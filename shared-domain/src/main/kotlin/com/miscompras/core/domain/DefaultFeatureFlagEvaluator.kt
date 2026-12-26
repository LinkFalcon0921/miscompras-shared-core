package com.miscompras.core.domain

import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.flags.FeatureFlagEvaluator
import com.miscompras.core.contracts.flags.FlagAccessError
import com.miscompras.core.contracts.flags.FlagAccessException
import com.miscompras.core.contracts.flags.FlagContextValidator
import com.miscompras.core.contracts.flags.FlagErrorCodes
import com.miscompras.core.contracts.flags.FlagProviderLink
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEntryError
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import com.miscompras.core.models.FlagValueType
import kotlinx.serialization.json.JsonElement

/**
 * Default synchronous [FeatureFlagEvaluator] backed by a [FlagProviderLink] chain and a
 * Zero-Knowledge [FlagContextValidator].
 *
 * Type mismatches are reported per-flag via [FlagEntry.Failed] (`FLAG_TYPE_MISMATCH`) or fall
 * back to caller-supplied defaults on typed getters; [FlagAccessError.Ineligible] is reserved
 * strictly for access/eligibility and Zero-Knowledge context violations.
 */
class DefaultFeatureFlagEvaluator(
    private val providerChain: FlagProviderLink,
    private val contextValidator: FlagContextValidator = DefaultFlagContextValidator(),
) : FeatureFlagEvaluator {
    override fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue? {
        if (key.isBlank()) {
            throw FlagAccessException(
                FlagAccessError.Ineligible(
                    safeMessage = "Feature flag key must not be blank.",
                ),
            )
        }
        validateContextOrThrow(context, flagKey = key)
        return providerChain.evaluate(key, context)
    }

    override fun evaluateEntry(
        key: String,
        context: FlagEvaluationContext,
        expectedType: FlagValueType?,
    ): FlagEntry? {
        val value = evaluate(key, context) ?: return null
        if (expectedType == null || value.valueType == expectedType) {
            return FlagEntry.Resolved(value)
        }
        return typeMismatchEntry(
            expectedType = expectedType,
            actualType = value.valueType,
            source = providerChain.sourceName,
        )
    }

    override fun evaluateBoolean(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Boolean,
    ): Boolean =
        when (val entry = evaluateEntry(key, context, FlagValueType.BOOLEAN)) {
            is FlagEntry.Resolved -> (entry.data as FlagValue.BooleanValue).value
            else -> defaultValue
        }

    override fun evaluateString(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: String,
    ): String =
        when (val entry = evaluateEntry(key, context, FlagValueType.STRING)) {
            is FlagEntry.Resolved -> (entry.data as FlagValue.StringValue).value
            else -> defaultValue
        }

    override fun evaluateLong(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Long,
    ): Long =
        when (val entry = evaluateEntry(key, context, FlagValueType.LONG)) {
            is FlagEntry.Resolved -> (entry.data as FlagValue.LongValue).value
            else -> defaultValue
        }

    override fun evaluateJson(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: JsonElement,
    ): JsonElement =
        when (val entry = evaluateEntry(key, context, FlagValueType.JSON)) {
            is FlagEntry.Resolved -> (entry.data as FlagValue.JsonValue).value
            else -> defaultValue
        }

    override fun evaluateSnapshot(
        context: FlagEvaluationContext,
        expectedTypes: Map<String, FlagValueType>,
    ): FlagSnapshot {
        validateContextOrThrow(context, flagKey = null)
        val snapshot =
            providerChain.evaluateSnapshot(context)
                ?: throw FlagAccessException(FlagAccessError.ProviderUnavailable())
        if (expectedTypes.isEmpty()) {
            return snapshot
        }
        val validatedFlags =
            snapshot.flags.mapValues { (key, entry) ->
                val expectedType = expectedTypes[key]
                if (expectedType != null && entry is FlagEntry.Resolved && entry.data.valueType != expectedType) {
                    typeMismatchEntry(
                        expectedType = expectedType,
                        actualType = entry.data.valueType,
                        source = snapshot.source,
                    )
                } else {
                    entry
                }
            }
        return snapshot.copy(flags = validatedFlags)
    }

    private fun validateContextOrThrow(
        context: FlagEvaluationContext,
        flagKey: String?,
    ) {
        when (val decision = contextValidator.validate(context)) {
            PolicyDecision.Allowed -> Unit
            is PolicyDecision.Denied ->
                throw FlagAccessException(
                    FlagAccessError.Ineligible(
                        flagKey = flagKey,
                        safeMessage = decision.reason,
                    ),
                )
        }
    }

    private fun typeMismatchEntry(
        expectedType: FlagValueType,
        actualType: FlagValueType,
        source: String,
    ): FlagEntry.Failed =
        FlagEntry.Failed(
            FlagEntryError(
                code = FlagErrorCodes.FLAG_TYPE_MISMATCH,
                reason = "Feature flag value type does not match expected type.",
                details =
                    mapOf(
                        "expected_type" to expectedType.wireName,
                        "actual_type" to actualType.wireName,
                        "source" to source,
                    ),
            ),
        )
}
