package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.LifecyclePolicyConfig
import com.miscompras.core.contracts.domain.LifecyclePolicyValidator
import com.miscompras.core.contracts.domain.PolicyDecision

/**
 * Default pure KMP implementation of [LifecyclePolicyValidator].
 *
 * @property config Injectable lifecycle policy configuration (defaults to [LifecyclePolicyConfig]).
 */
class DefaultLifecyclePolicyValidator(
    private val config: LifecyclePolicyConfig = LifecyclePolicyConfig(),
) : LifecyclePolicyValidator {
    override fun canRestore(
        isDeleted: Boolean,
        restoreCooldownUntilEpochMs: Long?,
        nowEpochMs: Long,
    ): PolicyDecision {
        if (!isDeleted) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.INVALID_STATE_TRANSITION,
                reason = "Cannot restore an entity that is not soft-deleted.",
            )
        }
        if (restoreCooldownUntilEpochMs != null && nowEpochMs < restoreCooldownUntilEpochMs) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.RESTORE_COOLDOWN_ACTIVE,
                reason =
                    "Restore cooldown is active until $restoreCooldownUntilEpochMs " +
                        "(now=$nowEpochMs).",
            )
        }
        return PolicyDecision.Allowed
    }

    override fun canMutateRoom(
        isImmutableRecord: Boolean,
        isDeleted: Boolean,
    ): PolicyDecision {
        if (isImmutableRecord) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.ROOM_IMMUTABLE_RECORD,
                reason = "Room is an immutable historical record and cannot be mutated.",
            )
        }
        if (isDeleted) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.ROOM_DELETED_READ_ONLY,
                reason = "Soft-deleted room is read-only.",
            )
        }
        return PolicyDecision.Allowed
    }

    override fun computeRestoreCooldownUntilEpochMs(deletedAtEpochMs: Long): Long = deletedAtEpochMs + config.restoreCooldownMs
}
