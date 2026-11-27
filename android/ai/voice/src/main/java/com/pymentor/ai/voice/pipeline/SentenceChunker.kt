package com.pymentor.ai.voice.pipeline

/**
 * Accumulates streaming LLM tokens and emits complete, speech-sanitized sentences
 * as soon as a natural sentence boundary is reached, skipping fenced code blocks.
 */
class SentenceChunker(
    private val maxSentences: Int = 5
) {
    private val buffer = StringBuilder()
    private var insideCodeBlock = false
    private var emittedCount = 0

    fun appendToken(token: String): List<String> {
        if (token.isEmpty() || emittedCount >= maxSentences) return emptyList()

        buffer.append(token)
        val emitted = mutableListOf<String>()

        while (emittedCount < maxSentences) {
            val text = buffer.toString()
            val fenceIdx = text.indexOf("```")
            if (fenceIdx != -1) {
                if (!insideCodeBlock) {
                    val beforeFence = text.substring(0, fenceIdx)
                    val clean = SpeechSanitizer.sanitizeForSpeech(beforeFence)
                    if (clean.isNotBlank()) {
                        emitted.add(clean)
                        emittedCount++
                    }
                    buffer.delete(0, fenceIdx + 3)
                    insideCodeBlock = true
                    continue
                } else {
                    // Exiting fenced code block — discard raw code
                    buffer.delete(0, fenceIdx + 3)
                    insideCodeBlock = false
                    continue
                }
            }

            if (insideCodeBlock) {
                // Keep buffering until closing ```
                break
            }

            val splitIdx = findFirstSentenceEnd(text)
            if (splitIdx == -1) break

            val rawSentence = text.substring(0, splitIdx + 1)
            buffer.delete(0, splitIdx + 1)
            val clean = SpeechSanitizer.sanitizeForSpeech(rawSentence)
            if (clean.isNotBlank()) {
                emitted.add(clean)
                emittedCount++
            }
        }
        return emitted
    }

    fun flush(): List<String> {
        if (insideCodeBlock || emittedCount >= maxSentences) {
            buffer.clear()
            insideCodeBlock = false
            return emptyList()
        }
        val remaining = buffer.toString()
        buffer.clear()
        val clean = SpeechSanitizer.sanitizeForSpeech(remaining)
        if (clean.isBlank()) return emptyList()
        val sentences = SpeechSanitizer.splitIntoSentences(clean)
        val allowed = (maxSentences - emittedCount).coerceAtLeast(0)
        val out = sentences.take(allowed)
        emittedCount += out.size
        return out
    }

    fun reset() {
        buffer.clear()
        insideCodeBlock = false
        emittedCount = 0
    }

    private fun findFirstSentenceEnd(text: String): Int {
        for (i in text.indices) {
            val ch = text[i]
            if (ch != '.' && ch != '!' && ch != '?') continue
            // Wait until we see whitespace after punctuation so we don't split on "3.14" or "e.g."
            if (i == text.lastIndex) return -1
            if (!text[i + 1].isWhitespace()) continue

            val prev = if (i > 0) text[i - 1] else ' '
            if (ch == '.' && prev.isDigit() && i + 1 < text.length && text[i + 1].isDigit()) {
                continue
            }
            val candidate = text.substring(0, i + 1).trim()
            val lastWord = candidate.substringAfterLast(' ').lowercase()
            if (ch == '.' && (lastWord == "e.g." || lastWord == "i.e." || lastWord == "dr." ||
                    lastWord == "mr." || lastWord == "ms." || lastWord == "etc." || lastWord == "vs.")
            ) {
                continue
            }
            if (candidate.length >= 6) {
                return i
            }
        }
        return -1
    }
}
