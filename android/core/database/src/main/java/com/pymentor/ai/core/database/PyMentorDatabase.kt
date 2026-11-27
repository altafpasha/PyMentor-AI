package com.pymentor.ai.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase

class PyMentorTypeConverters {
    @TypeConverter
    fun fromModelStatus(status: LocalModelStatus): String = status.name

    @TypeConverter
    fun toModelStatus(value: String): LocalModelStatus =
        runCatching { LocalModelStatus.valueOf(value) }.getOrDefault(LocalModelStatus.NOT_DOWNLOADED)
}

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        LocalModelEntity::class,
        TaskProgressEntity::class,
        LearningStatsEntity::class,
        ProjectRecordEntity::class,
        ProjectFileEntity::class,
        TerminalHistoryEntity::class,
        DailyMissionEntity::class,
        TopicMasteryEntity::class,
        DailyActivityEntity::class,
        CertificateEntity::class,
        LevelAssessmentEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(PyMentorTypeConverters::class)
abstract class PyMentorDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun modelDao(): ModelDao
    abstract fun taskProgressDao(): TaskProgressDao
    abstract fun learningStatsDao(): LearningStatsDao
    abstract fun projectDao(): ProjectDao
    abstract fun terminalHistoryDao(): TerminalHistoryDao
    abstract fun dailyMissionDao(): DailyMissionDao
    abstract fun topicMasteryDao(): TopicMasteryDao
    abstract fun dailyActivityDao(): DailyActivityDao
    abstract fun certificateDao(): CertificateDao
    abstract fun levelAssessmentDao(): LevelAssessmentDao

    suspend fun <R> runInTransactionCompat(block: suspend () -> R): R = withTransaction(block)

    companion object {
        @Volatile
        private var INSTANCE: PyMentorDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_missions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `dateKey` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `difficulty` TEXT NOT NULL,
                        `progress` INTEGER NOT NULL DEFAULT 0,
                        `target` INTEGER NOT NULL DEFAULT 1,
                        `xpReward` INTEGER NOT NULL DEFAULT 20,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `xpAwarded` INTEGER NOT NULL DEFAULT 0,
                        `targetTopic` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `completedAt` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `topic_mastery` (
                        `topic` TEXT NOT NULL PRIMARY KEY,
                        `attempts` INTEGER NOT NULL DEFAULT 0,
                        `failures` INTEGER NOT NULL DEFAULT 0,
                        `completions` INTEGER NOT NULL DEFAULT 0,
                        `lastPracticedAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_activity` (
                        `dateKey` TEXT NOT NULL PRIMARY KEY,
                        `dailyXp` INTEGER NOT NULL DEFAULT 0,
                        `minutesLearned` INTEGER NOT NULL DEFAULT 0,
                        `lessonsDone` INTEGER NOT NULL DEFAULT 0,
                        `tasksDone` INTEGER NOT NULL DEFAULT 0,
                        `ideRuns` INTEGER NOT NULL DEFAULT 0,
                        `aiQueries` INTEGER NOT NULL DEFAULT 0,
                        `missionsDone` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `certificates` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `certificateCode` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `studentName` TEXT NOT NULL,
                        `level` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `issueDate` INTEGER NOT NULL,
                        `finalScore` INTEGER NOT NULL,
                        `completedLessons` INTEGER NOT NULL,
                        `completedTasks` INTEGER NOT NULL,
                        `completedProjects` INTEGER NOT NULL,
                        `verificationUrl` TEXT,
                        `pdfPath` TEXT,
                        `status` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_certificates_level` ON `certificates` (`level`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `level_assessments` (
                        `level` TEXT NOT NULL PRIMARY KEY,
                        `bestScore` INTEGER NOT NULL,
                        `lastScore` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `passed` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PyMentorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PyMentorDatabase::class.java,
                    "pymentor_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
