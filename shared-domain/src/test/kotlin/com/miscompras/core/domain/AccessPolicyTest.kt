package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.AccessPolicy
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import com.miscompras.core.models.UserPreferencesDto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Instant

class AccessPolicyTest :
    StringSpec({
        val accessPolicy: AccessPolicy = DefaultAccessPolicy()
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 16)
        val activeCommon =
            RoomSummaryDto(
                roomId = "r1",
                encryptedMetadata = env,
                state = RoomState.ACTIVE,
                lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                currentSequence = 1L,
                activeKeyVersion = 1,
                createdByActorId = "owner-1",
                closesAt = "2026-12-23T12:00:00.000Z",
                createdAt = "2026-12-23T08:00:00.000Z",
            )
        val closedEphemeral = activeCommon.copy(lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL, state = RoomState.CLOSED)
        val deletedCommon = activeCommon.copy(deletedAtUtc = "2026-12-23T10:00:00.000Z", deletedByActorId = "owner-1")

        fun member(role: RoomPermissionRole) =
            RoomMemberDto(
                roomId = "r1",
                actorId = "u-${role.name}",
                permissionRole = role,
                operationalRole = LiveOperationalRole.CONSULTANT,
                membershipType = MembershipType.PERMANENT,
                paymentStatus = MemberPaymentStatus.PENDING,
                joinedAt = "2026-12-23T08:00:00.000Z",
            )

        "AccessPolicy blocks edits on closed ephemeral and deleted common rooms, but allows viewing settlement" {
            RoomPermissionRole.entries.forEach { role ->
                val m = member(role)
                accessPolicy
                    .canEditRoomData(closedEphemeral, m)
                    .shouldBeInstanceOf<PolicyDecision.Denied>()
                    .errorCode shouldBe ApiErrorCode.ROOM_IMMUTABLE_RECORD
                accessPolicy
                    .canEditRoomData(deletedCommon, m)
                    .shouldBeInstanceOf<PolicyDecision.Denied>()
                    .errorCode shouldBe ApiErrorCode.ROOM_DELETED_READ_ONLY
                accessPolicy.canViewSettlement(closedEphemeral, m) shouldBe PolicyDecision.Allowed
                accessPolicy.canViewSettlement(deletedCommon, m) shouldBe PolicyDecision.Allowed
            }
        }

        "AccessPolicy canDeleteRoom requires OWNER and checks conditions" {
            accessPolicy
                .canDeleteRoom(activeCommon, member(RoomPermissionRole.ADMIN))
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.FORBIDDEN_NOT_OWNER
            accessPolicy
                .canDeleteRoom(activeCommon, member(RoomPermissionRole.OWNER), deleteConditionsMet = false)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.ROOM_DELETE_CONDITION_NOT_MET
            accessPolicy.canDeleteRoom(activeCommon, member(RoomPermissionRole.OWNER), deleteConditionsMet = true) shouldBe
                PolicyDecision.Allowed
        }

        "AccessPolicy canMarkMemberPaid allows OWNER on deleted common room only when hasPendingPayments is true" {
            val owner = member(RoomPermissionRole.OWNER)
            accessPolicy.canMarkMemberPaid(deletedCommon, owner, hasPendingPayments = true) shouldBe PolicyDecision.Allowed
            accessPolicy
                .canMarkMemberPaid(deletedCommon, owner, hasPendingPayments = false)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.ROOM_DELETED_READ_ONLY
            accessPolicy
                .canMarkMemberPaid(closedEphemeral, owner, hasPendingPayments = true)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.ROOM_IMMUTABLE_RECORD
        }

        "AccessPolicy enforces 1h pre-close and 2h post-close windows, membership expiry, cloud backup, and notifications" {
            val owner = member(RoomPermissionRole.OWNER)
            accessPolicy.canCloseOrExtendRoom(activeCommon, owner, Instant.parse("2026-12-23T11:30:00.000Z")) shouldBe
                PolicyDecision.Allowed
            accessPolicy
                .canCloseOrExtendRoom(activeCommon, owner, Instant.parse("2026-12-23T14:01:00.000Z"))
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVALID_STATE_TRANSITION

            val ephemeralMember =
                owner.copy(
                    membershipType = MembershipType.EPHEMERAL,
                    accessExpiresAt = "2026-12-23T10:00:00.000Z",
                )
            accessPolicy.isMembershipActive(ephemeralMember, Instant.parse("2026-12-23T09:59:59.000Z")) shouldBe true
            accessPolicy.isMembershipActive(ephemeralMember, Instant.parse("2026-12-23T10:00:00.000Z")) shouldBe false

            val prefsDisabled = UserPreferencesDto(cloudMediaBackupEnabled = false, notificationsEnabled = true, notifyAfterClose = false)
            accessPolicy
                .canUploadPersistentMedia(prefsDisabled)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.CLOUD_BACKUP_DISABLED
            accessPolicy.shouldNotifyUser(prefsDisabled, RoomState.CLOSED) shouldBe false
            accessPolicy.shouldNotifyUser(prefsDisabled, RoomState.ACTIVE) shouldBe true
        }
    })
