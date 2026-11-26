package com.pymentor.ai.core.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class LocalModelStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    INSTALLED,
    CORRUPTED,
    ERROR
}

@Entity(tableName = "local_models")
data class LocalModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val fileName: String,
    val filePath: String,
    val totalSizeBytes: Long,
    val downloadedBytes: Long,
    val sha256: String,
    val status: LocalModelStatus,
    val isActive: Boolean = false,
    val downloadUrl: String,
    val installedAt: Long = 0L
)

@Dao
interface ModelDao {
    @Query("SELECT * FROM local_models")
    fun getAllModels(): Flow<List<LocalModelEntity>>

    @Query("SELECT * FROM local_models WHERE id = :id LIMIT 1")
    suspend fun getModelById(id: String): LocalModelEntity?

    @Query("SELECT * FROM local_models WHERE isActive = 1 LIMIT 1")
    fun getActiveModel(): Flow<LocalModelEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(model: LocalModelEntity)

    @Query("UPDATE local_models SET isActive = CASE WHEN id = :modelId THEN 1 ELSE 0 END")
    suspend fun setActiveModel(modelId: String)

    @Query("DELETE FROM local_models WHERE id = :id")
    suspend fun deleteModel(id: String)
}
