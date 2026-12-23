package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiErrorResponse

sealed interface PolicyDecision {
    val isAllowed: Boolean
        get() = this is Allowed

    data object Allowed : PolicyDecision

    data class Denied(
        val errorCode: ApiErrorCode,
        val reason: String,
    ) : PolicyDecision {
        fun toErrorResponse(retryable: Boolean = false): ApiErrorResponse =
            ApiErrorResponse(
                errorCode = errorCode,
                message = reason,
                retryable = retryable,
            )
    }
}
