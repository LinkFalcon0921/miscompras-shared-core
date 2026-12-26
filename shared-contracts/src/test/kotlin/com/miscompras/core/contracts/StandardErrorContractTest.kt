package com.miscompras.core.contracts

import com.miscompras.core.models.CoreJson
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class StandardErrorContractTest :
    StringSpec({
        "StandardErrorResponse round-trips cleanly with snake_case wire keys" {
            val response =
                StandardErrorResponse(
                    code = StandardErrorCodes.RATE_LIMIT_EXCEEDED,
                    category = ErrorCategory.RATE_LIMIT,
                    message = "Too many requests",
                    requestId = "req-061-abc",
                    retryAfterSeconds = 30L,
                    details = mapOf("field" to "room_id"),
                )

            val encoded = CoreJson.encodeToString(response)
            encoded shouldContain "\"code\":\"RATE_LIMIT_EXCEEDED\""
            encoded shouldContain "\"category\":\"RATE_LIMIT\""
            encoded shouldContain "\"message\":\"Too many requests\""
            encoded shouldContain "\"request_id\":\"req-061-abc\""
            encoded shouldContain "\"retry_after_seconds\":30"
            encoded shouldContain "\"details\":{\"field\":\"room_id\"}"

            CoreJson.decodeFromString<StandardErrorResponse>(encoded) shouldBe response
        }

        "StandardErrorResponse decodes minimal JSON using defaults for optional fields" {
            val minimalJson =
                """
                {
                  "code": "NOT_FOUND",
                  "category": "NOT_FOUND",
                  "message": "Resource not found"
                }
                """.trimIndent()

            val decoded = CoreJson.decodeFromString<StandardErrorResponse>(minimalJson)
            decoded shouldBe
                StandardErrorResponse(
                    code = StandardErrorCodes.NOT_FOUND,
                    category = ErrorCategory.NOT_FOUND,
                    message = "Resource not found",
                    requestId = null,
                    retryAfterSeconds = null,
                    details = emptyMap(),
                )
        }

        "All ErrorCategory entries round-trip cleanly" {
            ErrorCategory.entries.forEach { category ->
                val payload =
                    StandardErrorResponse(
                        code = StandardErrorCodes.INTERNAL_ERROR,
                        category = category,
                        message = "Error in ${category.name}",
                    )
                val encoded = CoreJson.encodeToString(payload)
                CoreJson.decodeFromString<StandardErrorResponse>(encoded) shouldBe payload
            }
        }

        "StandardErrorCodes constants are unified verbatim with canonical ApiErrorCode names" {
            StandardErrorCodes.UNAUTHORIZED shouldBe ApiErrorCode.UNAUTHORIZED.name
            StandardErrorCodes.FORBIDDEN shouldBe ApiErrorCode.FORBIDDEN.name
            StandardErrorCodes.VALIDATION_ERROR shouldBe ApiErrorCode.VALIDATION_ERROR.name
            StandardErrorCodes.NOT_FOUND shouldBe ApiErrorCode.NOT_FOUND.name
            StandardErrorCodes.OPTIMISTIC_LOCK_CONFLICT shouldBe ApiErrorCode.OPTIMISTIC_LOCK_CONFLICT.name
            StandardErrorCodes.IDEMPOTENCY_CONFLICT shouldBe ApiErrorCode.IDEMPOTENCY_CONFLICT.name
            StandardErrorCodes.RATE_LIMIT_EXCEEDED shouldBe ApiErrorCode.RATE_LIMIT_EXCEEDED.name
            StandardErrorCodes.SERVICE_UNAVAILABLE shouldBe ApiErrorCode.SERVICE_UNAVAILABLE.name
            StandardErrorCodes.INTERNAL_ERROR shouldBe ApiErrorCode.INTERNAL_ERROR.name
        }

        "ApiErrorCode.toErrorCategory exhaustively maps every domain code and covers all categories" {
            ApiErrorCode.UNAUTHORIZED.toErrorCategory() shouldBe ErrorCategory.AUTH
            ApiErrorCode.FORBIDDEN.toErrorCategory() shouldBe ErrorCategory.AUTH
            ApiErrorCode.FORBIDDEN_NOT_OWNER.toErrorCategory() shouldBe ErrorCategory.AUTH
            ApiErrorCode.CLIENT_ATTESTATION_FAILED.toErrorCategory() shouldBe ErrorCategory.AUTH
            ApiErrorCode.MEMBERSHIP_EXPIRED.toErrorCategory() shouldBe ErrorCategory.AUTH

            ApiErrorCode.VALIDATION_ERROR.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.INVALID_PAYLOAD.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.INVALID_ENCRYPTED_ENVELOPE.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.INVALID_PAYMENT_AMOUNT.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.PAYMENT_METHOD_REQUIRED.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.SETTLEMENT_UNBALANCED.toErrorCategory() shouldBe ErrorCategory.VALIDATION
            ApiErrorCode.SELF_SETTLEMENT_NOT_ALLOWED.toErrorCategory() shouldBe ErrorCategory.VALIDATION

            ApiErrorCode.NOT_FOUND.toErrorCategory() shouldBe ErrorCategory.NOT_FOUND

            ApiErrorCode.OPTIMISTIC_LOCK_CONFLICT.toErrorCategory() shouldBe ErrorCategory.CONFLICT
            ApiErrorCode.IDEMPOTENCY_CONFLICT.toErrorCategory() shouldBe ErrorCategory.CONFLICT
            ApiErrorCode.IDEMPOTENCY_IN_PROGRESS.toErrorCategory() shouldBe ErrorCategory.CONFLICT
            ApiErrorCode.CONFLICT_DELETE_WINS.toErrorCategory() shouldBe ErrorCategory.CONFLICT
            ApiErrorCode.ROOM_IMMUTABLE_RECORD.toErrorCategory() shouldBe ErrorCategory.CONFLICT

            ApiErrorCode.RATE_LIMIT_EXCEEDED.toErrorCategory() shouldBe ErrorCategory.RATE_LIMIT
            ApiErrorCode.QUOTA_LIMIT_REACHED.toErrorCategory() shouldBe ErrorCategory.RATE_LIMIT

            ApiErrorCode.SERVICE_UNAVAILABLE.toErrorCategory() shouldBe ErrorCategory.DEPENDENCY
            ApiErrorCode.INTERNAL_ERROR.toErrorCategory() shouldBe ErrorCategory.INTERNAL

            val mappedCategories = ApiErrorCode.entries.map { it.toErrorCategory() }.toSet()
            mappedCategories shouldContainExactlyInAnyOrder ErrorCategory.entries
        }
    })
