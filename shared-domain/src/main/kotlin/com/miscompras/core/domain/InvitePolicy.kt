package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.models.InviteAuditDto
import com.miscompras.core.models.InviteDurationPreset
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomSummaryDto
import kotlin.time.Instant

data class InviteExpirationTimestamps(
    val linkExpiresAtUtc: String,
    val accessExpiresAtUtc: String?,
)

interface InvitePolicy {
    fun canIssueInvite(room: RoomSummaryDto): PolicyDecision

    fun validateInviteRedemption(
        invite: InviteAuditDto,
        isRevoked: Boolean,
        now: Instant,
    ): PolicyDecision

    fun computeExpirations(
        now: Instant,
        linkDuration: InviteDurationPreset,
        membershipType: MembershipType,
        accessDuration: InviteDurationPreset?,
    ): InviteExpirationTimestamps
}

class DefaultInvitePolicy : InvitePolicy {
    override fun canIssueInvite(room: RoomSummaryDto): PolicyDecision {
        if (room.isImmutableRecord) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_IMMUTABLE_RECORD, "Ephemeral closed room is immutable.")
        }
        if (room.isDeleted) {
            return PolicyDecision.Denied(ApiErrorCode.ROOM_DELETED_READ_ONLY, "Deleted room cannot issue invites.")
        }
        return PolicyDecision.Allowed
    }

    override fun validateInviteRedemption(
        invite: InviteAuditDto,
        isRevoked: Boolean,
        now: Instant,
    ): PolicyDecision {
        if (isRevoked) {
            return PolicyDecision.Denied(ApiErrorCode.INVITE_EXPIRED_OR_REVOKED, "Invite has been revoked.")
        }
        val linkExpiresAt = Instant.parse(invite.linkExpiresAt)
        if (now >= linkExpiresAt) {
            return PolicyDecision.Denied(ApiErrorCode.INVITE_EXPIRED_OR_REVOKED, "Invite link has expired.")
        }
        if (invite.usesCount >= invite.maxUses) {
            return PolicyDecision.Denied(ApiErrorCode.INVITE_EXPIRED_OR_REVOKED, "Invite max uses reached.")
        }
        return PolicyDecision.Allowed
    }

    override fun computeExpirations(
        now: Instant,
        linkDuration: InviteDurationPreset,
        membershipType: MembershipType,
        accessDuration: InviteDurationPreset?,
    ): InviteExpirationTimestamps {
        val linkExpiresAt = (now + linkDuration.duration).toString()
        val accessExpiresAt =
            if (membershipType == MembershipType.EPHEMERAL) {
                accessDuration?.let { (now + it.duration).toString() }
            } else {
                null
            }
        return InviteExpirationTimestamps(
            linkExpiresAtUtc = linkExpiresAt,
            accessExpiresAtUtc = accessExpiresAt,
        )
    }
}
