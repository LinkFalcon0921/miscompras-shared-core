package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FeatureFlagEvaluator
import com.miscompras.core.contracts.flags.ScopedFlagManager
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import kotlinx.serialization.json.JsonElement

/**
 * Default [ScopedFlagManager] that binds a fixed namespace [scope] and [FlagEvaluationContext],
 * prefixing all evaluated keys and filtering snapshots to that namespace so environments and
 * domains stay isolated.
 */
class DefaultScopedFlagManager(
    override val scope: String,
    override val context: FlagEvaluationContext,
    private val evaluator: FeatureFlagEvaluator,
    private val separator: String = DEFAULT_SEPARATOR,
) : ScopedFlagManager {
    init {
        require(scope.isNotBlank()) { "scope must not be blank" }
        require(separator.isNotBlank()) { "separator must not be blank" }
    }

    override fun isEnabled(
        key: String,
        defaultValue: Boolean,
    ): Boolean = evaluator.evaluateBoolean(scopedKey(key), context, defaultValue)

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = evaluator.evaluateString(scopedKey(key), context, defaultValue)

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = evaluator.evaluateLong(scopedKey(key), context, defaultValue)

    override fun getJson(
        key: String,
        defaultValue: JsonElement,
    ): JsonElement = evaluator.evaluateJson(scopedKey(key), context, defaultValue)

    override fun snapshot(): FlagSnapshot {
        val fullSnapshot = evaluator.evaluateSnapshot(context)
        val prefix = "$scope$separator"
        val scopedValues =
            fullSnapshot.values
                .asSequence()
                .filter { (key, _) -> key.startsWith(prefix) && key.length > prefix.length }
                .associate { (key, value) -> key.removePrefix(prefix) to value }
        return fullSnapshot.copy(values = scopedValues)
    }

    override fun childScope(subScope: String): ScopedFlagManager {
        require(subScope.isNotBlank()) { "subScope must not be blank" }
        return DefaultScopedFlagManager(
            scope = "$scope$separator$subScope",
            context = context,
            evaluator = evaluator,
            separator = separator,
        )
    }

    private fun scopedKey(key: String): String {
        require(key.isNotBlank()) { "key must not be blank" }
        return "$scope$separator$key"
    }

    companion object {
        const val DEFAULT_SEPARATOR: String = "."
    }
}
