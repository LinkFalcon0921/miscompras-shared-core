package com.miscompras.core.contracts

import com.miscompras.core.models.CoreJson
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe

class BoundaryErrorsAndLimitsTest :
    StringSpec({
        "All 0.2.1 boundary ApiErrorCode values round-trip cleanly in ApiErrorResponse" {
            val newCodes =
                listOf(
                    ApiErrorCode.INVALID_PAYLOAD,
                    ApiErrorCode.VALIDATION_ERROR,
                    ApiErrorCode.FORBIDDEN,
                    ApiErrorCode.RATE_LIMIT_EXCEEDED,
                    ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE,
                    ApiErrorCode.SERVICE_UNAVAILABLE,
                )

            newCodes.forEach { code ->
                val response =
                    ApiErrorResponse(
                        errorCode = code,
                        message = "Boundary failure for ${code.name}",
                        retryable = code == ApiErrorCode.SERVICE_UNAVAILABLE || code == ApiErrorCode.RATE_LIMIT_EXCEEDED,
                        details = mapOf("request_id" to "req-123"),
                    )
                val encoded = CoreJson.encodeToString(response)
                CoreJson.decodeFromString<ApiErrorResponse>(encoded) shouldBe response
            }
        }

        "ApiLimits default thresholds are positive, ordered, and safely reject 1 GiB+ media blobs" {
            val oneGiB = 1_073_741_824L

            ApiLimits.MIN_KEY_VERSION shouldBe 1
            ApiLimits.CURRENT_ENVELOPE_SCHEMA_VERSION shouldBe 1
            ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES shouldBeGreaterThan ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES.toLong()
            ApiLimits.DEFAULT_MAX_MEDIA_BLOB_BYTES shouldBeLessThan oneGiB
            ApiLimits.DEFAULT_TIMELINE_PAGE_SIZE shouldBe 50
            ApiLimits.MAX_TIMELINE_PAGE_SIZE shouldBe 200
            ApiLimits.MAX_OFFLINE_MUTATIONS_BATCH shouldBe 100
        }
    })
