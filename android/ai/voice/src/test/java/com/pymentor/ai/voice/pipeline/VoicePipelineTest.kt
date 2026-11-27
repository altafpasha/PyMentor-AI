package com.pymentor.ai.voice.pipeline

import com.pymentor.ai.voice.models.VoiceModelCatalog
import org.junit.Assert.*
import org.junit.Test

class SpeechSanitizerTest {

    @Test
    fun stripsMarkdownAndCodeBlocks() {
        val raw = """
            ### Variables in Python
            Use **name** with `print()` to show output:
            ```python
            name = "Altaf"
            print(name)
            ```
            That is how `x == 5` works!
        """.trimIndent()

        val spoken = SpeechSanitizer.sanitizeForSpeech(raw)
        assertFalse(spoken.contains("```"))
        assertFalse(spoken.contains("**"))
        assertFalse(spoken.contains("###"))
        assertFalse(spoken.contains("print(name)"))
        assertTrue(spoken.contains("print function"))
        assertTrue(spoken.contains("equals"))
    }

    @Test
    fun handlesCodeOnlyResponseGracefully() {
        val raw = "```python\nprint('Hello')\n```"
        val spoken = SpeechSanitizer.sanitizeForSpeech(raw)
        assertEquals("I have placed the code example in your chat panel.", spoken)
    }

    @Test
    fun respectsDecimalsAndAbbreviationsWhenSplitting() {
        val text = "Pi is 3.14 in Python, e.g. for circles. Try it now! Does it work?"
        val sentences = SpeechSanitizer.splitIntoSentences(text)
        assertEquals(3, sentences.size)
        assertEquals("Pi is 3.14 in Python, e.g. for circles.", sentences[0])
        assertEquals("Try it now!", sentences[1])
        assertEquals("Does it work?", sentences[2])
    }

    @Test
    fun limitsSpokenSentences() {
        val text = "First sentence. Second sentence. Third sentence. Fourth sentence."
        val limited = SpeechSanitizer.sanitizeForSpeech(text, maxSentences = 2)
        assertEquals("First sentence. Second sentence.", limited)
    }
}

class SentenceChunkerTest {

    @Test
    fun streamsCompleteSentencesAndSkipsCodeBlocks() {
        val chunker = SentenceChunker(maxSentences = 4)
        val out = mutableListOf<String>()
        val tokens = listOf(
            "Python is ", "a language. ",
            "Here is ", "an example: ```python\nprint(1)\n``` ",
            "It prints one."
        )
        tokens.forEach { out.addAll(chunker.appendToken(it)) }
        out.addAll(chunker.flush())

        assertTrue(out.any { it.contains("Python is a language.") })
        assertTrue(out.any { it.contains("It prints one.") })
        assertFalse(out.any { it.contains("print(1)") })
    }

    @Test
    fun resetClearsBufferedState() {
        val chunker = SentenceChunker()
        chunker.appendToken("Partial sentence without end")
        chunker.reset()
        assertTrue(chunker.flush().isEmpty())
    }
}

class LocalVoiceCommandRouterTest {

    @Test
    fun matchesOfflineNavigationAndControlCommands() {
        assertEquals(LocalVoiceCommand.OPEN_LEARN, LocalVoiceCommandRouter.match("Open Learn."))
        assertEquals(LocalVoiceCommand.OPEN_CODE, LocalVoiceCommandRouter.match("open code"))
        assertEquals(LocalVoiceCommand.STOP_SPEAKING, LocalVoiceCommandRouter.match("Stop speaking!"))
        assertEquals(LocalVoiceCommand.REPEAT_LAST, LocalVoiceCommandRouter.match("Repeat that?"))
        assertEquals(LocalVoiceCommand.NEXT_LESSON, LocalVoiceCommandRouter.match("next lesson"))
        assertEquals(LocalVoiceCommand.GO_BACK, LocalVoiceCommandRouter.match("go back"))
        assertNull(LocalVoiceCommandRouter.match("What is a Python list comprehension?"))
    }
}

class VoiceModelCatalogTest {

    @Test
    fun catalogContainsVerifiedHttpsModels() {
        assertTrue(VoiceModelCatalog.sttModels.isNotEmpty())
        assertTrue(VoiceModelCatalog.ttsModels.isNotEmpty())
        VoiceModelCatalog.allModels.forEach { spec ->
            assertTrue("Expected https URL for ${spec.id}", spec.downloadUrl.startsWith("https://"))
            assertTrue("Expected positive size for ${spec.id}", spec.downloadSizeBytes > 0L)
        }
    }
}
