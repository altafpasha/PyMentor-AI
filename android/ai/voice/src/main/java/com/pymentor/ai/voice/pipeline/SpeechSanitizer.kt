package com.pymentor.ai.voice.pipeline

object SpeechSanitizer {

    private val fencedCodeRegex = Regex("```[a-zA-Z0-9_-]*\\n?[\\s\\S]*?```")
    private val unclosedFenceRegex = Regex("```[a-zA-Z0-9_-]*\\n?[\\s\\S]*$")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val urlRegex = Regex("https?://\\S+")
    private val markdownHeadingRegex = Regex("(?m)^#{1,6}\\s*")
    private val markdownQuoteRegex = Regex("(?m)^>\\s?")
    private val markdownTableSeparatorRegex = Regex("(?m)^\\s*\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{0,}:?\\s*\\|?\\s*$")
    private val markdownTablePipeRegex = Regex("\\s*\\|\\s*")
    private val markdownBulletRegex = Regex("(?m)^\\s*[-*+]\\s+(.+)$")
    private val markdownNumberedRegex = Regex("(?m)^\\s*(\\d+)\\.\\s+(.+)$")
    private val markdownBoldItalicRegex = Regex("(\\*\\*\\*|\\*\\*|__|\\*|_|~~)")
    private val funcCallRegex = Regex("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\(\\)")
    private val multiSpaceRegex = Regex("\\s+")

    private val abbreviations = setOf(
        "e.g.", "i.e.", "dr.", "mr.", "mrs.", "ms.", "prof.", "vs.", "etc.", "fig.", "no."
    )

    fun sanitizeForSpeech(rawText: String, maxSentences: Int? = null): String {
        if (rawText.isBlank()) return ""

        val hadFencedCode = fencedCodeRegex.containsMatchIn(rawText) || unclosedFenceRegex.containsMatchIn(rawText)
        var codePlaceholderInserted = false
        fun handleCodeBlock(blockBody: String): String {
            val cleanedBody = blockBody
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val lineCount = cleanedBody.lines().count { it.isNotBlank() }
            return if (lineCount >= 2 || cleanedBody.length >= 40) {
                if (!codePlaceholderInserted) {
                    codePlaceholderInserted = true
                    " I've included the code on your screen. Let me explain what it does. "
                } else {
                    " "
                }
            } else {
                " "
            }
        }

        var text = fencedCodeRegex.replace(rawText) { match -> handleCodeBlock(match.value) }
        text = unclosedFenceRegex.replace(text) { match -> handleCodeBlock(match.value) }

        val proseOnlyCheck = text
            .replace("I've included the code on your screen. Let me explain what it does.", "")
            .trim()
        if (hadFencedCode && proseOnlyCheck.isBlank()) {
            return "I have placed the code example in your chat panel."
        }

        text = markdownLinkRegex.replace(text, "$1")
        text = urlRegex.replace(text, "the link on your screen")
        text = markdownTableSeparatorRegex.replace(text, " ")
        text = markdownTablePipeRegex.replace(text, ", ")
        text = markdownHeadingRegex.replace(text) { "" }
        text = markdownQuoteRegex.replace(text, "")
        text = markdownBulletRegex.replace(text) { match ->
            val item = match.groupValues[1].trim()
            if (item.endsWith(".") || item.endsWith("!") || item.endsWith("?")) "$item " else "$item. "
        }
        text = markdownNumberedRegex.replace(text) { match ->
            val num = match.groupValues[1]
            val item = match.groupValues[2].trim()
            val body = if (item.endsWith(".") || item.endsWith("!") || item.endsWith("?")) item else "$item."
            "$num, $body "
        }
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
            .replace("###", "")
            .replace("##", "")
            .replace("---", " ")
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
