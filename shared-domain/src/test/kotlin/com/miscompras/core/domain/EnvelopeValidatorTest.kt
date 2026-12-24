package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.contracts.domain.EnvelopePolicyConfig
import com.miscompras.core.contracts.domain.EnvelopeValidator
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.DefaultEncryptionAlgorithms
import com.miscompras.core.models.EncryptedEnvelope
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class EnvelopeValidatorTest :
    StringSpec({
        val defaultValidator: EnvelopeValidator = DefaultEnvelopeValidator()

        fun validEnvelope(
            keyVersion: Int = 1,
            algorithm: String = DefaultEncryptionAlgorithms.AES_256_GCM,
            nonce: String = "nonce-base64",
            ciphertext: String = "ciphertext-base64",
            byteLength: Int = 256,
            schemaVersion: Int = 1,
            aad: String? = "room-1:card-1",
        ) = EncryptedEnvelope(
            keyVersion = keyVersion,
            algorithm = algorithm,
            nonce = nonce,
            ciphertext = ciphertext,
            byteLength = byteLength,
            schemaVersion = schemaVersion,
            aad = aad,
        )

        "EnvelopePolicyConfig fails fast on invalid bounds or empty algorithm allow-list" {
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(minKeyVersion = 0) }
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(maxSupportedSchemaVersion = 0) }
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(maxPayloadBytes = 0) }
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(maxMediaBlobBytes = -1L) }
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(allowedAlgorithms = emptySet()) }
            shouldThrow<IllegalArgumentException> { EnvelopePolicyConfig(allowedAlgorithms = setOf("   ")) }
        }

        "DefaultEnvelopeValidator accepts valid envelope at exact maxPayloadBytes boundary" {
            val exactLimit = validEnvelope(byteLength = ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES)
            defaultValidator.validate(exactLimit) shouldBe PolicyDecision.Allowed
        }

        "DefaultEnvelopeValidator rejects maxPayloadBytes + 1, Int.MAX_VALUE, zero, and negative byteLength" {
            listOf(ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES + 1, Int.MAX_VALUE).forEach { oversize ->
                val denied =
                    defaultValidator
                        .validate(validEnvelope(byteLength = oversize))
                        .shouldBeInstanceOf<PolicyDecision.Denied>()
                denied.errorCode shouldBe ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED
            }

            listOf(0, -1, Int.MIN_VALUE).forEach { invalidSize ->
                val denied =
                    defaultValidator
                        .validate(validEnvelope(byteLength = invalidSize))
                        .shouldBeInstanceOf<PolicyDecision.Denied>()
                denied.errorCode shouldBe ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE
            }
        }

        "DefaultEnvelopeValidator enforces externally injected EnvelopePolicyConfig for small productive systems" {
            val strictPolicy =
                EnvelopePolicyConfig(
                    minKeyVersion = 2,
                    maxSupportedSchemaVersion = 1,
                    maxPayloadBytes = 2048,
                    maxMediaBlobBytes = 1_048_576L,
                    allowedAlgorithms = setOf(DefaultEncryptionAlgorithms.XCHACHA20_POLY1305),
                )
            val strictValidator: EnvelopeValidator = DefaultEnvelopeValidator(strictPolicy)

            strictValidator.validate(
                validEnvelope(
                    keyVersion = 2,
                    algorithm = DefaultEncryptionAlgorithms.XCHACHA20_POLY1305,
                    byteLength = 2048,
                ),
            ) shouldBe PolicyDecision.Allowed

            // Legacy AEAD_V1 must be rejected when not in injected allow-list
            val wrongAlgo =
                strictValidator
                    .validate(
                        validEnvelope(
                            keyVersion = 2,
                            algorithm = DefaultEncryptionAlgorithms.AEAD_V1,
                            byteLength = 128,
                        ),
                    ).shouldBeInstanceOf<PolicyDecision.Denied>()
            wrongAlgo.errorCode shouldBe ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE

            // keyVersion below injected minKeyVersion
            val oldKey =
                strictValidator
                    .validate(
                        validEnvelope(
                            keyVersion = 1,
                            algorithm = DefaultEncryptionAlgorithms.XCHACHA20_POLY1305,
                            byteLength = 128,
                        ),
                    ).shouldBeInstanceOf<PolicyDecision.Denied>()
            oldKey.errorCode shouldBe ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE

            // Exceeding strict 2048-byte limit
            val tooLarge =
                strictValidator
                    .validate(
                        validEnvelope(
                            keyVersion = 2,
                            algorithm = DefaultEncryptionAlgorithms.XCHACHA20_POLY1305,
                            byteLength = 2049,
                        ),
                    ).shouldBeInstanceOf<PolicyDecision.Denied>()
            tooLarge.errorCode shouldBe ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED
        }

        "DefaultEnvelopeValidator rejects unsupported schemaVersion and blank nonce or ciphertext" {
            listOf(
                validEnvelope(schemaVersion = 0),
                validEnvelope(schemaVersion = 99),
                validEnvelope(nonce = "   "),
                validEnvelope(ciphertext = ""),
            ).forEach { invalid ->
                val denied = defaultValidator.validate(invalid).shouldBeInstanceOf<PolicyDecision.Denied>()
                denied.errorCode shouldBe ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE
            }
        }

        "DefaultEnvelopeValidator.validateMediaBlobSize blocks 1 GiB, 100 GiB, and Long.MAX_VALUE blobs" {
            val oneGiB = 1_073_741_824L
            val hundredGiB = 100L * oneGiB

            defaultValidator.validateMediaBlobSize(ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES) shouldBe PolicyDecision.Allowed

            listOf(
                ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES + 1L,
                oneGiB,
                hundredGiB,
                Long.MAX_VALUE,
            ).forEach { massiveBlob ->
                val denied =
                    defaultValidator
                        .validateMediaBlobSize(massiveBlob)
                        .shouldBeInstanceOf<PolicyDecision.Denied>()
                denied.errorCode shouldBe ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED
            }

            listOf(0L, -1L, Long.MIN_VALUE).forEach { invalidBlob ->
                val denied =
                    defaultValidator
                        .validateMediaBlobSize(invalidBlob)
                        .shouldBeInstanceOf<PolicyDecision.Denied>()
                denied.errorCode shouldBe ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE
            }
        }

        "EncryptedEnvelope remains JSON backwards-compatible with 0.1.x payloads omitting schema_version and aad" {
            val legacyJson =
                """{"key_version":1,"algorithm":"AEAD_V1","nonce":"n1","ciphertext":"ct1","byte_length":42}"""
            val decoded = CoreJson.decodeFromString<EncryptedEnvelope>(legacyJson)
            decoded.schemaVersion shouldBe 1
            decoded.aad shouldBe null
            defaultValidator.validate(decoded) shouldBe PolicyDecision.Allowed
        }
    })
