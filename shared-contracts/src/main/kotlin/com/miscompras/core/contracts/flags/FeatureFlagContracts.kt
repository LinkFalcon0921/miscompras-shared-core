package com.miscompras.core.contracts.flags

import com.miscompras.core.contracts.domain.PolicyDecision
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue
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
 * Centralized synchronous feature flag evaluator supporting point evaluation and snapshot reads.
 */
interface FeatureFlagEvaluator {
    fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue?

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

    fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot
}

/**
 * Domain- and environment-scoped facade over [FeatureFlagEvaluator] that binds a fixed
 * namespace [scope] and [context], preventing `DEV`/`STAGING`/`PROD` or cross-domain flag mixing.
 */
interface ScopedFlagManager {
    val scope: String
    val context: FlagEvaluationContext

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
