package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.domain.SettlementCalculator
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MemberSplitEntry
import com.miscompras.core.models.PaymentMethodType
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomSettlementContent
import com.miscompras.core.models.SettlementBalance

class DefaultSettlementCalculator : SettlementCalculator {
    override fun validateSettlementParties(
        payerUserId: String,
        payeeUserId: String,
    ): PolicyDecision {
        if (payerUserId.isBlank() || payeeUserId.isBlank()) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.VALIDATION_ERROR,
                reason = "Both payerUserId and payeeUserId must be non-blank.",
            )
        }
        if (payerUserId == payeeUserId) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.SELF_SETTLEMENT_NOT_ALLOWED,
                reason = "payerUserId and payeeUserId must be different ($payerUserId).",
            )
        }
        return PolicyDecision.Allowed
    }

    override fun validateCheckoutInput(
        totalAmountMinor: Long,
        paymentMethodType: PaymentMethodType?,
    ): PolicyDecision {
        if (totalAmountMinor <= 0L) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.INVALID_PAYMENT_AMOUNT,
                reason = "Total amount must be greater than 0, was $totalAmountMinor.",
            )
        }
        if (paymentMethodType == null) {
            return PolicyDecision.Denied(
                errorCode = ApiErrorCode.PAYMENT_METHOD_REQUIRED,
                reason = "Payment method is required for checkout.",
            )
        }
        return PolicyDecision.Allowed
    }

    override fun splitEvenly(
        totalAmountMinor: Long,
        includedActorIds: List<String>,
    ): List<MemberSplitEntry> {
        require(totalAmountMinor > 0L) { "totalAmountMinor must be > 0" }
        require(includedActorIds.isNotEmpty()) { "includedActorIds must not be empty" }

        val count = includedActorIds.size.toLong()
        val baseShare = totalAmountMinor / count
        val remainder = (totalAmountMinor % count).toInt()

        return includedActorIds.mapIndexed { index, actorId ->
            val extra = if (index < remainder) 1L else 0L
            MemberSplitEntry(
                actorId = actorId,
                includedInSplit = true,
                amountMinor = baseShare + extra,
            )
        }
    }

    override fun isSettlementBalanced(settlement: RoomSettlementContent): PolicyDecision {
        val includedSum = settlement.splits.filter { it.includedInSplit }.sumOf { it.amountMinor }
        return if (includedSum == settlement.totalAmountMinor) {
            PolicyDecision.Allowed
        } else {
            PolicyDecision.Denied(
                errorCode = ApiErrorCode.SETTLEMENT_UNBALANCED,
                reason = "Included splits sum ($includedSum) does not match total (${settlement.totalAmountMinor}).",
            )
        }
    }

    override fun computeSettlementBalance(
        settlement: RoomSettlementContent,
        members: List<RoomMemberDto>,
    ): SettlementBalance {
        val memberStatusById = members.associate { it.actorId to it.paymentStatus }
        val includedSplits = settlement.splits.filter { it.includedInSplit }
        var paidCount = 0
        var paidAmountMinor = 0L
        var pendingAmountMinor = 0L

        for (split in includedSplits) {
            when (memberStatusById[split.actorId]) {
                MemberPaymentStatus.PAID -> {
                    paidCount += 1
                    paidAmountMinor += split.amountMinor
                }
                MemberPaymentStatus.PENDING -> {
                    pendingAmountMinor += split.amountMinor
                }
                MemberPaymentStatus.NOT_APPLICABLE, null -> Unit
            }
        }

        return SettlementBalance(
            includedCount = includedSplits.size,
            paidCount = paidCount,
            paidAmountMinor = paidAmountMinor,
            pendingAmountMinor = pendingAmountMinor,
            isBalanced = isSettlementBalanced(settlement).isAllowed,
        )
    }
}
