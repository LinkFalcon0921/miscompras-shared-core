package com.miscompras.core.contracts

import com.miscompras.core.models.CardDto
import com.miscompras.core.models.CardState
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.DecisionPingAction
import com.miscompras.core.models.EncryptedEnvelope
import com.miscompras.core.models.LiveOperationalRole
import com.miscompras.core.models.MemberPaymentStatus
import com.miscompras.core.models.MembershipType
import com.miscompras.core.models.PresenceStatus
import com.miscompras.core.models.RoomMemberDto
import com.miscompras.core.models.RoomPermissionRole
import com.miscompras.core.models.RoomState
import com.miscompras.core.models.UserPreferencesDto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class RoomEventSerializationTest :
    StringSpec({
        val env = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 16)
        val member =
            RoomMemberDto(
                roomId = "r1",
                actorId = "a1",
                permissionRole = RoomPermissionRole.MEMBER,
                operationalRole = LiveOperationalRole.CONSULTANT,
                membershipType = MembershipType.PERMANENT,
                paymentStatus = MemberPaymentStatus.NOT_APPLICABLE,
                joinedAt = "2026-12-23T08:00:00.000Z",
            )
        val card =
            CardDto(
                cardId = "c1",
                roomId = "r1",
                state = CardState.PENDING,
                encryptedPayload = env,
                lastActorId = "a1",
                sequenceNumber = 1L,
                updatedAt = "2026-12-23T08:00:00.000Z",
            )

        "all 25 RoomEvent subtypes round-trip polymorphically inside RoomEventEnvelope" {
            val cases: List<Pair<String, RoomEvent>> =
                listOf(
                    "HEARTBEAT" to RoomEvent.Heartbeat("2026-12-23T08:00:00.000Z"),
                    "CARD_ADDED" to RoomEvent.CardAdded(card),
                    "CARD_UPDATED" to RoomEvent.CardUpdated("c1", env, "a1"),
                    "CARD_STATE_CHANGED" to RoomEvent.CardStateChanged("c1", CardState.PENDING, CardState.COMPLETED, "a1"),
                    "CARD_DELETED" to RoomEvent.CardDeleted("c1", "a1", "2026-12-23T08:00:02.000Z"),
                    "CARD_RESTORED" to RoomEvent.CardRestored("c1", "a1"),
                    "DECISION_PING" to RoomEvent.DecisionPing("p1", "c1", "a1", env),
                    "DECISION_PING_REPLIED" to
                        RoomEvent.DecisionPingReplied("p1", "c1", "a2", DecisionPingAction.APPROVE, env),
                    "MEMBER_JOINED" to RoomEvent.MemberJoined(member),
                    "MEMBER_REMOVED" to RoomEvent.MemberRemoved("a2"),
                    "MEMBER_ROLE_CHANGED" to RoomEvent.MemberRoleChanged("a1", LiveOperationalRole.BUYER),
                    "MEMBER_PRESENCE_CHANGED" to RoomEvent.MemberPresenceChanged("a1", PresenceStatus.ONLINE),
                    "MEMBER_COMPOSING" to RoomEvent.MemberComposing("a1", true),
                    "ACCESS_EXPIRED" to RoomEvent.AccessExpired("a2", "2026-12-23T10:00:00.000Z"),
                    "ROOM_METADATA_UPDATED" to RoomEvent.RoomMetadataUpdated(env, "a1"),
                    "ROOM_STATE_CHANGED" to RoomEvent.RoomStateChanged(RoomState.ACTIVE, RoomState.CHECKOUT, "a1"),
                    "ROOM_DELETED" to
                        RoomEvent.RoomDeleted(
                            actorId = "a1",
                            deletedAtUtc = "2026-12-23T09:00:00.000Z",
                            deletedByActorId = "a1",
                            paymentStatePreserved = true,
                            hasPendingPayments = false,
                        ),
                    "ROOM_OWNER_TRANSFERRED" to RoomEvent.RoomOwnerTransferred("a1", "a2"),
                    "CHECKOUT_STARTED" to RoomEvent.CheckoutStarted("a1"),
                    "CHECKOUT_CANCELLED" to RoomEvent.CheckoutCancelled("a1"),
                    "SETTLEMENT_UPDATED" to RoomEvent.SettlementUpdated(env, "a1"),
                    "MEMBER_PAYMENT_STATUS_CHANGED" to
                        RoomEvent.MemberPaymentStatusChanged("a2", MemberPaymentStatus.PAID),
                    "CONFIG_INVALIDATED" to RoomEvent.ConfigInvalidated("flag_update"),
                    "RESYNC_REQUIRED" to RoomEvent.ResyncRequired(10L),
                    "USER_PREFERENCES_UPDATED" to RoomEvent.UserPreferencesUpdated("a1", UserPreferencesDto()),
                )

            cases.size shouldBe 25

            cases.forEachIndexed { index, (expectedDiscriminator, event) ->
                val envelope =
                    RoomEventEnvelope(
                        eventId = "evt-$index",
                        sequenceNumber = index.toLong() + 1L,
                        roomId = "r1",
                        timestampUtc = "2026-12-23T08:00:00.000Z",
                        event = event,
                    )
                val encoded = CoreJson.encodeToString(envelope)
                val eventJson = CoreJson.parseToJsonElement(encoded).jsonObject["event"]!!.jsonObject
                eventJson["event_type"]!!.jsonPrimitive.content shouldBe expectedDiscriminator

                val decoded = CoreJson.decodeFromString<RoomEventEnvelope>(encoded)
                decoded shouldBe envelope
                decoded.event::class shouldBe event::class
            }
        }
    })
