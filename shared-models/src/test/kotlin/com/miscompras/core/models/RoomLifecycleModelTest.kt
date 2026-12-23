package com.miscompras.core.models

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class RoomLifecycleModelTest :
    StringSpec({
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 12)

        "RoomLifecycleMode.isEphemeral is true only for EPHEMERAL_TTL" {
            RoomLifecycleMode.EPHEMERAL_TTL.isEphemeral shouldBe true
            RoomLifecycleMode.MANUAL_CLOSE.isEphemeral shouldBe false
            RoomLifecycleMode.PERMANENT.isEphemeral shouldBe false
            RoomLifecycleMode.RECURRENT.isEphemeral shouldBe false
        }

        "ephemeral active vs closed rooms compute isImmutableRecord and round-trip" {
            val activeEphemeral =
                RoomSummaryDto(
                    roomId = "r-eph-1",
                    encryptedMetadata = env,
                    state = RoomState.ACTIVE,
                    lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL,
                    currentSequence = 1L,
                    activeKeyVersion = 1,
                    createdByActorId = "owner-1",
                    createdAt = "2026-12-23T08:00:00.000Z",
                )
            activeEphemeral.isImmutableRecord shouldBe false
            activeEphemeral.isDeleted shouldBe false
            CoreJson.decodeFromString<RoomSummaryDto>(CoreJson.encodeToString(activeEphemeral)) shouldBe activeEphemeral

            val closedEphemeral = activeEphemeral.copy(state = RoomState.CLOSED)
            closedEphemeral.isImmutableRecord shouldBe true
            CoreJson.decodeFromString<RoomSummaryDto>(CoreJson.encodeToString(closedEphemeral)) shouldBe closedEphemeral
        }

        "common active vs deleted rooms compute isDeleted and preserve payment state" {
            val activeCommon =
                RoomSummaryDto(
                    roomId = "r-com-1",
                    encryptedMetadata = env,
                    state = RoomState.ACTIVE,
                    lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                    currentSequence = 3L,
                    activeKeyVersion = 1,
                    createdByActorId = "owner-1",
                    createdAt = "2026-12-23T08:00:00.000Z",
                )
            activeCommon.isImmutableRecord shouldBe false
            activeCommon.isDeleted shouldBe false

            val deletedCommon =
                activeCommon.copy(
                    deletedAtUtc = "2026-12-23T09:00:00.000Z",
                    deletedByActorId = "owner-1",
                )
            deletedCommon.isDeleted shouldBe true
            deletedCommon.isImmutableRecord shouldBe false
            CoreJson.decodeFromString<RoomSummaryDto>(CoreJson.encodeToString(deletedCommon)) shouldBe deletedCommon
        }
    })
