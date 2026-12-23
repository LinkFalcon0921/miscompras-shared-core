package com.miscompras.core.domain

data class ModerationResult(
    val isAllowed: Boolean,
    val matchedTerms: List<String>,
)

object ModerationPolicy {
    fun evaluate(
        text: String,
        blockedTerms: Collection<String>,
    ): ModerationResult {
        if (text.isBlank() || blockedTerms.isEmpty()) {
            return ModerationResult(isAllowed = true, matchedTerms = emptyList())
        }
        val normalizedText = TextSanitizer.normalizeTitle(text)
        val matched =
            blockedTerms
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { term ->
                    val normalizedTerm = TextSanitizer.normalizeTitle(term)
                    normalizedTerm.isNotEmpty() && normalizedText.contains(normalizedTerm)
                }.distinct()

        return ModerationResult(
            isAllowed = matched.isEmpty(),
            matchedTerms = matched,
        )
    }
}
