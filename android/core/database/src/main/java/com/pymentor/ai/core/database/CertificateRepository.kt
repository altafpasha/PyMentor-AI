package com.pymentor.ai.core.database

import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificateIdGenerator
import com.pymentor.ai.core.model.CertificateStatus
import com.pymentor.ai.core.model.CertificationEngine
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.CurriculumLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface CertificateRepository {
    fun observeCertificates(): Flow<List<Certificate>>
    fun observeAssessmentScores(): Flow<Map<CertificationLevel, Int>>
    suspend fun getCertificates(): List<Certificate>
    suspend fun getAssessmentScores(): Map<CertificationLevel, Int>
    suspend fun recordAssessmentScore(level: CertificationLevel, score: Int): LevelAssessmentEntity
    suspend fun issueIfEligible(
        level: CertificationLevel,
        studentName: String,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>,
        completedTaskIds: Set<String>,
        completedProjectCount: Int
    ): Certificate?
    suspend fun updatePdfPath(certificateId: String, pdfPath: String)
}

class LocalCertificateRepository(
    private val database: PyMentorDatabase
) : CertificateRepository {

    private val certDao = database.certificateDao()
    private val assessmentDao = database.levelAssessmentDao()

    override fun observeCertificates(): Flow<List<Certificate>> =
        certDao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeAssessmentScores(): Flow<Map<CertificationLevel, Int>> =
        assessmentDao.observeAll().map { list ->
            list.mapNotNull { entity ->
                runCatching { CertificationLevel.valueOf(entity.level) to entity.bestScore }.getOrNull()
            }.toMap()
        }

    override suspend fun getCertificates(): List<Certificate> =
        certDao.getAll().map { it.toModel() }

    override suspend fun getAssessmentScores(): Map<CertificationLevel, Int> =
        assessmentDao.getAll().mapNotNull { entity ->
            runCatching { CertificationLevel.valueOf(entity.level) to entity.bestScore }.getOrNull()
        }.toMap()

    override suspend fun recordAssessmentScore(
        level: CertificationLevel,
        score: Int
    ): LevelAssessmentEntity {
        val existing = assessmentDao.getByLevel(level.name)
        val clamped = score.coerceIn(0, 100)
        val best = maxOf(existing?.bestScore ?: 0, clamped)
        val updated = LevelAssessmentEntity(
            level = level.name,
            bestScore = best,
            lastScore = clamped,
            attempts = (existing?.attempts ?: 0) + 1,
            passed = best >= level.minimumScore,
            updatedAt = System.currentTimeMillis()
        )
        assessmentDao.upsert(updated)
        return updated
    }

    override suspend fun issueIfEligible(
        level: CertificationLevel,
        studentName: String,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>,
        completedTaskIds: Set<String>,
        completedProjectCount: Int
    ): Certificate? {
        val cleanName = studentName.trim()
        if (cleanName.isEmpty()) return null

        // Idempotency check: never issue duplicate certificate for same level
        val existing = certDao.getByLevel(level.name)
        if (existing != null) return null

        val earnedLevels = certDao.getAll()
            .mapNotNull { runCatching { CertificationLevel.valueOf(it.level) }.getOrNull() }
            .toSet()
        val scores = getAssessmentScores()

        val progress = CertificationEngine.evaluateLevel(
            level = level,
            levels = levels,
            completedLessonIds = completedLessonIds,
            completedTaskIds = completedTaskIds,
            completedProjectCount = completedProjectCount,
            assessmentScore = scores[level],
            earnedLevels = earnedLevels
        )

        if (!progress.isEligibleToIssue) return null

        val now = System.currentTimeMillis()
        val cert = Certificate(
            id = UUID.randomUUID().toString(),
            certificateCode = CertificateIdGenerator.generateCode(level, now),
            userId = "local_user",
            studentName = cleanName,
            level = level,
            courseName = "Python Mastery",
            issueDate = now,
            finalScore = progress.assessmentScore ?: level.minimumScore,
            completedLessons = progress.completedLessons,
            completedTasks = progress.completedTasks,
            completedProjects = progress.completedProjects,
            verificationUrl = null, // No online verification backend yet
            pdfPath = null,
            status = CertificateStatus.EARNED
        )

        val insertedRow = certDao.insertIfAbsent(CertificateEntity.fromModel(cert))
        return if (insertedRow != -1L) cert else null
    }

    override suspend fun updatePdfPath(certificateId: String, pdfPath: String) {
        certDao.updatePdfPath(certificateId, pdfPath)
    }
}
