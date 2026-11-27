package com.pymentor.ai.core.model

object CertificationEngine {

    fun evaluateLevel(
        level: CertificationLevel,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>,
        completedTaskIds: Set<String>,
        completedProjectCount: Int,
        assessmentScore: Int?,
        earnedLevels: Set<CertificationLevel>
    ): LevelCertificationProgress {
        val tierLevels = levels.filter { it.difficultyTier.equals(level.tierName, ignoreCase = true) }
        val tierLessons = tierLevels.flatMap { it.lessons }
        val tierTasks = tierLevels.flatMap { it.tasks }

        val doneLessons = tierLessons.count { it.id in completedLessonIds }
        val totalLessons = tierLessons.size
        val doneTasks = tierTasks.count { it.id in completedTaskIds }
        val totalTasks = tierTasks.size
        val reqProjects = level.requiredProjects

        val prerequisiteMet = when (level) {
            CertificationLevel.PYTHON_BEGINNER -> true
            CertificationLevel.PYTHON_INTERMEDIATE -> CertificationLevel.PYTHON_BEGINNER in earnedLevels
            CertificationLevel.PYTHON_ADVANCED -> CertificationLevel.PYTHON_INTERMEDIATE in earnedLevels
        }

        val isEarned = level in earnedLevels
        val lessonsDone = totalLessons == 0 || doneLessons >= totalLessons
        val tasksDone = totalTasks == 0 || doneTasks >= totalTasks
        val projectsDone = completedProjectCount >= reqProjects
        val assessmentPassed = (assessmentScore ?: 0) >= level.minimumScore

        val missing = mutableListOf<String>()
        if (!prerequisiteMet) {
            val prevName = when (level) {
                CertificationLevel.PYTHON_INTERMEDIATE -> "Python Beginner certificate"
                CertificationLevel.PYTHON_ADVANCED -> "Python Intermediate certificate"
                else -> ""
            }
            if (prevName.isNotEmpty()) missing.add("Earn $prevName")
        }
        if (!lessonsDone) missing.add("Lessons: $doneLessons/$totalLessons")
        if (!tasksDone) missing.add("Tasks: $doneTasks/$totalTasks")
        if (!projectsDone) missing.add("Projects: $completedProjectCount/$reqProjects")
        if (!assessmentPassed) {
            missing.add(
                if (assessmentScore == null) "Assessment: Not completed (min ${level.minimumScore}%)"
                else "Assessment: $assessmentScore% (need ${level.minimumScore}%)"
            )
        }

        val lessonFrac = if (totalLessons > 0) (doneLessons.toFloat() / totalLessons).coerceIn(0f, 1f) else 1f
        val taskFrac = if (totalTasks > 0) (doneTasks.toFloat() / totalTasks).coerceIn(0f, 1f) else 1f
        val projFrac = (completedProjectCount.toFloat() / reqProjects.coerceAtLeast(1)).coerceIn(0f, 1f)
        val assessFrac = if (assessmentPassed) 1f else ((assessmentScore ?: 0).toFloat() / level.minimumScore).coerceIn(0f, 0.9f)
        val progressFraction = ((lessonFrac + taskFrac + projFrac + assessFrac) / 4f).coerceIn(0f, 1f)

        val eligible = !isEarned && prerequisiteMet && lessonsDone && tasksDone && projectsDone && assessmentPassed

        return LevelCertificationProgress(
            level = level,
            completedLessons = doneLessons,
            totalLessons = totalLessons,
            completedTasks = doneTasks,
            totalTasks = totalTasks,
            completedProjects = completedProjectCount,
            requiredProjects = reqProjects,
            assessmentScore = assessmentScore,
            prerequisiteMet = prerequisiteMet,
            isEarned = isEarned,
            isEligibleToIssue = eligible,
            progressFraction = if (isEarned) 1f else progressFraction,
            missingRequirements = missing
        )
    }

    fun evaluateAllLevels(
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>,
        completedTaskIds: Set<String>,
        completedProjectCount: Int,
        assessmentScores: Map<CertificationLevel, Int>,
        earnedLevels: Set<CertificationLevel>
    ): List<LevelCertificationProgress> {
        return CertificationLevel.entries.map { certLevel ->
            evaluateLevel(
                level = certLevel,
                levels = levels,
                completedLessonIds = completedLessonIds,
                completedTaskIds = completedTaskIds,
                completedProjectCount = completedProjectCount,
                assessmentScore = assessmentScores[certLevel],
                earnedLevels = earnedLevels
            )
        }
    }
}
