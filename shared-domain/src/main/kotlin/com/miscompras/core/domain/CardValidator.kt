package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.models.EncryptedEnvelope

object CardValidator {
    fun validatePayloadSize(
        envelope: EncryptedEnvelope,
        maxBytes: Int = ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES,
    ): PolicyDecision =
        if (envelope.byteLength in 1..maxBytes) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(
                errorCode = ApiErrorCode.PAYLOAD_BYTE_LIMIT_EXCEEDED,
                reason = "Encrypted payload byteLength (${envelope.byteLength}) exceeds limit ($maxBytes).",
            )
        }
}
