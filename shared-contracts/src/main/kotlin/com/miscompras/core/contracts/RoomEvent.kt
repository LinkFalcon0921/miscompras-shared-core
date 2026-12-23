package com.miscompras.core.contracts

import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.DecisionPingAction
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.PresenceStatus
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.UserPreferencesDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RoomEventEnvelope(
    @SerialName("event_id")
    val eventId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("timestamp_utc")
    val timestampUtc: String,
    @SerialName("event")
    val event: RoomEvent,
)

@Serializable
sealed interface RoomEvent {
    @Serializable
    @SerialName("HEARTBEAT")
    data class Heartbeat(
        @SerialName("server_time_utc")
        val serverTimeUtc: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CARD_ADDED")
    data class CardAdded(
        @SerialName("card")
        val card: CardDto,
    ) : RoomEvent

    @Serializable
    @SerialName("CARD_UPDATED")
    data class CardUpdated(
        @SerialName("card_id")
        val cardId: String,
        @SerialName("encrypted_payload")
        val encryptedPayload: EncryptedEnvelope,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CARD_STATE_CHANGED")
    data class CardStateChanged(
        @SerialName("card_id")
        val cardId: String,
        @SerialName("previous_state")
        val previousState: CardState,
        @SerialName("new_state")
        val newState: CardState,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CARD_DELETED")
    data class CardDeleted(
        @SerialName("card_id")
        val cardId: String,
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("restore_cooldown_until")
        val restoreCooldownUntil: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CARD_RESTORED")
    data class CardRestored(
        @SerialName("card_id")
        val cardId: String,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("DECISION_PING")
    data class DecisionPing(
        @SerialName("ping_id")
        val pingId: String,
        @SerialName("card_id")
        val cardId: String,
        @SerialName("sender_actor_id")
        val senderActorId: String,
        @SerialName("encrypted_prompt")
        val encryptedPrompt: EncryptedEnvelope? = null,
    ) : RoomEvent

    @Serializable
    @SerialName("DECISION_PING_REPLIED")
    data class DecisionPingReplied(
        @SerialName("ping_id")
        val pingId: String,
        @SerialName("card_id")
        val cardId: String,
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("decision")
        val decision: DecisionPingAction,
        @SerialName("encrypted_note")
        val encryptedNote: EncryptedEnvelope? = null,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_JOINED")
    data class MemberJoined(
        @SerialName("member")
        val member: RoomMemberDto,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_REMOVED")
    data class MemberRemoved(
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_ROLE_CHANGED")
    data class MemberRoleChanged(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("operational_role")
        val operationalRole: LiveOperationalRole,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_PRESENCE_CHANGED")
    data class MemberPresenceChanged(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("presence")
        val presence: PresenceStatus,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_COMPOSING")
    data class MemberComposing(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("is_composing")
        val isComposing: Boolean,
    ) : RoomEvent

    @Serializable
    @SerialName("ACCESS_EXPIRED")
    data class AccessExpired(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("expired_at")
        val expiredAt: String,
    ) : RoomEvent

    @Serializable
    @SerialName("ROOM_METADATA_UPDATED")
    data class RoomMetadataUpdated(
        @SerialName("encrypted_metadata")
        val encryptedMetadata: EncryptedEnvelope,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("ROOM_STATE_CHANGED")
    data class RoomStateChanged(
        @SerialName("previous_state")
        val previousState: RoomState,
        @SerialName("new_state")
        val newState: RoomState,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("ROOM_DELETED")
    data class RoomDeleted(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("deleted_at_utc")
        val deletedAtUtc: String,
        @SerialName("deleted_by_actor_id")
        val deletedByActorId: String,
        @SerialName("payment_state_preserved")
        val paymentStatePreserved: Boolean,
        @SerialName("has_pending_payments")
        val hasPendingPayments: Boolean,
    ) : RoomEvent

    @Serializable
    @SerialName("ROOM_OWNER_TRANSFERRED")
    data class RoomOwnerTransferred(
        @SerialName("previous_owner_id")
        val previousOwnerId: String,
        @SerialName("new_owner_id")
        val newOwnerId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CHECKOUT_STARTED")
    data class CheckoutStarted(
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("CHECKOUT_CANCELLED")
    data class CheckoutCancelled(
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("SETTLEMENT_UPDATED")
    data class SettlementUpdated(
        @SerialName("encrypted_settlement")
        val encryptedSettlement: EncryptedEnvelope,
        @SerialName("actor_id")
        val actorId: String,
    ) : RoomEvent

    @Serializable
    @SerialName("MEMBER_PAYMENT_STATUS_CHANGED")
    data class MemberPaymentStatusChanged(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("payment_status")
        val paymentStatus: MemberPaymentStatus,
    ) : RoomEvent

    @Serializable
    @SerialName("CONFIG_INVALIDATED")
    data class ConfigInvalidated(
        @SerialName("reason")
        val reason: String,
    ) : RoomEvent

    @Serializable
    @SerialName("RESYNC_REQUIRED")
    data class ResyncRequired(
        @SerialName("from_sequence")
        val fromSequence: Long,
    ) : RoomEvent

    @Serializable
    @SerialName("USER_PREFERENCES_UPDATED")
    data class UserPreferencesUpdated(
        @SerialName("actor_id")
        val actorId: String,
        @SerialName("preferences")
        val preferences: UserPreferencesDto,
    ) : RoomEvent
}
