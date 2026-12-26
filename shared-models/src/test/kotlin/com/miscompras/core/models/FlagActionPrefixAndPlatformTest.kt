package com.miscompras.core.models

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class FlagActionPrefixAndPlatformTest :
    StringSpec({
        "FlagPlatform.fromWireOrNull parses MOBILE and BACKEND case-insensitively and rejects unknown values" {
            FlagPlatform.fromWireOrNull("MOBILE") shouldBe FlagPlatform.MOBILE
            FlagPlatform.fromWireOrNull("mobile") shouldBe FlagPlatform.MOBILE
            FlagPlatform.fromWireOrNull("  backend ") shouldBe FlagPlatform.BACKEND
            FlagPlatform.fromWireOrNull("WEB") shouldBe null
            FlagPlatform.fromWireOrNull("") shouldBe null
            FlagPlatform.fromWireOrNull("   ") shouldBe null
            FlagPlatform.fromWireOrNull(null) shouldBe null
        }

        "FlagActionPrefix.matchByKey resolves canonical action prefixes and rejects bare prefixes or unknown keys" {
            FlagActionPrefix.matchByKey("is_checkout_v2") shouldBe FlagActionPrefix.IS
            FlagActionPrefix.matchByKey("LIST_ALLOWED_COUNTRIES") shouldBe FlagActionPrefix.LIST
            FlagActionPrefix.matchByKey("body_banner_payload") shouldBe FlagActionPrefix.BODY
            FlagActionPrefix.matchByKey("system_count_max_rooms") shouldBe FlagActionPrefix.SYSTEM_COUNT
            FlagActionPrefix.matchByKey("text_welcome_banner") shouldBe FlagActionPrefix.TEXT
            FlagActionPrefix.matchByKey("mode_sync_strategy") shouldBe FlagActionPrefix.MODE

            FlagActionPrefix.matchByKey("is_") shouldBe null
            FlagActionPrefix.matchByKey("sse_realtime_enabled") shouldBe null
            FlagActionPrefix.matchByKey("   ") shouldBe null
        }

        "FlagActionPrefix entries round-trip through CoreJson" {
            FlagActionPrefix.entries.forEach { prefix ->
                CoreJson.decodeFromString<FlagActionPrefix>(CoreJson.encodeToString(prefix)) shouldBe prefix
            }
        }
    })
