package com.miscompras.core.models

import kotlinx.serialization.Serializable

/**
 * Lifecycle states of a collaborative shopping room.
 */
@Serializable
enum class RoomState {
    PENDING,
    ACTIVE,
    CHECKOUT,
    CLOSED,
    ARCHIVED,
}
