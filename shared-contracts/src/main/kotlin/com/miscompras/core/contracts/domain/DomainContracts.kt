package com.miscompras.core.contracts.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.ApiErrorResponse
import com.miscompras.core.contracts.ApiLimits
import com.miscompras.core.contracts.OfflineMutationDto
import com.miscompras.core.contracts.RoomEventEnvelope
import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.GalleryMediaGroup
import com.miscompras.core.models.InviteAuditDto
import com.miscompras.core.models.InviteDurationPreset
import com.miscompras.core.models.MediaKind
import com.miscompras.core.models.MemberSplitEntry
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.PaymentMethodType
import com.miscompras.core.models.RoomCounts
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomSettlementContent
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import com.miscompras.core.models.SettlementBalance
import com.miscompras.core.models.UserPreferencesDto
import kotlin.time.Instant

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

data class ModerationResult(
    val isAllowed: Boolean,
    val matchedTerms: List<String>,
)

@Deprecated(
    message =
        "Legacy 0.1.0 offline reconciliation record referencing plaintext CardState. " +
            "Deferred (YAGNI) until an explicit Zero-Knowledge offline batch contract is defined.",
)
data class AppliedMutationRecord(
    val idempotencyKey: String,
    val cardId: String,
    val action: String,
    val previousState: CardState?,
    val newState: CardState,
    val actorId: String,
    val timestampUtc: String,
)

@Deprecated(
    message =
        "Legacy 0.1.0 offline reconciliation result referencing AppliedMutationRecord. " +
            "Deferred (YAGNI) until an explicit Zero-Knowledge offline batch contract is defined.",
)
data class OfflineReconcileResult(
    val applied: List<AppliedMutationRecord>,
    val conflicts: List<ApiErrorResponse>,
    val resyncRequired: Boolean,
    val newSequence: Long,
)

data class InviteExpirationTimestamps(
    val linkExpiresAtUtc: String,
    val accessExpiresAtUtc: String?,
)

data class CachedRoomEntry(
    val room: RoomSummaryDto,
    val lastAccessedEpochMs: Long,
    val hasPendingPayments: Boolean,
)

interface RoomStateMachine {
    fun canTransition(
        room: RoomSummaryDto,
        targetState: RoomState,
    ): PolicyDecision
}

interface CardStateMachine {
    fun canTransition(
        room: RoomSummaryDto,
        currentState: CardState,
        targetState: CardState,
        now: Instant,
        restoreCooldownUntilUtc: String? = null,
    ): PolicyDecision
}

interface TextSanitizer {
    fun truncateNotes(
        notes: String,
        recommendedLimit: Int = ApiLimits.RECOMMENDED_NOTES_LENGTH,
        hardLimit: Int = ApiLimits.SEMANTIC_NOTES_MAX_LENGTH,
    ): String

    fun normalizeTitle(title: String): String
}

interface CardValidator {
    fun validatePayloadSize(
        envelope: EncryptedEnvelope,
        maxBytes: Int = ApiLimits.MAX_ENCRYPTED_PAYLOAD_BYTES,
    ): PolicyDecision
}

/**
 * Pure Zero-Knowledge validator for external [EncryptedEnvelope] metadata and encrypted media
 * blob sizes.
 *
 * Implementations receive an [EnvelopePolicyConfig] (loaded from `.properties` or environment
 * variables by the host application) via constructor injection and never inspect plaintext data.
 */
interface EnvelopeValidator {
    /**
     * Validates structural metadata of [envelope] (`keyVersion`, `schemaVersion`, `algorithm`,
     * non-blank `nonce` and `ciphertext`, and `byteLength` within configured bounds).
     *
     * @return [PolicyDecision.Allowed] if valid, or [PolicyDecision.Denied] with
     * `INVALID_ENCRYPTED_ENVELOPE` or `PAYLOAD_BYTE_LIMIT_EXCEEDED`.
     */
    fun validate(envelope: EncryptedEnvelope): PolicyDecision

    /**
     * Validates the declared byte size of an encrypted media blob prior to storage allocation.
     *
     * Accepts [Long] so extreme payloads (such as `1 GiB+` or `Long.MAX_VALUE`) are rejected
     * cleanly without 32-bit overflow.
     *
     * @return [PolicyDecision.Allowed] if `byteLength in 1..maxMediaBlobBytes`, or
     * [PolicyDecision.Denied] with `INVALID_ENCRYPTED_ENVELOPE` (if `<= 0L`) or
     * `PAYLOAD_BYTE_LIMIT_EXCEEDED` (if `> maxMediaBlobBytes`).
     */
    fun validateMediaBlobSize(byteLength: Long): PolicyDecision
}

/**
 * Pure KMP validator for room/card lifecycle mutations and soft-delete restore cooldowns.
 *
 * Receives `nowEpochMs` explicitly so both Backend and Mobile evaluate identical rules
 * without coupling to platform clocks.
 */
interface LifecyclePolicyValidator {
    /**
     * Evaluates whether a soft-deleted entity can be restored at [nowEpochMs].
     *
     * @return [PolicyDecision.Allowed] if deleted and cooldown has elapsed, or
     * [PolicyDecision.Denied] with `INVALID_STATE_TRANSITION` (not deleted) or
     * `RESTORE_COOLDOWN_ACTIVE` (cooldown still active).
     */
    fun canRestore(
        isDeleted: Boolean,
        restoreCooldownUntilEpochMs: Long?,
        nowEpochMs: Long,
    ): PolicyDecision

    /**
     * Evaluates whether a room may accept mutations based on its immutability and tombstone flags.
     *
     * @return [PolicyDecision.Allowed] if mutable, or [PolicyDecision.Denied] with
     * `ROOM_IMMUTABLE_RECORD` or `ROOM_DELETED_READ_ONLY`.
     */
    fun canMutateRoom(
        isImmutableRecord: Boolean,
        isDeleted: Boolean,
    ): PolicyDecision

    /**
     * Computes the epoch timestamp (ms) until which restore is blocked after a soft-delete.
     */
    fun computeRestoreCooldownUntilEpochMs(deletedAtEpochMs: Long): Long
}

interface ModerationPolicy {
    fun evaluate(
        text: String,
        blockedTerms: Collection<String>,
    ): ModerationResult
}

interface AccessPolicy {
    fun canEditRoomData(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision

    fun canDeleteRoom(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        deleteConditionsMet: Boolean = true,
    ): PolicyDecision

    fun canViewSettlement(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision

    fun canEditSettlement(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision

    fun canMarkMemberPaid(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        hasPendingPayments: Boolean,
    ): PolicyDecision

    fun canCloseOrExtendRoom(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        now: Instant,
    ): PolicyDecision

    fun canProposeAlternative(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision

    fun canSendDecisionPing(
        room: RoomSummaryDto,
        member: RoomMemberDto,
    ): PolicyDecision

    fun isMembershipActive(
        member: RoomMemberDto,
        now: Instant,
    ): Boolean

    fun canUploadPersistentMedia(userPrefs: UserPreferencesDto): PolicyDecision

    fun shouldNotifyUser(
        userPrefs: UserPreferencesDto,
        roomState: RoomState,
    ): Boolean
}

interface ConflictResolver {
    fun resolveCardMutation(
        cardId: String,
        targetState: CardState,
        interveningEvents: List<RoomEventEnvelope>,
    ): PolicyDecision
}

@Deprecated(
    message =
        "Legacy 0.1.0 offline reconciler contract referencing RoomSummaryDto and OfflineMutationDto. " +
            "Deferred (YAGNI) until an explicit Zero-Knowledge offline batch contract is defined.",
)
interface OfflineReconciler {
    fun reconcile(
        room: RoomSummaryDto,
        actorId: String,
        baseSequenceNumber: Long,
        currentSequence: Long,
        maxSequenceGap: Long,
        mutations: List<OfflineMutationDto>,
        interveningEvents: List<RoomEventEnvelope>,
        processedIdempotencyKeys: Set<String>,
        currentCardStates: Map<String, CardState>,
        now: Instant,
    ): OfflineReconcileResult

    fun canApplyPaymentStatusOffline(
        room: RoomSummaryDto,
        member: RoomMemberDto,
        idempotencyKey: String,
        processedIdempotencyKeys: Set<String>,
        hasPendingPayments: Boolean,
    ): PolicyDecision
}

interface SettlementCalculator {
    fun validateSettlementParties(
        payerUserId: String,
        payeeUserId: String,
    ): PolicyDecision

    fun validateCheckoutInput(
        totalAmountMinor: Long,
        paymentMethodType: PaymentMethodType?,
    ): PolicyDecision

    fun splitEvenly(
        totalAmountMinor: Long,
        includedActorIds: List<String>,
    ): List<MemberSplitEntry>

    fun isSettlementBalanced(settlement: RoomSettlementContent): PolicyDecision

    fun computeSettlementBalance(
        settlement: RoomSettlementContent,
        members: List<RoomMemberDto>,
    ): SettlementBalance
}

interface RoomMetricsCalculator {
    fun computeCounts(
        cards: List<CardDto>,
        mediaCount: Int,
        memberCount: Int,
    ): RoomCounts

    fun primaryActionLabel(state: RoomState): String
}

interface GalleryClassifier {
    fun classify(kind: MediaKind): GalleryMediaGroup
}

interface InvitePolicy {
    fun canIssueInvite(room: RoomSummaryDto): PolicyDecision

    fun validateInviteRedemption(
        invite: InviteAuditDto,
        isRevoked: Boolean,
        now: Instant,
    ): PolicyDecision

    fun computeExpirations(
        now: Instant,
        linkDuration: InviteDurationPreset,
        membershipType: MembershipType,
        accessDuration: InviteDurationPreset?,
    ): InviteExpirationTimestamps
}

interface CacheEvictionPolicy {
    fun selectRoomsToEvict(
        entries: List<CachedRoomEntry>,
        maxCachedRooms: Int,
    ): List<String>
}
