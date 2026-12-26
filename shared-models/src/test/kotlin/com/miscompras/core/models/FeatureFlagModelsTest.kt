package com.miscompras.core.models

import io.kotest.assertions.json.shouldContainJsonKey
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class FeatureFlagModelsTest :
    StringSpec({
        "FlagPlatform and FlagEnvironment contain expected entries and round-trip through CoreJson" {
            FlagPlatform.entries shouldContainExactly listOf(FlagPlatform.MOBILE, FlagPlatform.BACKEND)
            FlagEnvironment.entries shouldContainExactly
                listOf(FlagEnvironment.DEV, FlagEnvironment.STAGING, FlagEnvironment.PROD)

            FlagPlatform.entries.forEach {
                CoreJson.decodeFromString<FlagPlatform>(CoreJson.encodeToString(it)) shouldBe it
            }
            FlagEnvironment.entries.forEach {
                CoreJson.decodeFromString<FlagEnvironment>(CoreJson.encodeToString(it)) shouldBe it
            }
        }

        "FlagSnapshot round-trips in snake_case with mixed Resolved and Failed entries without event_type leakage" {
            val nestedJson =
                JsonObject(
                    mapOf(
                        "retries" to JsonPrimitive(3),
                        "tags" to JsonArray(listOf(JsonPrimitive("beta"), JsonPrimitive("fast"))),
                    ),
                )
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.STAGING,
                    platform = FlagPlatform.MOBILE,
                    revision = "rev-2026-12-26-01",
                    flags =
                        mapOf(
                            "sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true)),
                            "checkout_banner" to FlagEntry.Resolved(FlagValue.StringValue("Holiday")),
                            "system_count_max_items" to FlagEntry.Resolved(FlagValue.LongValue(50L)),
                            "body_checkout_config" to FlagEntry.Resolved(FlagValue.JsonValue(nestedJson)),
                            "broken_limit" to
                                FlagEntry.Failed(
                                    FlagEntryError(
                                        code = "FLAG_TYPE_MISMATCH",
                                        reason = "Expected long but got string.",
                                        details =
                                            mapOf(
                                                "expected_type" to "long",
                                                "actual_type" to "string",
                                                "source" to "bootstrap",
                                            ),
                                    ),
                                ),
                        ),
                    source = "bootstrap",
                )

            val encoded = CoreJson.encodeToString(snapshot)
            encoded shouldNotContain "event_type"

            val root = CoreJson.parseToJsonElement(encoded).jsonObject
            root["environment"]?.jsonPrimitive?.content shouldBe "STAGING"
            root["platform"]?.jsonPrimitive?.content shouldBe "MOBILE"
            root["revision"]?.jsonPrimitive?.content shouldBe "rev-2026-12-26-01"
            root["source"]?.jsonPrimitive?.content shouldBe "bootstrap"

            val flagsObj = root["flags"]!!.jsonObject
            val resolvedBool = flagsObj["sse_realtime_enabled"]!!.jsonObject
            resolvedBool["status"]!!.jsonPrimitive.content shouldBe "ok"
            resolvedBool["data"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "boolean"

            val resolvedStr = flagsObj["checkout_banner"]!!.jsonObject
            resolvedStr["status"]!!.jsonPrimitive.content shouldBe "ok"
            resolvedStr["data"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "string"

            val resolvedLong = flagsObj["system_count_max_items"]!!.jsonObject
            resolvedLong["status"]!!.jsonPrimitive.content shouldBe "ok"
            resolvedLong["data"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "long"

            val resolvedJson = flagsObj["body_checkout_config"]!!.jsonObject
            resolvedJson["status"]!!.jsonPrimitive.content shouldBe "ok"
            resolvedJson["data"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "json"

            val failedEntry = flagsObj["broken_limit"]!!.jsonObject
            failedEntry["status"]!!.jsonPrimitive.content shouldBe "error"
            val errorObj = failedEntry["error"]!!.jsonObject
            errorObj["code"]!!.jsonPrimitive.content shouldBe "FLAG_TYPE_MISMATCH"
            errorObj["details"]!!.jsonObject["expected_type"]!!.jsonPrimitive.content shouldBe "long"
            errorObj["details"]!!.jsonObject["actual_type"]!!.jsonPrimitive.content shouldBe "string"

            CoreJson.decodeFromString<FlagSnapshot>(encoded) shouldBe snapshot
            snapshot.resolvedValues().keys shouldBe
                setOf("sse_realtime_enabled", "checkout_banner", "system_count_max_items", "body_checkout_config")
        }

        "FlagValueSerializer rejects malformed JSON envelopes" {
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagValue>("123") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagValue>("""{"value":true}""") }
            shouldThrow<SerializationException> {
                CoreJson.decodeFromString<FlagValue>("""{"type":123,"value":true}""")
            }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagValue>("""{"type":"boolean"}""") }
            shouldThrow<SerializationException> {
                CoreJson.decodeFromString<FlagValue>("""{"type":"boolean","value":"true"}""")
            }
            shouldThrow<SerializationException> {
                CoreJson.decodeFromString<FlagValue>("""{"type":"string","value":42}""")
            }
            shouldThrow<SerializationException> {
                CoreJson.decodeFromString<FlagValue>("""{"type":"long","value":"42"}""")
            }
            shouldThrow<SerializationException> {
                CoreJson.decodeFromString<FlagValue>("""{"type":"float","value":1.5}""")
            }
        }

        "FlagEntrySerializer and FlagEntryError reject malformed envelopes and blank fields" {
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("123") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("""{"data":true}""") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("""{"status":123}""") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("""{"status":"ok"}""") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("""{"status":"error"}""") }
            shouldThrow<SerializationException> { CoreJson.decodeFromString<FlagEntry>("""{"status":"unknown"}""") }

            shouldThrow<IllegalArgumentException> { FlagEntryError(code = " ", reason = "bad") }
            shouldThrow<IllegalArgumentException> { FlagEntryError(code = "FLAG_OFFLINE", reason = " ") }
        }

        "FlagSnapshot rejects blank revision or source" {
            shouldThrow<IllegalArgumentException> {
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.BACKEND,
                    revision = "   ",
                    source = "bootstrap",
                )
            }
            shouldThrow<IllegalArgumentException> {
                FlagSnapshot(
                    environment = FlagEnvironment.DEV,
                    platform = FlagPlatform.BACKEND,
                    revision = "r1",
                    source = "",
                )
            }
        }

        "BootstrapConfigDto round-trips with and without flag_snapshot" {
            @Suppress("DEPRECATION")
            val legacyFlags = FeatureFlagsConfig(flagsMap = mapOf("legacy" to true))
            val withoutSnapshot =
                BootstrapConfigDto(
                    featureFlags = legacyFlags,
                    moderationRulesVersion = 1,
                    ttlSeconds = 300L,
                )
            val encodedWithout = CoreJson.encodeToString(withoutSnapshot)
            encodedWithout.shouldContainJsonKey("flag_snapshot")
            CoreJson.decodeFromString<BootstrapConfigDto>(encodedWithout) shouldBe withoutSnapshot

            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.PROD,
                    platform = FlagPlatform.MOBILE,
                    revision = "etag-99",
                    flags = mapOf("sse_realtime_enabled" to FlagEntry.Resolved(FlagValue.BooleanValue(true))),
                    source = "bootstrap",
                )
            val withSnapshot = withoutSnapshot.copy(flagSnapshot = snapshot)
            val encodedWith = CoreJson.encodeToString(withSnapshot)
            encodedWith shouldNotContain "event_type"
            CoreJson.decodeFromString<BootstrapConfigDto>(encodedWith) shouldBe withSnapshot
        }
    })
