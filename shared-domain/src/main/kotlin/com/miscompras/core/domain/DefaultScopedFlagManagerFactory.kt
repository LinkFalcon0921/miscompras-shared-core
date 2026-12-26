package com.miscompras.core.domain

import com.miscompras.core.contracts.flags.FeatureFlagEvaluator
import com.miscompras.core.contracts.flags.ScopedFlagManager
import com.miscompras.core.contracts.flags.ScopedFlagManagerFactory
import com.miscompras.core.models.FlagEvaluationContext

/**
 * Default [ScopedFlagManagerFactory] backed by a shared [FeatureFlagEvaluator], allowing
 * consumers (Backend and Mobile) to instantiate scoped managers through `:shared-contracts`
 * without importing `:shared-domain` outside their DI composition root.
 */
class DefaultScopedFlagManagerFactory(
    private val evaluator: FeatureFlagEvaluator,
) : ScopedFlagManagerFactory {
    override fun create(
        scope: String,
        context: FlagEvaluationContext,
        separator: String?,
        allowedKeys: Set<String>,
    ): ScopedFlagManager =
        DefaultScopedFlagManager(
            scope = scope,
            context = context,
            evaluator = evaluator,
            separator = separator,
            allowedKeys = allowedKeys,
        )
}
