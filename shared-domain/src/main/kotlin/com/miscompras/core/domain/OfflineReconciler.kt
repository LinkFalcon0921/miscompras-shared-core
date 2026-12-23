package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiErrorResponse
import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.contracts.OfflineMutationDto
import com.miscompras.core.contracts.RoomEvent
import com.miscompras.core.contracts.RoomEventEnvelope
import com.miscompras.core.models.CardState
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomSummaryDto
import kotlin.time.Instant

data class AppliedMutationRecord(
    val idempotencyKey: String,
    val cardId: String,
    val action: String,
    val previousState: CardState?,
    val newState: CardState,
    val actorId: String,
    val timestampUtc: String,
)

data class OfflineReconcileResult(
    val applied: List<AppliedMutationRecord>,
    val conflicts: List<ApiErrorResponse>,
    val resyncRequired: Boolean,
    val newSequence: Long,
)

interface ConflictResolver {
    fun resolveCardMutation(
        cardId: String,
        targetState: CardState,
        interveningEvents: List<RoomEventEnvelope>,
    ): PolicyDecision
}

class DefaultConflictResolver : ConflictResolver {
    override fun resolveCardMutation(
        cardId: String,
        targetState: CardState,
        interveningEvents: List<RoomEventEnvelope>,
    ): PolicyDecision {
        val deleteEvent =
            interveningEvents
                .map { it.event }
                .filterIsInstance<RoomEvent.CardDeleted>()
                .firstOrNull { it.cardId == cardId }

        if (deleteEvent != null && targetState != CardState.DELETED) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.CONFLICT_DELETE_WINS,
                reason =
                    "Card $cardId was deleted by ${deleteEvent.actorId}; " +
                        "restore cooldown ${ApiLimits.RESTORE_COOLDOWN_MIN_MS}..${ApiLimits.RESTORE_COOLDOWN_MAX_MS}ms.",
            )
        }
        return PolicyDecision.Allowed
    }
}

interface OfflineReconciler {
    fun reconcile(
        room: RoomSummaryDto,
        actorId: String,
        baseSequenceNumber: Long,
        currentSequence: Long,
        maxSequenceGap: Long,
        mutations: List<OfflineMutationDto>,
        interveningEvents: List<RoomEventEnvelope>,
        processedIdempotencyKeys: Set<String>,
        currentCardStates: Map<String, CardState>,
        now: Instant,
    ): OfflineReconcileResult

    fun canApplyPaymentStatusOffline(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        idempotencyKey: String,
        processedIdempotencyKeys: Set<String>,
        hasPendingPayments: Boolean,
    ): PolicyDecision
}

class DefaultOfflineReconciler(
    private val conflictResolver: ConflictResolver = DefaultConflictResolver(),
    private val accessPolicy: AccessPolicy = DefaultAccessPolicy(),
) : OfflineReconciler {
    override fun reconcile(
        room: RoomSummaryDto,
        actorId: String,
        baseSequenceNumber: Long,
        currentSequence: Long,
        maxSequenceGap: Long,
        mutations: List<OfflineMutationDto>,
        interveningEvents: List<RoomEventEnvelope>,
        processedIdempotencyKeys: Set<String>,
        currentCardStates: Map<String, CardState>,
        now: Instant,
    ): OfflineReconcileResult {
        if (currentSequence - baseSequenceNumber > maxSequenceGap) {
            return OfflineReconcileResult(
                applied = emptyList(),
                conflicts = emptyList(),
                resyncRequired = true,
                newSequence = currentSequence,
            )
        }

        val applied = mutableListOf<AppliedMutationRecord>()
        val conflicts = mutableListOf<ApiErrorResponse>()
        val seenKeys = processedIdempotencyKeys.toMutableSet()
        var seq = currentSequence
        val nowIso = now.toString()

        for (mutation in mutations) {
            if (!seenKeys.add(mutation.idempotencyKey)) {
                continue
            }
            if (room.isImmutableRecord) {
                conflicts += ApiErrorResponse(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral room is closed/archived.", false)
                continue
            }
            if (room.isDeleted) {
                conflicts += ApiErrorResponse(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room is read-only.", false)
                continue
            }
            val conflictDecision = conflictResolver.resolveCardMutation(mutation.cardId, mutation.targetState, interveningEvents)
            if (conflictDecision is PolicyDecision.Denied) {
                conflicts += conflictDecision.toErrorResponse()
                continue
            }
            val prev = currentCardStates[mutation.cardId]
            seq += 1L
            applied +=
                AppliedMutationRecord(
                    idempotencyKey = mutation.idempotencyKey,
                    cardId = mutation.cardId,
                    action = "CARD_STATE_CHANGED",
                    previousState = prev,
                    newState = mutation.targetState,
                    actorId = actorId,
                    timestampUtc = nowIso,
                )
        }

        return OfflineReconcileResult(
            applied = applied,
            conflicts = conflicts,
            resyncRequired = false,
            newSequence = seq,
        )
    }

    override fun canApplyPaymentStatusOffline(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        idempotencyKey: String,
        processedIdempotencyKeys: Set<String>,
        hasPendingPayments: Boolean,
    ): PolicyDecision {
        if (idempotencyKey in processedIdempotencyKeys) {
            return PolicyDecision.Allowed
        }
        return accessPolicy.canMarkMemberPaid(room, member, hasPendingPayments)
    }
}
