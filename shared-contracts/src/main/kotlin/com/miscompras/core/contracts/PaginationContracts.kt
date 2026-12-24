package com.miscompras.core.contracts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Cursor-based pagination request keyed by monotonic room/timeline `sequenceNumber`.
 *
 * Used by Ring 2 repository ports (`TimelineRepository`, `RoomRepository`, `CardRepository`)
 * and sync endpoints to fetch incremental slices deterministically without offset drift.
 *
 * **Configuration note:**
 * The default [limit] ([ApiLimits.DEFAULT_TIMELINE_PAGE_SIZE]) and upper bound
 * ([ApiLimits.MAX_TIMELINE_PAGE_SIZE]) serve as safe fallbacks; services may enforce stricter
 * per-environment caps loaded from `.properties` / environment variables (`timeline.maxPageSize`).
 *
 * @property afterSequence Exclusive lower-bound sequence cursor (`>= 0L`). When `null`, starts from the beginning.
 * @property limit Maximum number of items requested in this page (`1..ApiLimits.MAX_TIMELINE_PAGE_SIZE`).
 */
@Serializable
data class SequencePageRequest(
    @SerialName("after_sequence")
    val afterSequence: Long? = null,
    @SerialName("limit")
    val limit: Int = ApiLimits.DEFAULT_TIMELINE_PAGE_SIZE,
) {
    init {
        require(afterSequence == null || afterSequence >= 0L) {
            "afterSequence must be >= 0 when provided, was $afterSequence"
        }
        require(limit in 1..ApiLimits.MAX_TIMELINE_PAGE_SIZE) {
            "limit must be in 1..${ApiLimits.MAX_TIMELINE_PAGE_SIZE}, was $limit"
        }
    }
}

/**
 * Generic cursor-paginated slice returned by timeline and synchronization queries.
 *
 * @param T Serializable item type contained in this page (for example `TimelineEntryDto` or `CardDto`).
 * @property items Ordered slice of items for the requested page.
 * @property nextSequence Monotonic sequence cursor to pass as `afterSequence` on the next request, or `null` when exhausted.
 * @property hasMore `true` if additional items exist beyond [nextSequence].
 */
@Serializable
data class SequencePageResult<T>(
    @SerialName("items")
    val items: List<T>,
    @SerialName("next_sequence")
    val nextSequence: Long? = null,
    @SerialName("has_more")
    val hasMore: Boolean = false,
)
