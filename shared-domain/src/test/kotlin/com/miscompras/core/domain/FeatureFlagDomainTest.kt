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
import com.miscompras.core.models.FlagEnvironment
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagPlatform
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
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

        "mocked unleash provider in chain resolves typed evaluations and snapshots" {
            val jsonPayload = JsonObject(mapOf("max_retries" to JsonPrimitive(3)))
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "unleash-rev-42",
                    values =
                        mapOf(
                            "checkout.enabled" to FlagValue.BooleanValue(true),
                            "checkout.label" to FlagValue.StringValue("Fast Checkout"),
                            "checkout.limit" to FlagValue.LongValue(25L),
                            "checkout.config" to FlagValue.JsonValue(jsonPayload),
                            "rooms.beta" to FlagValue.BooleanValue(false),
                        ),
                    source = "unleash",
                )

            val mockedUnleash = mockk<FlagProviderLink>()
            every { mockedUnleash.sourceName } returns "unleash"
            every { mockedUnleash.evaluate(any(), devMobileContext) } answers {
                snapshot.values[firstArg()]
            }
            every { mockedUnleash.evaluateSnapshot(devMobileContext) } returns snapshot

            val evaluator = DefaultFeatureFlagEvaluator(FlagProviderLink.link(mockedUnleash))

            evaluator.evaluateBoolean("checkout.enabled", devMobileContext, defaultValue = false) shouldBe true
            evaluator.evaluateString("checkout.label", devMobileContext, defaultValue = "") shouldBe "Fast Checkout"
            evaluator.evaluateLong("checkout.limit", devMobileContext, defaultValue = 0L) shouldBe 25L
            evaluator.evaluateJson("checkout.config", devMobileContext, JsonObject(emptyMap())) shouldBe jsonPayload
            evaluator.evaluateBoolean("checkout.missing", devMobileContext, defaultValue = false) shouldBe false
            evaluator.evaluateSnapshot(devMobileContext) shouldBe snapshot

            val checkoutManager = DefaultScopedFlagManager("checkout", devMobileContext, evaluator)
            checkoutManager.isEnabled("enabled") shouldBe true
            checkoutManager.getString("label") shouldBe "Fast Checkout"
            checkoutManager.getLong("limit") shouldBe 25L
            checkoutManager.getJson("config", JsonObject(emptyMap())) shouldBe jsonPayload
            checkoutManager.snapshot().values.keys shouldBe setOf("enabled", "label", "limit", "config")

            val childManager = checkoutManager.childScope("nested")
            childManager.scope shouldBe "checkout.nested"
            childManager.isEnabled("missing", defaultValue = true) shouldBe true
        }

        "missing or failing provider propagates typed FlagAccessException and projects via ErrorHandlerChainLink" {
            val failureCases =
                listOf(
                    FlagAccessError.Offline(flagKey = "checkout.enabled", retryAfterSeconds = 5L) to
                        Pair(FlagErrorCodes.FLAG_OFFLINE, ErrorCategory.DEPENDENCY),
                    FlagAccessError.Timeout(flagKey = "checkout.enabled", retryAfterSeconds = 2L) to
                        Pair(FlagErrorCodes.FLAG_TIMEOUT, ErrorCategory.DEPENDENCY),
                    FlagAccessError.Unauthorized(flagKey = "checkout.enabled") to
                        Pair(FlagErrorCodes.FLAG_UNAUTHORIZED, ErrorCategory.AUTH),
                    FlagAccessError.Ineligible(flagKey = "checkout.enabled") to
                        Pair(FlagErrorCodes.FLAG_INELIGIBLE, ErrorCategory.AUTH),
                    FlagAccessError.ProviderUnavailable(flagKey = "checkout.enabled") to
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
                        evaluator.evaluateBoolean("checkout.enabled", devMobileContext, defaultValue = false)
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

            // Unrelated exceptions delegate to downstream ErrorHandlerChainLink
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
                    values = mapOf("sync.enabled" to FlagValue.BooleanValue(true)),
                    source = "bootstrap",
                )
            val prodSnapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.PROD,
                    platform = FlagPlatform.BACKEND,
                    revision = "prod-1",
                    values = mapOf("sync.enabled" to FlagValue.BooleanValue(false)),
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

            devManager.isEnabled("enabled") shouldBe true
            prodManager.isEnabled("enabled") shouldBe false
            devManager.snapshot().revision shouldBe "dev-1"
            prodManager.snapshot().revision shouldBe "prod-1"

            // Missing environment/platform in chain throws ProviderUnavailable on snapshot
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
                    evaluator.evaluateBoolean("checkout.enabled", badContext, defaultValue = false)
                }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()
            }
        }

        "DefaultFeatureFlagEvaluator rejects blank keys and value type mismatches with Ineligible" {
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "r1",
                    values = mapOf("flag.str" to FlagValue.StringValue("hello")),
                    source = "cache",
                )
            val evaluator = DefaultFeatureFlagEvaluator(SnapshotFlagProviderLink(snapshot))

            shouldThrow<FlagAccessException> {
                evaluator.evaluate("  ", devMobileContext)
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()

            shouldThrow<FlagAccessException> {
                evaluator.evaluateBoolean("flag.str", devMobileContext, defaultValue = false)
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()

            shouldThrow<FlagAccessException> {
                evaluator.evaluateLong("flag.str", devMobileContext, defaultValue = 0L)
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()

            shouldThrow<FlagAccessException> {
                evaluator.evaluateJson("flag.str", devMobileContext, JsonObject(emptyMap()))
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()
        }
    })
