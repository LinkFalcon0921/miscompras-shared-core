package com.miscompras.core.domain

import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.GalleryMediaGroup
import com.miscompras.core.models.MediaKind
import com.miscompras.core.models.RoomCounts
import com.miscompras.core.models.RoomState

interface RoomMetricsCalculator {
    fun computeCounts(
        cards: List<CardDto>,
        mediaCount: Int,
        memberCount: Int,
    ): RoomCounts

    fun primaryActionLabel(state: RoomState): String
}

class DefaultRoomMetricsCalculator : RoomMetricsCalculator {
    override fun computeCounts(
        cards: List<CardDto>,
        mediaCount: Int,
        memberCount: Int,
    ): RoomCounts {
        var pending = 0
        var awaitingDecision = 0
        var completed = 0
        var rejected = 0
        var deleted = 0

        for (card in cards) {
            when (card.state) {
                CardState.PENDING -> pending += 1
                CardState.AWAITING_DECISION, CardState.ALTERNATIVE_PROPOSED -> awaitingDecision += 1
                CardState.COMPLETED -> completed += 1
                CardState.REJECTED -> rejected += 1
                CardState.DELETED -> deleted += 1
            }
        }

        return RoomCounts(
            pending = pending,
            awaitingDecision = awaitingDecision,
            completed = completed,
            rejected = rejected,
            deleted = deleted,
            mediaCount = mediaCount,
            memberCount = memberCount,
        )
    }

    override fun primaryActionLabel(state: RoomState): String =
        when (state) {
            RoomState.PENDING -> "Iniciar compra"
            RoomState.ACTIVE, RoomState.CHECKOUT -> "Retomar compra"
            RoomState.CLOSED, RoomState.ARCHIVED -> "Ver resumen"
        }
}

interface GalleryClassifier {
    fun classify(kind: MediaKind): GalleryMediaGroup
}

class DefaultGalleryClassifier : GalleryClassifier {
    override fun classify(kind: MediaKind): GalleryMediaGroup =
        when (kind) {
            MediaKind.ITEM_REFERENCE, MediaKind.ALTERNATIVE_PHOTO -> GalleryMediaGroup.PRODUCTS
            MediaKind.RECEIPT_TICKET, MediaKind.PAYMENT_PROOF -> GalleryMediaGroup.RECEIPTS_AND_PROOFS
        }
}
