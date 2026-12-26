package com.miscompras.core.contracts

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private class SpecificValidationException(
    val field: String,
) : IllegalArgumentException("Invalid $field")

private class RecordingChainLink(
    private val name: String,
    private val trace: MutableList<String>,
    private val resolver: (Throwable, String) -> StandardErrorResponse?,
) : ErrorHandlerChainLink<String, StandardErrorResponse>() {
    override fun tryHandle(
        cause: Throwable,
        context: String,
    ): StandardErrorResponse? {
        trace.add(name)
        return resolver(cause, context)
    }
}

class ErrorHandlerChainLinkTest :
    StringSpec({
        "link executes specific -> general -> terminal in order and short-circuits on first match" {
            val trace = mutableListOf<String>()

            val specificHandler =
                RecordingChainLink("specific", trace) { cause, requestId ->
                    (cause as? SpecificValidationException)?.let {
                        StandardErrorResponse(
                            code = StandardErrorCodes.VALIDATION_ERROR,
                            category = ErrorCategory.VALIDATION,
                            message = "Validation failed",
                            requestId = requestId,
                            details = mapOf("field" to it.field),
                        )
                    }
                }

            val generalHandler =
                RecordingChainLink("general", trace) { cause, requestId ->
                    (cause as? IllegalArgumentException)?.let {
                        StandardErrorResponse(
                            code = StandardErrorCodes.VALIDATION_ERROR,
                            category = ErrorCategory.VALIDATION,
                            message = "Invalid argument",
                            requestId = requestId,
                        )
                    }
                }

            val terminalHandler =
                RecordingChainLink("terminal", trace) { _, requestId ->
                    StandardErrorResponse(
                        code = StandardErrorCodes.INTERNAL_ERROR,
                        category = ErrorCategory.INTERNAL,
                        message = "Unexpected error",
                        requestId = requestId,
                    )
                }

            val chain = ErrorHandlerChainLink.link(specificHandler, generalHandler, terminalHandler)

            // 1. Specific match short-circuits immediately
            val specificResult = chain.handle(SpecificValidationException("room_id"), "req-1")
            specificResult shouldBe
                StandardErrorResponse(
                    code = StandardErrorCodes.VALIDATION_ERROR,
                    category = ErrorCategory.VALIDATION,
                    message = "Validation failed",
                    requestId = "req-1",
                    details = mapOf("field" to "room_id"),
                )
            trace shouldBe listOf("specific")

            // 2. General match runs after specific returns null, short-circuits before terminal
            trace.clear()
            val generalResult = chain.handle(IllegalArgumentException("bad input"), "req-2")
            generalResult shouldBe
                StandardErrorResponse(
                    code = StandardErrorCodes.VALIDATION_ERROR,
                    category = ErrorCategory.VALIDATION,
                    message = "Invalid argument",
                    requestId = "req-2",
                )
            trace shouldBe listOf("specific", "general")

            // 3. Unknown exception falls through to terminal handler
            trace.clear()
            val terminalResult = chain.handle(IllegalStateException("boom"), "req-3")
            terminalResult shouldBe
                StandardErrorResponse(
                    code = StandardErrorCodes.INTERNAL_ERROR,
                    category = ErrorCategory.INTERNAL,
                    message = "Unexpected error",
                    requestId = "req-3",
                )
            trace shouldBe listOf("specific", "general", "terminal")
        }

        "chain without terminal handler returns null when no link matches" {
            val trace = mutableListOf<String>()
            val first = RecordingChainLink("first", trace) { _, _ -> null }
            val second = RecordingChainLink("second", trace) { _, _ -> null }

            val chain = ErrorHandlerChainLink.link(first, second)

            chain.handle(RuntimeException("unhandled"), "req-null") shouldBe null
            trace shouldBe listOf("first", "second")
        }

        "single-link chain works when called without vararg successors" {
            val trace = mutableListOf<String>()
            val only =
                RecordingChainLink("only", trace) { _, requestId ->
                    StandardErrorResponse(
                        code = StandardErrorCodes.NOT_FOUND,
                        category = ErrorCategory.NOT_FOUND,
                        message = "Missing",
                        requestId = requestId,
                    )
                }

            val chain = ErrorHandlerChainLink.link(only)
            chain.handle(NoSuchElementException(), "req-single")?.code shouldBe StandardErrorCodes.NOT_FOUND
            trace shouldBe listOf("only")
        }

        "link rejects duplicate handler instances to prevent cycles" {
            val trace = mutableListOf<String>()
            val first = RecordingChainLink("first", trace) { _, _ -> null }
            val second = RecordingChainLink("second", trace) { _, _ -> null }

            shouldThrow<IllegalArgumentException> {
                ErrorHandlerChainLink.link(first, second, first)
            }
        }
    })
