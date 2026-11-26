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
        assertTrue(prompt.contains("Explain the concept simply"))
        assertTrue(prompt.contains("What is a loop?"))
    }

    @Test
    fun `test buildPrompt includes debug mode instructions and selective IDE context`() {
        val code = "for i in 10:\n    print(i)"
        val prompt = PromptTemplates.buildPrompt(
            mode = TutorMode.DEBUG,
            userMessage = "Why do I get a TypeError?",
            contextCode = code,
            fileName = "main.py",
            cursorLine = 2,
            errorOutput = "TypeError: 'int' object is not iterable"
        )
        assertTrue(prompt.contains("[MODE: DEBUG]"))
        assertTrue(prompt.contains("File: main.py | Cursor Line: 2"))
        assertTrue(prompt.contains("Active File Snippet"))
        assertTrue(prompt.contains("for i in 10:"))
        assertTrue(prompt.contains("TypeError: 'int' object is not iterable"))
    }

    @Test
    fun `test progressive hints change instruction based on level`() {
        val hint1 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 1)
        val hint2 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 2)

        assertTrue(hint1.contains("Do NOT show the solution code"))
        assertTrue(hint2.contains("exact Python construct or line"))
    }

    @Test
    fun `test quiz and solve modes have distinct instructions`() {
        val quiz = PromptTemplates.buildPrompt(mode = TutorMode.QUIZ, userMessage = "Quiz me")
        val solve = PromptTemplates.buildPrompt(mode = TutorMode.SOLVE, userMessage = "Show solution")

        assertTrue(quiz.contains("[MODE: QUIZ]"))
        assertTrue(solve.contains("[MODE: SOLVE]"))
    }
}
