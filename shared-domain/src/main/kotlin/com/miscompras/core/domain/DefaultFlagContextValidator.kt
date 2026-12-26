package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.flags.FlagContextValidator
import com.miscompras.core.models.FlagEvaluationContext

/**
 * Pure Zero-Knowledge validator for [FlagEvaluationContext].
 *
 * Ensures evaluation attributes carry only bounded, non-sensitive operational metadata and rejects
 * keys or values resembling credentials, tokens, secrets, or serialized `EncryptedEnvelope`
 * payloads.
 */
class DefaultFlagContextValidator(
    private val maxAttributes: Int = DEFAULT_MAX_ATTRIBUTES,
    private val maxKeyLength: Int = DEFAULT_MAX_KEY_LENGTH,
    private val maxValueLength: Int = DEFAULT_MAX_VALUE_LENGTH,
) : FlagContextValidator {
    init {
        require(maxAttributes > 0) { "maxAttributes must be > 0" }
        require(maxKeyLength > 0) { "maxKeyLength must be > 0" }
        require(maxValueLength > 0) { "maxValueLength must be > 0" }
    }

    override fun validate(context: FlagEvaluationContext): PolicyDecision {
        if (context.userId != null && context.userId.isNullOrBlank()) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.VALIDATION_ERROR,
                reason = "Flag evaluation userId must not be blank when provided.",
            )
        }
        if (context.attributes.size > maxAttributes) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.VALIDATION_ERROR,
                reason = "Flag evaluation attributes exceed maximum allowed count ($maxAttributes).",
            )
        }

        for ((rawKey, rawValue) in context.attributes) {
            if (rawKey.isBlank() || rawKey.length > maxKeyLength) {
                return PolicyDecision.Denied(
                    errorCode = ApiErrorCode.VALIDATION_ERROR,
                    reason = "Flag evaluation attribute key is blank or exceeds maximum length ($maxKeyLength).",
                )
            }
            if (rawValue.length > maxValueLength) {
                return PolicyDecision.Denied(
                    errorCode = ApiErrorCode.VALIDATION_ERROR,
                    reason = "Flag evaluation attribute value exceeds maximum length ($maxValueLength).",
                )
            }
            if (isSensitiveKey(rawKey)) {
                return PolicyDecision.Denied(
                    errorCode = ApiErrorCode.VALIDATION_ERROR,
                    reason = "Flag evaluation attribute key is prohibited by Zero-Knowledge policy.",
                )
            }
            if (isSensitiveValue(rawValue)) {
                return PolicyDecision.Denied(
                    errorCode = ApiErrorCode.VALIDATION_ERROR,
                    reason = "Flag evaluation attribute value is prohibited by Zero-Knowledge policy.",
                )
            }
        }

        return PolicyDecision.Allowed
    }

    private fun isSensitiveKey(rawKey: String): Boolean {
        val tokens = tokenizeKey(rawKey)
        if (tokens.any { it in PROHIBITED_SINGLE_TOKENS }) {
            return true
        }
        for (i in 0 until tokens.size - 1) {
            val pair = "${tokens[i]}_${tokens[i + 1]}"
            if (pair in PROHIBITED_COMPOUND_TOKENS) {
                return true
            }
        }
        return false
    }

    private fun isSensitiveValue(rawValue: String): Boolean {
        val trimmed = rawValue.trim()
        val lower = trimmed.lowercase()
        if (lower.startsWith("bearer ")) {
            return true
        }
        if (looksLikeJwt(trimmed)) {
            return true
        }
        if (lower.contains("\"ciphertext\"") && lower.contains("\"nonce\"")) {
            return true
        }
        return false
    }

    private fun looksLikeJwt(value: String): Boolean {
        if (!value.startsWith("eyJ")) return false
        val segments = value.split('.')
        return segments.size == 3 && segments.all { it.isNotBlank() }
    }

    private fun tokenizeKey(rawKey: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                tokens.add(current.toString().lowercase())
                current.clear()
            }
        }

        for (index in rawKey.indices) {
            val ch = rawKey[index]
            when {
                !ch.isLetterOrDigit() -> flush()

                ch.isUpperCase() && current.isNotEmpty() && current.last().isLowerCase() -> {
                    flush()
                    current.append(ch)
                }

                else -> current.append(ch)
            }
        }
        flush()
        return tokens
    }

    companion object {
        const val DEFAULT_MAX_ATTRIBUTES: Int = 32
        const val DEFAULT_MAX_KEY_LENGTH: Int = 64
        const val DEFAULT_MAX_VALUE_LENGTH: Int = 256

        private val PROHIBITED_SINGLE_TOKENS: Set<String> =
            setOf(
                "token",
                "secret",
                "password",
                "passwd",
                "pwd",
                "credential",
                "credentials",
                "authorization",
                "auth",
                "cookie",
                "jwt",
                "bearer",
                "apikey",
                "ciphertext",
                "nonce",
                "aad",
                "dsn",
                "passphrase",
                "privatekey",
                "roomkey",
            )

        private val PROHIBITED_COMPOUND_TOKENS: Set<String> =
            setOf(
                "api_key",
                "private_key",
                "room_key",
                "access_key",
                "session_key",
                "signing_key",
                "master_key",
                "encrypted_envelope",
                "connection_string",
            )
    }
}
