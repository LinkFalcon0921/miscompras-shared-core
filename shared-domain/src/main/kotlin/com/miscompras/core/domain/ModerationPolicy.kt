package com.miscompras.core.domain

data class ModerationResult(
    val isAllowed: Boolean,
    val matchedTerms: List<String>,
)

interface ModerationPolicy {
    fun evaluate(
        text: String,
        blockedTerms: Collection<String>,
    ): ModerationResult
}

class DefaultModerationPolicy(
    private val textSanitizer: TextSanitizer = DefaultTextSanitizer(),
) : ModerationPolicy {
    override fun evaluate(
        text: String,
        blockedTerms: Collection<String>,
    ): ModerationResult {
        if (text.isBlank() || blockedTerms.isEmpty()) {
            return ModerationResult(isAllowed = true, matchedTerms = emptyList())
        }
        val normalizedText = textSanitizer.normalizeTitle(text)
        val matched =
            blockedTerms
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { term ->
                    val normalizedTerm = textSanitizer.normalizeTitle(term)
                    normalizedTerm.isNotEmpty() && normalizedText.contains(normalizedTerm)
                }.distinct()

        return ModerationResult(
            isAllowed = matched.isEmpty(),
            matchedTerms = matched,
        )
    }
}
