package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.CardStateMachine
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.domain.RoomStateMachine
import com.miscompras.core.models.CardState
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Instant

class StateMachineTest :
    StringSpec({
        val roomStateMachine: RoomStateMachine = DefaultRoomStateMachine()
        val cardStateMachine: CardStateMachine = DefaultCardStateMachine()
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 16)
        val baseRoom =
            RoomSummaryDto(
                roomId = "r1",
                encryptedMetadata = env,
                state = RoomState.ACTIVE,
                lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                currentSequence = 1L,
                activeKeyVersion = 1,
                createdByActorId = "owner-1",
                createdAt = "2026-12-23T08:00:00.000Z",
            )

        "RoomStateMachine allows valid transitions and rejects invalid ones on common room" {
            roomStateMachine.canTransition(baseRoom.copy(state = RoomState.PENDING), RoomState.ACTIVE) shouldBe PolicyDecision.Allowed
            roomStateMachine.canTransition(baseRoom, RoomState.CHECKOUT) shouldBe PolicyDecision.Allowed
            roomStateMachine.canTransition(baseRoom, RoomState.CLOSED) shouldBe PolicyDecision.Allowed
            roomStateMachine.canTransition(baseRoom.copy(state = RoomState.CHECKOUT), RoomState.ACTIVE) shouldBe PolicyDecision.Allowed
            roomStateMachine.canTransition(baseRoom.copy(state = RoomState.CHECKOUT), RoomState.CLOSED) shouldBe PolicyDecision.Allowed
            roomStateMachine.canTransition(baseRoom.copy(state = RoomState.CLOSED), RoomState.ARCHIVED) shouldBe PolicyDecision.Allowed

            val invalid = roomStateMachine.canTransition(baseRoom.copy(state = RoomState.PENDING), RoomState.CLOSED)
            invalid.shouldBeInstanceOf<PolicyDecision.Denied>().errorCode shouldBe ApiErrorCode.INVALID_STATE_TRANSITION
        }

        "RoomStateMachine blocks closed ephemeral room with ROOM_IMMUTABLE_RECORD and deleted common room with ROOM_DELETED_READ_ONLY" {
            val closedEphemeral = baseRoom.copy(lifecycleMode = RoomLifecycleMode.EPHEMERAL_TTL, state = RoomState.CLOSED)
            roomStateMachine
                .canTransition(closedEphemeral, RoomState.ARCHIVED)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.ROOM_IMMUTABLE_RECORD

            val deletedCommon = baseRoom.copy(deletedAtUtc = "2026-12-23T09:00:00.000Z", deletedByActorId = "owner-1")
            roomStateMachine
                .canTransition(deletedCommon, RoomState.CHECKOUT)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.ROOM_DELETED_READ_ONLY
        }

        "CardStateMachine enforces transitions and exact restoreCooldownUntilUtc boundaries" {
            val cooldown = "2026-12-23T08:00:02.000Z"
            val before = Instant.parse("2026-12-23T08:00:01.999Z")
            val exact = Instant.parse("2026-12-23T08:00:02.000Z")
            val after = Instant.parse("2026-12-23T08:00:02.001Z")

            cardStateMachine
                .canTransition(baseRoom, CardState.DELETED, CardState.PENDING, before, cooldown)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.RESTORE_COOLDOWN_ACTIVE

            cardStateMachine.canTransition(baseRoom, CardState.DELETED, CardState.PENDING, exact, cooldown) shouldBe
                PolicyDecision.Allowed
            cardStateMachine.canTransition(baseRoom, CardState.DELETED, CardState.PENDING, after, cooldown) shouldBe
                PolicyDecision.Allowed

            cardStateMachine
                .canTransition(baseRoom, CardState.COMPLETED, CardState.PENDING, after)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVALID_STATE_TRANSITION
        }
    })
