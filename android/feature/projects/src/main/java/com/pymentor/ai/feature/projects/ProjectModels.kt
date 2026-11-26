package com.pymentor.ai.feature.projects

import kotlinx.serialization.Serializable

@Serializable
enum class ProjectTemplate(val displayName: String, val description: String) {
    EMPTY("Empty Project", "Blank project with a single empty main.py"),
    HELLO_WORLD("Hello World", "Starter script with functions and formatted printing"),
    CALCULATOR("CLI Calculator", "Interactive command-line arithmetic calculator"),
    TODO("Todo List Manager", "File-backed tasks manager demonstrating lists and file I/O"),
    GUESSING_GAME("Number Guessing Game", "Interactive game with loops, random numbers, and user input"),
    QUIZ("Python Quiz App", "Multiple-choice quiz application utilizing dictionaries")
}

@Serializable
data class ProjectMetadata(
    val id: String,
    val name: String,
    val description: String = "",
    val template: ProjectTemplate = ProjectTemplate.EMPTY,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val mainFile: String = "main.py"
)

data class ProjectItem(
    val metadata: ProjectMetadata,
    val rootDir: java.io.File,
    val fileCount: Int,
    val totalSizeBytes: Long
)
