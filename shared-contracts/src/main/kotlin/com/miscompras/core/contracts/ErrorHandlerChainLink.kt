package com.miscompras.core.contracts

/**
 * Pure, dependency-free Chain of Responsibility base class for exception-to-result mapping,
 * reusable across Backend (e.g., Ktor `StatusPages`) and Mobile (e.g., UI error mappers).
 *
 * Links are wired once in specificity order (specific -> general -> terminal fallback) via
 * [link] and evaluated lazily until the first link returns a non-null result.
 *
 * @param C Context passed along the chain (e.g., request metadata, correlation ID, or locale).
 * @param R Mapped result type returned by the first matching link (e.g., [StandardErrorResponse]).
 */
abstract class ErrorHandlerChainLink<C, R> {
    private var next: ErrorHandlerChainLink<C, R>? = null

    /**
     * Attempts to handle [cause] with this link, delegating to the next link in the chain
     * if [tryHandle] returns `null`.
     */
    fun handle(
        cause: Throwable,
        context: C,
    ): R? = tryHandle(cause, context) ?: next?.handle(cause, context)

    /**
     * Attempts to map [cause] into a result [R] using [context], or returns `null` to pass
     * control to the next link in the chain.
     */
    protected abstract fun tryHandle(
        cause: Throwable,
        context: C,
    ): R?

    companion object {
        /**
         * Links [first] followed by each handler in [chain] sequentially and returns [first]
         * as the head of the chain.
         *
         * @throws IllegalArgumentException if the same handler instance appears more than once,
         * preventing cycles during traversal.
         */
        fun <C, R> link(
            first: ErrorHandlerChainLink<C, R>,
            vararg chain: ErrorHandlerChainLink<C, R>,
        ): ErrorHandlerChainLink<C, R> {
            val seen = mutableListOf<ErrorHandlerChainLink<C, R>>(first)
            var head = first
            for (nextInChain in chain) {
                require(seen.none { it === nextInChain }) {
                    "Duplicate ErrorHandlerChainLink instance detected while linking chain"
                }
                seen.add(nextInChain)
                head.next = nextInChain
                head = nextInChain
            }
            head.next = null
            return first
        }
    }
}
