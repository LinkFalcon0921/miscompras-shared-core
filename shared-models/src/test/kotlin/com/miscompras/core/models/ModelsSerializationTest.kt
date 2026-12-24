package com.miscompras.core.models

import io.kotest.assertions.json.shouldContainJsonKey
import io.kotest.assertions.json.shouldEqualJson
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.long

class ModelsSerializationTest :
    StringSpec({
        "all enums round-trip through CoreJson" {
            RoomState.entries.forEach { CoreJson.decodeFromString<RoomState>(CoreJson.encodeToString(it)) shouldBe it }
            RoomLifecycleMode.entries.forEach {
                CoreJson.decodeFromString<RoomLifecycleMode>(CoreJson.encodeToString(it)) shouldBe it
            }
            MembershipType.entries.forEach {
                CoreJson.decodeFromString<MembershipType>(CoreJson.encodeToString(it)) shouldBe it
            }
            RoomPermissionRole.entries.forEach {
                CoreJson.decodeFromString<RoomPermissionRole>(CoreJson.encodeToString(it)) shouldBe it
            }
            LiveOperationalRole.entries.forEach {
                CoreJson.decodeFromString<LiveOperationalRole>(CoreJson.encodeToString(it)) shouldBe it
            }
            ActorType.entries.forEach { CoreJson.decodeFromString<ActorType>(CoreJson.encodeToString(it)) shouldBe it }
            CardState.entries.forEach { CoreJson.decodeFromString<CardState>(CoreJson.encodeToString(it)) shouldBe it }
            DecisionPingAction.entries.forEach {
                CoreJson.decodeFromString<DecisionPingAction>(CoreJson.encodeToString(it)) shouldBe it
            }
            MediaKind.entries.forEach { CoreJson.decodeFromString<MediaKind>(CoreJson.encodeToString(it)) shouldBe it }
            GalleryMediaGroup.entries.forEach {
                CoreJson.decodeFromString<GalleryMediaGroup>(CoreJson.encodeToString(it)) shouldBe it
            }
            PaymentMethodType.entries.forEach {
                CoreJson.decodeFromString<PaymentMethodType>(CoreJson.encodeToString(it)) shouldBe it
            }
            MemberPaymentStatus.entries.forEach {
                CoreJson.decodeFromString<MemberPaymentStatus>(CoreJson.encodeToString(it)) shouldBe it
            }
            PresenceStatus.entries.forEach {
                CoreJson.decodeFromString<PresenceStatus>(CoreJson.encodeToString(it)) shouldBe it
            }
        }

        "EncryptedEnvelope and MediaRef round-trip and preserve snake_case keys" {
            val envelope = EncryptedEnvelope(keyVersion = 2, nonce = "n1", ciphertext = "ct1", byteLength = 128)
            val envJson = CoreJson.encodeToString(envelope)
            envJson shouldEqualJson
                """{"key_version":2,"algorithm":"AEAD_V1","nonce":"n1","ciphertext":"ct1","byte_length":128,"schema_version":1,"aad":null}"""
            CoreJson.decodeFromString<EncryptedEnvelope>(envJson) shouldBe envelope

            val media = MediaRef(blobId = "b1", kind = MediaKind.RECEIPT_TICKET, mimeType = "image/jpeg", fileNonce = "fn1")
            val mediaJson = CoreJson.encodeToString(media)
            mediaJson.shouldContainJsonKey("blob_id")
            mediaJson.shouldContainJsonKey("mime_type")
            CoreJson.decodeFromString<MediaRef>(mediaJson) shouldBe media
        }

        "private payloads round-trip and serialize monetary amounts as integer Longs" {
            val roomMeta = RoomMetadataContent(title = "Supermercado", description = "Compra semanal")
            CoreJson.decodeFromString<RoomMetadataContent>(CoreJson.encodeToString(roomMeta)) shouldBe roomMeta

            val card =
                CardContent(
                    title = "Leche",
                    quantity = "2",
                    unit = "L",
                    category = "Lácteos",
                    suggestedBrand = "Marca X",
                    notes = "Deslactosada",
                    attributes = mapOf("organic" to "true"),
                )
            CoreJson.decodeFromString<CardContent>(CoreJson.encodeToString(card)) shouldBe card

            val pingReply = DecisionPingReplyContent(comment = "Trae la otra")
            CoreJson.decodeFromString<DecisionPingReplyContent>(CoreJson.encodeToString(pingReply)) shouldBe pingReply

            val settlement =
                RoomSettlementContent(
                    currencyCode = "USD",
                    totalAmountMinor = 2599L,
                    paidByActorId = "actor-1",
                    paymentMethod = PaymentMethodDescriptor(type = PaymentMethodType.CARD, label = "Visa", last4 = "4242"),
                    splits = listOf(MemberSplitEntry(actorId = "actor-1", includedInSplit = true, amountMinor = 1300L)),
                )
            val settlementJson = CoreJson.encodeToString(settlement)
            val parsed = CoreJson.parseToJsonElement(settlementJson).jsonObject
            (parsed["total_amount_minor"] as JsonPrimitive).long shouldBe 2599L
            CoreJson.decodeFromString<RoomSettlementContent>(settlementJson) shouldBe settlement
        }

        "operational DTOs round-trip and ignore unknown keys" {
            val envelope = EncryptedEnvelope(keyVersion = 1, nonce = "n", ciphertext = "c", byteLength = 10)
            val summary =
                RoomSummaryDto(
                    roomId = "r1",
                    encryptedMetadata = envelope,
                    state = RoomState.ACTIVE,
                    lifecycleMode = RoomLifecycleMode.MANUAL_CLOSE,
                    currentSequence = 5L,
                    activeKeyVersion = 1,
                    createdByActorId = "a1",
                    createdAt = "2026-12-23T08:00:00.000Z",
                )
            CoreJson.decodeFromString<RoomSummaryDto>(CoreJson.encodeToString(summary)) shouldBe summary

            val withUnknown =
                """
                {"included_count":2,"paid_count":1,"paid_amount_minor":500,"pending_amount_minor":500,"is_balanced":true,"extra_field":"ignored"}
                """.trimIndent()
            val balance = CoreJson.decodeFromString<SettlementBalance>(withUnknown)
            balance.isBalanced shouldBe true
            balance.paidAmountMinor shouldBe 500L

            val bootstrap =
                BootstrapConfigDto(
                    featureFlags = FeatureFlagsConfig(),
                    moderationRulesVersion = 1,
                    ttlSeconds = 300L,
                )
            CoreJson.decodeFromString<BootstrapConfigDto>(CoreJson.encodeToString(bootstrap)) shouldBe bootstrap
        }
    })
