package com.pymentor.ai.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificateStatus
import com.pymentor.ai.core.model.CertificationLevel
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "certificates",
    indices = [Index(value = ["level"], unique = true)]
)
data class CertificateEntity(
    @PrimaryKey val id: String,
    val certificateCode: String,
    val userId: String,
    val studentName: String,
    val level: String,
    val courseName: String,
    val issueDate: Long,
    val finalScore: Int,
    val completedLessons: Int,
    val completedTasks: Int,
    val completedProjects: Int,
    val verificationUrl: String?,
    val pdfPath: String?,
    val status: String
) {
    fun toModel(): Certificate = Certificate(
        id = id,
        certificateCode = certificateCode,
        userId = userId,
        studentName = studentName,
        level = runCatching { CertificationLevel.valueOf(level) }.getOrDefault(CertificationLevel.PYTHON_BEGINNER),
        courseName = courseName,
        issueDate = issueDate,
        finalScore = finalScore,
        completedLessons = completedLessons,
        completedTasks = completedTasks,
        completedProjects = completedProjects,
        verificationUrl = verificationUrl,
        pdfPath = pdfPath,
        status = runCatching { CertificateStatus.valueOf(status) }.getOrDefault(CertificateStatus.EARNED)
    )

    companion object {
        fun fromModel(cert: Certificate): CertificateEntity = CertificateEntity(
            id = cert.id,
            certificateCode = cert.certificateCode,
            userId = cert.userId,
            studentName = cert.studentName,
            level = cert.level.name,
            courseName = cert.courseName,
            issueDate = cert.issueDate,
            finalScore = cert.finalScore,
            completedLessons = cert.completedLessons,
            completedTasks = cert.completedTasks,
            completedProjects = cert.completedProjects,
            verificationUrl = cert.verificationUrl,
            pdfPath = cert.pdfPath,
            status = cert.status.name
        )
    }
}

@Entity(tableName = "level_assessments")
data class LevelAssessmentEntity(
    @PrimaryKey val level: String,
    val bestScore: Int,
    val lastScore: Int,
    val attempts: Int,
    val passed: Boolean,
    val updatedAt: Long
)

@Dao
interface CertificateDao {
    @Query("SELECT * FROM certificates ORDER BY issueDate ASC")
    fun observeAll(): Flow<List<CertificateEntity>>

    @Query("SELECT * FROM certificates ORDER BY issueDate ASC")
    suspend fun getAll(): List<CertificateEntity>

    @Query("SELECT * FROM certificates WHERE level = :level LIMIT 1")
    suspend fun getByLevel(level: String): CertificateEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: CertificateEntity): Long

    @Query("UPDATE certificates SET pdfPath = :pdfPath WHERE id = :id")
    suspend fun updatePdfPath(id: String, pdfPath: String)
}

@Dao
interface LevelAssessmentDao {
    @Query("SELECT * FROM level_assessments")
    fun observeAll(): Flow<List<LevelAssessmentEntity>>

    @Query("SELECT * FROM level_assessments")
    suspend fun getAll(): List<LevelAssessmentEntity>

    @Query("SELECT * FROM level_assessments WHERE level = :level LIMIT 1")
    suspend fun getByLevel(level: String): LevelAssessmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LevelAssessmentEntity)
}
