package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import com.miscompras.core.models.UserPreferencesDto
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

object AccessPolicy {
    private val editBufferBeforeClose = 1.hours
    private val graceWindowAfterClose = 2.hours

    fun canEditRoomData(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral room is closed/archived.")
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room is read-only.")
        }
        if (member.roomId != room.roomId) {
            return PolicyDecision.Denied(ApiErrorCode.UNAUTHORIZED, "Actor is not a member of this room.")
        }
        return PolicyDecision.Allowed
    }

    fun canDeleteRoom(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        deleteConditionsMet: Boolean = true,
    ): PolicyDecision {
        if (member.permissionRole != RoomPermissionRole.OWNER) {
            return PolicyDecision.Denied(ApiErrorCode.FORBIDDEN_NOT_OWNER, "Only OWNER can delete a room.")
        }
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral closed room cannot be deleted.")
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Room is already deleted.")
        }
        if (!deleteConditionsMet) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETE_CONDITION_NOT_MET, "Default delete conditions not met.")
        }
        return PolicyDecision.Allowed
    }

    fun canViewSettlement(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision =
        if (member.roomId == room.roomId) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(ApiErrorCode.UNAUTHORIZED, "Actor is not a member of this room.")
        }

    fun canEditSettlement(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral closed room is immutable.")
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room is read-only.")
        }
        if (member.permissionRole != RoomPermissionRole.OWNER && member.permissionRole != RoomPermissionRole.ADMIN) {
            return PolicyDecision.Denied(ApiErrorCode.FORBIDDEN_NOT_OWNER, "Only OWNER or ADMIN can edit settlement.")
        }
        return PolicyDecision.Allowed
    }

    fun canMarkMemberPaid(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        hasPendingPayments: Boolean,
    ): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral closed room is immutable.")
        }
        if (room.isDeleted) {
            return if (member.permissionRole == RoomPermissionRole.OWNER && hasPendingPayments) {
                PolicyDecision.Allowed
            } else {
                PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room is read-only.")
            }
        }
        return if (member.permissionRole == RoomPermissionRole.OWNER || member.permissionRole == RoomPermissionRole.ADMIN) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(ApiErrorCode.FORBIDDEN_NOT_OWNER, "Only OWNER or ADMIN can mark payments.")
        }
    }

    fun canCloseOrExtendRoom(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        now: Instant,
    ): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral closed room is immutable.")
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room is read-only.")
        }
        if (member.permissionRole != RoomPermissionRole.OWNER && member.permissionRole != RoomPermissionRole.ADMIN) {
            return PolicyDecision.Denied(ApiErrorCode.FORBIDDEN_NOT_OWNER, "Only OWNER or ADMIN can close or extend room.")
        }
        val closesAtStr = room.closesAt ?: return PolicyDecision.Allowed
        val closesAt = Instant.parse(closesAtStr)
        val editCutoff = closesAt - editBufferBeforeClose
        val graceEnd = closesAt + graceWindowAfterClose
        return if (now in editCutoff..graceEnd) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(
                ApiErrorCode.INVALID_STATE_TRANSITION,
                "Outside 1h pre-close / 2h post-close grace window.",
            )
        }
    }

    fun canProposeAlternative(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision = canEditRoomData(room, member)

    fun canSendDecisionPing(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision = canEditRoomData(room, member)

    fun isMembershipActive(
        member: RoomMemberDto,
        now: Instant,
    ): Boolean {
        if (member.membershipType == MembershipType.PERMANENT) return true
        val expiresAtStr = member.accessExpiresAt ?: return false
        return now < Instant.parse(expiresAtStr)
    }

    fun canUploadPersistentMedia(userPrefs: UserPreferencesDto): PolicyDecision =
        if (userPrefs.cloudMediaBackupEnabled) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(ApiErrorCode.CLOUD_BACKUP_DISABLED, "Cloud media backup is disabled.")
        }

    fun shouldNotifyUser(
        userPrefs: UserPreferencesDto,
        roomState: RoomState,
    ): Boolean {
        if (!userPrefs.notificationsEnabled) return false
        if ((roomState == RoomState.CLOSED || roomState == RoomState.ARCHIVED) && !userPrefs.notifyAfterClose) {
            return false
        }
        return true
    }
}
