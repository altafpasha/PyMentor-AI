package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.ConversationIntent
import com.pymentor.ai.prompts.IntentClassifier
import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.prompts.TutorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTemplatesTest {

    @Test
    fun `intent classifier detects casual greetings without triggering code`() {
        assertEquals(ConversationIntent.GREETING, IntentClassifier.classify("hi", TutorMode.LEARN))
        assertEquals(ConversationIntent.GREETING, IntentClassifier.classify("Hello!", TutorMode.CODE))
        assertEquals(ConversationIntent.GREETING, IntentClassifier.classify("hey", TutorMode.EXPLAIN))
        assertEquals(ConversationIntent.GREETING, IntentClassifier.classify("thanks", TutorMode.DEBUG))
    }

    @Test
    fun `intent classifier detects python, debug, hint, explain, review, and code generation`() {
        assertEquals(ConversationIntent.PYTHON_QUESTION, IntentClassifier.classify("What is a loop?"))
        assertEquals(ConversationIntent.DEBUG, IntentClassifier.classify("Why am I getting NameError?"))
        assertEquals(ConversationIntent.HINT_REQUEST, IntentClassifier.classify("Give me a hint."))
        assertEquals(ConversationIntent.CODE_EXPLANATION, IntentClassifier.classify("Explain this code"))
        assertEquals(ConversationIntent.CODE_REVIEW, IntentClassifier.classify("Review my code for PEP 8"))
        assertEquals(ConversationIntent.CODE_GENERATION, IntentClassifier.classify("Write a function to sort a list"))
        assertEquals(ConversationIntent.QUIZ_REQUEST, IntentClassifier.classify("Quiz me on lists"))
        assertEquals(ConversationIntent.GENERAL_QUESTION, IntentClassifier.classify("Who created the Linux kernel?"))
    }

    @Test
    fun `regression hi must not inject IDE code or trigger lesson or code blocks`() {
        val prompt = PromptTemplates.buildPrompt(
            mode = TutorMode.LEARN,
            userMessage = "hi",
            contextCode = "def greet(name):\n    return name",
            fileName = "main.py"
        )
        assertFalse(prompt.contains("Active File Snippet"))
        assertFalse(prompt.contains("[MODE: LEARN]"))
        assertFalse(prompt.contains("```python"))
        assertTrue(prompt.contains("Do NOT include any code blocks"))
        assertTrue(prompt.contains("do NOT start a lesson"))
    }

    @Test
    fun `buildPrompt includes learn mode instructions for python question`() {
        val prompt = PromptTemplates.buildPrompt(
            mode = TutorMode.LEARN,
            userMessage = "What is a loop?"
        )
        assertTrue(prompt.contains("[MODE: LEARN]"))
        assertTrue(prompt.contains("Explain simply"))
        assertTrue(prompt.contains("What is a loop?"))
    }

    @Test
    fun `buildPrompt includes debug mode instructions and selective IDE context`() {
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
    fun `progressive hints change instruction based on level`() {
        val hint1 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 1)
        val hint2 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 2)
        val hint3 = PromptTemplates.buildPrompt(mode = TutorMode.HINT, userMessage = "Reverse list", hintLevel = 3)

        assertTrue(hint1.contains("Do NOT reveal the solution code"))
        assertTrue(hint2.contains("Python construct or line"))
        assertTrue(hint3.contains("near-complete structural hint"))
    }

    @Test
    fun `explain, review, quiz, and solve modes have distinct instructions`() {
        val explain = PromptTemplates.buildPrompt(mode = TutorMode.EXPLAIN, userMessage = "Explain this code", selectedCode = "x = [1, 2]")
        val review = PromptTemplates.buildPrompt(mode = TutorMode.REVIEW, userMessage = "Review my code", contextCode = "x=1")
        val quiz = PromptTemplates.buildPrompt(mode = TutorMode.QUIZ, userMessage = "Quiz me")
        val solve = PromptTemplates.buildPrompt(mode = TutorMode.SOLVE, userMessage = "Show me the solution")

        assertTrue(explain.contains("[MODE: EXPLAIN]"))
        assertTrue(explain.contains("Selected Code"))
        assertTrue(review.contains("[MODE: REVIEW]"))
        assertTrue(quiz.contains("[MODE: QUIZ]"))
        assertTrue(solve.contains("[MODE: SOLVE]"))
    }
}
