package com.pymentor.ai.cert

import com.pymentor.ai.core.model.CertificateIdGenerator
import com.pymentor.ai.core.model.CertificationEngine
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.LevelAssessmentCatalog
import com.pymentor.ai.core.model.OfflineCurriculum
import org.junit.Assert.*
import org.junit.Test

class CertificationTest {

    private val levels = OfflineCurriculum.levels

    private fun beginnerLessonIds() = levels
        .filter { it.difficultyTier.equals("Beginner", ignoreCase = true) }
        .flatMap { it.lessons }
        .map { it.id }
        .toSet()

    private fun beginnerTaskIds() = levels
        .filter { it.difficultyTier.equals("Beginner", ignoreCase = true) }
        .flatMap { it.tasks }
        .map { it.id }
        .toSet()

    private fun intermediateLessonIds() = levels
        .filter { it.difficultyTier.equals("Intermediate", ignoreCase = true) }
        .flatMap { it.lessons }
        .map { it.id }
        .toSet()

    private fun intermediateTaskIds() = levels
        .filter { it.difficultyTier.equals("Intermediate", ignoreCase = true) }
        .flatMap { it.tasks }
        .map { it.id }
        .toSet()

    @Test
    fun beginnerEligibilityRequiresLessonsTasksProjectAnd80PercentAssessment() {
        val allLessons = beginnerLessonIds()
        val allTasks = beginnerTaskIds()

        // Missing assessment
        val noAssess = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks,
            completedProjectCount = 1,
            assessmentScore = null,
            earnedLevels = emptySet()
        )
        assertFalse(noAssess.isEligibleToIssue)

        // Assessment below 80%
        val lowScore = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks,
            completedProjectCount = 1,
            assessmentScore = 60,
            earnedLevels = emptySet()
        )
        assertFalse(lowScore.isEligibleToIssue)

        // Missing project
        val noProject = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks,
            completedProjectCount = 0,
            assessmentScore = 90,
            earnedLevels = emptySet()
        )
        assertFalse(noProject.isEligibleToIssue)

        // Missing tasks
        val missingTask = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks.drop(1).toSet(),
            completedProjectCount = 1,
            assessmentScore = 90,
            earnedLevels = emptySet()
        )
        assertFalse(missingTask.isEligibleToIssue)

        // All met -> eligible!
        val eligible = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks,
            completedProjectCount = 1,
            assessmentScore = 80,
            earnedLevels = emptySet()
        )
        assertTrue(eligible.isEligibleToIssue)

        // Already earned -> not eligible for duplicate issuance
        val alreadyEarned = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_BEGINNER,
            levels = levels,
            completedLessonIds = allLessons,
            completedTaskIds = allTasks,
            completedProjectCount = 1,
            assessmentScore = 100,
            earnedLevels = setOf(CertificationLevel.PYTHON_BEGINNER)
        )
        assertFalse(alreadyEarned.isEligibleToIssue)
        assertTrue(alreadyEarned.isEarned)
    }

    @Test
    fun intermediateAndAdvancedEnforcePrerequisites() {
        val intLessons = intermediateLessonIds()
        val intTasks = intermediateTaskIds()

        // Without Beginner cert -> Intermediate blocked
        val lockedInt = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_INTERMEDIATE,
            levels = levels,
            completedLessonIds = intLessons,
            completedTaskIds = intTasks,
            completedProjectCount = 2,
            assessmentScore = 95,
            earnedLevels = emptySet()
        )
        assertFalse(lockedInt.prerequisiteMet)
        assertFalse(lockedInt.isEligibleToIssue)

        // With Beginner cert -> Intermediate eligible
        val unlockedInt = CertificationEngine.evaluateLevel(
            level = CertificationLevel.PYTHON_INTERMEDIATE,
            levels = levels,
            completedLessonIds = intLessons,
            completedTaskIds = intTasks,
            completedProjectCount = 2,
            assessmentScore = 95,
            earnedLevels = setOf(CertificationLevel.PYTHON_BEGINNER)
        )
        assertTrue(unlockedInt.prerequisiteMet)
        assertTrue(unlockedInt.isEligibleToIssue)
    }

    @Test
    fun certificateIdFormatAndUniqueness() {
        val codes = (1..20).map { CertificateIdGenerator.generateCode(CertificationLevel.PYTHON_BEGINNER) }.toSet()
        assertEquals(20, codes.size)
        codes.forEach { code ->
            assertTrue(code.matches(Regex("CODESEC-PY-BEG-\\d{4}-[0-9A-F]{6}")))
        }
        assertTrue(
            CertificateIdGenerator.generateCode(CertificationLevel.PYTHON_INTERMEDIATE)
                .startsWith("CODESEC-PY-INT-")
        )
        assertTrue(
            CertificateIdGenerator.generateCode(CertificationLevel.PYTHON_ADVANCED)
                .startsWith("CODESEC-PY-ADV-")
        )
    }

    @Test
    fun pdfFileNameSanitizesSpecialCharacters() {
        val name = CertificateIdGenerator.buildPdfFileName(
            CertificationLevel.PYTHON_BEGINNER,
            "  Altaf / Pasha @#2026!  "
        )
        assertEquals("PyMentor_Python_Beginner_Altaf_Pasha_2026.pdf", name)
    }

    @Test
    fun assessmentScoringWorksAccurately() {
        val questions = LevelAssessmentCatalog.getQuestions(CertificationLevel.PYTHON_BEGINNER)
        val allCorrect = questions.associate { it.id to it.correctIndex }
        assertEquals(100, LevelAssessmentCatalog.scoreAssessment(CertificationLevel.PYTHON_BEGINNER, allCorrect))

        val noneCorrect = questions.associate { it.id to ((it.correctIndex + 1) % it.options.size) }
        assertEquals(0, LevelAssessmentCatalog.scoreAssessment(CertificationLevel.PYTHON_BEGINNER, noneCorrect))
    }
}
