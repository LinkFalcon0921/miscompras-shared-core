package com.miscompras.core.models

/**
 * Lifecycle states of a collaborative shopping room.
 */
enum class RoomState {
    PENDING,
    ACTIVE,
    CHECKOUT,
    GRACE_PERIOD,
    CLOSED,
    ARCHIVED,
}
