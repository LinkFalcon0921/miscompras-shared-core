package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FlagProviderLink
import com.miscompras.core.models.FlagEntry
import com.miscompras.core.models.FlagEvaluationContext
import com.miscompras.core.models.FlagSnapshot
import com.miscompras.core.models.FlagValue

/**
 * Pure in-memory [FlagProviderLink] backed by a pre-fetched [FlagSnapshot].
 *
 * Serves values only when the requested [FlagEvaluationContext.environment] and
 * [FlagEvaluationContext.platform] match the snapshot, returning `null` otherwise so the chain
 * can continue to the next provider.
 */
class SnapshotFlagProviderLink(
    private val snapshot: FlagSnapshot,
) : FlagProviderLink {
    override val sourceName: String = snapshot.source

    override fun evaluate(
        key: String,
        context: FlagEvaluationContext,
    ): FlagValue? {
        if (!matches(context)) {
            return null
        }
        return (snapshot.flags[key] as? FlagEntry.Resolved)?.data
    }

    override fun evaluateSnapshot(context: FlagEvaluationContext): FlagSnapshot? {
        if (!matches(context)) {
            return null
        }
        return snapshot
    }

    private fun matches(context: FlagEvaluationContext): Boolean =
        context.environment == snapshot.environment && context.platform == snapshot.platform
}
