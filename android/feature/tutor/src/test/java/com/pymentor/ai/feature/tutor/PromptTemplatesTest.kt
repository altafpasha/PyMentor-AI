package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.prompts.TutorMode
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTemplatesTest {

    @Test
    fun `test buildPrompt includes learn mode instructions`() {
        val prompt = PromptTemplates.buildPrompt(
            mode = TutorMode.LEARN,
            userMessage = "What is a loop?"
        )
        assertTrue(prompt.contains("[MODE: LEARN]"))
        assertTrue(prompt.contains("Break down the concept into 3 digestible parts"))
        assertTrue(prompt.contains("What is a loop?"))
    }

    @Test
    fun `test buildPrompt includes debug mode instructions and code context`() {
        val code = "for i in 10:\n    print(i)"
        val prompt = PromptTemplates.buildPrompt(
            mode = TutorMode.DEBUG,
            userMessage = "Why do I get a TypeError?",
            contextCode = code
        )
        assertTrue(prompt.contains("[MODE: DEBUG]"))
        assertTrue(prompt.contains("User's Current Code Context"))
        assertTrue(prompt.contains("for i in 10:"))
        assertTrue(prompt.contains("Why do I get a TypeError?"))
    }

    @Test
    fun `test progressive hints change instruction based on level`() {
        val hint1 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 1)
        val hint2 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 2)

        assertTrue(hint1.contains("Do NOT show the solution code"))
        assertTrue(hint2.contains("exact Python function or construct"))
    }
}
