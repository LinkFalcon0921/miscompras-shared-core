package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto

interface RoomStateMachine {
    fun canTransition(
        room: RoomSummaryDto,
        targetState: RoomState,
    ): PolicyDecision
}

class DefaultRoomStateMachine : RoomStateMachine {
    private val allowedTransitions: Map<RoomState, Set<RoomState>> =
        mapOf(
            RoomState.PENDING to setOf(RoomState.ACTIVE),
            RoomState.ACTIVE to setOf(RoomState.CHECKOUT, RoomState.CLOSED),
            RoomState.CHECKOUT to setOf(RoomState.ACTIVE, RoomState.CLOSED),
            RoomState.CLOSED to setOf(RoomState.ARCHIVED),
            RoomState.ARCHIVED to emptySet(),
        )

    override fun canTransition(
        room: RoomSummaryDto,
        targetState: RoomState,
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
        val allowedTargets = allowedTransitions[room.state].orEmpty()
        return if (targetState in allowedTargets) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(
                errorCode = ApiErrorCode.INVALID_STATE_TRANSITION,
                reason = "Transition from ${room.state} to $targetState is not allowed.",
            )
        }
    }
}
