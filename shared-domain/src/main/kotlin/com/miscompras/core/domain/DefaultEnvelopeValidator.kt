package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.EnvelopePolicyConfig
import com.miscompras.core.contracts.domain.EnvelopeValidator
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.EncryptedEnvelope

/**
 * Default SOLID implementation of [EnvelopeValidator].
 *
 * Enforces Zero-Knowledge E2EE boundary invariants using an externally provided
 * [EnvelopePolicyConfig] (typically constructed from `.properties`, `.env`, or OS environment
 * variables in the host application's Composition Root).
 *
 * @property policy Immutable security thresholds and algorithm allow-list for this validator instance.
 */
class DefaultEnvelopeValidator(
    private val policy: EnvelopePolicyConfig = EnvelopePolicyConfig(),
) : EnvelopeValidator {
    override fun validate(envelope: EncryptedEnvelope): PolicyDecision =
        when {
            envelope.keyVersion < policy.minKeyVersion ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Envelope keyVersion ${envelope.keyVersion} is below minimum ${policy.minKeyVersion}.",
                )

            envelope.schemaVersion !in 1..policy.maxSupportedSchemaVersion ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason =
                        "Envelope schemaVersion ${envelope.schemaVersion} is outside supported range " +
                            "1..${policy.maxSupportedSchemaVersion}.",
                )

            envelope.algorithm !in policy.allowedAlgorithms ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Envelope algorithm '${envelope.algorithm}' is not permitted by active policy.",
                )

            envelope.nonce.isBlank() ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Envelope nonce must not be blank.",
                )

            envelope.ciphertext.isBlank() ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Envelope ciphertext must not be blank.",
                )

            envelope.byteLength <= 0 ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Envelope byteLength must be positive, was ${envelope.byteLength}.",
                )

            envelope.byteLength > policy.maxPayloadBytes ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED,
                    reason =
                        "Envelope byteLength ${envelope.byteLength} exceeds configured limit of " +
                            "${policy.maxPayloadBytes} bytes.",
                )

            else -> PolicyDecision.Allowed
        }

    override fun validateMediaBlobSize(byteLength: Long): PolicyDecision =
        when {
            byteLength <= 0L ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    reason = "Media blob byteLength must be positive, was $byteLength.",
                )

            byteLength > policy.maxMediaBlobBytes ->
                PolicyDecision.Denied(
                    errorCode = ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED,
                    reason =
                        "Media blob byteLength $byteLength exceeds configured limit of " +
                            "${policy.maxMediaBlobBytes} bytes.",
                )

            else -> PolicyDecision.Allowed
        }
}
