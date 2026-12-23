package com.miscompras.core.domain

import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto

data class CachedRoomEntry(
    val room: RoomSummaryDto,
    val lastAccessedEpochMs: Long,
    val hasPendingPayments: Boolean,
)

interface CacheEvictionPolicy {
    fun selectRoomsToEvict(
        entries: List<CachedRoomEntry>,
        maxCachedRooms: Int,
    ): List<String>
}

class DefaultCacheEvictionPolicy : CacheEvictionPolicy {
    override fun selectRoomsToEvict(
        entries: List<CachedRoomEntry>,
        maxCachedRooms: Int,
    ): List<String> {
        if (maxCachedRooms < 0) return entries.map { it.room.roomId }
        if (entries.size <= maxCachedRooms) return emptyList()

        val evictCount = entries.size - maxCachedRooms
        val sortedByEvictionPriority =
            entries.sortedWith(
                compareBy<CachedRoomEntry> { priorityBucket(it) }
                    .thenBy { it.lastAccessedEpochMs },
            )
        return sortedByEvictionPriority.take(evictCount).map { it.room.roomId }
    }

    private fun priorityBucket(entry: CachedRoomEntry): Int {
        val isActiveOrCheckout =
            !entry.room.isDeleted &&
                (entry.room.state == RoomState.ACTIVE || entry.room.state == RoomState.CHECKOUT)
        return when {
            isActiveOrCheckout -> 2
            entry.hasPendingPayments -> 1
            else -> 0
        }
    }
}
