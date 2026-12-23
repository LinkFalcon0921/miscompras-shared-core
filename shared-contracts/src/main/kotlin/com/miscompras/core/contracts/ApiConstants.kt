package com.miscompras.core.contracts

object ApiHeaders {
    const val IDEMPOTENCY_KEY: String = "Idempotency-Key"
    const val CLIENT_ATTESTATION: String = "X-Client-Attestation"
    const val CORRELATION_ID: String = "X-Correlation-Id"
    const val BASE_SEQUENCE_NUMBER: String = "X-Base-Sequence-Number"
    const val AUTHORIZATION: String = "Authorization"
}

object ApiLimits {
    const val RECOMMENDED_NOTES_LENGTH: Int = 200
    const val SEMANTIC_NOTES_MAX_LENGTH: Int = 250
    const val RESTORE_COOLDOWN_MIN_MS: Long = 1000L
    const val RESTORE_COOLDOWN_MAX_MS: Long = 2000L
    const val MAX_ENCRYPTED_PAYLOAD_BYTES: Int = 16_384
}

object ApiRoutes {
    const val BOOTSTRAP_CONFIG: String = "/v1/bootstrap/config"
    const val PROFILE: String = "/v1/users/me"
    const val PREFERENCES: String = "/v1/users/me/preferences"
    const val REVOKE_SESSION: String = "/v1/users/me/sessions/revoke"

    const val ROOMS: String = "/v1/rooms"
    const val ROOM_BY_ID: String = "/v1/rooms/{roomId}"
    const val ROOM_STATE: String = "/v1/rooms/{roomId}/state"
    const val ROOM_INVITES: String = "/v1/rooms/{roomId}/invites"
    const val ROOM_INVITE_REDEEM: String = "/v1/rooms/{roomId}/invites/redeem"
    const val ROOM_MEMBER_ROLE: String = "/v1/rooms/{roomId}/members/role"
    const val ROOM_NOTIFICATION_PREFS: String = "/v1/rooms/{roomId}/notifications"

    const val ROOM_CARDS: String = "/v1/rooms/{roomId}/cards"
    const val CARD_STATE: String = "/v1/rooms/{roomId}/cards/{cardId}/state"
    const val CARD_PING: String = "/v1/rooms/{roomId}/cards/{cardId}/pings"
    const val CARD_PING_REPLY: String = "/v1/rooms/{roomId}/cards/{cardId}/pings/{pingId}/reply"

    const val MEDIA_UPLOAD: String = "/v1/rooms/{roomId}/media/upload"
    const val MEDIA_DOWNLOAD: String = "/v1/rooms/{roomId}/media/{blobId}/download"

    const val ROOM_SNAPSHOT: String = "/v1/rooms/{roomId}/snapshot"
    const val ROOM_TIMELINE: String = "/v1/rooms/{roomId}/timeline"
    const val ROOM_RECONCILE: String = "/v1/rooms/{roomId}/reconcile"
    const val ROOM_STREAM: String = "/v1/rooms/{roomId}/stream"

    const val CHECKOUT_START: String = "/v1/rooms/{roomId}/checkout/start"
    const val CHECKOUT_CANCEL: String = "/v1/rooms/{roomId}/checkout/cancel"
    const val CHECKOUT_SETTLEMENT: String = "/v1/rooms/{roomId}/checkout/settlement"
    const val CHECKOUT_PAYMENT_STATUS: String = "/v1/rooms/{roomId}/checkout/payments"
    const val CHECKOUT_FINALIZE: String = "/v1/rooms/{roomId}/checkout/finalize"
}
