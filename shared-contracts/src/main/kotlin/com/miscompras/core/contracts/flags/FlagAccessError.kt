package com.miscompras.core.contracts.flags

import com.miscompras.core.contracts.ErrorCategory
import com.miscompras.core.contracts.StandardErrorResponse

/**
 * Canonical `SCREAMING_SNAKE_CASE` error codes for feature flag access failures projected into
 * [StandardErrorResponse] without modifying [com.miscompras.core.contracts.ApiErrorCode].
 */
object FlagErrorCodes {
    const val FLAG_OFFLINE: String = "FLAG_OFFLINE"
    const val FLAG_TIMEOUT: String = "FLAG_TIMEOUT"
    const val FLAG_UNAUTHORIZED: String = "FLAG_UNAUTHORIZED"
    const val FLAG_INELIGIBLE: String = "FLAG_INELIGIBLE"
    const val FLAG_PROVIDER_UNAVAILABLE: String = "FLAG_PROVIDER_UNAVAILABLE"
    const val FLAG_TYPE_MISMATCH: String = "FLAG_TYPE_MISMATCH"
}

/**
 * Exhaustive Zero-Knowledge error taxonomy for feature flag retrieval and evaluation failures.
 *
 * Every variant projects cleanly into [StandardErrorResponse] (`snake_case`) without leaking
 * internal provider details, user identifiers, or evaluation attribute values.
 */
sealed interface FlagAccessError {
    /** Machine-readable `SCREAMING_SNAKE_CASE` error code (from [FlagErrorCodes]). */
    val code: String

    /** Coarse-grained [ErrorCategory] aligned with `0.6.1` [StandardErrorResponse]. */
    val category: ErrorCategory

    /** Safe Zero-Knowledge human-readable message. */
    val safeMessage: String

    /**
     * Whether a [FlagProviderLink] chain may fall through to the next provider when this error
     * occurs. Security/eligibility denials (`Unauthorized`, `Ineligible`) MUST short-circuit.
     */
    val isFallbackEligible: Boolean

    /** Optional logical flag key associated with the failure (never raw user values or secrets). */
    val flagKey: String?

    /** Optional retry backoff hint in seconds. */
    val retryAfterSeconds: Long?

    /**
     * Projects this error into a Zero-Knowledge [StandardErrorResponse] without exposing
     * internal exception messages, stack traces, user IDs, or attribute values.
     */
    fun toStandardErrorResponse(requestId: String? = null): StandardErrorResponse {
        val safeDetails =
            buildMap {
                flagKey?.takeIf { it.isNotBlank() }?.let { put("flag_key", it) }
            }
        return StandardErrorResponse(
            code = code,
            category = category,
            message = safeMessage,
            requestId = requestId,
            retryAfterSeconds = retryAfterSeconds,
            details = safeDetails,
        )
    }

    /** Flag provider is unreachable due to offline client or disconnected network state. */
    data class Offline(
        override val flagKey: String? = null,
        override val retryAfterSeconds: Long? = null,
        override val safeMessage: String = "Feature flag provider is currently offline.",
    ) : FlagAccessError {
        override val code: String = FlagErrorCodes.FLAG_OFFLINE
        override val category: ErrorCategory = ErrorCategory.DEPENDENCY
        override val isFallbackEligible: Boolean = true
    }

    /** Flag provider failed to respond within the configured deadline. */
    data class Timeout(
        override val flagKey: String? = null,
        override val retryAfterSeconds: Long? = null,
        override val safeMessage: String = "Feature flag provider request timed out.",
    ) : FlagAccessError {
        override val code: String = FlagErrorCodes.FLAG_TIMEOUT
        override val category: ErrorCategory = ErrorCategory.DEPENDENCY
        override val isFallbackEligible: Boolean = true
    }

    /** Caller or client credentials are not authorized to access the flag provider. */
    data class Unauthorized(
        override val flagKey: String? = null,
        override val safeMessage: String = "Caller is not authorized to access feature flags.",
    ) : FlagAccessError {
        override val code: String = FlagErrorCodes.FLAG_UNAUTHORIZED
        override val category: ErrorCategory = ErrorCategory.AUTH
        override val isFallbackEligible: Boolean = false
        override val retryAfterSeconds: Long? = null
    }

    /** Evaluation context is ineligible or failed Zero-Knowledge context validation. */
    data class Ineligible(
        override val flagKey: String? = null,
        override val safeMessage: String = "Evaluation context is not eligible for feature flag access.",
    ) : FlagAccessError {
        override val code: String = FlagErrorCodes.FLAG_INELIGIBLE
        override val category: ErrorCategory = ErrorCategory.AUTH
        override val isFallbackEligible: Boolean = false
        override val retryAfterSeconds: Long? = null
    }

    /** No feature flag provider is configured or available to serve the request. */
    data class ProviderUnavailable(
        override val flagKey: String? = null,
        override val retryAfterSeconds: Long? = null,
        override val safeMessage: String = "Feature flag provider is unavailable.",
    ) : FlagAccessError {
        override val code: String = FlagErrorCodes.FLAG_PROVIDER_UNAVAILABLE
        override val category: ErrorCategory = ErrorCategory.DEPENDENCY
        override val isFallbackEligible: Boolean = true
    }
}

/**
 * Typed runtime exception wrapping a [FlagAccessError] for synchronous provider chains and
 * boundary error mappers (such as `ErrorHandlerChainLink`).
 */
class FlagAccessException(
    val error: FlagAccessError,
    cause: Throwable? = null,
) : RuntimeException(error.safeMessage, cause) {
    /** Projects the wrapped [error] into a safe [StandardErrorResponse]. */
    fun toStandardErrorResponse(requestId: String? = null): StandardErrorResponse = error.toStandardErrorResponse(requestId = requestId)
}
