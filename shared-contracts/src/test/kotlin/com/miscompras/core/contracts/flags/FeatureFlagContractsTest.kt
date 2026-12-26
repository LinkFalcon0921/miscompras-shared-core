package com.miscompras.core.contracts.flags

import com.miscompras.core.contracts.ErrorCategory
import com.miscompras.core.contracts.StandardErrorResponse
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEnvironment
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagPlatform
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import io.kotest.assertions.json.shouldContainJsonKey
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf

class FeatureFlagContractsTest :
    StringSpec({
        val devContext =
            FlagEvaluationContext(
                userId = "user-secret-123",
                platform = FlagPlatform.MOBILE,
                environment = FlagEnvironment.DEV,
                attributes = mapOf("cohort" to "beta"),
            )

        "all FlagAccessError variants project cleanly to snake_case StandardErrorResponse without leaking context" {
            val cases =
                listOf(
                    Triple(
                        FlagAccessError.Offline(flagKey = "checkout.v2", retryAfterSeconds = 10L),
                        FlagErrorCodes.FLAG_OFFLINE,
                        ErrorCategory.DEPENDENCY,
                    ),
                    Triple(
                        FlagAccessError.Timeout(flagKey = "checkout.v2", retryAfterSeconds = 5L),
                        FlagErrorCodes.FLAG_TIMEOUT,
                        ErrorCategory.DEPENDENCY,
                    ),
                    Triple(
                        FlagAccessError.Unauthorized(flagKey = "checkout.v2"),
                        FlagErrorCodes.FLAG_UNAUTHORIZED,
                        ErrorCategory.AUTH,
                    ),
                    Triple(
                        FlagAccessError.Ineligible(flagKey = "checkout.v2"),
                        FlagErrorCodes.FLAG_INELIGIBLE,
                        ErrorCategory.AUTH,
                    ),
                    Triple(
                        FlagAccessError.ProviderUnavailable(flagKey = "checkout.v2", retryAfterSeconds = 30L),
                        FlagErrorCodes.FLAG_PROVIDER_UNAVAILABLE,
                        ErrorCategory.DEPENDENCY,
                    ),
                )

            cases.forEach { (error, expectedCode, expectedCategory) ->
                val exception = FlagAccessException(error)
                val response = exception.toStandardErrorResponse(requestId = "req-42")
                response.code shouldBe expectedCode
                response.category shouldBe expectedCategory
                response.requestId shouldBe "req-42"
                response.details shouldBe mapOf("flag_key" to "checkout.v2")

                val json = CoreJson.encodeToString(response)
                json.shouldContainJsonKey("request_id")
                json.shouldContainJsonKey("retry_after_seconds")
                json shouldNotContain "user-secret-123"
                CoreJson.decodeFromString<StandardErrorResponse>(json) shouldBe response
            }
        }

        "FlagProviderLink.link rejects duplicate instances and preserves immutability across shared fallback links" {
            val sharedFallback =
                object : FlagProviderLink {
                    override val sourceName: String = "fallback"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue = FlagValue.StringValue("from-fallback")

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot =
                        FlagSnapshot(
                            environment = context.environment,
                            platform = context.platform,
                            revision = "fb-1",
                            flags = mapOf("k" to FlagEntry.Resolved(FlagValue.StringValue("from-fallback"))),
                            source = sourceName,
                        )
                }

            shouldThrow<IllegalArgumentException> {
                FlagProviderLink.link(sharedFallback, sharedFallback)
            }

            FlagProviderLink.link(sharedFallback) shouldBe sharedFallback

            val primaryA =
                object : FlagProviderLink {
                    override val sourceName: String = "primary-a"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue? = if (key == "a") FlagValue.BooleanValue(true) else null

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? = null
                }
            val primaryB =
                object : FlagProviderLink {
                    override val sourceName: String = "primary-b"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue? = if (key == "b") FlagValue.BooleanValue(false) else null

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? = null
                }

            val chainA = FlagProviderLink.link(primaryA, sharedFallback)
            val chainB = FlagProviderLink.link(primaryB, sharedFallback)

            chainA.sourceName shouldBe "primary-a->fallback"
            chainB.sourceName shouldBe "primary-b->fallback"
            chainA.evaluate("a", devContext) shouldBe FlagValue.BooleanValue(true)
            chainA.evaluate("missing", devContext) shouldBe FlagValue.StringValue("from-fallback")
            chainB.evaluate("b", devContext) shouldBe FlagValue.BooleanValue(false)
            chainB.evaluate("missing", devContext) shouldBe FlagValue.StringValue("from-fallback")
        }

        "FlagProviderLink falls through on fallback-eligible errors and short-circuits on Unauthorized/Ineligible" {
            var fallbackCalls = 0
            val fallback =
                object : FlagProviderLink {
                    override val sourceName: String = "cache"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue {
                        fallbackCalls++
                        return FlagValue.BooleanValue(true)
                    }

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot {
                        fallbackCalls++
                        return FlagSnapshot(
                            environment = context.environment,
                            platform = context.platform,
                            revision = "cache-1",
                            flags = mapOf("f" to FlagEntry.Resolved(FlagValue.BooleanValue(true))),
                            source = sourceName,
                        )
                    }
                }

            val offlinePrimary =
                object : FlagProviderLink {
                    override val sourceName: String = "remote"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue = throw FlagAccessException(FlagAccessError.Offline(flagKey = key))

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot =
                        throw FlagAccessException(FlagAccessError.Timeout())
                }

            val fallbackChain = FlagProviderLink.link(offlinePrimary, fallback)
            fallbackChain.evaluate("f", devContext) shouldBe FlagValue.BooleanValue(true)
            fallbackChain.evaluateSnapshot(devContext)?.source shouldBe "cache"
            fallbackCalls shouldBe 2

            fallbackCalls = 0
            val unauthorizedPrimary =
                object : FlagProviderLink {
                    override val sourceName: String = "remote"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue = throw FlagAccessException(FlagAccessError.Unauthorized(flagKey = key))

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot =
                        throw FlagAccessException(FlagAccessError.Ineligible())
                }

            val authChain = FlagProviderLink.link(unauthorizedPrimary, fallback)
            shouldThrow<FlagAccessException> {
                authChain.evaluate("f", devContext)
            }.error.shouldBeInstanceOf<FlagAccessError.Unauthorized>()
            shouldThrow<FlagAccessException> {
                authChain.evaluateSnapshot(devContext)
            }.error.shouldBeInstanceOf<FlagAccessError.Ineligible>()
            fallbackCalls shouldBe 0
        }

        "FlagProviderLink propagates last error or ProviderUnavailable when chain is exhausted" {
            val emptyProvider =
                object : FlagProviderLink {
                    override val sourceName: String = "empty"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue? = null

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? = null
                }
            val secondEmpty =
                object : FlagProviderLink {
                    override val sourceName: String = "empty-2"

                    override fun evaluate(
                        key: String,
                        context: FlagEvaluationContext,
                    ): FlagValue? = null

                    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? = null
                }

            val emptyChain = FlagProviderLink.link(emptyProvider, secondEmpty)
            emptyChain.evaluate("unknown", devContext) shouldBe null
            shouldThrow<FlagAccessException> {
                emptyChain.evaluateSnapshot(devContext)
            }.error.shouldBeInstanceOf<FlagAccessError.ProviderUnavailable>()
            FlagErrorCodes.FLAG_TYPE_MISMATCH shouldBe "FLAG_TYPE_MISMATCH"
        }
    })
