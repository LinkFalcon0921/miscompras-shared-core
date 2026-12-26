package com.miscompras.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RoomCounts(
    @SerialName("pending")
    val pending: Int,
    @SerialName("awaiting_decision")
    val awaitingDecision: Int,
    @SerialName("completed")
    val completed: Int,
    @SerialName("rejected")
    val rejected: Int,
    @SerialName("deleted")
    val deleted: Int,
    @SerialName("media_count")
    val mediaCount: Int,
    @SerialName("member_count")
    val memberCount: Int,
) {
    val activeListTotal: Int
        get() = pending + awaitingDecision + completed

    val progressPercent: Int
        get() = if (activeListTotal == 0) 0 else (completed * 100) / activeListTotal
}

@Serializable
data class RoomSummaryDto(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("encrypted_metadata")
    val encryptedMetadata: EncryptedEnvelope,
    @SerialName("state")
    val state: RoomState,
    @SerialName("lifecycle_mode")
    val lifecycleMode: RoomLifecycleMode,
    @SerialName("current_sequence")
    val currentSequence: Long,
    @SerialName("active_key_version")
    val activeKeyVersion: Int,
    @SerialName("created_by_actor_id")
    val createdByActorId: String,
    @SerialName("closes_at")
    val closesAt: String? = null,
    @SerialName("edit_cutoff_at")
    val editCutoffAt: String? = null,
    @SerialName("grace_expires_at")
    val graceExpiresAt: String? = null,
    @SerialName("recurrence_rule")
    val recurrenceRule: String? = null,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("deleted_at_utc")
    val deletedAtUtc: String? = null,
    @SerialName("deleted_by_actor_id")
    val deletedByActorId: String? = null,
    @SerialName("counts")
    val counts: RoomCounts? = null,
    @SerialName("version")
    val version: Long = 1L,
) {
    val isDeleted: Boolean
        get() = deletedAtUtc != null

    val isImmutableRecord: Boolean
        get() = lifecycleMode.isEphemeral && (state == RoomState.CLOSED || state == RoomState.ARCHIVED)
}

@Serializable
data class RoomMemberDto(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("actor_id")
    val actorId: String,
    @SerialName("permission_role")
    val permissionRole: RoomPermissionRole,
    @SerialName("operational_role")
    val operationalRole: LiveOperationalRole,
    @SerialName("membership_type")
    val membershipType: MembershipType,
    @SerialName("access_expires_at")
    val accessExpiresAt: String? = null,
    @SerialName("payment_status")
    val paymentStatus: MemberPaymentStatus,
    @SerialName("payment_proof_blob_id")
    val paymentProofBlobId: String? = null,
    @SerialName("presence_status")
    val presenceStatus: PresenceStatus = PresenceStatus.OFFLINE,
    @SerialName("joined_at")
    val joinedAt: String,
)

@Serializable
data class CardDto(
    @SerialName("card_id")
    val cardId: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("parent_card_id")
    val parentCardId: String? = null,
    @SerialName("state")
    val state: CardState,
    @SerialName("is_alternative")
    val isAlternative: Boolean = false,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope,
    @SerialName("last_actor_id")
    val lastActorId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("decision_expires_at")
    val decisionExpiresAt: String? = null,
    @SerialName("last_ping_at")
    val lastPingAt: String? = null,
    @SerialName("restore_cooldown_until")
    val restoreCooldownUntil: String? = null,
    @SerialName("updated_at")
    val updatedAt: String,
    @SerialName("version")
    val version: Long = 1L,
)

@Serializable
data class TimelineEntryDto(
    @SerialName("event_id")
    val eventId: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("card_id")
    val cardId: String? = null,
    @SerialName("actor_id")
    val actorId: String,
    @SerialName("action")
    val action: String,
    @SerialName("previous_state")
    val previousState: String? = null,
    @SerialName("new_state")
    val newState: String? = null,
    @SerialName("encrypted_snapshot")
    val encryptedSnapshot: EncryptedEnvelope? = null,
    @SerialName("timestamp_utc")
    val timestampUtc: String,
)

@Serializable
data class InviteAuditDto(
    @SerialName("invite_id")
    val inviteId: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("created_by_actor_id")
    val createdByActorId: String,
    @SerialName("membership_type")
    val membershipType: MembershipType,
    @SerialName("max_uses")
    val maxUses: Int,
    @SerialName("uses_count")
    val usesCount: Int,
    @SerialName("link_expires_at")
    val linkExpiresAt: String,
    @SerialName("created_at")
    val createdAt: String,
)

@Serializable
data class UserPreferencesDto(
    @SerialName("live_alerts_enabled")
    val liveAlertsEnabled: Boolean = true,
    @SerialName("notifications_enabled")
    val notificationsEnabled: Boolean = true,
    @SerialName("cloud_media_backup_enabled")
    val cloudMediaBackupEnabled: Boolean = false,
    @SerialName("voice_alerts_enabled")
    val voiceAlertsEnabled: Boolean = false,
    @SerialName("notify_after_close")
    val notifyAfterClose: Boolean = false,
)

@Serializable
data class OwnUserProfileDto(
    @SerialName("actor_id")
    val actorId: String,
    @SerialName("actor_type")
    val actorType: ActorType,
    @SerialName("display_name")
    val displayName: String,
    @SerialName("email")
    val email: String? = null,
    @SerialName("subscription_tier")
    val subscriptionTier: String,
    @SerialName("preferences")
    val preferences: UserPreferencesDto,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("last_active_at")
    val lastActiveAt: String,
)

@Serializable
data class SettlementBalance(
    @SerialName("included_count")
    val includedCount: Int,
    @SerialName("paid_count")
    val paidCount: Int,
    @SerialName("paid_amount_minor")
    val paidAmountMinor: Long,
    @SerialName("pending_amount_minor")
    val pendingAmountMinor: Long,
    @SerialName("is_balanced")
    val isBalanced: Boolean,
)

@Deprecated(
    message =
        "Replaced by FlagSnapshot (via BootstrapConfigDto.flagSnapshot) for feature flag values. " +
            "Scheduled for removal in 0.8.x/0.9.x after backend migration; note that " +
            "allowedInviteDurations and keyRotationOnEphemeralExpiry must be migrated to dedicated " +
            "BootstrapConfigDto fields before removal.",
    replaceWith = ReplaceWith("FlagSnapshot"),
)
@Serializable
data class FeatureFlagsConfig(
    @SerialName("flags_map")
    val flagsMap: Map<String, Boolean> = emptyMap(),
    @SerialName("allowed_invite_durations")
    val allowedInviteDurations: List<InviteDurationPreset> = InviteDurationPreset.DEFAULT_PRESETS,
    @SerialName("key_rotation_on_ephemeral_expiry")
    val keyRotationOnEphemeralExpiry: Boolean = false,
)

@Serializable
data class BootstrapConfigDto(
    @SerialName("feature_flags")
    @Suppress("DEPRECATION")
    val featureFlags: FeatureFlagsConfig,
    @SerialName("routing_config")
    val routingConfig: Map<String, String> = emptyMap(),
    @SerialName("quotas")
    val quotas: Map<String, Long> = emptyMap(),
    @SerialName("moderation_rules_version")
    val moderationRulesVersion: Int,
    @SerialName("ttl_seconds")
    val ttlSeconds: Long,
    @SerialName("flag_snapshot")
    val flagSnapshot: FlagSnapshot? = null,
)

@Serializable
data class SettlementDto(
    @SerialName("settlement_id")
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("payer_user_id")
    val payerUserId: String,
    @SerialName("payee_user_id")
    val payeeUserId: String,
    @SerialName("payment_status")
    val paymentStatus: MemberPaymentStatus,
    @SerialName("encrypted_summary")
    val encryptedSummary: EncryptedEnvelope,
    @SerialName("is_immutable")
    val isImmutable: Boolean = false,
    @SerialName("created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @SerialName("updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @SerialName("settled_at_epoch_ms")
    val settledAtEpochMs: Long? = null,
    @SerialName("version")
    val version: Long = 1L,
)

@Serializable
data class RoomInviteSummaryDto(
    @SerialName("invite_id")
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("created_by_user_id")
    val createdByUserId: String,
    @SerialName("max_uses")
    val maxUses: Int,
    @SerialName("current_uses")
    val currentUses: Int = 0,
    @SerialName("expires_at_epoch_ms")
    val expiresAtEpochMs: Long,
    @SerialName("revoked_at_epoch_ms")
    val revokedAtEpochMs: Long? = null,
    @SerialName("created_at_epoch_ms")
    val createdAtEpochMs: Long,
)

@Serializable
data class ValidationViolation(
    @SerialName("field")
    val field: String,
    @SerialName("code")
    val code: String,
    @SerialName("message")
    val message: String,
) {
    init {
        require(field.isNotBlank()) { "field must not be blank" }
        require(code.isNotBlank()) { "code must not be blank" }
        require(message.isNotBlank()) { "message must not be blank" }
    }
}

// --- Zero-Knowledge REST API DTOs (0.6.0+) ---

@Serializable
data class RoomDto(
    @SerialName("room_id")
    val id: String,
    @SerialName("lifecycle_mode")
    val lifecycleMode: RoomLifecycleMode,
    @SerialName("owner_user_id")
    val ownerUserId: String,
    @SerialName("status")
    val status: RoomState,
    @SerialName("encrypted_metadata")
    val encryptedMetadata: EncryptedEnvelope,
    @SerialName("is_immutable")
    val isImmutable: Boolean = false,
    @SerialName("current_sequence")
    val currentSequence: Long = 0L,
    @SerialName("expires_at_epoch_ms")
    val expiresAtEpochMs: Long? = null,
    @SerialName("created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @SerialName("updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @SerialName("deleted_at_epoch_ms")
    val deletedAtEpochMs: Long? = null,
    @SerialName("restore_cooldown_until_epoch_ms")
    val restoreCooldownUntilEpochMs: Long? = null,
    @SerialName("version")
    val version: Long = 1L,
)

@Serializable
data class RoomMemberSummaryDto(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("permission_role")
    val permissionRole: RoomPermissionRole,
    @SerialName("operational_role")
    val operationalRole: LiveOperationalRole,
    @SerialName("payment_status")
    val paymentStatus: MemberPaymentStatus,
    @SerialName("payment_proof_blob_id")
    val paymentProofBlobId: String? = null,
    @SerialName("status")
    val status: MemberStatus,
    @SerialName("joined_at_epoch_ms")
    val joinedAtEpochMs: Long,
    @SerialName("updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Serializable
data class CardRecordDto(
    @SerialName("card_id")
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("created_by_user_id")
    val createdByUserId: String,
    @SerialName("encrypted_envelope")
    val encryptedEnvelope: EncryptedEnvelope,
    @SerialName("envelope_byte_size")
    val envelopeByteSize: Int,
    @SerialName("schema_version")
    val schemaVersion: Int,
    @SerialName("is_immutable")
    val isImmutable: Boolean = false,
    @SerialName("created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @SerialName("updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @SerialName("deleted_at_epoch_ms")
    val deletedAtEpochMs: Long? = null,
    @SerialName("restore_cooldown_until_epoch_ms")
    val restoreCooldownUntilEpochMs: Long? = null,
    @SerialName("version")
    val version: Long = 1L,
)

@Serializable
data class TimelineEventDto(
    @SerialName("event_id")
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("actor_user_id")
    val actorUserId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("event_type")
    val eventType: String,
    @SerialName("target_entity_id")
    val targetEntityId: String? = null,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope,
    @SerialName("occurred_at_epoch_ms")
    val occurredAtEpochMs: Long,
)
