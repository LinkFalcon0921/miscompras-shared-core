package com.miscompras.core.domain

import com.miscompras.core.contracts.ErrorCategory
import com.miscompras.core.contracts.ErrorHandlerChainLink
import com.miscompras.core.contracts.StandardErrorCodes
import com.miscompras.core.contracts.StandardErrorResponse
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.flags.FlagAccessError
import com.miscompras.core.contracts.flags.FlagAccessException
import com.miscompras.core.contracts.flags.FlagErrorCodes
import com.miscompras.core.contracts.flags.FlagProviderLink
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEnvironment
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagPlatform
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import com.miscompras.core.models.FlagValueType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class FeatureFlagDomainTest :
    StringSpec({
        val devMobileContext =
            FlagEvaluationContext(
                userId = "user-1",
                platform = FlagPlatform.MOBILE,
                environment = FlagEnvironment.DEV,
                attributes = mapOf("app_version" to "1.4.0", "locale" to "es-CO"),
            )

        val prodBackendContext =
            FlagEvaluationContext(
                userId = null,
                platform = FlagPlatform.BACKEND,
                environment = FlagEnvironment.PROD,
                attributes = mapOf("region" to "us-east"),
            )

        "mocked unleash provider in chain resolves flat keys, optional namespaced scopes, and snapshots" {
            val jsonPayload = JsonObject(mapOf("max_retries" to JsonPrimitive(3)))
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "unleash-rev-42",
                    flags =
                        mapOf(
                            "sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "checkout.enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "checkout.label" to FlagEntry.Resolved(FlagValue.StringValue("Fast Checkout")),
                            "checkout.limit" to FlagEntry.Resolved(FlagValue.LongValue(25L)),
                            "checkout.config" to FlagEntry.Resolved(FlagValue.JsonValue(jsonPayload)),
                            "rooms.beta" to FlagEntry.Resolved(FlagValue.BooleanValue(false)),
                        ),
                    source = "unleash",
                )

            val mockedUnleash = mockk<FlagProviderLink>()
            every { mockedUnleash.sourceName } returns "unleash"
            every { mockedUnleash.evaluate(any(), devMobileContext) } answers {
                (snapshot.flags[firstArg()] as? FlagEntry.Resolved)?.data
            }
            every { mockedUnleash.evaluateSnapshot(devMobileContext) } returns snapshot

            val evaluator = DefaultFeatureFlagEvaluator(FlagProviderLink.link(mockedUnleash))

            evaluator.evaluateBoolean("sse_realtime_enabled", devMobileContext, defaultValue = false) shouldBe true
            evaluator.evaluateBoolean("checkout.enabled", devMobileContext, defaultValue = false) shouldBe true
            evaluator.evaluateString("checkout.label", devMobileContext, defaultValue = "") shouldBe "Fast Checkout"
            evaluator.evaluateLong("checkout.limit", devMobileContext, defaultValue = 0L) shouldBe 25L
            evaluator.evaluateJson("checkout.config", devMobileContext, JsonObject(emptyMap())) shouldBe jsonPayload
            evaluator.evaluateBoolean("checkout.missing", devMobileContext, defaultValue = false) shouldBe false
            evaluator.evaluateSnapshot(devMobileContext) shouldBe snapshot

            // Exact flat keys without forced prefix
            val flatManager =
                DefaultScopedFlagManager(
                    scope = "bootstrap",
                    context = devMobileContext,
                    evaluator = evaluator,
                    allowedKeys = setOf("sse_realtime_enabled"),
                )
            flatManager.isEnabled("sse_realtime_enabled") shouldBe true
            flatManager.isEnabled("rooms.beta", defaultValue = true) shouldBe true
            flatManager.snapshot().flags.keys shouldBe setOf("sse_realtime_enabled")

            // Opt-in namespace prefixing with separator = "."
            val checkoutManager =
                DefaultScopedFlagManager(
                    scope = "checkout",
                    context = devMobileContext,
                    evaluator = evaluator,
                    separator = DefaultScopedFlagManager.DEFAULT_SEPARATOR,
                )
            checkoutManager.isEnabled("enabled") shouldBe true
            checkoutManager.getString("label") shouldBe "Fast Checkout"
            checkoutManager.getLong("limit") shouldBe 25L
            checkoutManager.getJson("config", JsonObject(emptyMap())) shouldBe jsonPayload
            checkoutManager.snapshot().flags.keys shouldBe setOf("enabled", "label", "limit", "config")

            val childManager = checkoutManager.childScope("nested")
            childManager.scope shouldBe "checkout.nested"
            childManager.isEnabled("missing", defaultValue = true) shouldBe true
        }

        "missing or failing provider propagates typed FlagAccessException and projects via ErrorHandlerChainLink" {
            val failureCases =
                listOf(
                    FlagAccessError.Offline(flagKey = "sse_realtime_enabled", retryAfterSeconds = 5L) to
                        Pair(FlagErrorCodes.FLAG_OFFLINE, ErrorCategory.DEPENDENCY),
                    FlagAccessError.Timeout(flagKey = "sse_realtime_enabled", retryAfterSeconds = 2L) to
                        Pair(FlagErrorCodes.FLAG_TIMEOUT, ErrorCategory.DEPENDENCY),
                    FlagAccessError.Unauthorized(flagKey = "sse_realtime_enabled") to
                        Pair(FlagErrorCodes.FLAG_UNAUTHORIZED, ErrorCategory.AUTH),
                    FlagAccessError.Ineligible(flagKey = "sse_realtime_enabled") to
                        Pair(FlagErrorCodes.FLAG_INELIGIBLE, ErrorCategory.AUTH),
                    FlagAccessError.ProviderUnavailable(flagKey = "sse_realtime_enabled") to
                        Pair(FlagErrorCodes.FLAG_PROVIDER_UNAVAILABLE, ErrorCategory.DEPENDENCY),
                )

            val fallbackLink =
                object : ErrorHandlerChainLink<String, StandardErrorResponse>() {
                    override fun tryHandle(
                        cause: Throwable,
                        context: String,
                    ): StandardErrorResponse =
                        StandardErrorResponse(
                            code = StandardErrorCodes.INTERNAL_ERROR,
                            category = ErrorCategory.INTERNAL,
                            message = "Unexpected error",
                            requestId = context,
                        )
                }
            val errorChain =
                ErrorHandlerChainLink.link(
                    DefaultFlagAccessErrorHandlerLink<String>(requestIdExtractor = { it }),
                    fallbackLink,
                )

            failureCases.forEach { (accessError, expected) ->
                val failingProvider = mockk<FlagProviderLink>()
                every { failingProvider.sourceName } returns "unleash"
                every { failingProvider.evaluate(any(), any()) } throws FlagAccessException(accessError)
                every { failingProvider.evaluateSnapshot(any()) } throws FlagAccessException(accessError)

                val evaluator = DefaultFeatureFlagEvaluator(FlagProviderLink.link(failingProvider))

                val thrownEval =
                    shouldThrow<FlagAccessException> {
                        evaluator.evaluateBoolean("sse_realtime_enabled", devMobileContext, defaultValue = false)
                    }
                thrownEval.error shouldBe accessError

                val thrownSnapshot =
                    shouldThrow<FlagAccessException> {
                        evaluator.evaluateSnapshot(devMobileContext)
                    }
                thrownSnapshot.error shouldBe accessError

                val projected = errorChain.handle(thrownEval, "req-99")!!
                projected.code shouldBe expected.first
                projected.category shouldBe expected.second
                projected.requestId shouldBe "req-99"
                CoreJson.decodeFromString<StandardErrorResponse>(CoreJson.encodeToString(projected)) shouldBe projected
            }

            val fallbackResponse = errorChain.handle(IllegalStateException("boom"), "req-100")!!
            fallbackResponse.code shouldBe StandardErrorCodes.INTERNAL_ERROR
            fallbackResponse.category shouldBe ErrorCategory.INTERNAL
        }

        "SnapshotFlagProviderLink isolates DEV and PROD environments across ScopedFlagManagers" {
            val devSnapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "dev-1",
                    flags = mapOf("sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true))),
                    source = "bootstrap",
                )
            val prodSnapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.PROD,
                    platform = FlagPlatform.BACKEND,
                    revision = "prod-1",
                    flags = mapOf("sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(false))),
                    source = "bootstrap",
                )

            val chain =
                FlagProviderLink.link(
                    SnapshotFlagProviderLink(devSnapshot),
                    SnapshotFlagProviderLink(prodSnapshot),
                )
            val evaluator = DefaultFeatureFlagEvaluator(chain)

            val devManager = DefaultScopedFlagManager("sync", devMobileContext, evaluator)
            val prodManager = DefaultScopedFlagManager("sync", prodBackendContext, evaluator)

            devManager.isEnabled("sse_realtime_enabled") shouldBe true
            prodManager.isEnabled("sse_realtime_enabled") shouldBe false
            devManager.snapshot().revision shouldBe "dev-1"
            prodManager.snapshot().revision shouldBe "prod-1"

            val stagingContext = devMobileContext.copy(environment = FlagEnvironment.STAGING)
            shouldThrow<FlagAccessException> {
                evaluator.evaluateSnapshot(stagingContext)
            }.error.shouldBeInstanceOf<FlagAccessError.ProviderUnavailable>()
        }

        "DefaultFlagContextValidator blocks sensitive attributes and allows benign metadata" {
            val validator = DefaultFlagContextValidator()

            validator.validate(devMobileContext) shouldBe PolicyDecision.Allowed
            validator.validate(
                devMobileContext.copy(attributes = mapOf("monkey_count" to "5", "theme" to "dark")),
            ) shouldBe PolicyDecision.Allowed

            val blockedContexts =
                listOf(
                    devMobileContext.copy(userId = "   "),
                    devMobileContext.copy(attributes = mapOf("auth_token" to "abc")),
                    devMobileContext.copy(attributes = mapOf("clientSecret" to "xyz")),
                    devMobileContext.copy(attributes = mapOf("api_key" to "123")),
                    devMobileContext.copy(attributes = mapOf("encrypted_envelope" to "{}")),
                    devMobileContext.copy(attributes = mapOf("roomKey" to "raw")),
                    devMobileContext.copy(attributes = mapOf("header" to "Bearer eyJhbGciOiJIUzI1NiJ9.a.b")),
                    devMobileContext.copy(attributes = mapOf("jwt_raw" to "eyJhbGciOiJIUzI1NiJ9.payload.sig")),
                    devMobileContext.copy(
                        attributes = mapOf("payload" to """{"ciphertext":"abc","nonce":"def"}"""),
                    ),
                    devMobileContext.copy(attributes = mapOf("" to "blank-key")),
                )

            val evaluator =
                DefaultFeatureFlagEvaluator(
                    SnapshotFlagProviderLink(
                        FlagSnapshot(
                            environment = FlagEnvironment.DEV,
                            platform = FlagPlatform.MOBILE,
                            revision = "r1",
                            source = "cache",
                        ),
                    ),
                    validator,
                )

            blockedContexts.forEach { badContext ->
                validator.validate(badContext).shouldBeInstanceOf<PolicyDecision.Denied>()
                shouldThrow<FlagAccessException> {
                    evaluator.evaluateBoolean("sse_realtime_enabled", badContext, defaultValue = false)
                }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()
            }
        }

        "type mismatch returns per-flag FlagEntry.Failed without breaking other snapshot flags or throwing Ineligible" {
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "r-mix",
                    flags =
                        mapOf(
                            "sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "system_count_limit" to FlagEntry.Resolved(FlagValue.StringValue("not-a-number")),
                        ),
                    source = "bootstrap",
                )
            val evaluator = DefaultFeatureFlagEvaluator(SnapshotFlagProviderLink(snapshot))

            // Blank keys remain rejected with Ineligible
            shouldThrow<FlagAccessException> {
                evaluator.evaluate("  ", devMobileContext)
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()

            // Typed getters fall back to defaultValue instead of throwing Ineligible
            evaluator.evaluateBoolean("system_count_limit", devMobileContext, defaultValue = false) shouldBe false
            evaluator.evaluateLong("system_count_limit", devMobileContext, defaultValue = 42L) shouldBe 42L
            evaluator.evaluateJson("system_count_limit", devMobileContext, JsonObject(emptyMap())) shouldBe
                JsonObject(emptyMap())

            // Per-flag entry inspection surfaces FLAG_TYPE_MISMATCH with safe details
            val entry =
                evaluator
                    .evaluateEntry("system_count_limit", devMobileContext, FlagValueType.LONG)
                    .shouldBeInstanceOf<FlagEntry.Failed>()
            entry.error.code shouldBe FlagErrorCodes.FLAG_TYPE_MISMATCH
            entry.error.details shouldBe
                mapOf(
                    "expected_type" to "long",
                    "actual_type" to "string",
                    "source" to "bootstrap",
                )

            // Snapshot with expectedTypes fails only the mismatched flag while keeping others Resolved
            val evaluatedSnapshot =
                evaluator.evaluateSnapshot(
                    context = devMobileContext,
                    expectedTypes =
                        mapOf(
                            "sse_realtime_enabled" to FlagValueType.BOOLEAN,
                            "system_count_limit" to FlagValueType.LONG,
                        ),
                )
            evaluatedSnapshot.flags["sse_realtime_enabled"] shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(true))
            val failedSnapEntry =
                evaluatedSnapshot.flags["system_count_limit"].shouldBeInstanceOf<FlagEntry.Failed>()
            failedSnapEntry.error.code shouldBe FlagErrorCodes.FLAG_TYPE_MISMATCH
            failedSnapEntry.error.details["expected_type"] shouldBe "long"
            failedSnapEntry.error.details["actual_type"] shouldBe "string"
            failedSnapEntry.error.details["source"] shouldBe "bootstrap"

            val manager = DefaultScopedFlagManager("bootstrap", devMobileContext, evaluator)
            manager.evaluateEntry("system_count_limit", FlagValueType.LONG).shouldBeInstanceOf<FlagEntry.Failed>()
            manager.evaluateEntry("sse_realtime_enabled", FlagValueType.BOOLEAN) shouldBe
                FlagEntry.Resolved(FlagValue.BooleanValue(true))
        }
    })
