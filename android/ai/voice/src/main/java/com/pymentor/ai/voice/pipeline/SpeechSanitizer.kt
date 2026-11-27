package com.pymentor.ai.voice.pipeline

object SpeechSanitizer {

    private val fencedCodeRegex = Regex("```[\\s\\S]*?```")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val markdownHeadingRegex = Regex("(?m)^#{1,6}\\s*")
    private val markdownQuoteRegex = Regex("(?m)^>\\s?")
    private val markdownBulletRegex = Regex("(?m)^\\s*[-*+]\\s+")
    private val markdownBoldItalicRegex = Regex("(\\*\\*|__|\\*|_|~~)")
    private val funcCallRegex = Regex("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\(\\)")
    private val multiSpaceRegex = Regex("\\s+")

    private val abbreviations = setOf(
        "e.g.", "i.e.", "dr.", "mr.", "mrs.", "ms.", "prof.", "vs.", "etc.", "fig.", "no."
    )

    fun sanitizeForSpeech(rawText: String, maxSentences: Int? = null): String {
        if (rawText.isBlank()) return ""

        val withoutFencedCode = fencedCodeRegex.replace(rawText, " ")
        var text = withoutFencedCode
        if (text.isBlank()) {
            return "I have placed the code example in your chat panel."
        }

        text = markdownLinkRegex.replace(text, "$1")
        text = markdownHeadingRegex.replace(text, "")
        text = markdownQuoteRegex.replace(text, "")
        text = markdownBulletRegex.replace(text, "")
        text = inlineCodeRegex.replace(text) { match ->
            normalizeCodeToken(match.groupValues[1])
        }
        text = markdownBoldItalicRegex.replace(text, "")
        text = funcCallRegex.replace(text) { match ->
            "${match.groupValues[1]} function"
        }
        text = text
            .replace("==", " equals ")
            .replace("!=", " not equal to ")
            .replace(">=", " greater than or equal to ")
            .replace("<=", " less than or equal to ")
            .replace("->", " to ")
            .replace("\n", " ")
        text = multiSpaceRegex.replace(text, " ").trim()

        if (maxSentences != null && maxSentences > 0) {
            val sentences = splitIntoSentences(text)
            if (sentences.size > maxSentences) {
                return sentences.take(maxSentences).joinToString(" ")
            }
        }
        return text
    }

    fun normalizeCodeToken(token: String): String {
        return token
            .replace("==", " equals ")
            .replace("!=", " not equal to ")
            .replace("()", " function")
            .replace("_", " ")
            .trim()
    }

    fun splitIntoSentences(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            current.append(ch)
            val isEndPunct = ch == '.' || ch == '!' || ch == '?'
            val nextIsBoundary = (i == text.lastIndex) || text[i + 1].isWhitespace()
            if (isEndPunct && nextIsBoundary) {
                val candidate = current.toString().trim()
                val prevChar = if (i > 0) text[i - 1] else ' '
                val nextChar = if (i < text.lastIndex) text[i + 1] else ' '
                val isDecimal = ch == '.' && prevChar.isDigit() && nextChar.isDigit()
                val lastWord = candidate.substringAfterLast(' ').lowercase()
                val isAbbrev = ch == '.' && lastWord in abbreviations
                if (!isDecimal && !isAbbrev && candidate.isNotEmpty()) {
                    result.add(candidate)
                    current.clear()
                }
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) {
            result.add(tail)
        }
        return result
    }
}
