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

        "FlagSnapshot round-trips in snake_case with all FlagValue types without event_type discriminator leakage" {
            val nestedJson =
                JsonObject(
                    mapOf(
                        "event_type" to JsonPrimitive("custom_payload"),
                        "retries" to JsonPrimitive(3),
                        "tags" to JsonArray(listOf(JsonPrimitive("beta"), JsonPrimitive("fast"))),
                    ),
                )
            val snapshot =
                FlagSnapshot(
                    environment = FlagEnvironment.STAGING,
                    platform = FlagPlatform.MOBILE,
                    revision = "rev-2026-12-26-01",
                    values =
                        mapOf(
                            "checkout.v2" to FlagValue.BooleanValue(true),
                            "checkout.banner" to FlagValue.StringValue("Holiday"),
                            "checkout.max_items" to FlagValue.LongValue(50L),
                            "checkout.config" to FlagValue.JsonValue(nestedJson),
                        ),
                    source = "bootstrap",
                )

            val encoded = CoreJson.encodeToString(snapshot)
            val root = CoreJson.parseToJsonElement(encoded).jsonObject
            root["environment"]?.jsonPrimitive?.content shouldBe "STAGING"
            root["platform"]?.jsonPrimitive?.content shouldBe "MOBILE"
            root["revision"]?.jsonPrimitive?.content shouldBe "rev-2026-12-26-01"
            root["source"]?.jsonPrimitive?.content shouldBe "bootstrap"

            val valuesObj = root["values"]!!.jsonObject
            valuesObj["checkout.v2"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "boolean"
            valuesObj["checkout.v2"].toString() shouldNotContain "event_type"
            valuesObj["checkout.banner"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "string"
            valuesObj["checkout.max_items"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "long"
            valuesObj["checkout.config"]!!.jsonObject["type"]!!.jsonPrimitive.content shouldBe "json"

            CoreJson.decodeFromString<FlagSnapshot>(encoded) shouldBe snapshot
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
                    values = mapOf("rooms.live_sync" to FlagValue.BooleanValue(true)),
                    source = "bootstrap",
                )
            val withSnapshot = withoutSnapshot.copy(flagSnapshot = snapshot)
            val encodedWith = CoreJson.encodeToString(withSnapshot)
            CoreJson.decodeFromString<BootstrapConfigDto>(encodedWith) shouldBe withSnapshot
        }
    })
