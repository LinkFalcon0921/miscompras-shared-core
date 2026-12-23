package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.CardValidator
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.EncryptedEnvelope

class DefaultCardValidator : CardValidator {
    override fun validatePayloadSize(
        envelope: EncryptedEnvelope,
        maxBytes: Int,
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
