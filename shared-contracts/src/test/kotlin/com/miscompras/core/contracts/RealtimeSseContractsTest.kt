package com.miscompras.core.contracts

import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.EncryptedEnvelope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class RealtimeSseContractsTest :
    FunSpec({
        test("SSE headers, query params, event names, and route constants match wire spec") {
            ApiHeaders.LAST_EVENT_ID shouldBe "Last-Event-ID"
            ApiQueryParams.AFTER_SEQUENCE shouldBe "afterSequence"
            SseEventNames.TIMELINE_EVENT shouldBe "timeline_event"
            SseEventNames.HEARTBEAT shouldBe "heartbeat"
            SseEventNames.RESYNC_REQUIRED shouldBe "resync_required"
            ApiRoutes.ROOM_STREAM shouldBe "/v1/rooms/{roomId}/stream"
        }

        test("RealtimeEventEnvelope round-trips cleanly via CoreJson") {
            val envelope =
                RealtimeEventEnvelope(
                    eventId = "evt-42",
                    roomId = "room-1",
                    sequenceNumber = 42L,
                    action = "CARD_ADDED",
                    encryptedPayload =
                        EncryptedEnvelope(
                            keyVersion = 1,
                            algorithm = "AES_256_GCM",
                            nonce = "bm9uY2UtNDI=",
                            ciphertext = "Y2lwaGVydGV4dC00Mg==",
                            byteLength = 128,
                        ),
                    occurredAtEpochMs = 1_700_000_042_000L,
                )

            val encoded = CoreJson.encodeToString(RealtimeEventEnvelope.serializer(), envelope)
            encoded shouldContain "\"event_id\":\"evt-42\""
            encoded shouldContain "\"room_id\":\"room-1\""
            encoded shouldContain "\"sequence_number\":42"
            encoded shouldContain "\"action\":\"CARD_ADDED\""
            encoded shouldContain "\"occurred_at_epoch_ms\":1700000042000"
            CoreJson.decodeFromString(RealtimeEventEnvelope.serializer(), encoded) shouldBe envelope
        }

        test("RealtimeHeartbeatPayload round-trips cleanly via CoreJson") {
            val payload = RealtimeHeartbeatPayload(serverTimeEpochMs = 1_700_000_100_000L)
            val encoded = CoreJson.encodeToString(RealtimeHeartbeatPayload.serializer(), payload)
            encoded shouldContain "\"server_time_epoch_ms\":1700000100000"
            CoreJson.decodeFromString(RealtimeHeartbeatPayload.serializer(), encoded) shouldBe payload
        }

        test("RealtimeResyncRequiredPayload round-trips cleanly via CoreJson") {
            val payload =
                RealtimeResyncRequiredPayload(
                    roomId = "room-1",
                    fromSequence = 10L,
                    latestSequence = 95L,
                )
            val encoded = CoreJson.encodeToString(RealtimeResyncRequiredPayload.serializer(), payload)
            encoded shouldContain "\"room_id\":\"room-1\""
            encoded shouldContain "\"from_sequence\":10"
            encoded shouldContain "\"latest_sequence\":95"
            CoreJson.decodeFromString(RealtimeResyncRequiredPayload.serializer(), encoded) shouldBe payload
        }
    })
