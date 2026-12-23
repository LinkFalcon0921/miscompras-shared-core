package com.miscompras.core.contracts

import com.miscompras.core.models.CardState
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.InviteDurationPreset
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomLifecycleMode
import io.kotest.assertions.json.shouldNotContainJsonKey
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.minutes

class ContractsSerializationTest :
    StringSpec({
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n1", ciphertext = "ct1", byteLength = 32)

        "CreateRoomRequest with InitialCardDraftDto round-trips" {
            val req =
                CreateRoomRequest(
                    idempotencyKey = "idem-1",
                    encryptedMetadata = env,
                    lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                    initialCards =
                        listOf(
                            InitialCardDraftDto(
                                clientCardId = "cc-1",
                                encryptedPayload = env,
                                pendingMediaUpload = true,
                            ),
                        ),
                )
            CoreJson.decodeFromString<CreateRoomRequest>(CoreJson.encodeToString(req)) shouldBe req
        }

        "CreateInviteTokenRequest round-trips with standard and custom InviteDurationPreset" {
            val req =
                CreateInviteTokenRequest(
                    idempotencyKey = "idem-2",
                    roomId = "r1",
                    linkDuration = InviteDurationPreset.FOUR_HOURS,
                    maxUses = 5,
                    membershipType = MembershipType.EPHEMERAL,
                    accessDuration = InviteDurationPreset(45.minutes),
                )
            CoreJson.decodeFromString<CreateInviteTokenRequest>(CoreJson.encodeToString(req)) shouldBe req
        }

        "ReconcileOfflineBatch and UpsertSettlement round-trip" {
            val reconcile =
                ReconcileOfflineBatchRequest(
                    idempotencyKey = "idem-3",
                    roomId = "r1",
                    baseSequenceNumber = 12L,
                    mutations =
                        listOf(
                            OfflineMutationDto(
                                idempotencyKey = "m1",
                                cardId = "c1",
                                targetState = CardState.COMPLETED,
                                encryptedPayload = env,
                            ),
                        ),
                )
            CoreJson.decodeFromString<ReconcileOfflineBatchRequest>(CoreJson.encodeToString(reconcile)) shouldBe reconcile

            val settlement = UpsertSettlementRequest(idempotencyKey = "idem-4", roomId = "r1", encryptedSettlement = env)
            CoreJson.decodeFromString<UpsertSettlementRequest>(CoreJson.encodeToString(settlement)) shouldBe settlement
        }

        "PushDataPayload exposes no plaintext card, room, or amount fields" {
            val push =
                PushDataPayload(
                    roomId = "r1",
                    eventType = "DECISION_PING",
                    actorId = "a1",
                    sequenceNumber = 7L,
                    encryptedPayload = env,
                    requiresUrgentChannel = true,
                    timestampUtc = "2026-12-23T08:00:00.000Z",
                )
            val json = CoreJson.encodeToString(push)
            json.shouldNotContainJsonKey("title")
            json.shouldNotContainJsonKey("notes")
            json.shouldNotContainJsonKey("total_amount_minor")
            CoreJson.decodeFromString<PushDataPayload>(json) shouldBe push
        }

        "ApiErrorResponse preserves errorCode, retryable, details and ignores unknown keys" {
            val raw =
                """
                {
                  "error_code": "CONFLICT_DELETE_WINS",
                  "message": "Card was deleted",
                  "retryable": false,
                  "details": {"card_id": "c1"},
                  "extra": 123
                }
                """.trimIndent()
            val decoded = CoreJson.decodeFromString<ApiErrorResponse>(raw)
            decoded.errorCode shouldBe ApiErrorCode.CONFLICT_DELETE_WINS
            decoded.retryable shouldBe false
            decoded.details shouldBe mapOf("card_id" to "c1")

            listOf(
                ApiErrorCode.ROOM_IMMUTABLE_RECORD,
                ApiErrorCode.ROOM_DELETED_READ_ONLY,
                ApiErrorCode.ROOM_DELETE_CONDITION_NOT_MET,
            ).forEach { code ->
                CoreJson.decodeFromString<ApiErrorCode>(CoreJson.encodeToString(code)) shouldBe code
            }
        }

        "DeleteRoomResponse round-trips with tombstone and payment preservation fields" {
            val resp =
                DeleteRoomResponse(
                    acknowledged = true,
                    deletedAtUtc = "2026-12-23T09:00:00.000Z",
                    deletedByActorId = "owner-1",
                    paymentStatePreserved = true,
                    hasPendingPayments = true,
                )
            CoreJson.decodeFromString<DeleteRoomResponse>(CoreJson.encodeToString(resp)) shouldBe resp
        }
    })
