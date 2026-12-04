package com.pymentor.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val content: String,
    val codeExample: String = "",
    val whyItMatters: String = "",
    val syntax: String = "",
    val expectedOutput: String = "",
    val explanation: String = "",
    val commonMistakes: String = "",
    val practicePrompt: String = "",
    val quizQuestion: String = "",
    val quizOptions: List<String> = emptyList(),
    val quizAnswerIndex: Int = 0
)

@Serializable
data class TaskChallenge(
    val id: String,
    val title: String,
    val topic: String,
    val difficulty: String,
    val instructions: String,
    val starterCode: String,
    val expectedOutput: String = "",
    val hints: List<String> = emptyList(),
    val testScript: String = "",
    val xp: Int = 10,
    val lessonId: String? = null
)

@Serializable
data class CurriculumLevel(
    val level: Int,
    val title: String,
    val topic: String,
    val description: String,
    val difficultyTier: String = "Beginner",
    val lessons: List<Lesson> = emptyList(),
    val tasks: List<TaskChallenge> = emptyList()
)

@Serializable
data class FullCurriculum(
    val version: String,
    val levels: List<CurriculumLevel>
)

data class TaskEvaluationResult(
    val taskId: String,
    val isPassed: Boolean,
    val actualOutput: String,
    val expectedOutput: String,
    val earnedXp: Int,
    val feedbackMessage: String
)
