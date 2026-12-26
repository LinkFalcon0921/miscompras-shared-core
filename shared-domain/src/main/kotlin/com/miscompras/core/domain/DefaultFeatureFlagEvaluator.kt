package com.miscompras.core.domain

import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.contracts.flags.FeatureFlagEvaluator
import com.miscompras.core.contracts.flags.FlagAccessError
import com.miscompras.core.contracts.flags.FlagAccessException
import com.miscompras.core.contracts.flags.FlagContextValidator
import com.miscompras.core.contracts.flags.FlagProviderLink
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import kotlinx.serialization.json.JsonElement

/**
 * Default synchronous [FeatureFlagEvaluator] backed by a [FlagProviderLink] chain and a
 * Zero-Knowledge [FlagContextValidator].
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

    override fun evaluateBoolean(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Boolean,
    ): Boolean =
        when (val value = evaluate(key, context)) {
            null -> defaultValue
            is FlagValue.BooleanValue -> value.value
            else -> throw typeMismatch(key)
        }

    override fun evaluateString(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: String,
    ): String =
        when (val value = evaluate(key, context)) {
            null -> defaultValue
            is FlagValue.StringValue -> value.value
            else -> throw typeMismatch(key)
        }

    override fun evaluateLong(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Long,
    ): Long =
        when (val value = evaluate(key, context)) {
            null -> defaultValue
            is FlagValue.LongValue -> value.value
            else -> throw typeMismatch(key)
        }

    override fun evaluateJson(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: JsonElement,
    ): JsonElement =
        when (val value = evaluate(key, context)) {
            null -> defaultValue
            is FlagValue.JsonValue -> value.value
            else -> throw typeMismatch(key)
        }

    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot {
        validateContextOrThrow(context, flagKey = null)
        return providerChain.evaluateSnapshot(context)
            ?: throw FlagAccessException(FlagAccessError.ProviderUnavailable())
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

    private fun typeMismatch(key: String): FlagAccessException =
        FlagAccessException(
            FlagAccessError.Ineligible(
                flagKey = key,
                safeMessage = "Feature flag value type does not match the requested type.",
            ),
        )
}
