package com.pymentor.ai.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

object MissionTypes {
    const val COMPLETE_LESSON = "COMPLETE_LESSON"
    const val COMPLETE_TASKS = "COMPLETE_TASKS"
    const val RUN_IDE = "RUN_IDE"
    const val ASK_AI = "ASK_AI"
    const val REVIEW_WEAK_TOPIC = "REVIEW_WEAK_TOPIC"
    const val COMPLETE_QUIZ = "COMPLETE_QUIZ"
}

@Entity(tableName = "daily_missions")
data class DailyMissionEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val type: String,
    val title: String,
    val description: String,
    val difficulty: String,
    val progress: Int = 0,
    val target: Int = 1,
    val xpReward: Int = 20,
    val isCompleted: Boolean = false,
    val xpAwarded: Boolean = false,
    val targetTopic: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(tableName = "topic_mastery")
data class TopicMasteryEntity(
    @PrimaryKey val topic: String,
    val attempts: Int = 0,
    val failures: Int = 0,
    val completions: Int = 0,
    val lastPracticedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val dateKey: String,
    val dailyXp: Int = 0,
    val minutesLearned: Int = 0,
    val lessonsDone: Int = 0,
    val tasksDone: Int = 0,
    val ideRuns: Int = 0,
    val aiQueries: Int = 0,
    val missionsDone: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface DailyMissionDao {
    @Query("SELECT * FROM daily_missions WHERE dateKey = :dateKey ORDER BY createdAt ASC")
    suspend fun getMissionsForDate(dateKey: String): List<DailyMissionEntity>

    @Query("SELECT * FROM daily_missions WHERE dateKey = :dateKey ORDER BY createdAt ASC")
    fun observeMissionsForDate(dateKey: String): Flow<List<DailyMissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMission(mission: DailyMissionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissions(missions: List<DailyMissionEntity>)

    @Query("DELETE FROM daily_missions WHERE dateKey != :currentDateKey")
    suspend fun deleteOldMissions(currentDateKey: String)

    @Query("DELETE FROM daily_missions")
    suspend fun clearAll()
}

@Dao
interface TopicMasteryDao {
    @Query("SELECT * FROM topic_mastery ORDER BY failures DESC, attempts ASC")
    suspend fun getAllTopics(): List<TopicMasteryEntity>

    @Query("SELECT * FROM topic_mastery WHERE topic = :topic LIMIT 1")
    suspend fun getTopic(topic: String): TopicMasteryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTopic(entity: TopicMasteryEntity)

    @Query("DELETE FROM topic_mastery")
    suspend fun clearAll()
}

@Dao
interface DailyActivityDao {
    @Query("SELECT * FROM daily_activity WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getActivity(dateKey: String): DailyActivityEntity?

    @Query("SELECT * FROM daily_activity ORDER BY dateKey DESC LIMIT 7")
    suspend fun getRecentActivity(): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(entity: DailyActivityEntity)

    @Query("DELETE FROM daily_activity")
    suspend fun clearAll()
}

/**
 * Deterministic offline-first daily mission, topic mastery, and daily activity repository.
 * Guarantees XP is awarded at most once per mission, respects local timezone rollover,
 * and never resets completed missions within the same day.
 */
class MissionAndLearningRepository(
    private val db: PyMentorDatabase
) {
    private val missionDao = db.dailyMissionDao()
    private val topicDao = db.topicMasteryDao()
    private val activityDao = db.dailyActivityDao()
    private val statsDao = db.learningStatsDao()

    fun currentDateKey(): String = LocalDate.now().toString()

    suspend fun getOrGenerateTodayMissions(
        completedLessonCount: Int,
        totalLessonsCount: Int,
        completedTaskCount: Int,
        totalTasksCount: Int,
        currentModuleTitle: String,
        currentLessonTitle: String,
        skillLevel: String
    ): List<DailyMissionEntity> {
        val today = currentDateKey()
        return db.runInTransactionCompat {
            val existing = missionDao.getMissionsForDate(today)
            if (existing.size == 3) {
                return@runInTransactionCompat existing
            }
            // Clean up expired missions from prior days without touching completed history in daily_activity
            missionDao.deleteOldMissions(today)

            val weakTopic = topicDao.getAllTopics()
                .firstOrNull { it.failures >= 2 }
                ?.topic

            val now = System.currentTimeMillis()
            val generated = mutableListOf<DailyMissionEntity>()

            // Mission 1: Lesson or Weak Topic review
            if (weakTopic != null) {
                generated += DailyMissionEntity(
                    id = "${today}_weak",
                    dateKey = today,
                    type = MissionTypes.REVIEW_WEAK_TOPIC,
                    title = "Strengthen $weakTopic",
                    description = "Review or pass a challenge in $weakTopic to clear recent mistakes.",
                    difficulty = "Medium",
                    progress = 0,
                    target = 1,
                    xpReward = 25,
                    targetTopic = weakTopic,
                    createdAt = now
                )
            } else if (completedLessonCount < totalLessonsCount) {
                generated += DailyMissionEntity(
                    id = "${today}_lesson",
                    dateKey = today,
                    type = MissionTypes.COMPLETE_LESSON,
                    title = "Complete 1 Python Lesson",
                    description = "Continue '$currentLessonTitle' in $currentModuleTitle.",
                    difficulty = "Easy",
                    progress = 0,
                    target = 1,
                    xpReward = 20,
                    createdAt = now
                )
            } else {
                generated += DailyMissionEntity(
                    id = "${today}_quiz",
                    dateKey = today,
                    type = MissionTypes.COMPLETE_QUIZ,
                    title = "Pass 1 Knowledge Check",
                    description = "Answer a lesson quiz correctly to keep concepts sharp.",
                    difficulty = "Easy",
                    progress = 0,
                    target = 1,
                    xpReward = 20,
                    createdAt = now + 1
                )
            }

            // Mission 2: Coding task or IDE practice
            if (completedTaskCount < totalTasksCount) {
                val taskTarget = if (skillLevel.equals("Advanced", ignoreCase = true) && totalTasksCount - completedTaskCount >= 2) 2 else 1
                generated += DailyMissionEntity(
                    id = "${today}_tasks",
                    dateKey = today,
                    type = MissionTypes.COMPLETE_TASKS,
                    title = if (taskTarget == 2) "Solve 2 Coding Tasks" else "Solve 1 Coding Task",
                    description = "Write Python code and pass all test cases in Tasks.",
                    difficulty = if (taskTarget == 2) "Hard" else "Medium",
                    progress = 0,
                    target = taskTarget,
                    xpReward = if (taskTarget == 2) 35 else 25,
                    createdAt = now + 2
                )
            } else {
                generated += DailyMissionEntity(
                    id = "${today}_ide_extra",
                    dateKey = today,
                    type = MissionTypes.RUN_IDE,
                    title = "Run 2 Python Scripts",
                    description = "Experiment in the Code IDE and execute 2 programs.",
                    difficulty = "Easy",
                    progress = 0,
                    target = 2,
                    xpReward = 20,
                    createdAt = now + 2
                )
            }

            // Mission 3: IDE run or AI Mentor interaction (distinct type from Mission 1 & 2)
            val hasIdeMission = generated.any { it.type == MissionTypes.RUN_IDE }
            if (!hasIdeMission) {
                generated += DailyMissionEntity(
                    id = "${today}_ide",
                    dateKey = today,
                    type = MissionTypes.RUN_IDE,
                    title = "Run 2 Programs in IDE",
                    description = "Test your Python ideas directly in the offline Code tab.",
                    difficulty = "Easy",
                    progress = 0,
                    target = 2,
                    xpReward = 15,
                    createdAt = now + 3
                )
            } else {
                generated += DailyMissionEntity(
                    id = "${today}_ai",
                    dateKey = today,
                    type = MissionTypes.ASK_AI,
                    title = "Ask JARVIS 1 Question",
                    description = "Use Explain, Hint, or Debug in the AI Mentor tab.",
                    difficulty = "Easy",
                    progress = 0,
                    target = 1,
                    xpReward = 15,
                    createdAt = now + 3
                )
            }

            missionDao.upsertMissions(generated)
            generated
        }
    }

    suspend fun getOrInitTodayActivity(): DailyActivityEntity {
        val today = currentDateKey()
        return activityDao.getActivity(today) ?: DailyActivityEntity(dateKey = today).also {
            activityDao.upsertActivity(it)
        }
    }

    suspend fun getAllTopicMastery(): List<TopicMasteryEntity> = topicDao.getAllTopics()

    suspend fun recordStudyMinutes(minutesDelta: Int): DailyActivityEntity {
        if (minutesDelta <= 0) return getOrInitTodayActivity()
        val today = currentDateKey()
        return db.runInTransactionCompat {
            val prev = activityDao.getActivity(today) ?: DailyActivityEntity(dateKey = today)
            val updated = prev.copy(
                minutesLearned = prev.minutesLearned + minutesDelta,
                updatedAt = System.currentTimeMillis()
            )
            activityDao.upsertActivity(updated)
            updated
        }
    }

    suspend fun onLessonCompleted(topic: String): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        return recordAction(
            topic = topic,
            passed = true,
            missionTypes = setOf(MissionTypes.COMPLETE_LESSON, MissionTypes.REVIEW_WEAK_TOPIC),
            lessonDelta = 1
        )
    }

    suspend fun onQuizAnswered(topic: String, isCorrect: Boolean): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        return recordAction(
            topic = topic,
            passed = isCorrect,
            missionTypes = if (isCorrect) setOf(MissionTypes.COMPLETE_QUIZ, MissionTypes.REVIEW_WEAK_TOPIC) else emptySet()
        )
    }

    suspend fun onTaskCompleted(topic: String, passed: Boolean, taskXpAwarded: Int): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        return recordAction(
            topic = topic,
            passed = passed,
            missionTypes = if (passed) setOf(MissionTypes.COMPLETE_TASKS, MissionTypes.REVIEW_WEAK_TOPIC) else emptySet(),
            taskDelta = if (passed) 1 else 0,
            directXp = taskXpAwarded
        )
    }

    suspend fun onIdeRun(): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        return recordAction(
            topic = null,
            passed = true,
            missionTypes = setOf(MissionTypes.RUN_IDE),
            ideDelta = 1
        )
    }

    suspend fun onAiQuery(): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        return recordAction(
            topic = null,
            passed = true,
            missionTypes = setOf(MissionTypes.ASK_AI),
            aiDelta = 1
        )
    }

    private suspend fun recordAction(
        topic: String?,
        passed: Boolean,
        missionTypes: Set<String>,
        lessonDelta: Int = 0,
        taskDelta: Int = 0,
        ideDelta: Int = 0,
        aiDelta: Int = 0,
        directXp: Int = 0
    ): Pair<List<DailyMissionEntity>, DailyActivityEntity> {
        val today = currentDateKey()
        val now = System.currentTimeMillis()
        return db.runInTransactionCompat {
            if (!topic.isNullOrBlank()) {
                val existingTopic = topicDao.getTopic(topic) ?: TopicMasteryEntity(topic = topic)
                topicDao.upsertTopic(
                    existingTopic.copy(
                        attempts = existingTopic.attempts + 1,
                        failures = existingTopic.failures + if (passed) 0 else 1,
                        completions = existingTopic.completions + if (passed) 1 else 0,
                        lastPracticedAt = now
                    )
                )
            }

            var bonusMissionXp = 0
            var newlyCompletedMissions = 0
            val missions = missionDao.getMissionsForDate(today).map { m ->
                val topicMatches = m.type != MissionTypes.REVIEW_WEAK_TOPIC ||
                    m.targetTopic.isBlank() ||
                    m.targetTopic.equals(topic, ignoreCase = true)
                if (!m.isCompleted && m.type in missionTypes && topicMatches) {
                    val nextProg = (m.progress + 1).coerceAtMost(m.target)
                    val done = nextProg >= m.target
                    val awardNow = done && !m.xpAwarded
                    if (awardNow) {
                        bonusMissionXp += m.xpReward
                        newlyCompletedMissions += 1
                    }
                    m.copy(
                        progress = nextProg,
                        isCompleted = done,
                        xpAwarded = m.xpAwarded || awardNow,
                        completedAt = if (done) now else null
                    )
                } else {
                    m
                }
            }
            if (missions.isNotEmpty()) {
                missionDao.upsertMissions(missions)
            }

            if (bonusMissionXp > 0) {
                val stats = statsDao.getStats() ?: LearningStatsEntity()
                statsDao.upsertStats(
                    stats.copy(
                        totalXp = stats.totalXp + bonusMissionXp,
                        updatedAt = now
                    )
                )
            }

            val prevAct = activityDao.getActivity(today) ?: DailyActivityEntity(dateKey = today)
            val updatedAct = prevAct.copy(
                dailyXp = prevAct.dailyXp + directXp + bonusMissionXp,
                lessonsDone = prevAct.lessonsDone + lessonDelta,
                tasksDone = prevAct.tasksDone + taskDelta,
                ideRuns = prevAct.ideRuns + ideDelta,
                aiQueries = prevAct.aiQueries + aiDelta,
                missionsDone = missions.count { it.isCompleted },
                updatedAt = now
            )
            activityDao.upsertActivity(updatedAct)
            missions to updatedAct
        }
    }

    suspend fun resetAllProgress() {
        db.runInTransactionCompat {
            missionDao.clearAll()
            topicDao.clearAll()
            activityDao.clearAll()
            statsDao.upsertStats(LearningStatsEntity())
        }
    }
}
