package com.miscompras.core.contracts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ApiErrorCode {
    CONFLICT_DELETE_WINS,
    RESTORE_COOLDOWN_ACTIVE,
    PAYLOAD_BYTE_LIMIT_EXCEEDED,
    INVITE_EXPIRED_OR_REVOKED,
    MEMBERSHIP_EXPIRED,
    QUOTA_LIMIT_REACHED,
    CLIENT_ATTESTATION_FAILED,
    FORBIDDEN_NOT_OWNER,
    CLOUD_BACKUP_DISABLED,
    INVALID_PAYMENT_AMOUNT,
    PAYMENT_METHOD_REQUIRED,
    SETTLEMENT_UNBALANCED,
    ACCOUNT_DELETION_REQUIRES_OWNERSHIP_TRANSFER,
    ROOM_IMMUTABLE_RECORD,
    ROOM_DELETED_READ_ONLY,
    ROOM_DELETE_CONDITION_NOT_MET,
    INVALID_STATE_TRANSITION,
    IDEMPOTENCY_CONFLICT,
    UNAUTHORIZED,
    NOT_FOUND,
    INTERNAL_ERROR,
}

@Serializable
data class ApiErrorResponse(
    @SerialName("error_code")
    val errorCode: ApiErrorCode,
    @SerialName("message")
    val message: String,
    @SerialName("retryable")
    val retryable: Boolean,
    @SerialName("details")
    val details: Map<String, String> = emptyMap(),
)
