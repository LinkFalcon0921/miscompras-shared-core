package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.domain.SettlementCalculator
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MemberSplitEntry
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.PaymentMethodType
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomSettlementContent
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll

class SettlementCalculatorTest :
    StringSpec({
        val settlementCalculator: SettlementCalculator = DefaultSettlementCalculator()

        "splitEvenly property: sum equals totalAmountMinor, each share >= 0, and (max - min) <= 1" {
            checkAll(Arb.long(1L..1_000_000L), Arb.int(1..20)) { total, count ->
                val actors = (1..count).map { "actor-$it" }
                val splits = settlementCalculator.splitEvenly(total, actors)
                splits.size shouldBe count
                splits.sumOf { it.amountMinor } shouldBe total
                val min = splits.minOf { it.amountMinor }
                val max = splits.maxOf { it.amountMinor }
                min shouldBeGreaterThanOrEqual 0L
                (max - min) shouldBeLessThanOrEqual 1L
            }
        }

        "validateCheckoutInput and isSettlementBalanced enforce rules" {
            settlementCalculator
                .validateCheckoutInput(0L, PaymentMethodType.CARD)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVALID_PAYMENT_AMOUNT
            settlementCalculator
                .validateCheckoutInput(1000L, null)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.PAYMENT_METHOD_REQUIRED
            settlementCalculator.validateCheckoutInput(1000L, PaymentMethodType.CASH) shouldBe PolicyDecision.Allowed

            val unbalanced =
                RoomSettlementContent(
                    currencyCode = "USD",
                    totalAmountMinor = 1000L,
                    paidByActorId = "a1",
                    splits = listOf(MemberSplitEntry("a1", true, 400L), MemberSplitEntry("a2", true, 400L)),
                )
            settlementCalculator
                .isSettlementBalanced(unbalanced)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.SETTLEMENT_UNBALANCED
        }

        "computeSettlementBalance handles PAID, PENDING, and NOT_APPLICABLE" {
            val settlement =
                RoomSettlementContent(
                    currencyCode = "USD",
                    totalAmountMinor = 1000L,
                    paidByActorId = "a1",
                    splits =
                        listOf(
                            MemberSplitEntry("a1", true, 500L),
                            MemberSplitEntry("a2", true, 500L),
                            MemberSplitEntry("a3", false, 0L),
                        ),
                )
            val members =
                listOf(
                    RoomMemberDto(
                        "r1",
                        "a1",
                        RoomPermissionRole.OWNER,
                        LiveOperationalRole.BUYER,
                        MembershipType.PERMANENT,
                        paymentStatus = MemberPaymentStatus.PAID,
                        joinedAt = "2026-12-23T08:00:00.000Z",
                    ),
                    RoomMemberDto(
                        "r1",
                        "a2",
                        RoomPermissionRole.MEMBER,
                        LiveOperationalRole.CONSULTANT,
                        MembershipType.PERMANENT,
                        paymentStatus = MemberPaymentStatus.PENDING,
                        joinedAt = "2026-12-23T08:00:00.000Z",
                    ),
                    RoomMemberDto(
                        "r1",
                        "a3",
                        RoomPermissionRole.MEMBER,
                        LiveOperationalRole.CONSULTANT,
                        MembershipType.PERMANENT,
                        paymentStatus = MemberPaymentStatus.NOT_APPLICABLE,
                        joinedAt = "2026-12-23T08:00:00.000Z",
                    ),
                )

            val balance = settlementCalculator.computeSettlementBalance(settlement, members)
            balance.includedCount shouldBe 2
            balance.paidCount shouldBe 1
            balance.paidAmountMinor shouldBe 500L
            balance.pendingAmountMinor shouldBe 500L
            balance.isBalanced shouldBe true
        }
    })
