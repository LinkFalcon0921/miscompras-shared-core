package com.miscompras.core.contracts

import com.miscompras.core.models.CardState
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.RoomLifecycleMode
import io.kotest.assertions.json.shouldNotContainJsonKey
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ContractsSerializationTest :
    StringSpec({
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n1", ciphertext = "ct1", byteLength = 32)

        "CreateRoomRequest round-trips with Zero-Knowledge 0.6.0 fields" {
            val req =
                CreateRoomRequest(
                    lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                    encryptedMetadata = env,
                    ownerEncryptedMemberKey = "enc-owner-key-v1",
                    expiresAtEpochMs = 1_700_086_400_000L,
                )
            val json = CoreJson.encodeToString(req)
            json.shouldNotContainJsonKey("idempotency_key")
            json.shouldNotContainJsonKey("room_id")
            CoreJson.decodeFromString<CreateRoomRequest>(json) shouldBe req
        }

        "CreateInviteRequest round-trips with defaults and explicit values" {
            val defaultReq = CreateInviteRequest()
            defaultReq.maxUses shouldBe 1
            defaultReq.ttlSeconds shouldBe 86_400L
            CoreJson.decodeFromString<CreateInviteRequest>(CoreJson.encodeToString(defaultReq)) shouldBe defaultReq

            val customReq = CreateInviteRequest(maxUses = 5, ttlSeconds = 3_600L)
            CoreJson.decodeFromString<CreateInviteRequest>(CoreJson.encodeToString(customReq)) shouldBe customReq
        }

        "ReconcileOfflineBatch and UpsertSettlement round-trip" {
            @Suppress("DEPRECATION")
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
            @Suppress("DEPRECATION")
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
    })
