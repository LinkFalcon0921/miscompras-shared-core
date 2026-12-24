package com.miscompras.core.contracts.domain

import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.models.DefaultEncryptionAlgorithms

/**
 * Immutable, constructor-injectable security policy governing Zero-Knowledge E2EE envelope
 * and encrypted media blob validation.
 *
 * **How to configure in Backend / Mobile:**
 * Consumers must populate this configuration from their `.properties` file first, falling back
 * to `.env` or OS environment variables when `.properties` is absent:
 * - `e2ee.minKeyVersion` / `E2EE_MIN_KEY_VERSION` -> [minKeyVersion]
 * - `e2ee.maxSchemaVersion` / `E2EE_MAX_SCHEMA_VERSION` -> [maxSupportedSchemaVersion]
 * - `e2ee.maxPayloadBytes` / `E2EE_MAX_PAYLOAD_BYTES` -> [maxPayloadBytes]
 * - `media.maxBlobBytes` / `MEDIA_MAX_BLOB_BYTES` -> [maxMediaBlobBytes]
 * - `e2ee.allowedAlgorithms` / `E2EE_ALLOWED_ALGORITHMS` -> [allowedAlgorithms]
 *
 * The default constructor values exist **only** as safe fallbacks for quick unit tests and
 * internal tooling.
 *
 * @property minKeyVersion Minimum accepted key rotation version (`>= 1`).
 * @property maxSupportedSchemaVersion Highest accepted `EncryptedEnvelope.schemaVersion` (`>= 1`).
 * @property maxPayloadBytes Maximum allowed byte length for JSON `EncryptedEnvelope` payloads (`> 0`).
 * @property maxMediaBlobBytes Maximum allowed byte length for encrypted media uploads (`> 0L`). Uses [Long] to safely reject `1 GiB+` payloads without integer overflow.
 * @property allowedAlgorithms Non-empty allow-list of permitted AEAD algorithm identifiers.
 */
data class EnvelopePolicyConfig(
    val minKeyVersion: Int = ApiLimits.MIN_KEY_VERSION,
    val maxSupportedSchemaVersion: Int = ApiLimits.CURRENT_ENVELOPE_SCHEMA_VERSION,
    val maxPayloadBytes: Int = ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES,
    val maxMediaBlobBytes: Long = ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES,
    val allowedAlgorithms: Set<String> = DefaultEncryptionAlgorithms.ALL,
) {
    init {
        require(minKeyVersion >= 1) { "minKeyVersion must be >= 1, was $minKeyVersion" }
        require(maxSupportedSchemaVersion >= 1) {
            "maxSupportedSchemaVersion must be >= 1, was $maxSupportedSchemaVersion"
        }
        require(maxPayloadBytes > 0) { "maxPayloadBytes must be > 0, was $maxPayloadBytes" }
        require(maxMediaBlobBytes > 0L) { "maxMediaBlobBytes must be > 0, was $maxMediaBlobBytes" }
        require(allowedAlgorithms.isNotEmpty() && allowedAlgorithms.all { it.isNotBlank() }) {
            "allowedAlgorithms must be non-empty and contain no blank entries"
        }
    }
}
