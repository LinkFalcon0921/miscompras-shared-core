package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiHeaders
import com.miscompras.core.contracts.ApiQueryParams
import com.miscompras.core.contracts.flags.FlagErrorCodes
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEnvironment
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagPlatform
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import com.miscompras.core.models.FlagValueType
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class FeatureFlagUtilitiesTest :
    StringSpec({
        "wire header and query constants for bootstrap platform filtering match contract" {
            ApiHeaders.FLAG_PLATFORM shouldBe "X-Flag-Platform"
            ApiHeaders.BACKEND_BOOTSTRAP_SECRET shouldBe "X-Backend-Bootstrap-Secret"
            ApiQueryParams.PLATFORM shouldBe "platform"
        }

        "DefaultFlagEnvironmentKeyMapper translates default and custom aliases/keys cleanly" {
            val defaultMapper = DefaultFlagEnvironmentKeyMapper()
            defaultMapper.toFlagEnvironment("local") shouldBe FlagEnvironment.DEV
            defaultMapper.toFlagEnvironment("qa") shouldBe FlagEnvironment.DEV
            defaultMapper.toFlagEnvironment("DEVELOPMENT") shouldBe FlagEnvironment.DEV
            defaultMapper.toFlagEnvironment("preprod") shouldBe FlagEnvironment.STAGING
            defaultMapper.toFlagEnvironment("production") shouldBe FlagEnvironment.PROD
            defaultMapper.toFlagEnvironment("unknown-env") shouldBe FlagEnvironment.DEV
            defaultMapper.toFlagEnvironment(null) shouldBe FlagEnvironment.DEV
            defaultMapper.toEnvironmentKey(FlagEnvironment.DEV) shouldBe "dev"
            defaultMapper.toEnvironmentKey(FlagEnvironment.STAGING) shouldBe "staging"
            defaultMapper.toEnvironmentKey(FlagEnvironment.PROD) shouldBe "prod"

            val customMapper =
                DefaultFlagEnvironmentKeyMapper(
                    customAliases = mapOf("canary" to FlagEnvironment.STAGING, " " to FlagEnvironment.PROD),
                    customKeysByEnvironment = mapOf(FlagEnvironment.PROD to "production-eu"),
                )
            customMapper.toFlagEnvironment("canary") shouldBe FlagEnvironment.STAGING
            customMapper.toFlagEnvironment("production-eu") shouldBe FlagEnvironment.PROD
            customMapper.toEnvironmentKey(FlagEnvironment.PROD) shouldBe "production-eu"

            DefaultFlagEnvironmentKeyMapper.parseFlagEnvironmentOrNull("DEV") shouldBe FlagEnvironment.DEV
            DefaultFlagEnvironmentKeyMapper.parseFlagEnvironmentOrNull("stage") shouldBe FlagEnvironment.STAGING
            DefaultFlagEnvironmentKeyMapper.parseFlagEnvironmentOrNull("production") shouldBe FlagEnvironment.PROD
            DefaultFlagEnvironmentKeyMapper.parseFlagEnvironmentOrNull("qa") shouldBe null
            DefaultFlagEnvironmentKeyMapper.parseFlagEnvironmentOrNull(null) shouldBe null
        }

        "DefaultFlagValueParser parses valid values and records FLAG_TYPE_MISMATCH for malformed inputs" {
            val parser = DefaultFlagValueParser()

            parser.parse("true", FlagValueType.BOOLEAN) shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(true))
            parser.parse("yes", FlagValueType.BOOLEAN) shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(true))
            parser.parse("0", FlagValueType.BOOLEAN) shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(false))
            parser.parse("off", FlagValueType.BOOLEAN) shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(false))

            val invalidBool = parser.parse("maybe", FlagValueType.BOOLEAN, source = "env-bootstrap")
            invalidBool.shouldBeInstanceOf<FlagEntry.Failed>()
            invalidBool.error.code shouldBe FlagErrorCodes.FLAG_TYPE_MISMATCH
            invalidBool.error.details["expected_type"] shouldBe "boolean"
            invalidBool.error.details["source"] shouldBe "env-bootstrap"

            parser.parse("42", FlagValueType.LONG) shouldBe FlagEntry.Resolved(FlagValue.LongValue(42L))
            val invalidLong = parser.parse("not-a-number", FlagValueType.LONG)
            invalidLong.shouldBeInstanceOf<FlagEntry.Failed>()
            invalidLong.error.code shouldBe FlagErrorCodes.FLAG_TYPE_MISMATCH

            parser.parse("hello", FlagValueType.STRING) shouldBe FlagEntry.Resolved(FlagValue.StringValue("hello"))

            val jsonObj = parser.parse("""{"retries":3}""", FlagValueType.JSON)
            jsonObj shouldBe
                FlagEntry.Resolved(FlagValue.JsonValue(JsonObject(mapOf("retries" to JsonPrimitive(3)))))

            val csvList = parser.parse("co, mx, ar", FlagValueType.JSON)
            csvList shouldBe
                FlagEntry.Resolved(
                    FlagValue.JsonValue(
                        JsonArray(listOf(JsonPrimitive("co"), JsonPrimitive("mx"), JsonPrimitive("ar"))),
                    ),
                )

            parser.parse("{broken", FlagValueType.JSON).shouldBeInstanceOf<FlagEntry.Failed>()
            parser.parse("  ,  ", FlagValueType.JSON).shouldBeInstanceOf<FlagEntry.Failed>()

            parser.parseByKey("is_beta_ui", "on") shouldBe FlagEntry.Resolved(FlagValue.BooleanValue(true))
            parser.parseByKey("system_count_max", "100") shouldBe FlagEntry.Resolved(FlagValue.LongValue(100L))
            parser.parseByKey("mode_cache", "hybrid") shouldBe FlagEntry.Resolved(FlagValue.StringValue("hybrid"))
            parser.parseByKey("plain_key", "true") shouldBe null
        }

        "DefaultScopedFlagManagerFactory creates flat and namespaced ScopedFlagManager instances" {
            val context =
                FlagEvaluationContext(
                    platform = FlagPlatform.MOBILE,
                    environment = FlagEnvironment.DEV,
                )
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.MOBILE,
                    revision = "rev-71",
                    flags =
                        mapOf(
                            "sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "checkout.fast_pay" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "internal_flag" to FlagEntry.Resolved(FlagValue.BooleanValue(false)),
                        ),
                    source = "bootstrap",
                )
            val evaluator = DefaultFeatureFlagEvaluator(SnapshotFlagProviderLink(snapshot))
            val factory = DefaultScopedFlagManagerFactory(evaluator)

            val flatManager =
                factory.create(
                    scope = "bootstrap",
                    context = context,
                    allowedKeys = setOf("sse_realtime_enabled"),
                )
            flatManager.isEnabled("sse_realtime_enabled") shouldBe true
            flatManager.isEnabled("internal_flag", defaultValue = true) shouldBe true
            flatManager.snapshot().flags.keys shouldBe setOf("sse_realtime_enabled")

            val namespacedManager =
                factory.create(
                    scope = "checkout",
                    context = context,
                    separator = ".",
                )
            namespacedManager.isEnabled("fast_pay") shouldBe true
            namespacedManager.snapshot().flags.keys shouldBe setOf("fast_pay")
        }
    })
