package com.miscompras.core.domain

import com.miscompras.core.contracts.ApiLimits

interface TextSanitizer {
    fun truncateNotes(
        notes: String,
        recommendedLimit: Int = ApiLimits.RECOMMENDED_NOTES_LENGTH,
        hardLimit: Int = ApiLimits.SEMANTIC_NOTES_MAX_LENGTH,
    ): String

    fun normalizeTitle(title: String): String
}

class DefaultTextSanitizer : TextSanitizer {
    private val semanticDelimiters = charArrayOf('.', ',', '\n', ' ')
    private val accentMap =
        mapOf(
            'á' to 'a',
            'à' to 'a',
            'ä' to 'a',
            'â' to 'a',
            'é' to 'e',
            'è' to 'e',
            'ë' to 'e',
            'ê' to 'e',
            'í' to 'i',
            'ì' to 'i',
            'ï' to 'i',
            'î' to 'i',
            'ó' to 'o',
            'ò' to 'o',
            'ö' to 'o',
            'ô' to 'o',
            'ú' to 'u',
            'ù' to 'u',
            'ü' to 'u',
            'û' to 'u',
            'ñ' to 'n',
        )

    override fun truncateNotes(
        notes: String,
        recommendedLimit: Int,
        hardLimit: Int,
    ): String {
        if (notes.length <= recommendedLimit) return notes
        val windowEnd = minOf(notes.length, hardLimit)
        val window = notes.substring(0, windowEnd)
        val lastDelimiter = window.lastIndexOfAny(semanticDelimiters)
        return if (lastDelimiter > 0) {
            window.substring(0, lastDelimiter).trimEnd()
        } else {
            window.trimEnd()
        }
    }

    override fun normalizeTitle(title: String): String {
        val sb = StringBuilder(title.length)
        var lastWasSpace = true
        for (raw in title.trim().lowercase()) {
            val ch = accentMap[raw] ?: raw
            when {
                ch.isLetterOrDigit() -> {
                    sb.append(ch)
                    lastWasSpace = false
                }
                ch.isWhitespace() && !lastWasSpace -> {
                    sb.append(' ')
                    lastWasSpace = true
                }
            }
        }
        return sb.toString().trim()
    }
}
