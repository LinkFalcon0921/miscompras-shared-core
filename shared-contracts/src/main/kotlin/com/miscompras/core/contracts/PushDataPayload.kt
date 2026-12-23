package com.miscompras.core.contracts

import com.miscompras.core.models.EncryptedEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PushDataPayload(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("event_type")
    val eventType: String,
    @SerialName("actor_id")
    val actorId: String,
    @SerialName("sequence_number")
    val sequenceNumber: Long,
    @SerialName("encrypted_payload")
    val encryptedPayload: EncryptedEnvelope? = null,
    @SerialName("requires_urgent_channel")
    val requiresUrgentChannel: Boolean = false,
    @SerialName("timestamp_utc")
    val timestampUtc: String,
)
