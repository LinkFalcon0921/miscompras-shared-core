package com.miscompras.core.contracts

/**
 * Standard HTTP header names exchanged between MisCompras clients and the backend API.
 */
object ApiHeaders {
    /** Mandatory UUID v4 header ensuring at-most-once execution on mutating endpoints. */
    const val IDEMPOTENCY_KEY: String = "Idempotency-Key"

    /** Standard HTTP header indicating how long (in seconds) a client should wait before retrying. */
    const val RETRY_AFTER: String = "Retry-After"

    /** Device/app integrity attestation token header. */
    const val CLIENT_ATTESTATION: String = "X-Client-Attestation"

    /** End-to-end request correlation identifier propagated into logs and error responses. */
    const val CORRELATION_ID: String = "X-Correlation-Id"

    /** Per-request unique identifier propagated across HTTP boundaries and structured logs. */
    const val REQUEST_ID: String = "X-Request-Id"

    /** Client's last known room sequence number for differential offline reconciliation. */
    const val BASE_SEQUENCE_NUMBER: String = "X-Base-Sequence-Number"

    /** Standard Bearer JWT authorization header. */
    const val AUTHORIZATION: String = "Authorization"

    /** Standard SSE reconnection header carrying the last received event identifier. */
    const val LAST_EVENT_ID: String = "Last-Event-ID"

    /** Observability header set to `"true"` when a response was replayed from the idempotency cache. */
    const val IDEMPOTENCY_REPLAYED: String = "X-Idempotency-Replayed"

    /** Optional header selecting the target [com.miscompras.core.models.FlagPlatform] on bootstrap config requests. */
    const val FLAG_PLATFORM: String = "X-Flag-Platform"

    /** Shared-secret header required when requesting `BACKEND` flags on `GET /v1/bootstrap/config`. */
    const val BACKEND_BOOTSTRAP_SECRET: String = "X-Backend-Bootstrap-Secret"
}

/**
 * Standard query parameter names exchanged across REST and SSE endpoints.
 */
object ApiQueryParams {
    /** Exclusive lower-bound sequence cursor used to resume timeline queries or SSE streams. */
    const val AFTER_SEQUENCE: String = "afterSequence"

    /** Maximum number of items requested in a paginated list or timeline query. */
    const val LIMIT: String = "limit"

    /** Boolean flag requesting inclusion of soft-deleted records in list queries. */
    const val INCLUDE_DELETED: String = "includeDeleted"

    /** Optimistic lock version passed as a query parameter on delete operations. */
    const val EXPECTED_VERSION: String = "expectedVersion"

    /** Optional filter by member or settlement payment status. */
    const val PAYMENT_STATUS: String = "paymentStatus"

    /** Optional query parameter selecting the target [com.miscompras.core.models.FlagPlatform] on bootstrap config. */
    const val PLATFORM: String = "platform"
}

/**
 * Standard Server-Sent Events (SSE) `event:` frame names emitted on [ApiRoutes.ROOM_STREAM].
 */
object SseEventNames {
    /** Encrypted timeline event envelope ([RealtimeEventEnvelope]). */
    const val TIMELINE_EVENT: String = "timeline_event"

    /** Periodic keep-alive heartbeat frame ([RealtimeHeartbeatPayload]). */
    const val HEARTBEAT: String = "heartbeat"

    /** Notification that the client cursor fell behind and must resync ([RealtimeResyncRequiredPayload]). */
    const val RESYNC_REQUIRED: String = "resync_required"
}

/**
 * Default protocol limits and reference thresholds for the MisCompras ecosystem.
 *
 * **Configuration precedence (important):**
 * These constants exist as **safe fallback defaults** for quick unit tests and internal tooling.
 * In deployed environments (`local`, `dev`, `qa`, `staging`, `production`), consumers (Backend and Mobile)
 * should load active limits from their `.properties` configuration file (or `.env` / system environment
 * variables when no `.properties` file is present) and inject them into domain policies via constructor
 * configuration objects (such as `EnvelopePolicyConfig`).
 */
object ApiLimits {
    /** Soft UI limit (in characters) recommended for card notes before semantic truncation. */
    const val RECOMMENDED_NOTES_LENGTH: Int = 200

    /** Hard client-side semantic truncation limit (in characters) for card notes. */
    const val SEMANTIC_NOTES_MAX_LENGTH: Int = 250

    /** Minimum cooldown window (in milliseconds) before a soft-deleted card may be restored. */
    const val RESTORE_COOLDOWN_MIN_MS: Long = 1000L

    /** Maximum cooldown window (in milliseconds) before a soft-deleted card may be restored. */
    const val RESTORE_COOLDOWN_MAX_MS: Long = 2000L

    /** Default maximum byte length for a JSON-wrapped `EncryptedEnvelope` (16 KiB). */
    const val MAX_ENCRYPTED_PAYLOAD_BYTES: Int = 16_384

    /** Default minimum valid cryptographic key rotation version (`>= 1`). */
    const val MIN_KEY_VERSION: Int = 1

    /** Default current supported `EncryptedEnvelope.schemaVersion`. */
    const val CURRENT_ENVELOPE_SCHEMA_VERSION: Int = 1

    /**
     * Default maximum byte length for an encrypted media blob uploaded via [ApiRoutes.MEDIA_UPLOAD]
     * (10 MiB = `10_485_760L` bytes). Stored as [Long] so validators can safely reject extreme sizes
     * (such as 1 GiB+ files) without 32-bit integer overflow.
     */
    const val DEFAULT_MAX_MEDIA_BLOB_BYTES: Long = 10_485_760L

    /** Default number of items per page when querying cursor-paginated timelines or lists. */
    const val DEFAULT_TIMELINE_PAGE_SIZE: Int = 50

    /** Default upper bound for items requested in a single cursor-paginated query. */
    const val MAX_TIMELINE_PAGE_SIZE: Int = 200

    /** Default maximum number of offline mutations accepted in a single [ApiRoutes.ROOM_RECONCILE] batch. */
    const val MAX_OFFLINE_MUTATIONS_BATCH: Int = 100
}

/**
 * Canonical versioned REST and SSE route templates exposed by `miscompras-backend-srv`.
 */
object ApiRoutes {
    const val BOOTSTRAP_CONFIG: String = "/v1/bootstrap/config"
    const val PROFILE: String = "/v1/users/me"
    const val PREFERENCES: String = "/v1/users/me/preferences"
    const val REVOKE_SESSION: String = "/v1/users/me/sessions/revoke"

    const val ROOMS: String = "/v1/rooms"
    const val ROOM_BY_ID: String = "/v1/rooms/{roomId}"
    const val ROOM_RESTORE: String = "/v1/rooms/{roomId}/restore"
    const val ROOM_STATE: String = "/v1/rooms/{roomId}/state"
    const val ROOM_MEMBERS: String = "/v1/rooms/{roomId}/members"
    const val ROOM_MEMBER_BY_ID: String = "/v1/rooms/{roomId}/members/{userId}"
    const val ROOM_MEMBER_ROLES: String = "/v1/rooms/{roomId}/members/{userId}/roles"
    const val ROOM_MEMBER_PAYMENT: String = "/v1/rooms/{roomId}/members/{userId}/payment"
    const val ROOM_INVITES: String = "/v1/rooms/{roomId}/invites"
    const val ROOM_INVITE_BY_ID: String = "/v1/rooms/{roomId}/invites/{inviteId}"
    const val INVITE_REDEEM: String = "/v1/invites/redeem"
    const val ROOM_MEMBER_ROLE: String = "/v1/rooms/{roomId}/members/role"
    const val ROOM_NOTIFICATION_PREFS: String = "/v1/rooms/{roomId}/notifications"

    const val ROOM_CARDS: String = "/v1/rooms/{roomId}/cards"
    const val ROOM_CARD_BY_ID: String = "/v1/rooms/{roomId}/cards/{cardId}"
    const val ROOM_CARD_RESTORE: String = "/v1/rooms/{roomId}/cards/{cardId}/restore"
    const val CARD_STATE: String = "/v1/rooms/{roomId}/cards/{cardId}/state"
    const val CARD_PING: String = "/v1/rooms/{roomId}/cards/{cardId}/pings"
    const val CARD_PING_REPLY: String = "/v1/rooms/{roomId}/cards/{cardId}/pings/{pingId}/reply"

    const val ROOM_SETTLEMENTS: String = "/v1/rooms/{roomId}/settlements"
    const val ROOM_SETTLEMENT_BY_ID: String = "/v1/rooms/{roomId}/settlements/{settlementId}"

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
