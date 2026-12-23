package com.miscompras.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EncryptedEnvelope(
    @SerialName("key_version")
    val keyVersion: Int,
    @SerialName("algorithm")
    val algorithm: String = "AEAD_V1",
    @SerialName("nonce")
    val nonce: String,
    @SerialName("ciphertext")
    val ciphertext: String,
    @SerialName("byte_length")
    val byteLength: Int,
)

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
