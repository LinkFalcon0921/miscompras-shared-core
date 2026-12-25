package com.miscompras.core.models

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

class DomainSyncModelsTest :
    FunSpec({
        val sampleEnvelope =
            EncryptedEnvelope(
                keyVersion = 1,
                algorithm = "AES-256-GCM",
                nonce = "bm9uY2UtMTIz",
                ciphertext = "Y2lwaGVydGV4dC0xMjM=",
                byteLength = 64,
            )

        test("MemberStatus serializes and deserializes all values") {
            MemberStatus.entries shouldBe listOf(MemberStatus.ACTIVE, MemberStatus.REMOVED)
            for (status in MemberStatus.entries) {
                val encoded = CoreJson.encodeToString(MemberStatus.serializer(), status)
                CoreJson.decodeFromString(MemberStatus.serializer(), encoded) shouldBe status
            }
        }

        test("SettlementDto round-trips JSON with expected snake_case keys and defaults") {
            val dto =
                SettlementDto(
                    id = "settle-1",
                    roomId = "room-1",
                    payerUserId = "user-a",
                    payeeUserId = "user-b",
                    paymentStatus = MemberPaymentStatus.PENDING,
                    encryptedSummary = sampleEnvelope,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_001_000L,
                )

            val json = CoreJson.encodeToString(SettlementDto.serializer(), dto)
            json shouldContain "\"settlement_id\":\"settle-1\""
            json shouldContain "\"payer_user_id\":\"user-a\""
            json shouldContain "\"payee_user_id\":\"user-b\""
            json shouldContain "\"is_immutable\":false"
            json shouldContain "\"version\":1"

            CoreJson.decodeFromString(SettlementDto.serializer(), json) shouldBe dto
        }

        test("RoomInviteSummaryDto round-trips JSON without exposing tokenHash") {
            val dto =
                RoomInviteSummaryDto(
                    id = "inv-1",
                    roomId = "room-1",
                    createdByUserId = "owner-1",
                    maxUses = 5,
                    currentUses = 2,
                    expiresAtEpochMs = 1_700_003_600_000L,
                    revokedAtEpochMs = null,
                    createdAtEpochMs = 1_700_000_000_000L,
                )

            val json = CoreJson.encodeToString(RoomInviteSummaryDto.serializer(), dto)
            json shouldContain "\"invite_id\":\"inv-1\""
            json shouldContain "\"max_uses\":5"
            json shouldContain "\"current_uses\":2"
            json shouldNotContain "token_hash"
            json shouldNotContain "tokenHash"

            CoreJson.decodeFromString(RoomInviteSummaryDto.serializer(), json) shouldBe dto
        }

        test("ValidationViolation enforces non-blank invariants and round-trips JSON") {
            val violation =
                ValidationViolation(
                    field = "payer_user_id",
                    code = "SELF_SETTLEMENT_NOT_ALLOWED",
                    message = "Payer and payee must be different",
                )

            val json = CoreJson.encodeToString(ValidationViolation.serializer(), violation)
            CoreJson.decodeFromString(ValidationViolation.serializer(), json) shouldBe violation

            shouldThrow<IllegalArgumentException> {
                ValidationViolation(field = " ", code = "ERR", message = "msg")
            }
            shouldThrow<IllegalArgumentException> {
                ValidationViolation(field = "f", code = "", message = "msg")
            }
            shouldThrow<IllegalArgumentException> {
                ValidationViolation(field = "f", code = "ERR", message = "   ")
            }
        }

        test("RoomSummaryDto and CardDto default version to 1L and preserve explicit version") {
            val room =
                RoomSummaryDto(
                    roomId = "room-1",
                    encryptedMetadata = sampleEnvelope,
                    state = RoomState.ACTIVE,
                    lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                    currentSequence = 10L,
                    activeKeyVersion = 1,
                    createdByActorId = "owner-1",
                    createdAt = "2026-12-25T00:00:00Z",
                )
            room.version shouldBe 1L

            val roomV3 = room.copy(version = 3L)
            val encodedRoom = CoreJson.encodeToString(RoomSummaryDto.serializer(), roomV3)
            encodedRoom shouldContain "\"version\":3"
            CoreJson.decodeFromString(RoomSummaryDto.serializer(), encodedRoom) shouldBe roomV3

            val card =
                CardDto(
                    cardId = "card-1",
                    roomId = "room-1",
                    state = CardState.PENDING,
                    encryptedPayload = sampleEnvelope,
                    lastActorId = "owner-1",
                    sequenceNumber = 11L,
                    updatedAt = "2026-12-25T00:01:00Z",
                )
            card.version shouldBe 1L

            val cardV4 = card.copy(version = 4L)
            val encodedCard = CoreJson.encodeToString(CardDto.serializer(), cardV4)
            encodedCard shouldContain "\"version\":4"
            CoreJson.decodeFromString(CardDto.serializer(), encodedCard) shouldBe cardV4
        }
    })
