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

        test("RoomDto round-trips JSON with Zero-Knowledge 0.6.0 schema and defaults") {
            val room =
                RoomDto(
                    id = "room-42",
                    lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL,
                    ownerUserId = "owner-1",
                    status = RoomState.ACTIVE,
                    encryptedMetadata = sampleEnvelope,
                    currentSequence = 15L,
                    expiresAtEpochMs = 1_700_086_400_000L,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_500_000L,
                    deletedAtEpochMs = null,
                    restoreCooldownUntilEpochMs = null,
                )

            room.isImmutable shouldBe false
            room.version shouldBe 1L

            val json = CoreJson.encodeToString(RoomDto.serializer(), room)
            json shouldContain "\"room_id\":\"room-42\""
            json shouldContain "\"owner_user_id\":\"owner-1\""
            json shouldContain "\"current_sequence\":15"
            json shouldContain "\"created_at_epoch_ms\":1700000000000"
            CoreJson.decodeFromString(RoomDto.serializer(), json) shouldBe room
        }

        test("RoomMemberSummaryDto round-trips JSON without exposing encryptedMemberKey") {
            val member =
                RoomMemberSummaryDto(
                    roomId = "room-42",
                    userId = "user-7",
                    permissionRole = RoomPermissionRole.MEMBER,
                    operationalRole = LiveOperationalRole.BUYER,
                    paymentStatus = MemberPaymentStatus.PAID,
                    paymentProofBlobId = "blob-9",
                    status = MemberStatus.ACTIVE,
                    joinedAtEpochMs = 1_700_000_100_000L,
                    updatedAtEpochMs = 1_700_000_200_000L,
                )

            val json = CoreJson.encodeToString(RoomMemberSummaryDto.serializer(), member)
            json shouldContain "\"user_id\":\"user-7\""
            json shouldContain "\"status\":\"ACTIVE\""
            json shouldNotContain "encrypted_member_key"
            json shouldNotContain "encryptedMemberKey"
            CoreJson.decodeFromString(RoomMemberSummaryDto.serializer(), json) shouldBe member
        }

        test("CardRecordDto round-trips JSON with optimistic locking and envelope metadata") {
            val card =
                CardRecordDto(
                    id = "card-99",
                    roomId = "room-42",
                    createdByUserId = "user-7",
                    encryptedEnvelope = sampleEnvelope,
                    envelopeByteSize = 64,
                    schemaVersion = 1,
                    isImmutable = false,
                    createdAtEpochMs = 1_700_000_300_000L,
                    updatedAtEpochMs = 1_700_000_400_000L,
                    deletedAtEpochMs = 1_700_000_500_000L,
                    restoreCooldownUntilEpochMs = 1_700_000_502_000L,
                    version = 2L,
                )

            val json = CoreJson.encodeToString(CardRecordDto.serializer(), card)
            json shouldContain "\"card_id\":\"card-99\""
            json shouldContain "\"envelope_byte_size\":64"
            json shouldContain "\"schema_version\":1"
            json shouldContain "\"version\":2"
            CoreJson.decodeFromString(CardRecordDto.serializer(), json) shouldBe card
        }

        test("TimelineEventDto round-trips JSON with nullable targetEntityId") {
            val event =
                TimelineEventDto(
                    id = "evt-100",
                    roomId = "room-42",
                    actorUserId = "user-7",
                    sequenceNumber = 16L,
                    eventType = "CARD_CREATED",
                    targetEntityId = "card-99",
                    encryptedPayload = sampleEnvelope,
                    occurredAtEpochMs = 1_700_000_600_000L,
                )

            val json = CoreJson.encodeToString(TimelineEventDto.serializer(), event)
            json shouldContain "\"event_id\":\"evt-100\""
            json shouldContain "\"actor_user_id\":\"user-7\""
            json shouldContain "\"event_type\":\"CARD_CREATED\""
            json shouldContain "\"target_entity_id\":\"card-99\""
            CoreJson.decodeFromString(TimelineEventDto.serializer(), json) shouldBe event
        }
    })
