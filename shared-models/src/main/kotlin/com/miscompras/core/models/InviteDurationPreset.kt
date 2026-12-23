package com.miscompras.core.models

import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@Serializable
@JvmRecord
data class InviteDurationPreset(
    val duration: Duration,
) {
    init {
        require(duration.isPositive() && duration.isFinite()) {
            "InviteDurationPreset duration must be positive and finite, was: $duration"
        }
    }

    companion object {
        val TWO_HOURS: InviteDurationPreset = InviteDurationPreset(2.hours)
        val FOUR_HOURS: InviteDurationPreset = InviteDurationPreset(4.hours)
        val TWENTY_FOUR_HOURS: InviteDurationPreset = InviteDurationPreset(24.hours)
        val THREE_DAYS: InviteDurationPreset = InviteDurationPreset(3.days)

        val DEFAULT_PRESETS: List<InviteDurationPreset> =
            listOf(
                TWO_HOURS,
                FOUR_HOURS,
                TWENTY_FOUR_HOURS,
                THREE_DAYS,
            )
    }
}
