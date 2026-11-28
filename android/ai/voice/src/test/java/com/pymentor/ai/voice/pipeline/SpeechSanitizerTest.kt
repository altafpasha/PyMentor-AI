package com.pymentor.ai.voice.pipeline

import com.pymentor.ai.voice.api.VoiceState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceMarkdownSpeechSanitizerTest {

    @Test
    fun `sanitizeForSpeech removes markdown headings bold code fences and summarizes long code`() {
        val raw = """
            ### Lesson: 2. Built-in Python Environment
            **Variables** store values cleanly.
            ```python
            name = "PyMentor"
            print("Running", name, "offline!")
            ```
            - Use `print()` to display output.
            1. Keep names readable.
        """.trimIndent()

        val spoken = SpeechSanitizer.sanitizeForSpeech(raw)
        assertFalse(spoken.contains("###"))
        assertFalse(spoken.contains("**"))
        assertFalse(spoken.contains("```"))
        assertFalse(spoken.contains("`"))
        assertTrue(spoken.contains("I've included the code on your screen."))
        assertTrue(spoken.contains("Variables store values cleanly."))
    }

    @Test
    fun `sanitizeForSpeech handles code-only response naturally`() {
        val raw = """
            ```python
            for i in range(5):
                print(i)
            ```
        """.trimIndent()
        val spoken = SpeechSanitizer.sanitizeForSpeech(raw)
        assertTrue(spoken.contains("chat panel"))
    }

    @Test
    fun `VoiceState includes SESSION_ENDED`() {
        assertTrue(VoiceState.values().contains(VoiceState.SESSION_ENDED))
    }
}
