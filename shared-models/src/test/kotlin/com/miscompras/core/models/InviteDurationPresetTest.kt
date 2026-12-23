package com.miscompras.core.models

import io.kotest.assertions.json.shouldEqualJson
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class InviteDurationPresetTest :
    StringSpec({
        "standard presets round-trip through CoreJson with ISO-8601 duration strings" {
            val expectedJson =
                mapOf(
                    InviteDurationPreset.TWO_HOURS to """{"duration":"PT2H"}""",
                    InviteDurationPreset.FOUR_HOURS to """{"duration":"PT4H"}""",
                    InviteDurationPreset.TWENTY_FOUR_HOURS to """{"duration":"PT24H"}""",
                    InviteDurationPreset.THREE_DAYS to """{"duration":"PT72H"}""",
                )

            expectedJson.forEach { (preset, jsonText) ->
                val encoded = CoreJson.encodeToString(preset)
                encoded shouldEqualJson jsonText
                CoreJson.decodeFromString<InviteDurationPreset>(encoded) shouldBe preset
            }
        }

        "custom positive finite duration is accepted and round-trips" {
            val custom = InviteDurationPreset(90.minutes)
            val encoded = CoreJson.encodeToString(custom)
            encoded shouldEqualJson """{"duration":"PT1H30M"}"""
            CoreJson.decodeFromString<InviteDurationPreset>(encoded) shouldBe custom
        }

        "zero, negative, and infinite durations throw IllegalArgumentException" {
            shouldThrow<IllegalArgumentException> {
                InviteDurationPreset(Duration.ZERO)
            }
            shouldThrow<IllegalArgumentException> {
                InviteDurationPreset((-5).minutes)
            }
            shouldThrow<IllegalArgumentException> {
                InviteDurationPreset(Duration.INFINITE)
            }
        }
    })
