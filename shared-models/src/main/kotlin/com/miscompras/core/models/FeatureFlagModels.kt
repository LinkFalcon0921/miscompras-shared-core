package com.miscompras.core.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * Target runtime platform for feature flag evaluation and snapshot delivery.
 */
@Serializable
enum class FlagPlatform {
    /** Mobile client (KMP / Android). */
    MOBILE,

    /** Backend API service (Ktor / JVM). */
    BACKEND,
}

/**
 * Target deployment environment for feature flag evaluation and snapshot delivery.
 */
@Serializable
enum class FlagEnvironment {
    DEV,
    STAGING,
    PROD,
}

/**
 * Typed feature flag value serialized with an explicit `"type"` / `"value"` envelope so it remains
 * immune to `CoreJson`'s global `classDiscriminator = "event_type"`.
 */
@Serializable(with = FlagValueSerializer::class)
sealed interface FlagValue {
    /** Boolean toggle value (`"type": "boolean"`). */
    data class BooleanValue(
        val value: Boolean,
    ) : FlagValue

    /** UTF-8 text value (`"type": "string"`). */
    data class StringValue(
        val value: String,
    ) : FlagValue

    /** 64-bit integer value (`"type": "long"`), covering both `Int` and `Long` thresholds. */
    data class LongValue(
        val value: Long,
    ) : FlagValue

    /** Arbitrary structured JSON payload (`"type": "json"`), serialized natively without double-escaping. */
    data class JsonValue(
        val value: JsonElement,
    ) : FlagValue
}

/**
 * Dedicated JSON serializer for [FlagValue] emitting `{"type": "<kind>", "value": <payload>}`.
 */
object FlagValueSerializer : KSerializer<FlagValue> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("com.miscompras.core.models.FlagValue") {
            element<String>("type")
            element<JsonElement>("value")
        }

    override fun serialize(
        encoder: Encoder,
        value: FlagValue,
    ) {
        val jsonEncoder =
            encoder as? JsonEncoder
                ?: throw SerializationException("FlagValueSerializer supports JSON encoding only")
        val payload =
            when (value) {
                is FlagValue.BooleanValue ->
                    JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("boolean"),
                            "value" to JsonPrimitive(value.value),
                        ),
                    )

                is FlagValue.StringValue ->
                    JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("string"),
                            "value" to JsonPrimitive(value.value),
                        ),
                    )

                is FlagValue.LongValue ->
                    JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("long"),
                            "value" to JsonPrimitive(value.value),
                        ),
                    )

                is FlagValue.JsonValue ->
                    JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("json"),
                            "value" to value.value,
                        ),
                    )
            }
        jsonEncoder.encodeJsonElement(payload)
    }

    override fun deserialize(decoder: Decoder): FlagValue {
        val jsonDecoder =
            decoder as? JsonDecoder
                ?: throw SerializationException("FlagValueSerializer supports JSON decoding only")
        val root =
            runCatching { jsonDecoder.decodeJsonElement().jsonObject }.getOrElse {
                throw SerializationException("FlagValue must be a JSON object", it)
            }
        val typePrimitive =
            root["type"] as? JsonPrimitive
                ?: throw SerializationException("Missing or invalid 'type' field in FlagValue")
        if (!typePrimitive.isString) {
            throw SerializationException("'type' field in FlagValue must be a JSON string")
        }
        val rawValue =
            root["value"]
                ?: throw SerializationException("Missing 'value' field in FlagValue")

        return when (val type = typePrimitive.content) {
            "boolean" -> {
                val primitive = rawValue as? JsonPrimitive
                val boolValue =
                    if (primitive != null && !primitive.isString) primitive.booleanOrNull else null
                boolValue?.let { FlagValue.BooleanValue(it) }
                    ?: throw SerializationException("FlagValue 'boolean' requires a JSON boolean in 'value'")
            }

            "string" -> {
                val primitive = rawValue as? JsonPrimitive
                if (primitive != null && primitive.isString) {
                    FlagValue.StringValue(primitive.content)
                } else {
                    throw SerializationException("FlagValue 'string' requires a JSON string in 'value'")
                }
            }

            "long" -> {
                val primitive = rawValue as? JsonPrimitive
                val longValue =
                    if (primitive != null && !primitive.isString) primitive.longOrNull else null
                longValue?.let { FlagValue.LongValue(it) }
                    ?: throw SerializationException("FlagValue 'long' requires a JSON integer in 'value'")
            }

            "json" -> FlagValue.JsonValue(rawValue)

            else -> throw SerializationException("Unsupported FlagValue type: '$type'")
        }
    }
}

/**
 * Safe evaluation context passed to feature flag evaluators and provider chains.
 *
 * **Zero-Knowledge invariant:** [attributes] MUST contain only non-sensitive operational metadata
 * (such as app version, locale, or cohort). Never place authentication tokens, secrets,
 * credentials, or [EncryptedEnvelope] payloads inside [attributes].
 *
 * @property userId Optional user identifier (null for anonymous or environment-only evaluations).
 * @property platform Target runtime platform ([FlagPlatform.MOBILE] or [FlagPlatform.BACKEND]).
 * @property environment Target deployment environment ([FlagEnvironment.DEV], `STAGING`, or `PROD`).
 * @property attributes Non-sensitive key-value metadata used for targeting.
 */
data class FlagEvaluationContext(
    val userId: String? = null,
    val platform: FlagPlatform,
    val environment: FlagEnvironment,
    val attributes: Map<String, String> = emptyMap(),
)

/**
 * Immutable wire snapshot of evaluated feature flags for a specific [environment] and [platform].
 *
 * @property environment Deployment environment this snapshot applies to.
 * @property platform Runtime platform this snapshot applies to.
 * @property revision Rotating revision token or ETag used by clients to detect snapshot changes.
 * @property values Map of flag keys to typed [FlagValue] entries.
 * @property source Logical provider/origin identifier (e.g., `"bootstrap"`, `"cache"`, `"mock"`).
 */
@Serializable
data class FlagSnapshot(
    @SerialName("environment")
    val environment: FlagEnvironment,
    @SerialName("platform")
    val platform: FlagPlatform,
    @SerialName("revision")
    val revision: String,
    @SerialName("values")
    val values: Map<String, FlagValue> = emptyMap(),
    @SerialName("source")
    val source: String,
) {
    init {
        require(revision.isNotBlank()) { "revision must not be blank" }
        require(source.isNotBlank()) { "source must not be blank" }
    }
}
