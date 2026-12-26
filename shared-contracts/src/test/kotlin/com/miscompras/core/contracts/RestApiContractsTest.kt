package com.miscompras.core.contracts

import com.miscompras.core.models.CardRecordDto
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MemberStatus
import com.miscompras.core.models.RoomDto
import com.miscompras.core.models.RoomInviteSummaryDto
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomMemberSummaryDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.SettlementDto
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

class RestApiContractsTest :
    FunSpec({
        val sampleEnvelope =
            EncryptedEnvelope(
                keyVersion = 1,
                algorithm = "AES-256-GCM",
                nonce = "bm9uY2UtMTIz",
                ciphertext = "Y2lwaGVydGV4dC0xMjM=",
                byteLength = 64,
            )

        val sampleRoom =
            RoomDto(
                id = "room-1",
                lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                ownerUserId = "owner-1",
                status = RoomState.ACTIVE,
                encryptedMetadata = sampleEnvelope,
                currentSequence = 4L,
                createdAtEpochMs = 1_700_000_000_000L,
                updatedAtEpochMs = 1_700_000_010_000L,
                version = 2L,
            )

        val sampleMember =
            RoomMemberSummaryDto(
                roomId = "room-1",
                userId = "user-2",
                permissionRole = RoomPermissionRole.MEMBER,
                operationalRole = LiveOperationalRole.CONSULTANT,
                paymentStatus = MemberPaymentStatus.PENDING,
                status = MemberStatus.ACTIVE,
                joinedAtEpochMs = 1_700_000_020_000L,
                updatedAtEpochMs = 1_700_000_030_000L,
            )

        val sampleInvite =
            RoomInviteSummaryDto(
                id = "inv-1",
                roomId = "room-1",
                createdByUserId = "owner-1",
                maxUses = 3,
                currentUses = 1,
                expiresAtEpochMs = 1_700_086_400_000L,
                createdAtEpochMs = 1_700_000_000_000L,
            )

        val sampleCard =
            CardRecordDto(
                id = "card-1",
                roomId = "room-1",
                createdByUserId = "user-2",
                encryptedEnvelope = sampleEnvelope,
                envelopeByteSize = 64,
                schemaVersion = 1,
                createdAtEpochMs = 1_700_000_040_000L,
                updatedAtEpochMs = 1_700_000_050_000L,
                version = 1L,
            )

        val sampleSettlement =
            SettlementDto(
                id = "settlement-1",
                roomId = "room-1",
                payerUserId = "user-2",
                payeeUserId = "owner-1",
                paymentStatus = MemberPaymentStatus.PENDING,
                encryptedSummary = sampleEnvelope,
                createdAtEpochMs = 1_700_000_060_000L,
                updatedAtEpochMs = 1_700_000_070_000L,
                version = 1L,
            )

        test("ApiConstants exposes 0.6.0 REST routes, query params and observability header") {
            ApiHeaders.IDEMPOTENCY_REPLAYED shouldBe "X-Idempotency-Replayed"

            ApiQueryParams.AFTER_SEQUENCE shouldBe "afterSequence"
            ApiQueryParams.LIMIT shouldBe "limit"
            ApiQueryParams.INCLUDE_DELETED shouldBe "includeDeleted"
            ApiQueryParams.EXPECTED_VERSION shouldBe "expectedVersion"
            ApiQueryParams.PAYMENT_STATUS shouldBe "paymentStatus"

            ApiRoutes.ROOM_RESTORE shouldBe "/v1/rooms/{roomId}/restore"
            ApiRoutes.ROOM_MEMBERS shouldBe "/v1/rooms/{roomId}/members"
            ApiRoutes.ROOM_MEMBER_BY_ID shouldBe "/v1/rooms/{roomId}/members/{userId}"
            ApiRoutes.ROOM_MEMBER_ROLES shouldBe "/v1/rooms/{roomId}/members/{userId}/roles"
            ApiRoutes.ROOM_MEMBER_PAYMENT shouldBe "/v1/rooms/{roomId}/members/{userId}/payment"
            ApiRoutes.ROOM_INVITE_BY_ID shouldBe "/v1/rooms/{roomId}/invites/{inviteId}"
            ApiRoutes.INVITE_REDEEM shouldBe "/v1/invites/redeem"
            ApiRoutes.ROOM_CARD_BY_ID shouldBe "/v1/rooms/{roomId}/cards/{cardId}"
            ApiRoutes.ROOM_CARD_RESTORE shouldBe "/v1/rooms/{roomId}/cards/{cardId}/restore"
            ApiRoutes.ROOM_SETTLEMENTS shouldBe "/v1/rooms/{roomId}/settlements"
            ApiRoutes.ROOM_SETTLEMENT_BY_ID shouldBe "/v1/rooms/{roomId}/settlements/{settlementId}"
        }

        test("Room REST contracts round-trip JSON") {
            val createReq =
                CreateRoomRequest(
                    lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL,
                    encryptedMetadata = sampleEnvelope,
                    ownerEncryptedMemberKey = "enc-owner-key",
                    expiresAtEpochMs = 1_700_086_400_000L,
                )
            val createJson = CoreJson.encodeToString(CreateRoomRequest.serializer(), createReq)
            createJson shouldNotContain "idempotency_key"
            CoreJson.decodeFromString(CreateRoomRequest.serializer(), createJson) shouldBe createReq

            val updateReq =
                UpdateRoomRequest(
                    expectedVersion = 2L,
                    newStatus = RoomState.CHECKOUT,
                    encryptedMetadata = sampleEnvelope,
                    isImmutable = false,
                )
            CoreJson.decodeFromString(
                UpdateRoomRequest.serializer(),
                CoreJson.encodeToString(UpdateRoomRequest.serializer(), updateReq),
            ) shouldBe updateReq

            val singleResp = RoomResponse(room = sampleRoom)
            CoreJson.decodeFromString(
                RoomResponse.serializer(),
                CoreJson.encodeToString(RoomResponse.serializer(), singleResp),
            ) shouldBe singleResp

            val listResp = ListRoomsResponse(items = listOf(sampleRoom))
            CoreJson.decodeFromString(
                ListRoomsResponse.serializer(),
                CoreJson.encodeToString(ListRoomsResponse.serializer(), listResp),
            ) shouldBe listResp
        }

        test("Member REST contracts round-trip JSON without sequence_number") {
            val rolesReq =
                UpdateMemberRolesRequest(
                    permissionRole = RoomPermissionRole.ADMIN,
                    operationalRole = LiveOperationalRole.BUYER,
                )
            CoreJson.decodeFromString(
                UpdateMemberRolesRequest.serializer(),
                CoreJson.encodeToString(UpdateMemberRolesRequest.serializer(), rolesReq),
            ) shouldBe rolesReq

            val paymentReq =
                UpdateMemberPaymentRequest(
                    paymentStatus = MemberPaymentStatus.PAID,
                    paymentProofBlobId = "blob-123",
                )
            CoreJson.decodeFromString(
                UpdateMemberPaymentRequest.serializer(),
                CoreJson.encodeToString(UpdateMemberPaymentRequest.serializer(), paymentReq),
            ) shouldBe paymentReq

            val memberResp = RoomMemberResponse(member = sampleMember)
            val memberJson = CoreJson.encodeToString(RoomMemberResponse.serializer(), memberResp)
            memberJson shouldNotContain "sequence_number"
            CoreJson.decodeFromString(RoomMemberResponse.serializer(), memberJson) shouldBe memberResp

            val listResp = ListRoomMembersResponse(items = listOf(sampleMember))
            CoreJson.decodeFromString(
                ListRoomMembersResponse.serializer(),
                CoreJson.encodeToString(ListRoomMembersResponse.serializer(), listResp),
            ) shouldBe listResp
        }

        test("Invite REST contracts round-trip JSON") {
            val createReq = CreateInviteRequest(maxUses = 4, ttlSeconds = 7_200L)
            CoreJson.decodeFromString(
                CreateInviteRequest.serializer(),
                CoreJson.encodeToString(CreateInviteRequest.serializer(), createReq),
            ) shouldBe createReq

            val redeemReq =
                RedeemInviteRequest(
                    rawToken = "raw-token-abc",
                    encryptedMemberKey = "enc-member-key",
                    timelineEventPayload = sampleEnvelope,
                )
            val redeemJson = CoreJson.encodeToString(RedeemInviteRequest.serializer(), redeemReq)
            redeemJson shouldContain "\"raw_token\":\"raw-token-abc\""
            redeemJson shouldNotContain "room_id"
            CoreJson.decodeFromString(RedeemInviteRequest.serializer(), redeemJson) shouldBe redeemReq

            val redeemedResp = RedeemedInviteResponse(invite = sampleInvite, member = sampleMember)
            CoreJson.decodeFromString(
                RedeemedInviteResponse.serializer(),
                CoreJson.encodeToString(RedeemedInviteResponse.serializer(), redeemedResp),
            ) shouldBe redeemedResp
        }

        test("Card REST contracts round-trip JSON") {
            val createReq = CreateCardPayloadRequest(encryptedEnvelope = sampleEnvelope)
            CoreJson.decodeFromString(
                CreateCardPayloadRequest.serializer(),
                CoreJson.encodeToString(CreateCardPayloadRequest.serializer(), createReq),
            ) shouldBe createReq

            val cardResp = CardResponse(card = sampleCard)
            CoreJson.decodeFromString(
                CardResponse.serializer(),
                CoreJson.encodeToString(CardResponse.serializer(), cardResp),
            ) shouldBe cardResp

            val listResp = ListCardsResponse(items = listOf(sampleCard))
            CoreJson.decodeFromString(
                ListCardsResponse.serializer(),
                CoreJson.encodeToString(ListCardsResponse.serializer(), listResp),
            ) shouldBe listResp
        }

        test("GetRoomSnapshotResponse round-trips JSON with Zero-Knowledge 0.6.0+ DTOs and snake_case keys") {
            val snapshot =
                GetRoomSnapshotResponse(
                    room = sampleRoom,
                    members = listOf(sampleMember),
                    cards = listOf(sampleCard),
                    settlements = listOf(sampleSettlement),
                    snapshotSequence = 4L,
                    serverTimeEpochMs = 1_700_000_080_000L,
                )

            val json = CoreJson.encodeToString(GetRoomSnapshotResponse.serializer(), snapshot)
            json shouldContain "\"room\":{"
            json shouldContain "\"members\":["
            json shouldContain "\"cards\":["
            json shouldContain "\"settlements\":["
            json shouldContain "\"snapshot_sequence\":4"
            json shouldContain "\"server_time_epoch_ms\":1700000080000"
            json shouldNotContain "room_summary"
            json shouldNotContain "encrypted_settlement"
            json shouldNotContain "encrypted_member_key"

            CoreJson.decodeFromString(GetRoomSnapshotResponse.serializer(), json) shouldBe snapshot
        }

        test("GetRoomSnapshotResponse defaults collections to empty lists and accepts snapshotSequence > room.currentSequence") {
            val snapshot =
                GetRoomSnapshotResponse(
                    room = sampleRoom,
                    snapshotSequence = 5L,
                    serverTimeEpochMs = 1_700_000_090_000L,
                )

            snapshot.members shouldBe emptyList()
            snapshot.cards shouldBe emptyList()
            snapshot.settlements shouldBe emptyList()
            val json = CoreJson.encodeToString(GetRoomSnapshotResponse.serializer(), snapshot)
            CoreJson.decodeFromString(GetRoomSnapshotResponse.serializer(), json) shouldBe snapshot
        }

        test("GetRoomSnapshotResponse enforces non-negative timestamps and monotonic snapshotSequence") {
            shouldThrow<IllegalArgumentException> {
                GetRoomSnapshotResponse(
                    room = sampleRoom.copy(currentSequence = 0L),
                    snapshotSequence = -1L,
                    serverTimeEpochMs = 1_700_000_080_000L,
                )
            }

            shouldThrow<IllegalArgumentException> {
                GetRoomSnapshotResponse(
                    room = sampleRoom,
                    snapshotSequence = 4L,
                    serverTimeEpochMs = -1L,
                )
            }

            shouldThrow<IllegalArgumentException> {
                GetRoomSnapshotResponse(
                    room = sampleRoom, // currentSequence = 4L
                    snapshotSequence = 3L,
                    serverTimeEpochMs = 1_700_000_080_000L,
                )
            }
        }
    })
