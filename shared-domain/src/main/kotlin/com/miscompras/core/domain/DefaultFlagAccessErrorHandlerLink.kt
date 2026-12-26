package com.miscompras.core.domain

import com.miscompras.core.contracts.ErrorHandlerChainLink
import com.miscompras.core.contracts.StandardErrorResponse
import com.miscompras.core.contracts.flags.FlagAccessException

/**
 * [ErrorHandlerChainLink] implementation that projects [FlagAccessException] instances into
 * Zero-Knowledge [StandardErrorResponse] payloads while delegating unrelated exceptions down
 * the chain.
 */
class DefaultFlagAccessErrorHandlerLink<C>(
    private val requestIdExtractor: (C) -> String? = { null },
) : ErrorHandlerChainLink<C, StandardErrorResponse>() {
    override fun tryHandle(
        cause: Throwable,
        context: C,
    ): StandardErrorResponse? {
        val flagException = cause as? FlagAccessException ?: return null
        return flagException.toStandardErrorResponse(requestId = requestIdExtractor(context))
    }
}
