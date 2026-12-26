package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FlagErrorCodes
import com.miscompras.core.contracts.flags.FlagValueParser
import com.miscompras.core.models.CoreJson
import com.miscompras.core.models.FlagActionPrefix
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEntryError
import com.miscompras.core.models.FlagValue
import com.miscompras.core.models.FlagValueType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * Pure [FlagValueParser] converting raw string configuration values into typed [FlagEntry]
 * instances without external SDKs or platform I/O.
 *
 * Invalid values are returned per-flag as [FlagEntry.Failed] (`FLAG_TYPE_MISMATCH`) so one
 * malformed entry never aborts an entire snapshot.
 */
class DefaultFlagValueParser : FlagValueParser {
    override fun parse(
        rawValue: String,
        expectedType: FlagValueType,
        source: String,
    ): FlagEntry =
        when (expectedType) {
            FlagValueType.BOOLEAN -> parseBoolean(rawValue, source)
            FlagValueType.LONG -> parseLong(rawValue, source)
            FlagValueType.STRING -> FlagEntry.Resolved(FlagValue.StringValue(rawValue))
            FlagValueType.JSON -> parseJson(rawValue, source)
        }

    override fun parseByKey(
        key: String,
        rawValue: String,
        source: String,
    ): FlagEntry? {
        val prefix = FlagActionPrefix.matchByKey(key) ?: return null
        return parse(rawValue = rawValue, expectedType = prefix.expectedType, source = source)
    }

    private fun parseBoolean(
        rawValue: String,
        source: String,
    ): FlagEntry =
        when (rawValue.trim().lowercase()) {
            "true", "1", "yes", "on" -> FlagEntry.Resolved(FlagValue.BooleanValue(true))
            "false", "0", "no", "off" -> FlagEntry.Resolved(FlagValue.BooleanValue(false))
            else -> mismatch(FlagValueType.BOOLEAN, FlagValueType.STRING, source)
        }

    private fun parseLong(
        rawValue: String,
        source: String,
    ): FlagEntry {
        val parsed = rawValue.trim().toLongOrNull()
        return if (parsed != null) {
            FlagEntry.Resolved(FlagValue.LongValue(parsed))
        } else {
            mismatch(FlagValueType.LONG, FlagValueType.STRING, source)
        }
    }

    private fun parseJson(
        rawValue: String,
        source: String,
    ): FlagEntry {
        val trimmed = rawValue.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return runCatching {
                FlagEntry.Resolved(FlagValue.JsonValue(CoreJson.parseToJsonElement(trimmed)))
            }.getOrElse {
                mismatch(FlagValueType.JSON, FlagValueType.STRING, source)
            }
        }
        val items =
            trimmed
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { JsonPrimitive(it) }
        return if (items.isNotEmpty()) {
            FlagEntry.Resolved(FlagValue.JsonValue(JsonArray(items)))
        } else {
            mismatch(FlagValueType.JSON, FlagValueType.STRING, source)
        }
    }

    private fun mismatch(
        expectedType: FlagValueType,
        actualType: FlagValueType,
        source: String,
    ): FlagEntry.Failed =
        FlagEntry.Failed(
            FlagEntryError(
                code = FlagErrorCodes.FLAG_TYPE_MISMATCH,
                reason = "Configured flag value could not be parsed as expected type.",
                details =
                    buildMap {
                        put("expected_type", expectedType.wireName)
                        put("actual_type", actualType.wireName)
                        if (source.isNotBlank()) {
                            put("source", source)
                        }
                    },
            ),
        )
}
