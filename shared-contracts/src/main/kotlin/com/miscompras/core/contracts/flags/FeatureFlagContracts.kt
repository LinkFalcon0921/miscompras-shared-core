package com.miscompras.core.contracts.flags

import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
import com.miscompras.core.models.FlagValueType
import kotlinx.serialization.json.JsonElement

/**
 * Pure domain validator ensuring a [FlagEvaluationContext] upholds Zero-Knowledge invariants
 * (no secrets, tokens, credentials, or encrypted envelopes inside `attributes`).
 */
interface FlagContextValidator {
    fun validate(context: FlagEvaluationContext): PolicyDecision
}

/**
 * Synchronous Chain of Responsibility link for resolving feature flags or snapshots from ordered
 * providers without coupling core to any external SDK.
 *
 * Use [link] to compose an immutable, cycle-safe provider chain.
 */
interface FlagProviderLink {
    /** Logical identifier of this provider (e.g., `"bootstrap"`, `"cache"`, `"mock"`). */
    val sourceName: String

    /**
     * Evaluates a single flag [key] for [context], returning `null` if this provider does not
     * define the key and control should pass to the next link.
     *
     * @throws FlagAccessException if the provider fails or rejects access.
     */
    fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue?

    /**
     * Retrieves a full [FlagSnapshot] for [context], returning `null` if this provider has no
     * snapshot for the requested environment/platform.
     *
     * @throws FlagAccessException if the provider fails or rejects access.
     */
    fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot?

    companion object {
        /**
         * Composes [first] followed by [chain] into an **immutable** [FlagProviderLink] chain.
         *
         * - Rejects duplicate link instances (by identity) to prevent cycles.
         * - Short-circuits immediately when a link throws [FlagAccessException] with
         *   `error.isFallbackEligible == false` (`Unauthorized`, `Ineligible`).
         * - Falls through to the next link when a link returns `null` or throws a fallback-eligible
         *   [FlagAccessException] (`Offline`, `Timeout`, `ProviderUnavailable`).
         */
        fun link(
            first: FlagProviderLink,
            vararg chain: FlagProviderLink,
        ): FlagProviderLink {
            val ordered = mutableListOf(first)
            for (nextInChain in chain) {
                require(ordered.none { it === nextInChain }) {
                    "Duplicate FlagProviderLink instance detected while linking chain"
                }
                ordered.add(nextInChain)
            }
            return if (ordered.size == 1) first else ImmutableFlagProviderChain(ordered.toList())
        }
    }
}

private class ImmutableFlagProviderChain(
    private val links: List<FlagProviderLink>,
) : FlagProviderLink {
    override val sourceName: String = links.joinToString(separator = "->") { it.sourceName }

    override fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue? {
        var lastFallbackError: FlagAccessException? = null
        for (provider in links) {
            try {
                val resolved = provider.evaluate(key, context)
                if (resolved != null) {
                    return resolved
                }
            } catch (ex: FlagAccessException) {
                if (!ex.error.isFallbackEligible) {
                    throw ex
                }
                lastFallbackError = ex
            }
        }
        if (lastFallbackError != null) {
            throw lastFallbackError
        }
        return null
    }

    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? {
        var lastFallbackError: FlagAccessException? = null
        for (provider in links) {
            try {
                val resolved = provider.evaluateSnapshot(context)
                if (resolved != null) {
                    return resolved
                }
            } catch (ex: FlagAccessException) {
                if (!ex.error.isFallbackEligible) {
                    throw ex
                }
                lastFallbackError = ex
            }
        }
        if (lastFallbackError != null) {
            throw lastFallbackError
        }
        throw FlagAccessException(FlagAccessError.ProviderUnavailable())
    }
}

/**
 * Centralized synchronous feature flag evaluator supporting point evaluation, per-flag
 * [FlagEntry] inspection, and snapshot reads.
 */
interface FeatureFlagEvaluator {
    fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue?

    /**
     * Evaluates [key] for [context], returning [FlagEntry.Resolved] when present and matching
     * [expectedType] (or when [expectedType] is `null`), [FlagEntry.Failed] with
     * [FlagErrorCodes.FLAG_TYPE_MISMATCH] when the stored value has a different type, or `null`
     * when the key is absent.
     */
    fun evaluateEntry(
        key: String,
        context: FlagEvaluationContext,
        expectedType: FlagValueType? = null,
    ): FlagEntry?

    fun evaluateBoolean(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Boolean,
    ): Boolean

    fun evaluateString(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: String,
    ): String

    fun evaluateLong(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: Long,
    ): Long

    fun evaluateJson(
        key: String,
        context: FlagEvaluationContext,
        defaultValue: JsonElement,
    ): JsonElement

    fun evaluateSnapshot(
        context: FlagEvaluationContext,
        expectedTypes: Map<String, FlagValueType> = emptyMap(),
    ): FlagSnapshot
}

/**
 * Domain- and environment-scoped facade over [FeatureFlagEvaluator] that binds a fixed
 * [scope] and [context], supporting exact flat keys as well as optional namespace prefixing.
 */
interface ScopedFlagManager {
    val scope: String
    val context: FlagEvaluationContext

    fun evaluateEntry(
        key: String,
        expectedType: FlagValueType? = null,
    ): FlagEntry?

    fun isEnabled(
        key: String,
        defaultValue: Boolean = false,
    ): Boolean

    fun getString(
        key: String,
        defaultValue: String = "",
    ): String

    fun getLong(
        key: String,
        defaultValue: Long = 0L,
    ): Long

    fun getJson(
        key: String,
        defaultValue: JsonElement,
    ): JsonElement

    fun snapshot(): FlagSnapshot

    fun childScope(subScope: String): ScopedFlagManager
}

/**
 * Factory port for creating [ScopedFlagManager] instances without coupling consumers to concrete
 * `:shared-domain` implementations outside their composition root.
 */
interface ScopedFlagManagerFactory {
    fun create(
        scope: String,
        context: FlagEvaluationContext,
        separator: String? = null,
        allowedKeys: Set<String> = emptySet(),
    ): ScopedFlagManager
}

/**
 * Pure port translating runtime environment names/aliases (e.g., `"development"`, `"qa"`,
 * `"production"`) into canonical [com.miscompras.core.models.FlagEnvironment] values and back to
 * configurable provider environment keys.
 */
interface FlagEnvironmentKeyMapper {
    fun toFlagEnvironment(rawEnvironment: String?): com.miscompras.core.models.FlagEnvironment

    fun toEnvironmentKey(environment: com.miscompras.core.models.FlagEnvironment): String
}

/**
 * Pure parser converting raw string flag values (from properties, environment variables, or remote
 * key-value payloads) into typed [FlagEntry] instances, recording invalid formats as
 * [FlagEntry.Failed] with [FlagErrorCodes.FLAG_TYPE_MISMATCH] instead of failing the snapshot.
 */
interface FlagValueParser {
    fun parse(
        rawValue: String,
        expectedType: FlagValueType,
        source: String = DEFAULT_SOURCE,
    ): FlagEntry

    /**
     * Infers the expected [FlagValueType] from [com.miscompras.core.models.FlagActionPrefix.matchByKey]
     * and parses [rawValue], returning `null` if [key] does not match any action prefix.
     */
    fun parseByKey(
        key: String,
        rawValue: String,
        source: String = DEFAULT_SOURCE,
    ): FlagEntry?

    companion object {
        const val DEFAULT_SOURCE: String = "config"
    }
}
