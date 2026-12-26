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
    ;

    companion object {
        /**
         * Parses a case-insensitive wire/header/query platform string (`"MOBILE"`, `"BACKEND"`),
         * returning `null` if blank or unrecognized.
         */
        fun fromWireOrNull(raw: String?): FlagPlatform? {
            val normalized = raw?.trim().orEmpty()
            if (normalized.isEmpty()) return null
            return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
        }
    }
}

/**
 * Canonical action-based prefix taxonomy for runtime feature flag keys, mapping each naming
 * convention deterministically to its expected [FlagValueType].
 */
@Serializable
enum class FlagActionPrefix(
    val keyPrefix: String,
    val envPrefix: String,
    val propertyPrefix: String,
    val expectedType: FlagValueType,
) {
    /** Boolean toggle flag (`is_*` / `IS_*` / `flags.is.*`). */
    IS("is_", "IS_", "flags.is.", FlagValueType.BOOLEAN),

    /** JSON list/array flag (`list_*` / `LIST_*` / `flags.list.*`). */
    LIST("list_", "LIST_", "flags.list.", FlagValueType.JSON),

    /** Structured JSON payload flag (`body_*` / `BODY_*` / `flags.body.*`). */
    BODY("body_", "BODY_", "flags.body.", FlagValueType.JSON),

    /** Integer counter/limit flag (`system_count_*` / `SYSTEM_COUNT_*` / `flags.system_count.*`). */
    SYSTEM_COUNT("system_count_", "SYSTEM_COUNT_", "flags.system_count.", FlagValueType.LONG),

    /** Text/copy flag (`text_*` / `TEXT_*` / `flags.text.*`). */
    TEXT("text_", "TEXT_", "flags.text.", FlagValueType.STRING),

    /** Mode/variant selector flag (`mode_*` / `MODE_*` / `flags.mode.*`). */
    MODE("mode_", "MODE_", "flags.mode.", FlagValueType.STRING),
    ;

    companion object {
        /**
         * Matches a normalized or raw flag [key] against the known [keyPrefix] conventions,
         * returning `null` when the key does not start with an action prefix.
         */
        fun matchByKey(key: String): FlagActionPrefix? {
            val normalized = key.trim().lowercase()
            if (normalized.isEmpty()) return null
            return entries.firstOrNull {
                normalized.startsWith(it.keyPrefix) && normalized.length > it.keyPrefix.length
            }
        }
    }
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
 * Canonical value types supported by [FlagValue].
 */
@Serializable
enum class FlagValueType(
    val wireName: String,
) {
    BOOLEAN("boolean"),
    STRING("string"),
    LONG("long"),
    JSON("json"),
}

/**
 * Typed feature flag value serialized with an explicit `"type"` / `"value"` envelope so it remains
 * immune to `CoreJson`'s global `classDiscriminator = "event_type"`.
 */
@Serializable(with = FlagValueSerializer::class)
sealed interface FlagValue {
    /** Canonical [FlagValueType] of this value. */
    val valueType: FlagValueType

    /** Boolean toggle value (`"type": "boolean"`). */
    data class BooleanValue(
        val value: Boolean,
    ) : FlagValue {
        override val valueType: FlagValueType = FlagValueType.BOOLEAN
    }

    /** UTF-8 text value (`"type": "string"`). */
    data class StringValue(
        val value: String,
    ) : FlagValue {
        override val valueType: FlagValueType = FlagValueType.STRING
    }

    /** 64-bit integer value (`"type": "long"`), covering both `Int` and `Long` thresholds. */
    data class LongValue(
        val value: Long,
    ) : FlagValue {
        override val valueType: FlagValueType = FlagValueType.LONG
    }

    /** Arbitrary structured JSON payload (`"type": "json"`), serialized natively without double-escaping. */
    data class JsonValue(
        val value: JsonElement,
    ) : FlagValue {
        override val valueType: FlagValueType = FlagValueType.JSON
    }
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
 * Safe Zero-Knowledge error descriptor for an individual flag entry inside a [FlagSnapshot].
 *
 * Allows partial snapshot resolution so a single broken or type-mismatched flag never fails
 * the entire snapshot with a global error.
 *
 * @property code Stable machine-readable `SCREAMING_SNAKE_CASE` code (e.g., `FLAG_TYPE_MISMATCH`,
 * `FLAG_OFFLINE`, `FLAG_TIMEOUT`, `FLAG_PROVIDER_UNAVAILABLE`, `FLAG_INELIGIBLE`).
 * @property reason Safe human-readable explanation (never secrets, tokens, or stack traces).
 * @property details Safe metadata such as `expected_type`, `actual_type`, or `source`.
 */
@Serializable
data class FlagEntryError(
    @SerialName("code")
    val code: String,
    @SerialName("reason")
    val reason: String,
    @SerialName("details")
    val details: Map<String, String> = emptyMap(),
) {
    init {
        require(code.isNotBlank()) { "code must not be blank" }
        require(reason.isNotBlank()) { "reason must not be blank" }
    }
}

/**
 * Per-flag outcome inside a [FlagSnapshot], serialized with an explicit `"status"` discriminator
 * (`"ok"` or `"error"`) so it stays immune to `CoreJson`'s global `classDiscriminator = "event_type"`.
 */
@Serializable(with = FlagEntrySerializer::class)
sealed interface FlagEntry {
    /** Flag evaluated successfully (`{"status": "ok", "data": ...}`). */
    data class Resolved(
        val data: FlagValue,
    ) : FlagEntry

    /** Flag evaluation failed individually (`{"status": "error", "error": ...}`). */
    data class Failed(
        val error: FlagEntryError,
    ) : FlagEntry
}

/**
 * Dedicated JSON serializer for [FlagEntry] emitting `{"status": "ok", "data": ...}` or
 * `{"status": "error", "error": ...}` without relying on `CoreJson`'s `event_type` discriminator.
 */
object FlagEntrySerializer : KSerializer<FlagEntry> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("com.miscompras.core.models.FlagEntry") {
            element<String>("status")
            element<JsonElement>("data", isOptional = true)
            element<JsonElement>("error", isOptional = true)
        }

    override fun serialize(
        encoder: Encoder,
        value: FlagEntry,
    ) {
        val jsonEncoder =
            encoder as? JsonEncoder
                ?: throw SerializationException("FlagEntrySerializer supports JSON encoding only")
        val payload =
            when (value) {
                is FlagEntry.Resolved ->
                    JsonObject(
                        mapOf(
                            "status" to JsonPrimitive("ok"),
                            "data" to jsonEncoder.json.encodeToJsonElement(FlagValueSerializer, value.data),
                        ),
                    )

                is FlagEntry.Failed ->
                    JsonObject(
                        mapOf(
                            "status" to JsonPrimitive("error"),
                            "error" to jsonEncoder.json.encodeToJsonElement(FlagEntryError.serializer(), value.error),
                        ),
                    )
            }
        jsonEncoder.encodeJsonElement(payload)
    }

    override fun deserialize(decoder: Decoder): FlagEntry {
        val jsonDecoder =
            decoder as? JsonDecoder
                ?: throw SerializationException("FlagEntrySerializer supports JSON decoding only")
        val root =
            runCatching { jsonDecoder.decodeJsonElement().jsonObject }.getOrElse {
                throw SerializationException("FlagEntry must be a JSON object", it)
            }
        val statusPrimitive =
            root["status"] as? JsonPrimitive
                ?: throw SerializationException("Missing or invalid 'status' field in FlagEntry")
        if (!statusPrimitive.isString) {
            throw SerializationException("'status' field in FlagEntry must be a JSON string")
        }

        return when (val status = statusPrimitive.content) {
            "ok" -> {
                val rawData =
                    root["data"]
                        ?: throw SerializationException("Missing 'data' field in FlagEntry with status 'ok'")
                FlagEntry.Resolved(jsonDecoder.json.decodeFromJsonElement(FlagValueSerializer, rawData))
            }

            "error" -> {
                val rawError =
                    root["error"]
                        ?: throw SerializationException("Missing 'error' field in FlagEntry with status 'error'")
                FlagEntry.Failed(jsonDecoder.json.decodeFromJsonElement(FlagEntryError.serializer(), rawError))
            }

            else -> throw SerializationException("Unsupported FlagEntry status: '$status'")
        }
    }
}

/**
 * Immutable wire snapshot of evaluated feature flags for a specific [environment] and [platform].
 *
 * Each entry in [flags] is either [FlagEntry.Resolved] or [FlagEntry.Failed], allowing partial
 * resolution without failing the entire snapshot when an individual flag encounters an error.
 *
 * @property environment Deployment environment this snapshot applies to.
 * @property platform Runtime platform this snapshot applies to.
 * @property revision Rotating revision token or ETag used by clients to detect snapshot changes.
 * @property flags Map of flag keys to per-flag [FlagEntry] outcomes (`ok` / `error`).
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
    @SerialName("flags")
    val flags: Map<String, FlagEntry> = emptyMap(),
    @SerialName("source")
    val source: String,
) {
    init {
        require(revision.isNotBlank()) { "revision must not be blank" }
        require(source.isNotBlank()) { "source must not be blank" }
    }

    /** Convenience view containing only successfully resolved [FlagValue] entries. */
    fun resolvedValues(): Map<String, FlagValue> =
        buildMap {
            for ((key, entry) in flags) {
                if (entry is FlagEntry.Resolved) {
                    put(key, entry.data)
                }
            }
        }
}
