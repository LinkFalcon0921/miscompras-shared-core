package com.miscompras.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Fallback AEAD algorithm identifiers provided for quick unit tests and internal defaults.
 *
 * **Configuration precedence (important):**
 * Deployed consumers (Backend and Mobile) should NOT rely exclusively on these hardcoded values.
 * Active allow-lists should be loaded from `.properties` (or `.env` / system environment variables
 * when no `.properties` file is present) and injected into `EnvelopePolicyConfig`.
 */
object DefaultEncryptionAlgorithms {
    /** Legacy/default v1 AEAD identifier preserved for backwards compatibility with `0.1.x` clients. */
    const val AEAD_V1: String = "AEAD_V1"

    /** NIST standard AES-256-GCM authenticated encryption. */
    const val AES_256_GCM: String = "AES_256_GCM"

    /** Modern XChaCha20-Poly1305 authenticated encryption with extended 192-bit nonces. */
    const val XCHACHA20_POLY1305: String = "XCHACHA20_POLY1305"

    /** Default fallback allow-list used when no external policy override is injected. */
    val ALL: Set<String> = setOf(AEAD_V1, AES_256_GCM, XCHACHA20_POLY1305)
}

/**
 * Zero-Knowledge End-to-End Encrypted (E2EE) container transmitted across the wire and stored
 * opaquely by the backend.
 *
 * The server **never** decrypts [ciphertext] or inspects plaintext room, card, note, or settlement
 * content; it only validates external metadata (`keyVersion`, `schemaVersion`, `algorithm`,
 * `nonce`, `ciphertext`, `byteLength`) using an injected `EnvelopeValidator`.
 *
 * @property keyVersion Positive integer (`>= 1`) identifying the room key rotation generation used to encrypt this payload.
 * @property algorithm Identifier of the AEAD cipher suite (defaults to [DefaultEncryptionAlgorithms.AEAD_V1] for `0.1.x` compatibility).
 * @property nonce Base64/hex-encoded cryptographic initialization vector / nonce (must be non-blank).
 * @property ciphertext Base64-encoded authenticated ciphertext including authentication tag (must be non-blank).
 * @property byteLength Declared byte size of the encrypted payload used for server-side DoS / quota enforcement.
 * @property schemaVersion Positive integer (`>= 1`) identifying the envelope wire schema independent of [keyVersion].
 * @property aad Optional Additional Authenticated Data (AAD) binding reference (for example `roomId:cardId`) to prevent cross-room replay attacks.
 */
@Serializable
data class EncryptedEnvelope(
    @SerialName("key_version")
    val keyVersion: Int,
    @SerialName("algorithm")
    val algorithm: String = DefaultEncryptionAlgorithms.AEAD_V1,
    @SerialName("nonce")
    val nonce: String,
    @SerialName("ciphertext")
    val ciphertext: String,
    @SerialName("byte_length")
    val byteLength: Int,
    @SerialName("schema_version")
    val schemaVersion: Int = 1,
    @SerialName("aad")
    val aad: String? = null,
)

/**
 * Opaque reference to an encrypted binary media blob (photo, receipt, or attachment) stored in
 * object storage.
 *
 * @property blobId Unique server-assigned blob identifier.
 * @property kind Semantic media classification ([MediaKind]).
 * @property mimeType MIME type of the underlying media (for example `image/webp`).
 * @property fileNonce Cryptographic nonce used to encrypt the binary file client-side.
 * @property originalFileName Optional sanitized client filename (never required for decryption).
 */
@Serializable
data class MediaRef(
    @SerialName("blob_id")
    val blobId: String,
    @SerialName("kind")
    val kind: MediaKind,
    @SerialName("mime_type")
    val mimeType: String,
    @SerialName("file_nonce")
    val fileNonce: String,
    @SerialName("original_file_name")
    val originalFileName: String? = null,
)
