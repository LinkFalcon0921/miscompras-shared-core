package com.miscompras.core.contracts

import com.miscompras.core.contracts.domain.LifecyclePolicyConfig
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.RoomInviteSummaryDto
import com.miscompras.core.models.SettlementDto
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class DomainSyncContractsTest :
    FunSpec({
        val sampleEnvelope =
            EncryptedEnvelope(
                keyVersion = 1,
                algorithm = "AES-256-GCM",
                nonce = "bm9uY2UtMTIz",
                ciphertext = "Y2lwaGVydGV4dC0xMjM=",
                byteLength = 64,
            )

        val sampleSettlement =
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

        val sampleInvite =
            RoomInviteSummaryDto(
                id = "inv-1",
                roomId = "room-1",
                createdByUserId = "owner-1",
                maxUses = 3,
                currentUses = 0,
                expiresAtEpochMs = 1_700_003_600_000L,
                createdAtEpochMs = 1_700_000_000_000L,
            )

        test("ApiHeaders exposes REQUEST_ID and RETRY_AFTER constants") {
            ApiHeaders.REQUEST_ID shouldBe "X-Request-Id"
            ApiHeaders.IDEMPOTENCY_KEY shouldBe "Idempotency-Key"
            ApiHeaders.RETRY_AFTER shouldBe "Retry-After"
        }

        test("IDEMPOTENCY_IN_PROGRESS serializes and round-trips in ApiErrorResponse") {
            val response =
                ApiErrorResponse(
                    errorCode = ApiErrorCode.IDEMPOTENCY_IN_PROGRESS,
                    message = "Request with this Idempotency-Key is currently in progress",
                    retryable = true,
                )
            val encoded = CoreJson.encodeToString(ApiErrorResponse.serializer(), response)
            encoded shouldContain "\"error_code\":\"IDEMPOTENCY_IN_PROGRESS\""
            CoreJson.decodeFromString(ApiErrorResponse.serializer(), encoded) shouldBe response
        }

        test("new granular ApiErrorCode values round-trip in ApiErrorResponse") {
            val newCodes =
                listOf(
                    ApiErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    ApiErrorCode.INVITE_EXPIRED,
                    ApiErrorCode.INVITE_REVOKED,
                    ApiErrorCode.INVITE_MAX_USES_REACHED,
                    ApiErrorCode.ALREADY_ROOM_MEMBER,
                    ApiErrorCode.SELF_SETTLEMENT_NOT_ALLOWED,
                    ApiErrorCode.CARD_IMMUTABLE_RECORD,
                    ApiErrorCode.SETTLEMENT_IMMUTABLE_RECORD,
                )

            for (code in newCodes) {
                val response =
                    ApiErrorResponse(
                        errorCode = code,
                        message = "error for ${code.name}",
                        retryable = false,
                    )
                val encoded = CoreJson.encodeToString(ApiErrorResponse.serializer(), response)
                CoreJson.decodeFromString(ApiErrorResponse.serializer(), encoded) shouldBe response
            }
        }

        test("settlement wire contracts round-trip JSON") {
            val createReq =
                CreateSettlementRequest(
                    payerUserId = "user-a",
                    payeeUserId = "user-b",
                    encryptedSummary = sampleEnvelope,
                )
            CoreJson.decodeFromString(
                CreateSettlementRequest.serializer(),
                CoreJson.encodeToString(CreateSettlementRequest.serializer(), createReq),
            ) shouldBe createReq

            val updateReq =
                UpdateSettlementRequest(
                    expectedVersion = 2L,
                    paymentStatus = MemberPaymentStatus.PAID,
                    encryptedSummary = sampleEnvelope,
                    markImmutable = true,
                )
            CoreJson.decodeFromString(
                UpdateSettlementRequest.serializer(),
                CoreJson.encodeToString(UpdateSettlementRequest.serializer(), updateReq),
            ) shouldBe updateReq

            val singleResp = SettlementResponse(settlement = sampleSettlement)
            CoreJson.decodeFromString(
                SettlementResponse.serializer(),
                CoreJson.encodeToString(SettlementResponse.serializer(), singleResp),
            ) shouldBe singleResp

            val listResp = ListSettlementsResponse(items = listOf(sampleSettlement))
            CoreJson.decodeFromString(
                ListSettlementsResponse.serializer(),
                CoreJson.encodeToString(ListSettlementsResponse.serializer(), listResp),
            ) shouldBe listResp
        }

        test("invite wire contracts round-trip JSON") {
            val createdResp =
                CreatedInviteResponse(
                    invite = sampleInvite,
                    rawToken = "raw-one-time-token",
                )
            val encoded = CoreJson.encodeToString(CreatedInviteResponse.serializer(), createdResp)
            encoded shouldContain "\"raw_token\":\"raw-one-time-token\""
            CoreJson.decodeFromString(CreatedInviteResponse.serializer(), encoded) shouldBe createdResp

            val listResp = ListInvitesResponse(items = listOf(sampleInvite))
            CoreJson.decodeFromString(
                ListInvitesResponse.serializer(),
                CoreJson.encodeToString(ListInvitesResponse.serializer(), listResp),
            ) shouldBe listResp
        }

        test("optimistic locking and restore wire contracts round-trip JSON") {
            val restoreRoom = RestoreRoomRequest(expectedVersion = 5L)
            CoreJson.decodeFromString(
                RestoreRoomRequest.serializer(),
                CoreJson.encodeToString(RestoreRoomRequest.serializer(), restoreRoom),
            ) shouldBe restoreRoom

            val restoreCard = RestoreCardRequest(expectedVersion = 7L)
            CoreJson.decodeFromString(
                RestoreCardRequest.serializer(),
                CoreJson.encodeToString(RestoreCardRequest.serializer(), restoreCard),
            ) shouldBe restoreCard

            val updatePayload =
                UpdateCardPayloadRequest(
                    expectedVersion = 8L,
                    encryptedEnvelope = sampleEnvelope,
                )
            CoreJson.decodeFromString(
                UpdateCardPayloadRequest.serializer(),
                CoreJson.encodeToString(UpdateCardPayloadRequest.serializer(), updatePayload),
            ) shouldBe updatePayload
        }

        test("LifecyclePolicyConfig validates non-negative restoreCooldownMs") {
            LifecyclePolicyConfig().restoreCooldownMs shouldBe ApiLimits.RESTORE_COOLDOWN_MAX_MS
            LifecyclePolicyConfig(restoreCooldownMs = 0L).restoreCooldownMs shouldBe 0L

            shouldThrow<IllegalArgumentException> {
                LifecyclePolicyConfig(restoreCooldownMs = -1L)
            }
        }
    })
