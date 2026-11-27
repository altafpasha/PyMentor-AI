package com.pymentor.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class CertificationLevel(
    val title: String,
    val codePrefix: String,
    val tierName: String,
    val requiredProjects: Int,
    val minimumScore: Int = 80
) {
    PYTHON_BEGINNER(
        title = "PYTHON BEGINNER",
        codePrefix = "BEG",
        tierName = "Beginner",
        requiredProjects = 1,
        minimumScore = 80
    ),
    PYTHON_INTERMEDIATE(
        title = "PYTHON INTERMEDIATE",
        codePrefix = "INT",
        tierName = "Intermediate",
        requiredProjects = 2,
        minimumScore = 80
    ),
    PYTHON_ADVANCED(
        title = "PYTHON ADVANCED",
        codePrefix = "ADV",
        tierName = "Advanced",
        requiredProjects = 3,
        minimumScore = 80
    )
}

@Serializable
enum class CertificateStatus {
    EARNED,
    VALID,
    REVOKED
}

@Serializable
data class Certificate(
    val id: String,
    val certificateCode: String,
    val userId: String,
    val studentName: String,
    val level: CertificationLevel,
    val courseName: String = "Python Mastery",
    val issueDate: Long,
    val finalScore: Int,
    val completedLessons: Int,
    val completedTasks: Int,
    val completedProjects: Int,
    val verificationUrl: String? = null,
    val pdfPath: String? = null,
    val status: CertificateStatus = CertificateStatus.EARNED
)

data class LevelCertificationProgress(
    val level: CertificationLevel,
    val completedLessons: Int,
    val totalLessons: Int,
    val completedTasks: Int,
    val totalTasks: Int,
    val completedProjects: Int,
    val requiredProjects: Int,
    val assessmentScore: Int?,
    val prerequisiteMet: Boolean,
    val isEarned: Boolean,
    val isEligibleToIssue: Boolean,
    val progressFraction: Float,
    val missingRequirements: List<String>
)

data class AssessmentQuestion(
    val id: String,
    val prompt: String,
    val codeSnippet: String? = null,
    val options: List<String>,
    val correctIndex: Int
)
