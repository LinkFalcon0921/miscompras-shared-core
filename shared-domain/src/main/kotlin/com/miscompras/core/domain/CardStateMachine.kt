package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.models.CardState
import com.miscompras.core.models.RoomSummaryDto
import kotlin.time.Instant

interface CardStateMachine {
    fun canTransition(
        room: RoomSummaryDto,
        currentState: CardState,
        targetState: CardState,
        now: Instant,
        restoreCooldownUntilUtc: String? = null,
    ): PolicyDecision
}

class DefaultCardStateMachine : CardStateMachine {
    private val allowedTransitions: Map<CardState, Set<CardState>> =
        mapOf(
            CardState.PENDING to setOf(CardState.AWAITING_DECISION, CardState.COMPLETED, CardState.REJECTED, CardState.DELETED),
            CardState.ALTERNATIVE_PROPOSED to setOf(CardState.AWAITING_DECISION, CardState.COMPLETED, CardState.DELETED),
            CardState.AWAITING_DECISION to setOf(CardState.COMPLETED, CardState.REJECTED, CardState.PENDING, CardState.DELETED),
            CardState.COMPLETED to setOf(CardState.DELETED),
            CardState.REJECTED to setOf(CardState.PENDING, CardState.DELETED),
            CardState.DELETED to setOf(CardState.PENDING),
        )

    override fun canTransition(
        room: RoomSummaryDto,
        currentState: CardState,
        targetState: CardState,
        now: Instant,
        restoreCooldownUntilUtc: String?,
    ): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.ROOM_IMMUTABLE_RECORD,
                reason = "Ephemeral room is closed/archived and immutable.",
            )
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.ROOM_DELETED_READ_ONLY,
                reason = "Deleted room is read-only.",
            )
        }
        val allowedTargets = allowedTransitions[currentState].orEmpty()
        if (targetState !in allowedTargets) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.INVALID_STATE_TRANSITION,
                reason = "Card transition from $currentState to $targetState is not allowed.",
            )
        }
        if ((currentState == CardState.DELETED || currentState == CardState.REJECTED) &&
            targetState == CardState.PENDING &&
            restoreCooldownUntilUtc != null
        ) {
            val cooldownUntil = Instant.parse(restoreCooldownUntilUtc)
            if (now < cooldownUntil) {
                return PolicyDecision.Denied(
                    errorCode = ApiErrorCode.RESTORE_COOLDOWN_ACTIVE,
                    reason = "Restore cooldown active until $restoreCooldownUntilUtc.",
                )
            }
        }
        return PolicyDecision.Allowed
    }
}
