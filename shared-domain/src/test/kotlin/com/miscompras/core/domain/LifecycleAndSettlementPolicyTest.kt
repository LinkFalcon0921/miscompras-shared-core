package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.LifecyclePolicyConfig
import com.miscompras.core.contracts.domain.PolicyDecision
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class LifecycleAndSettlementPolicyTest :
    FunSpec({
        val lifecycleValidator = DefaultLifecyclePolicyValidator()
        val settlementCalculator = DefaultSettlementCalculator()

        test("canRestore denies when entity is not deleted") {
            val decision =
                lifecycleValidator.canRestore(
                    isDeleted = false,
                    restoreCooldownUntilEpochMs = null,
                    nowEpochMs = 10_000L,
                )
            val denied = decision.shouldBeInstanceOf<PolicyDecision.Denied>()
            denied.errorCode shouldBe ApiErrorCode.INVALID_STATE_TRANSITION
        }

        test("canRestore denies while cooldown is still active") {
            val decision =
                lifecycleValidator.canRestore(
                    isDeleted = true,
                    restoreCooldownUntilEpochMs = 12_000L,
                    nowEpochMs = 11_999L,
                )
            val denied = decision.shouldBeInstanceOf<PolicyDecision.Denied>()
            denied.errorCode shouldBe ApiErrorCode.RESTORE_COOLDOWN_ACTIVE
        }

        test("canRestore allows when cooldown has elapsed or is null") {
            lifecycleValidator.canRestore(
                isDeleted = true,
                restoreCooldownUntilEpochMs = 12_000L,
                nowEpochMs = 12_000L,
            ) shouldBe PolicyDecision.Allowed

            lifecycleValidator.canRestore(
                isDeleted = true,
                restoreCooldownUntilEpochMs = null,
                nowEpochMs = 12_000L,
            ) shouldBe PolicyDecision.Allowed
        }

        test("canMutateRoom enforces immutability before tombstone read-only") {
            val immutable =
                lifecycleValidator.canMutateRoom(
                    isImmutableRecord = true,
                    isDeleted = true,
                )
            immutable.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe
                ApiErrorCode.ROOM_IMMUTABLE_RECORD

            val deleted =
                lifecycleValidator.canMutateRoom(
                    isImmutableRecord = false,
                    isDeleted = true,
                )
            deleted.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe
                ApiErrorCode.ROOM_DELETED_READ_ONLY

            lifecycleValidator.canMutateRoom(
                isImmutableRecord = false,
                isDeleted = false,
            ) shouldBe PolicyDecision.Allowed
        }

        test("computeRestoreCooldownUntilEpochMs uses configured cooldown") {
            lifecycleValidator.computeRestoreCooldownUntilEpochMs(10_000L) shouldBe 12_000L

            val custom = DefaultLifecyclePolicyValidator(LifecyclePolicyConfig(restoreCooldownMs = 1_500L))
            custom.computeRestoreCooldownUntilEpochMs(10_000L) shouldBe 11_500L
        }

        test("validateSettlementParties denies blank users and self-settlement, allows distinct users") {
            val blankPayer = settlementCalculator.validateSettlementParties(" ", "user-b")
            blankPayer.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe
                ApiErrorCode.VALIDATION_ERROR

            val blankPayee = settlementCalculator.validateSettlementParties("user-a", "")
            blankPayee.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe
                ApiErrorCode.VALIDATION_ERROR

            val selfSettlement = settlementCalculator.validateSettlementParties("user-a", "user-a")
            selfSettlement.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe
                ApiErrorCode.SELF_SETTLEMENT_NOT_ALLOWED

            settlementCalculator.validateSettlementParties("user-a", "user-b") shouldBe
                PolicyDecision.Allowed
        }
    })
