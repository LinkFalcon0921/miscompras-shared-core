package com.miscompras.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RoomMetadataContent(
    @SerialName("title")
    val title: String,
    @SerialName("description")
    val description: String? = null,
)

@Serializable
data class CardContent(
    @SerialName("item_type")
    val itemType: String = "SHOPPING_ITEM",
    @SerialName("title")
    val title: String,
    @SerialName("quantity")
    val quantity: String? = null,
    @SerialName("unit")
    val unit: String? = null,
    @SerialName("category")
    val category: String? = null,
    @SerialName("suggested_brand")
    val suggestedBrand: String? = null,
    @SerialName("notes")
    val notes: String? = null,
    @SerialName("attributes")
    val attributes: Map<String, String> = emptyMap(),
    @SerialName("alternative_of_card_id")
    val alternativeOfCardId: String? = null,
    @SerialName("media_ref")
    val mediaRef: MediaRef? = null,
)

@Serializable
data class DecisionPingReplyContent(
    @SerialName("comment")
    val comment: String? = null,
)

@Serializable
data class PaymentMethodDescriptor(
    @SerialName("type")
    val type: PaymentMethodType,
    @SerialName("label")
    val label: String? = null,
    @SerialName("last4")
    val last4: String? = null,
)

@Serializable
data class MemberSplitEntry(
    @SerialName("actor_id")
    val actorId: String,
    @SerialName("included_in_split")
    val includedInSplit: Boolean,
    @SerialName("amount_minor")
    val amountMinor: Long,
)

@Serializable
data class RoomSettlementContent(
    @SerialName("currency_code")
    val currencyCode: String,
    @SerialName("total_amount_minor")
    val totalAmountMinor: Long,
    @SerialName("paid_by_actor_id")
    val paidByActorId: String,
    @SerialName("payment_method")
    val paymentMethod: PaymentMethodDescriptor? = null,
    @SerialName("receipt_media_ref")
    val receiptMediaRef: MediaRef? = null,
    @SerialName("splits")
    val splits: List<MemberSplitEntry> = emptyList(),
)
