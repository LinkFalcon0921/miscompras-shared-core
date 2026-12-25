package com.miscompras.core.contracts

import com.miscompras.core.models.BootstrapConfigDto
import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.DecisionPingAction
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.InviteDurationPreset
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MediaKind
import com.miscompras.core.models.MediaRef
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.OwnUserProfileDto
import com.miscompras.core.models.RoomInviteSummaryDto
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import com.miscompras.core.models.SettlementDto
import com.miscompras.core.models.TimelineEntryDto
import com.miscompras.core.models.UserPreferencesDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- Bootstrap & Account ---

@Serializable
data class GetBootstrapConfigRequest(
    @SerialName("client_version")
    val clientVersion: String,
    @SerialName("platform")
    val platform: String,
    @SerialName("actor_token")
    val actorToken: String? = null,
)

@Serializable
data class GetBootstrapConfigResponse(
    @SerialName("config")
    val config: BootstrapConfigDto,
)

@Serializable
data class UpdateOwnProfileRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("display_name")
    val displayName: String,
)

@Serializable
data class UpdateOwnProfileResponse(
    @SerialName("profile")
    val profile: OwnUserProfileDto,
)

@Serializable
data class UpdateUserPreferencesRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("preferences")
    val preferences: UserPreferencesDto,
)

@Serializable
data class UpdateUserPreferencesResponse(
    @SerialName("preferences")
    val preferences: UserPreferencesDto,
)

@Serializable
data class DeleteAccountRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("confirmation_token")
    val confirmationToken: String? = null,
)

@Serializable
data class DeleteAccountResponse(
    @SerialName("acknowledged")
    val acknowledged: Boolean,
)

@Serializable
data class RevokeDeviceSessionRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("device_id")
    val deviceId: String,
)

@Serializable
data class RevokeDeviceSessionResponse(
    @SerialName("revoked")
    val revoked: Boolean,
)

// --- Rooms ---

@Serializable
data class InitialCardDraftDto(
    @SerialName("client_card_id")
    val clientCardId: String,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope,
    @SerialName("pending_media_upload")
    val pendingMediaUpload: Boolean = false,
)

@Serializable
data class CreateRoomRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("encrypted_metadata")
    val encryptedMetadata: EncryptedEnvelope,
    @SerialName("lifecycle_mode")
    val lifecycleMode: RoomLifecycleMode,
    @SerialName("ttl_hours")
    val ttlHours: Int? = null,
    @SerialName("initial_cards")
    val initialCards: List<InitialCardDraftDto> = emptyList(),
)

@Serializable
data class CreateRoomResponse(
    @SerialName("room_summary")
    val roomSummary: RoomSummaryDto,
    @SerialName("current_sequence")
    val currentSequence: Long,
)

@Serializable
data class UpdateRoomMetadataRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("encrypted_metadata")
    val encryptedMetadata: EncryptedEnvelope,
)

@Serializable
data class UpdateRoomMetadataResponse(
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class TransitionRoomStateRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("target_state")
    val targetState: RoomState,
)

@Serializable
data class TransitionRoomStateResponse(
    @SerialName("room_summary")
    val roomSummary: RoomSummaryDto,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class DeleteRoomRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
)

@Serializable
data class DeleteRoomResponse(
    @SerialName("acknowledged")
    val acknowledged: Boolean,
    @SerialName("deleted_at_utc")
    val deletedAtUtc: String,
    @SerialName("deleted_by_actor_id")
    val deletedByActorId: String,
    @SerialName("payment_state_preserved")
    val paymentStatePreserved: Boolean,
    @SerialName("has_pending_payments")
    val hasPendingPayments: Boolean,
)

// --- Invites & Members ---

@Serializable
data class CreateInviteTokenRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("link_duration")
    val linkDuration: InviteDurationPreset,
    @SerialName("max_uses")
    val maxUses: Int,
    @SerialName("membership_type")
    val membershipType: MembershipType,
    @SerialName("access_duration")
    val accessDuration: InviteDurationPreset? = null,
)

@Serializable
data class CreateInviteTokenResponse(
    @SerialName("invite_token")
    val inviteToken: String,
    @SerialName("link_expires_at")
    val linkExpiresAt: String,
    @SerialName("membership_type")
    val membershipType: MembershipType,
)

@Serializable
data class RedeemInviteTokenRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("invite_token")
    val inviteToken: String,
    @SerialName("guest_alias")
    val guestAlias: String? = null,
)

@Serializable
data class RedeemInviteTokenResponse(
    @SerialName("session_jwt")
    val sessionJwt: String,
    @SerialName("room_snapshot")
    val roomSnapshot: GetRoomSnapshotResponse,
    @SerialName("assigned_role")
    val assignedRole: RoomPermissionRole,
    @SerialName("membership_type")
    val membershipType: MembershipType,
    @SerialName("access_expires_at")
    val accessExpiresAt: String? = null,
)

@Serializable
data class SetMemberRoleRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("role")
    val role: LiveOperationalRole,
)

@Serializable
data class SetMemberRoleResponse(
    @SerialName("member_state")
    val memberState: RoomMemberDto,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class UpdateNotificationPrefsRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("muted")
    val muted: Boolean,
)

@Serializable
data class UpdateNotificationPrefsResponse(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("muted")
    val muted: Boolean,
)

// --- Cards & Pings ---

@Serializable
data class CreateCardRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("client_card_id")
    val clientCardId: String,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope,
    @SerialName("is_alternative")
    val isAlternative: Boolean = false,
    @SerialName("parent_card_id")
    val parentCardId: String? = null,
)

@Serializable
data class CreateCardResponse(
    @SerialName("card_id")
    val cardId: String,
    @SerialName("state")
    val state: CardState,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class MutateCardStateRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("card_id")
    val cardId: String,
    @SerialName("target_state")
    val targetState: CardState,
    @SerialName("base_sequence_number")
    val baseSequenceNumber: Long,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope? = null,
    @SerialName("decision_timeout_seconds")
    val decisionTimeoutSeconds: Long? = null,
)

@Serializable
data class MutateCardStateResponse(
    @SerialName("card_state")
    val cardState: CardState,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class SendDecisionPingRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("card_id")
    val cardId: String,
    @SerialName("target_actor_ids")
    val targetActorIds: List<String>? = null,
    @SerialName("encrypted_prompt")
    val encryptedPrompt: EncryptedEnvelope? = null,
)

@Serializable
data class SendDecisionPingResponse(
    @SerialName("ping_id")
    val pingId: String,
    @SerialName("cooldown_until")
    val cooldownUntil: String,
    @SerialName("delivered_via")
    val deliveredVia: List<String> = emptyList(),
)

@Serializable
data class ReplyToDecisionPingRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("card_id")
    val cardId: String,
    @SerialName("ping_id")
    val pingId: String,
    @SerialName("decision")
    val decision: DecisionPingAction,
    @SerialName("encrypted_note")
    val encryptedNote: EncryptedEnvelope? = null,
)

@Serializable
data class ReplyToDecisionPingResponse(
    @SerialName("acknowledged")
    val acknowledged: Boolean,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

// --- Encrypted Media ---

@Serializable
data class RequestMediaUploadRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("card_id")
    val cardId: String? = null,
    @SerialName("kind")
    val kind: MediaKind,
    @SerialName("byte_length")
    val byteLength: Int,
    @SerialName("checksum_sha256")
    val checksumSha256: String,
)

@Serializable
data class RequestMediaUploadResponse(
    @SerialName("blob_id")
    val blobId: String,
    @SerialName("signed_url")
    val signedUrl: String,
    @SerialName("expires_at")
    val expiresAt: String,
)

@Serializable
data class RequestMediaDownloadRequest(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("blob_id")
    val blobId: String,
)

@Serializable
data class RequestMediaDownloadResponse(
    @SerialName("blob_id")
    val blobId: String,
    @SerialName("signed_url")
    val signedUrl: String,
    @SerialName("expires_at")
    val expiresAt: String,
)

// --- Sync & Query ---

@Serializable
data class GetRoomSnapshotRequest(
    @SerialName("room_id")
    val roomId: String,
)

@Serializable
data class GetRoomSnapshotResponse(
    @SerialName("room_summary")
    val roomSummary: RoomSummaryDto,
    @SerialName("members")
    val members: List<RoomMemberDto>,
    @SerialName("cards")
    val cards: List<CardDto>,
    @SerialName("encrypted_settlement")
    val encryptedSettlement: EncryptedEnvelope? = null,
)

@Serializable
data class GetRoomTimelineRequest(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("from_sequence")
    val fromSequence: Long = 0L,
)

@Serializable
data class GetRoomTimelineResponse(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("entries")
    val entries: List<TimelineEntryDto>,
)

@Serializable
data class OfflineMutationDto(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("card_id")
    val cardId: String,
    @SerialName("target_state")
    val targetState: CardState,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope? = null,
)

@Serializable
data class ReconcileOfflineBatchRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("base_sequence_number")
    val baseSequenceNumber: Long,
    @SerialName("mutations")
    val mutations: List<OfflineMutationDto>,
)

@Serializable
data class ReconcileOfflineBatchResponse(
    @SerialName("applied")
    val applied: List<String>,
    @SerialName("conflicts")
    val conflicts: List<ApiErrorResponse>,
    @SerialName("missing_events")
    val missingEvents: List<TimelineEntryDto>,
    @SerialName("new_sequence")
    val newSequence: Long,
)

// --- Checkout & Settlement ---

@Serializable
data class StartCheckoutRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
)

@Serializable
data class StartCheckoutResponse(
    @SerialName("room_state")
    val roomState: RoomState,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class CancelCheckoutRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
)

@Serializable
data class CancelCheckoutResponse(
    @SerialName("room_state")
    val roomState: RoomState,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class UpsertSettlementRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("encrypted_settlement")
    val encryptedSettlement: EncryptedEnvelope,
)

@Serializable
data class UpsertSettlementResponse(
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class SetMemberPaymentStatusRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("target_actor_id")
    val targetActorId: String,
    @SerialName("payment_status")
    val paymentStatus: MemberPaymentStatus,
    @SerialName("proof_media_ref")
    val proofMediaRef: MediaRef? = null,
)

@Serializable
data class SetMemberPaymentStatusResponse(
    @SerialName("member_state")
    val memberState: RoomMemberDto,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

@Serializable
data class FinalizeCheckoutRequest(
    @SerialName("idempotency_key")
    val idempotencyKey: String,
    @SerialName("room_id")
    val roomId: String,
)

@Serializable
data class FinalizeCheckoutResponse(
    @SerialName("room_state")
    val roomState: RoomState,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
)

// --- Domain Sync Contracts (Settlements, Invites, Optimistic Locking & Restore) ---

@Serializable
data class CreateSettlementRequest(
    @SerialName("payer_user_id")
    val payerUserId: String,
    @SerialName("payee_user_id")
    val payeeUserId: String,
    @SerialName("encrypted_summary")
    val encryptedSummary: EncryptedEnvelope,
)

@Serializable
data class UpdateSettlementRequest(
    @SerialName("expected_version")
    val expectedVersion: Long,
    @SerialName("payment_status")
    val paymentStatus: MemberPaymentStatus? = null,
    @SerialName("encrypted_summary")
    val encryptedSummary: EncryptedEnvelope? = null,
    @SerialName("mark_immutable")
    val markImmutable: Boolean? = null,
)

@Serializable
data class SettlementResponse(
    @SerialName("settlement")
    val settlement: SettlementDto,
)

@Serializable
data class ListSettlementsResponse(
    @SerialName("items")
    val items: List<SettlementDto>,
)

@Serializable
data class CreatedInviteResponse(
    @SerialName("invite")
    val invite: RoomInviteSummaryDto,
    @SerialName("raw_token")
    val rawToken: String,
)

@Serializable
data class ListInvitesResponse(
    @SerialName("items")
    val items: List<RoomInviteSummaryDto>,
)

@Serializable
data class RestoreRoomRequest(
    @SerialName("expected_version")
    val expectedVersion: Long,
)

@Serializable
data class RestoreCardRequest(
    @SerialName("expected_version")
    val expectedVersion: Long,
)

@Serializable
data class UpdateCardPayloadRequest(
    @SerialName("expected_version")
    val expectedVersion: Long,
    @SerialName("encrypted_envelope")
    val encryptedEnvelope: EncryptedEnvelope,
)
