package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FeatureFlagEvaluator
import com.miscompras.core.contracts.flags.ScopedFlagManager
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValueType
import kotlinx.serialization.json.JsonElement

/**
 * Default [ScopedFlagManager] that binds a fixed [scope] and [FlagEvaluationContext].
 *
 * By default ([separator] == `null`), keys are evaluated and filtered as exact flat keys
 * (e.g., `"sse_realtime_enabled"`). Domains that want hierarchical namespace prefixing can
 * opt in by supplying a non-blank [separator] (e.g., `"."`).
 */
class DefaultScopedFlagManager(
    override val scope: String,
    override val context: FlagEvaluationContext,
    private val evaluator: FeatureFlagEvaluator,
    private val separator: String? = null,
    private val allowedKeys: Set<String> = emptySet(),
) : ScopedFlagManager {
    init {
        require(scope.isNotBlank()) { "scope must not be blank" }
        require(separator == null || separator.isNotBlank()) { "separator must not be blank when provided" }
        require(allowedKeys.all { it.isNotBlank() }) { "allowedKeys must not contain blank entries" }
    }

    override fun evaluateEntry(
        key: String,
        expectedType: FlagValueType?,
    ): FlagEntry? {
        val resolvedKey = resolveKey(key) ?: return null
        return evaluator.evaluateEntry(resolvedKey, context, expectedType)
    }

    override fun isEnabled(
        key: String,
        defaultValue: Boolean,
    ): Boolean {
        val resolvedKey = resolveKey(key) ?: return defaultValue
        return evaluator.evaluateBoolean(resolvedKey, context, defaultValue)
    }

    override fun getString(
        key: String,
        defaultValue: String,
    ): String {
        val resolvedKey = resolveKey(key) ?: return defaultValue
        return evaluator.evaluateString(resolvedKey, context, defaultValue)
    }

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long {
        val resolvedKey = resolveKey(key) ?: return defaultValue
        return evaluator.evaluateLong(resolvedKey, context, defaultValue)
    }

    override fun getJson(
        key: String,
        defaultValue: JsonElement,
    ): JsonElement {
        val resolvedKey = resolveKey(key) ?: return defaultValue
        return evaluator.evaluateJson(resolvedKey, context, defaultValue)
    }

    override fun snapshot(): FlagSnapshot {
        val fullSnapshot = evaluator.evaluateSnapshot(context)
        val filteredFlags =
            if (separator != null) {
                val prefix = "$scope$separator"
                fullSnapshot.flags
                    .asSequence()
                    .filter { (key, _) -> key.startsWith(prefix) && key.length > prefix.length }
                    .map { (key, entry) -> key.removePrefix(prefix) to entry }
                    .filter { (unprefixedKey, _) -> allowedKeys.isEmpty() || unprefixedKey in allowedKeys }
                    .toMap()
            } else if (allowedKeys.isNotEmpty()) {
                fullSnapshot.flags.filterKeys { it in allowedKeys }
            } else {
                fullSnapshot.flags
            }
        return fullSnapshot.copy(flags = filteredFlags)
    }

    override fun childScope(subScope: String): ScopedFlagManager {
        require(subScope.isNotBlank()) { "subScope must not be blank" }
        val joiner = separator ?: DEFAULT_SEPARATOR
        return DefaultScopedFlagManager(
            scope = "$scope$joiner$subScope",
            context = context,
            evaluator = evaluator,
            separator = separator,
            allowedKeys = allowedKeys,
        )
    }

    private fun resolveKey(key: String): String? {
        require(key.isNotBlank()) { "key must not be blank" }
        if (allowedKeys.isNotEmpty() && key !in allowedKeys) {
            return null
        }
        return if (separator != null) "$scope$separator$key" else key
    }

    companion object {
        const val DEFAULT_SEPARATOR: String = "."
    }
}
