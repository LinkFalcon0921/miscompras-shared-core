package com.miscompras.core.models

import kotlinx.serialization.Serializable

@Serializable
enum class RoomLifecycleMode {
    EPHEMERAL_TTL,
    MANUAL_CLOSE,
    PERMANENT,
    RECURRENT,
    ;

    val isEphemeral: Boolean
        get() = this == EPHEMERAL_TTL
}

@Serializable
enum class MembershipType {
    PERMANENT,
    EPHEMERAL,
}

@Serializable
enum class RoomPermissionRole {
    OWNER,
    ADMIN,
    MEMBER,
    EPHEMERAL_GUEST,
}

@Serializable
enum class LiveOperationalRole {
    BUYER,
    CONSULTANT,
}

@Serializable
enum class ActorType {
    REGISTERED,
    EPHEMERAL_GUEST,
}

@Serializable
enum class CardState {
    PENDING,
    AWAITING_DECISION,
    COMPLETED,
    REJECTED,
    ALTERNATIVE_PROPOSED,
    DELETED,
}

@Serializable
enum class DecisionPingAction {
    APPROVE,
    REJECT,
    COMMENT,
}

@Serializable
enum class MediaKind {
    ITEM_REFERENCE,
    ALTERNATIVE_PHOTO,
    RECEIPT_TICKET,
    PAYMENT_PROOF,
}

@Serializable
enum class GalleryMediaGroup {
    ALL,
    PRODUCTS,
    RECEIPTS_AND_PROOFS,
}

@Serializable
enum class PaymentMethodType {
    CARD,
    CASH,
    TRANSFER,
    OTHER,
}

@Serializable
enum class MemberPaymentStatus {
    NOT_APPLICABLE,
    PENDING,
    PAID,
}

@Serializable
enum class PresenceStatus {
    ONLINE,
    OFFLINE,
    AWAY,
}

@Serializable
enum class MemberStatus {
    ACTIVE,
    REMOVED,
}
