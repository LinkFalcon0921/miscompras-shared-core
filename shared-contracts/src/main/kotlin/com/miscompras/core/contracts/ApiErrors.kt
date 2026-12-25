package com.miscompras.core.contracts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Standardized machine-readable error codes shared across the MisCompras ecosystem
 * (Mobile KMP client and Ktor backend).
 *
 * Consumers map these codes to HTTP status codes (for example in Ktor `StatusPages`)
 * and localized user-facing messages without leaking internal stack traces or plaintext
 * E2EE data.
 */
@Serializable
enum class ApiErrorCode {
    /** A concurrent delete operation took precedence over an update/restore mutation. */
    CONFLICT_DELETE_WINS,

    /** Attempted to restore a deleted card before the mandatory cooldown window elapsed. */
    RESTORE_COOLDOWN_ACTIVE,

    /** Encrypted payload or media blob exceeded the configured maximum byte limit (HTTP 413 / 400). */
    PAYLOAD_BYTE_LIMIT_EXCEEDED,

    /** Invite token has expired, reached max uses, or been revoked. */
    INVITE_EXPIRED_OR_REVOKED,

    /** Ephemeral room membership has expired and can no longer perform mutations. */
    MEMBERSHIP_EXPIRED,

    /** Account or room resource quota limit has been reached. */
    QUOTA_LIMIT_REACHED,

    /** Client attestation header failed verification. */
    CLIENT_ATTESTATION_FAILED,

    /** Action requires room `OWNER` privileges. */
    FORBIDDEN_NOT_OWNER,

    /** Persistent cloud media upload was attempted while cloud backup is disabled. */
    CLOUD_BACKUP_DISABLED,

    /** Monetary settlement amount is invalid (for example negative or zero minor units). */
    INVALID_PAYMENT_AMOUNT,

    /** Checkout requires an explicit payment method descriptor. */
    PAYMENT_METHOD_REQUIRED,

    /** Sum of member splits does not match the total settlement amount. */
    SETTLEMENT_UNBALANCED,

    /** Account deletion is blocked until room ownership is transferred. */
    ACCOUNT_DELETION_REQUIRES_OWNERSHIP_TRANSFER,

    /** Closed ephemeral room is an immutable historical record and rejects mutations. */
    ROOM_IMMUTABLE_RECORD,

    /** Soft-deleted room is read-only. */
    ROOM_DELETED_READ_ONLY,

    /** Preconditions to soft-delete a room (such as settled payments) were not met. */
    ROOM_DELETE_CONDITION_NOT_MET,

    /** Requested state machine transition is not allowed from the current state. */
    INVALID_STATE_TRANSITION,

    /** Reused idempotency key with conflicting parameters. */
    IDEMPOTENCY_CONFLICT,

    /** Concurrent request with the same idempotency key is still in progress (HTTP 409 with `Retry-After`). */
    IDEMPOTENCY_IN_PROGRESS,

    /** Missing, expired, or invalid authentication credentials (HTTP 401). */
    UNAUTHORIZED,

    /** Requested resource does not exist or is not visible to the caller (HTTP 404). */
    NOT_FOUND,

    /** Unexpected internal server error (HTTP 500). */
    INTERNAL_ERROR,

    /**
     * Malformed JSON, unreadable request body, or deserialization failure at the HTTP boundary
     * (HTTP 400 Bad Request).
     */
    INVALID_PAYLOAD,

    /**
     * Structured contract or input validation failure carrying one or more field/rule violations
     * (HTTP 400 Bad Request / 422 Unprocessable Entity).
     */
    VALIDATION_ERROR,

    /**
     * Generic authorization denial when the authenticated actor lacks permission for the operation
     * and a more specific code such as [FORBIDDEN_NOT_OWNER] does not apply (HTTP 403 Forbidden).
     */
    FORBIDDEN,

    /**
     * Request rejected because the caller exceeded the configured rate-limit bucket
     * (HTTP 429 Too Many Requests). Distinct from business [QUOTA_LIMIT_REACHED].
     */
    RATE_LIMIT_EXCEEDED,

    /**
     * Zero-Knowledge E2EE envelope failed structural validation (invalid `keyVersion`, unsupported
     * `schemaVersion` or `algorithm`, blank `nonce`/`ciphertext`, or non-positive `byteLength`)
     * (HTTP 400 Bad Request).
     */
    INVALID_ENCRYPTED_ENVELOPE,

    /**
     * Upstream dependency (database, cache, broker) is temporarily unavailable or timed out
     * (HTTP 503 Service Unavailable).
     */
    SERVICE_UNAVAILABLE,

    /** Optimistic lock `expectedVersion` does not match the current persisted entity version (HTTP 409). */
    OPTIMISTIC_LOCK_CONFLICT,

    /** Invite token has expired past `expiresAtEpochMs` (HTTP 409 / 410). */
    INVITE_EXPIRED,

    /** Invite token was explicitly revoked (HTTP 409 / 410). */
    INVITE_REVOKED,

    /** Invite token has reached its `maxUses` limit (HTTP 409). */
    INVITE_MAX_USES_REACHED,

    /** Actor is already an active member of the room when redeeming an invite (HTTP 409). */
    ALREADY_ROOM_MEMBER,

    /** Attempted to create a settlement where `payerUserId == payeeUserId` (HTTP 422 / 400). */
    SELF_SETTLEMENT_NOT_ALLOWED,

    /** Attempted to mutate or delete a card marked as an immutable record (HTTP 409). */
    CARD_IMMUTABLE_RECORD,

    /** Attempted to mutate a settlement already closed/marked as immutable (HTTP 409). */
    SETTLEMENT_IMMUTABLE_RECORD,
}

/**
 * Canonical wire error payload returned by the backend on any non-2xx failure.
 *
 * @property errorCode Stable machine-readable [ApiErrorCode] identifying the failure category.
 * @property message Safe, non-sensitive human-readable summary (never contains E2EE plaintext or secrets).
 * @property retryable Indicates whether the client may safely retry the same operation (with the same idempotency key).
 * @property details Optional structured key-value metadata (for example `request_id`, `max_bytes`, or field names).
 */
@Serializable
data class ApiErrorResponse(
    @SerialName("error_code")
    val errorCode: ApiErrorCode,
    @SerialName("message")
    val message: String,
    @SerialName("retryable")
    val retryable: Boolean,
    @SerialName("details")
    val details: Map<String, String> = emptyMap(),
)
