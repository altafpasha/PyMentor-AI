package com.pymentor.ai.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "task_progress")
data class TaskProgressEntity(
    @PrimaryKey val taskId: String,
    val taskTitle: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val xpAwarded: Int = 0,
    val attemptsCount: Int = 0,
    val hintCount: Int = 0,
    val hintRevealed: Boolean = false,
    val userCode: String = "",
    val lastTestPassed: Boolean? = null,
    val expectedOutput: String = "",
    val actualOutput: String = "",
    val feedbackMessage: String = "",
    val lastExecutedAt: Long? = null,
    val lastTutorResponse: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "learning_stats")
data class LearningStatsEntity(
    @PrimaryKey val id: Int = 1,
    val totalXp: Int = 0,
    val completedTasksCount: Int = 0,
    val currentStreak: Int = 0,
    val lastActiveDayEpoch: Long = 0L,
    val lessonsCompleted: Int = 0,
    val successfulTests: Int = 0,
    val failedAttempts: Int = 0,
    val hintsUsed: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectRecordEntity(
    @PrimaryKey val id: String,
    val name: String,
    val rootPath: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_files",
    foreignKeys = [
        ForeignKey(
            entity = ProjectRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProjectFileEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val relativePath: String,
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "terminal_history")
data class TerminalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val fileName: String,
    val command: String,
    val output: String,
    val exitCode: Int,
    val executedAt: Long = System.currentTimeMillis()
)

@Dao
interface TaskProgressDao {
    @Query("SELECT * FROM task_progress WHERE taskId = :taskId LIMIT 1")
    suspend fun getTaskProgress(taskId: String): TaskProgressEntity?

    @Query("SELECT * FROM task_progress")
    fun observeAllTaskProgress(): Flow<List<TaskProgressEntity>>

    @Query("SELECT * FROM task_progress")
    suspend fun getAllTaskProgress(): List<TaskProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskProgress(entity: TaskProgressEntity)

    @Query("SELECT COUNT(*) FROM task_progress WHERE isCompleted = 1")
    suspend fun countCompletedTasks(): Int

    @Query("SELECT COALESCE(SUM(xpAwarded), 0) FROM task_progress")
    suspend fun sumAwardedXp(): Int

    @Query("DELETE FROM task_progress")
    suspend fun clearAll()
}

@Dao
interface LearningStatsDao {
    @Query("SELECT * FROM learning_stats WHERE id = 1 LIMIT 1")
    suspend fun getStats(): LearningStatsEntity?

    @Query("SELECT * FROM learning_stats WHERE id = 1 LIMIT 1")
    fun observeStats(): Flow<LearningStatsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStats(stats: LearningStatsEntity)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    suspend fun getAllProjects(): List<ProjectRecordEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProject(id: String): ProjectRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectRecordEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY lastOpenedAt DESC")
    suspend fun getFilesForProject(projectId: String): List<ProjectFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: ProjectFileEntity)
}

@Dao
interface TerminalHistoryDao {
    @Query("SELECT * FROM terminal_history ORDER BY executedAt DESC LIMIT 1")
    suspend fun getLatestExecution(): TerminalHistoryEntity?

    @Query("SELECT * FROM terminal_history ORDER BY executedAt DESC LIMIT :limit")
    suspend fun getRecentExecutions(limit: Int = 20): List<TerminalHistoryEntity>

    @Insert
    suspend fun insertExecution(entry: TerminalHistoryEntity)
}

/**
 * Transaction-safe repository helper preventing duplicate XP awards and silent resets.
 */
class ProgressRepository(
    private val db: PyMentorDatabase
) {
    private val taskDao = db.taskProgressDao()
    private val statsDao = db.learningStatsDao()

    suspend fun getOrInitStats(): LearningStatsEntity {
        return statsDao.getStats() ?: LearningStatsEntity().also { statsDao.upsertStats(it) }
    }

    suspend fun recordLessonCompleted(completedLessonsCount: Int): LearningStatsEntity {
        return db.runInTransactionCompat {
            val now = System.currentTimeMillis()
            val todayEpoch = now / 86_400_000L
            val prevStats = statsDao.getStats() ?: LearningStatsEntity()
            val nextStreak = when {
                prevStats.lastActiveDayEpoch == 0L -> 1
                prevStats.lastActiveDayEpoch == todayEpoch -> prevStats.currentStreak.coerceAtLeast(1)
                prevStats.lastActiveDayEpoch == todayEpoch - 1L -> prevStats.currentStreak + 1
                else -> 1
            }
            val updated = prevStats.copy(
                lessonsCompleted = maxOf(prevStats.lessonsCompleted, completedLessonsCount),
                currentStreak = nextStreak,
                lastActiveDayEpoch = todayEpoch,
                updatedAt = now
            )
            statsDao.upsertStats(updated)
            updated
        }
    }

    suspend fun saveTaskCodeDraft(taskId: String, taskTitle: String, code: String) {
        val existing = taskDao.getTaskProgress(taskId)
        val updated = (existing ?: TaskProgressEntity(taskId = taskId, taskTitle = taskTitle)).copy(
            taskTitle = taskTitle,
            userCode = code,
            updatedAt = System.currentTimeMillis()
        )
        taskDao.upsertTaskProgress(updated)
    }

    suspend fun recordHintRevealed(taskId: String, taskTitle: String) {
        db.runInTransactionCompat {
            val existing = taskDao.getTaskProgress(taskId) ?: TaskProgressEntity(taskId = taskId, taskTitle = taskTitle)
            if (!existing.hintRevealed) {
                taskDao.upsertTaskProgress(
                    existing.copy(
                        hintRevealed = true,
                        hintCount = existing.hintCount + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                val stats = statsDao.getStats() ?: LearningStatsEntity()
                statsDao.upsertStats(
                    stats.copy(
                        hintsUsed = stats.hintsUsed + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun saveTaskTutorResponse(taskId: String, taskTitle: String, response: String) {
        val existing = taskDao.getTaskProgress(taskId) ?: TaskProgressEntity(taskId = taskId, taskTitle = taskTitle)
        taskDao.upsertTaskProgress(
            existing.copy(
                lastTutorResponse = response,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordTaskEvaluation(
        taskId: String,
        taskTitle: String,
        userCode: String,
        passed: Boolean,
        expectedOutput: String,
        actualOutput: String,
        feedbackMessage: String,
        taskXp: Int
    ): LearningStatsEntity {
        return db.runInTransactionCompat {
            val now = System.currentTimeMillis()
            val todayEpoch = now / 86_400_000L
            val existing = taskDao.getTaskProgress(taskId) ?: TaskProgressEntity(taskId = taskId, taskTitle = taskTitle)

            // Never award XP twice for an already-completed task
            val newlyCompleted = passed && !existing.isCompleted
            val xpToAward = if (newlyCompleted) taskXp else 0

            taskDao.upsertTaskProgress(
                existing.copy(
                    taskTitle = taskTitle,
                    userCode = userCode,
                    isCompleted = existing.isCompleted || passed,
                    completedAt = existing.completedAt ?: if (passed) now else null,
                    xpAwarded = existing.xpAwarded + xpToAward,
                    attemptsCount = existing.attemptsCount + 1,
                    lastTestPassed = passed,
                    expectedOutput = expectedOutput,
                    actualOutput = actualOutput,
                    feedbackMessage = feedbackMessage,
                    lastExecutedAt = now,
                    updatedAt = now
                )
            )

            val prevStats = statsDao.getStats() ?: LearningStatsEntity()
            val nextStreak = when {
                prevStats.lastActiveDayEpoch == 0L -> 1
                prevStats.lastActiveDayEpoch == todayEpoch -> prevStats.currentStreak.coerceAtLeast(1)
                prevStats.lastActiveDayEpoch == todayEpoch - 1L -> prevStats.currentStreak + 1
                else -> 1
            }
            val completedCount = taskDao.countCompletedTasks()
            val totalXp = taskDao.sumAwardedXp()

            val updatedStats = prevStats.copy(
                totalXp = totalXp,
                completedTasksCount = completedCount,
                currentStreak = nextStreak,
                lastActiveDayEpoch = todayEpoch,
                successfulTests = prevStats.successfulTests + if (passed) 1 else 0,
                failedAttempts = prevStats.failedAttempts + if (passed) 0 else 1,
                updatedAt = now
            )
            statsDao.upsertStats(updatedStats)
            updatedStats
        }
    }
}
