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
        TerminalHistoryEntity::class
    ],
    version = 1,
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

    suspend fun <R> runInTransactionCompat(block: suspend () -> R): R = withTransaction(block)

    companion object {
        @Volatile
        private var INSTANCE: PyMentorDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive schema evolution hook; preserves all user data
            }
        }

        fun getInstance(context: Context): PyMentorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PyMentorDatabase::class.java,
                    "pymentor_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
