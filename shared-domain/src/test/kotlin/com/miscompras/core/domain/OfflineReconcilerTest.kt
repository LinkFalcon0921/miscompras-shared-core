package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.OfflineMutationDto
import com.miscompras.core.contracts.RoomEvent
import com.miscompras.core.contracts.RoomEventEnvelope
import com.miscompras.core.contracts.domain.AccessPolicy
import com.miscompras.core.contracts.domain.ConflictResolver
import com.miscompras.core.contracts.domain.OfflineReconciler
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.CardState
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.shuffle
import io.kotest.property.checkAll
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.time.Instant

@Suppress("DEPRECATION")
class OfflineReconcilerTest :
    StringSpec({
        val conflictResolver: ConflictResolver = DefaultConflictResolver()
        val offlineReconciler: OfflineReconciler = DefaultOfflineReconciler(conflictResolver, DefaultAccessPolicy())
        val now = Instant.parse("2026-12-23T09:00:00.000Z")
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 16)
        val activeRoom =
            RoomSummaryDto(
                roomId = "r1",
                encryptedMetadata = env,
                state = RoomState.ACTIVE,
                lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                currentSequence = 10L,
                activeKeyVersion = 1,
                createdByActorId = "owner-1",
                createdAt = "2026-12-23T08:00:00.000Z",
            )

        "ConflictResolver always enforces Delete-Wins under any event permutation" {
            val baseEvents =
                listOf(
                    RoomEventEnvelope("e1", 1L, "r1", "2026-12-23T08:01:00.000Z", RoomEvent.CardUpdated("c1", env, "a2")),
                    RoomEventEnvelope(
                        "e2",
                        2L,
                        "r1",
                        "2026-12-23T08:02:00.000Z",
                        RoomEvent.CardDeleted("c1", "a3", "2026-12-23T08:02:02.000Z"),
                    ),
                    RoomEventEnvelope(
                        "e3",
                        3L,
                        "r1",
                        "2026-12-23T08:03:00.000Z",
                        RoomEvent.CardStateChanged("c1", CardState.PENDING, CardState.COMPLETED, "a4"),
                    ),
                )
            checkAll(Arb.shuffle(baseEvents)) { permuted ->
                val decision = conflictResolver.resolveCardMutation("c1", CardState.COMPLETED, permuted)
                decision.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe ApiErrorCode.CONFLICT_DELETE_WINS
            }
        }

        "OfflineReconciler handles idempotency, sequence gap, immutable ephemeral, and deleted common rooms" {
            val gapResult =
                offlineReconciler.reconcile(
                    room = activeRoom,
                    actorId = "a1",
                    baseSequenceNumber = 1L,
                    currentSequence = 100L,
                    maxSequenceGap = 50L,
                    mutations = emptyList(),
                    interveningEvents = emptyList(),
                    processedIdempotencyKeys = emptySet(),
                    currentCardStates = emptyMap(),
                    now = now,
                )
            gapResult.resyncRequired shouldBe true

            val mutation = OfflineMutationDto("idem-1", "c1", CardState.COMPLETED, env)
            val dedupResult =
                offlineReconciler.reconcile(
                    room = activeRoom,
                    actorId = "a1",
                    baseSequenceNumber = 9L,
                    currentSequence = 10L,
                    maxSequenceGap = 50L,
                    mutations = listOf(mutation, mutation),
                    interveningEvents = emptyList(),
                    processedIdempotencyKeys = emptySet(),
                    currentCardStates = mapOf("c1" to CardState.PENDING),
                    now = now,
                )
            dedupResult.applied.size shouldBe 1
            dedupResult.newSequence shouldBe 11L

            val closedEphemeral = activeRoom.copy(lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL, state = RoomState.CLOSED)
            val ephResult =
                offlineReconciler.reconcile(
                    room = closedEphemeral,
                    actorId = "a1",
                    baseSequenceNumber = 10L,
                    currentSequence = 10L,
                    maxSequenceGap = 50L,
                    mutations = listOf(mutation),
                    interveningEvents = emptyList(),
                    processedIdempotencyKeys = emptySet(),
                    currentCardStates = emptyMap(),
                    now = now,
                )
            ephResult.conflicts.single().errorCode shouldBe ApiErrorCode.ROOM_IMMUTABLE_RECORD

            val deletedCommon = activeRoom.copy(deletedAtUtc = "2026-12-23T08:30:00.000Z", deletedByActorId = "owner-1")
            val delResult =
                offlineReconciler.reconcile(
                    room = deletedCommon,
                    actorId = "a1",
                    baseSequenceNumber = 10L,
                    currentSequence = 10L,
                    maxSequenceGap = 50L,
                    mutations = listOf(mutation),
                    interveningEvents = emptyList(),
                    processedIdempotencyKeys = emptySet(),
                    currentCardStates = emptyMap(),
                    now = now,
                )
            delResult.conflicts.single().errorCode shouldBe ApiErrorCode.ROOM_DELETED_READ_ONLY

            val owner =
                RoomMemberDto(
                    roomId = "r1",
                    actorId = "owner-1",
                    permissionRole = RoomPermissionRole.OWNER,
                    operationalRole = LiveOperationalRole.BUYER,
                    membershipType = MembershipType.PERMANENT,
                    paymentStatus = MemberPaymentStatus.PENDING,
                    joinedAt = "2026-12-23T08:00:00.000Z",
                )
            offlineReconciler.canApplyPaymentStatusOffline(
                room = deletedCommon,
                member = owner,
                idempotencyKey = "pay-1",
                processedIdempotencyKeys = emptySet(),
                hasPendingPayments = true,
            ) shouldBe PolicyDecision.Allowed
        }

        "DefaultOfflineReconciler delegates conflict resolution and payment access to injected contracts (MockK)" {
            val resolverMock = mockk<ConflictResolver>()
            val accessMock = mockk<AccessPolicy>()
            every { resolverMock.resolveCardMutation("c1", CardState.COMPLETED, emptyList()) } returns
                PolicyDecision.Denied(ApiErrorCode.CONFLICT_DELETE_WINS, "mocked conflict")

            val reconciler: OfflineReconciler = DefaultOfflineReconciler(resolverMock, accessMock)
            val result =
                reconciler.reconcile(
                    room = activeRoom,
                    actorId = "a1",
                    baseSequenceNumber = 10L,
                    currentSequence = 10L,
                    maxSequenceGap = 50L,
                    mutations = listOf(OfflineMutationDto("idem-mock", "c1", CardState.COMPLETED, env)),
                    interveningEvents = emptyList(),
                    processedIdempotencyKeys = emptySet(),
                    currentCardStates = emptyMap(),
                    now = now,
                )
            result.conflicts.single().errorCode shouldBe ApiErrorCode.CONFLICT_DELETE_WINS
            verify(exactly = 1) { resolverMock.resolveCardMutation("c1", CardState.COMPLETED, emptyList()) }
        }
    })
