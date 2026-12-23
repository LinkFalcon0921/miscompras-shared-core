package com.miscompras.core.models

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class RoomCountsTest :
    StringSpec({
        "empty active list returns 0 progressPercent" {
            val counts =
                RoomCounts(
                    pending = 0,
                    awaitingDecision = 0,
                    completed = 0,
                    rejected = 2,
                    deleted = 3,
                    mediaCount = 0,
                    memberCount = 1,
                )

            counts.activeListTotal shouldBe 0
            counts.progressPercent shouldBe 0
        }

        "progressPercent excludes DELETED and REJECTED from denominator" {
            val counts =
                RoomCounts(
                    pending = 3,
                    awaitingDecision = 1,
                    completed = 8,
                    rejected = 1,
                    deleted = 2,
                    mediaCount = 4,
                    memberCount = 3,
                )

            counts.activeListTotal shouldBe 12
            counts.progressPercent shouldBe 66
        }
    })
