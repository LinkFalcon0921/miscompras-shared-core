package com.miscompras.core.contracts

import com.miscompras.core.models.EncryptedEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Zero-Knowledge opaque wire envelope emitted by the backend over SSE ([ApiRoutes.ROOM_STREAM])
 * for [SseEventNames.TIMELINE_EVENT] frames.
 *
 * Carries only portable KMP types and the opaque [EncryptedEnvelope] without exposing plaintext
 * room, card, or settlement content.
 *
 * @property eventId Unique identifier of the emitted timeline event (also used as SSE `id:`).
 * @property roomId Identifier of the room this event belongs to.
 * @property sequenceNumber Monotonic room sequence number for cursor ordering and deduplication.
 * @property action Action name aligned with `TimelineEntryDto.action`.
 * @property encryptedPayload Opaque Zero-Knowledge E2EE payload.
 * @property occurredAtEpochMs UTC epoch timestamp in milliseconds when the event occurred.
 */
@Serializable
data class RealtimeEventEnvelope(
    @SerialName("event_id")
    val eventId: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("action")
    val action: String,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope,
    @SerialName("occurred_at_epoch_ms")
    val occurredAtEpochMs: Long,
)

/**
 * Wire payload emitted on [SseEventNames.HEARTBEAT] SSE frames to keep connections alive.
 *
 * @property serverTimeEpochMs Current server UTC epoch timestamp in milliseconds.
 */
@Serializable
data class RealtimeHeartbeatPayload(
    @SerialName("server_time_epoch_ms")
    val serverTimeEpochMs: Long,
)

/**
 * Wire payload emitted on [SseEventNames.RESYNC_REQUIRED] SSE frames when a subscriber's cursor
 * (`Last-Event-ID` or `afterSequence`) is behind the available stream window.
 *
 * @property roomId Identifier of the room that requires resynchronization.
 * @property fromSequence Sequence number from which the client should resynchronize.
 * @property latestSequence Latest persisted sequence number currently available in the room.
 */
@Serializable
data class RealtimeResyncRequiredPayload(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("from_sequence")
    val fromSequence: Long,
    @SerialName("latest_sequence")
    val latestSequence: Long,
)
