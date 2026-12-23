package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiErrorCode
import com.miscompras.core.contracts.domain.CacheEvictionPolicy
import com.miscompras.core.contracts.domain.CachedRoomEntry
import com.miscompras.core.contracts.domain.GalleryClassifier
import com.miscompras.core.contracts.domain.InvitePolicy
import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.domain.RoomMetricsCalculator
import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.GalleryMediaGroup
import com.miscompras.core.models.InviteAuditDto
import com.miscompras.core.models.InviteDurationPreset
import com.miscompras.core.models.MediaKind
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.RoomLifecycleMode
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.RoomSummaryDto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class MetricsInviteCacheTest :
    StringSpec({
        val roomMetrics: RoomMetricsCalculator = DefaultRoomMetricsCalculator()
        val galleryClassifier: GalleryClassifier = DefaultGalleryClassifier()
        val invitePolicy: InvitePolicy = DefaultInvitePolicy()
        val cacheEvictionPolicy: CacheEvictionPolicy = DefaultCacheEvictionPolicy()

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

        "RoomMetricsCalculator and GalleryClassifier compute counts, labels, and groups" {
            val cards =
                listOf(
                    CardDto(
                        "c1",
                        "r1",
                        state = CardState.COMPLETED,
                        encryptedPayload = env,
                        lastActorId = "a1",
                        sequenceNumber = 1L,
                        updatedAt = "2026-12-23T08:00:00.000Z",
                    ),
                    CardDto(
                        "c2",
                        "r1",
                        state = CardState.PENDING,
                        encryptedPayload = env,
                        lastActorId = "a1",
                        sequenceNumber = 2L,
                        updatedAt = "2026-12-23T08:00:00.000Z",
                    ),
                    CardDto(
                        "c3",
                        "r1",
                        state = CardState.DELETED,
                        encryptedPayload = env,
                        lastActorId = "a1",
                        sequenceNumber = 3L,
                        updatedAt = "2026-12-23T08:00:00.000Z",
                    ),
                )
            val counts = roomMetrics.computeCounts(cards, mediaCount = 2, memberCount = 3)
            counts.progressPercent shouldBe 50
            roomMetrics.primaryActionLabel(RoomState.PENDING) shouldBe "Iniciar compra"
            roomMetrics.primaryActionLabel(RoomState.ACTIVE) shouldBe "Retomar compra"

            galleryClassifier.classify(MediaKind.ITEM_REFERENCE) shouldBe GalleryMediaGroup.PRODUCTS
            galleryClassifier.classify(MediaKind.RECEIPT_TICKET) shouldBe GalleryMediaGroup.RECEIPTS_AND_PROOFS
        }

        "InvitePolicy validates presets, expiration boundary, revocation, and maxUses" {
            val now = Instant.parse("2026-12-23T08:00:00.000Z")
            val exp =
                invitePolicy.computeExpirations(
                    now,
                    InviteDurationPreset.TWO_HOURS,
                    MembershipType.EPHEMERAL,
                    InviteDurationPreset(45.minutes),
                )
            exp.linkExpiresAtUtc shouldBe "2026-12-23T10:00:00Z"
            exp.accessExpiresAtUtc shouldBe "2026-12-23T08:45:00Z"

            val audit =
                InviteAuditDto(
                    "i1",
                    "r1",
                    "owner-1",
                    MembershipType.EPHEMERAL,
                    maxUses = 2,
                    usesCount = 1,
                    linkExpiresAt = "2026-12-23T10:00:00Z",
                    createdAt = "2026-12-23T08:00:00Z",
                )
            invitePolicy.validateInviteRedemption(audit, isRevoked = false, now = now) shouldBe PolicyDecision.Allowed
            invitePolicy
                .validateInviteRedemption(audit, isRevoked = true, now = now)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVITE_EXPIRED_OR_REVOKED
            invitePolicy
                .validateInviteRedemption(audit, isRevoked = false, now = Instant.parse("2026-12-23T10:00:00Z"))
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVITE_EXPIRED_OR_REVOKED
            invitePolicy
                .validateInviteRedemption(audit.copy(usesCount = 2), isRevoked = false, now = now)
                .shouldBeInstanceOf<PolicyDecision.Denied>()
                .errorCode shouldBe ApiErrorCode.INVITE_EXPIRED_OR_REVOKED
        }

        "CacheEvictionPolicy retains active and pending-payment rooms over settled closed rooms" {
            val settledClosed =
                CachedRoomEntry(baseRoom.copy(roomId = "settled", state = RoomState.CLOSED), 100L, hasPendingPayments = false)
            val pendingClosed = CachedRoomEntry(baseRoom.copy(roomId = "pending", state = RoomState.CLOSED), 50L, hasPendingPayments = true)
            val active = CachedRoomEntry(baseRoom.copy(roomId = "active", state = RoomState.ACTIVE), 10L, hasPendingPayments = false)

            cacheEvictionPolicy.selectRoomsToEvict(listOf(settledClosed, pendingClosed, active), maxCachedRooms = 2) shouldBe
                listOf("settled")
        }
    })
