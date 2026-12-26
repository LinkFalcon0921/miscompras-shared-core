package com.miscompras.core.contracts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Coarse-grained error classification shared across Backend and Mobile clients.
 *
 * Allows clients to branch on transport/UX behavior (e.g., re-authentication, form validation,
 * optimistic retry, rate-limit backoff) without coupling to HTTP status codes or internal
 * server exception types.
 */
@Serializable
enum class ErrorCategory {
    /** Missing, expired, invalid credentials, or insufficient permissions. */
    AUTH,

    /** Malformed payload, schema violation, or domain input validation failure. */
    VALIDATION,

    /** Requested resource does not exist or is not visible to the caller. */
    NOT_FOUND,

    /** State, version, idempotency, immutability, or lifecycle conflict. */
    CONFLICT,

    /** Rate-limit or quota threshold exceeded. */
    RATE_LIMIT,

    /** Upstream infrastructure or external dependency temporarily unavailable. */
    DEPENDENCY,

    /** Unexpected internal server failure. */
    INTERNAL,
}

/**
 * Standard Zero-Knowledge wire error contract shared between Backend and Mobile (`0.6.1+`).
 *
 * Coexists additively with [ApiErrorResponse] without breaking `0.6.0` consumers.
 *
 * @property code Stable machine-readable code in `SCREAMING_SNAKE_CASE` (canonical values in
 * [StandardErrorCodes] or [ApiErrorCode.name]), used by Mobile for i18n/UI mapping.
 * @property category Coarse-grained [ErrorCategory] for client-side handling.
 * @property message Safe Zero-Knowledge human-readable message (never internal details or E2EE plaintext).
 * @property requestId Optional correlation/request identifier for observability.
 * @property retryAfterSeconds Optional backoff hint in seconds (e.g., rate limits or in-progress idempotency).
 * @property details Safe structured metadata (such as `field`), never raw user values or secrets.
 */
@Serializable
data class StandardErrorResponse(
    @SerialName("code")
    val code: String,
    @SerialName("category")
    val category: ErrorCategory,
    @SerialName("message")
    val message: String,
    @SerialName("request_id")
    val requestId: String? = null,
    @SerialName("retry_after_seconds")
    val retryAfterSeconds: Long? = null,
    @SerialName("details")
    val details: Map<String, String> = emptyMap(),
)

/**
 * Canonical `SCREAMING_SNAKE_CASE` error code constants unified with [ApiErrorCode] for `0.6.x`.
 *
 * Each constant matches its corresponding [ApiErrorCode.name] verbatim to preserve a single
 * source of truth across Backend error mapping and Mobile i18n keys.
 */
object StandardErrorCodes {
    const val UNAUTHORIZED: String = "UNAUTHORIZED"
    const val FORBIDDEN: String = "FORBIDDEN"
    const val VALIDATION_ERROR: String = "VALIDATION_ERROR"
    const val NOT_FOUND: String = "NOT_FOUND"
    const val OPTIMISTIC_LOCK_CONFLICT: String = "OPTIMISTIC_LOCK_CONFLICT"
    const val IDEMPOTENCY_CONFLICT: String = "IDEMPOTENCY_CONFLICT"
    const val RATE_LIMIT_EXCEEDED: String = "RATE_LIMIT_EXCEEDED"
    const val SERVICE_UNAVAILABLE: String = "SERVICE_UNAVAILABLE"
    const val INTERNAL_ERROR: String = "INTERNAL_ERROR"
}

/**
 * Exhaustively maps any domain [ApiErrorCode] to its corresponding [ErrorCategory] so the
 * backend can emit [StandardErrorResponse] without ad-hoc mapping tables.
 */
fun ApiErrorCode.toErrorCategory(): ErrorCategory =
    when (this) {
        ApiErrorCode.UNAUTHORIZED,
        ApiErrorCode.FORBIDDEN,
        ApiErrorCode.FORBIDDEN_NOT_OWNER,
        ApiErrorCode.CLIENT_ATTESTATION_FAILED,
        ApiErrorCode.MEMBERSHIP_EXPIRED,
        -> ErrorCategory.AUTH

        ApiErrorCode.INVALID_PAYLOAD,
        ApiErrorCode.VALIDATION_ERROR,
        ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
        ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED,
        ApiErrorCode.INVALID_PAYMENT_AMOUNT,
        ApiErrorCode.PAYMENT_METHOD_REQUIRED,
        ApiErrorCode.SETTLEMENT_UNBALANCED,
        ApiErrorCode.SELF_SETTLEMENT_NOT_ALLOWED,
        -> ErrorCategory.VALIDATION

        ApiErrorCode.NOT_FOUND,
        -> ErrorCategory.NOT_FOUND

        ApiErrorCode.CONFLICT_DELETE_WINS,
        ApiErrorCode.RESTORE_COOLDOWN_ACTIVE,
        ApiErrorCode.INVITE_EXPIRED_OR_REVOKED,
        ApiErrorCode.INVITE_EXPIRED,
        ApiErrorCode.INVITE_REVOKED,
        ApiErrorCode.INVITE_MAX_USES_REACHED,
        ApiErrorCode.ALREADY_ROOM_MEMBER,
        ApiErrorCode.CLOUD_BACKUP_DISABLED,
        ApiErrorCode.ACCOUNT_DELETION_REQUIRES_OWNERSHIP_TRANSFER,
        ApiErrorCode.ROOM_IMMUTABLE_RECORD,
        ApiErrorCode.ROOM_DELETED_READ_ONLY,
        ApiErrorCode.ROOM_DELETE_CONDITION_NOT_MET,
        ApiErrorCode.INVALID_STATE_TRANSITION,
        ApiErrorCode.IDEMPOTENCY_CONFLICT,
        ApiErrorCode.IDEMPOTENCY_IN_PROGRESS,
        ApiErrorCode.OPTIMISTIC_LOCK_CONFLICT,
        ApiErrorCode.CARD_IMMUTABLE_RECORD,
        ApiErrorCode.SETTLEMENT_IMMUTABLE_RECORD,
        -> ErrorCategory.CONFLICT

        ApiErrorCode.RATE_LIMIT_EXCEEDED,
        ApiErrorCode.QUOTA_LIMIT_REACHED,
        -> ErrorCategory.RATE_LIMIT

        ApiErrorCode.SERVICE_UNAVAILABLE,
        -> ErrorCategory.DEPENDENCY

        ApiErrorCode.INTERNAL_ERROR,
        -> ErrorCategory.INTERNAL
    }
