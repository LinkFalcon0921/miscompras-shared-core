package com.miscompras.core.contracts.domain

import com.miscompras.core.contracts.ApiLimits

/**
 * Injectable configuration for [LifecyclePolicyValidator].
 *
 * @property restoreCooldownMs Mandatory cooldown window (in milliseconds) after a soft-delete
 * before a room or card may be restored. Defaults to [ApiLimits.RESTORE_COOLDOWN_MAX_MS].
 */
data class LifecyclePolicyConfig(
    val restoreCooldownMs: Long = ApiLimits.RESTORE_COOLDOWN_MAX_MS,
) {
    init {
        require(restoreCooldownMs >= 0L) {
            "restoreCooldownMs must be >= 0, was $restoreCooldownMs"
        }
    }
}
