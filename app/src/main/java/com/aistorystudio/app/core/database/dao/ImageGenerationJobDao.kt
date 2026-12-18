package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aistorystudio.app.core.database.entity.ImageGenerationJobEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageGenerationJobDao {

    @Query("SELECT * FROM image_generation_jobs WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<ImageGenerationJobEntity>>

    @Query(
        "SELECT * FROM image_generation_jobs WHERE sceneId = :sceneId AND jobType = 'SCENE_IMAGE' " +
            "AND status IN ('PENDING', 'RUNNING') LIMIT 1"
    )
    suspend fun findActiveSceneJob(sceneId: Long): ImageGenerationJobEntity?

    @Query(
        "SELECT * FROM image_generation_jobs WHERE characterId = :characterId AND jobType = 'CHARACTER_REFERENCE' " +
            "AND status IN ('PENDING', 'RUNNING') LIMIT 1"
    )
    suspend fun findActiveCharacterJob(characterId: Long): ImageGenerationJobEntity?

    @Query("SELECT * FROM image_generation_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getById(jobId: Long): ImageGenerationJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: ImageGenerationJobEntity): Long

    @Query(
        "UPDATE image_generation_jobs SET status = :status, errorMessage = :errorMessage, completedAt = :completedAt WHERE id = :jobId"
    )
    suspend fun updateStatus(jobId: Long, status: String, errorMessage: String?, completedAt: Long?)

    @Query(
        "UPDATE image_generation_jobs SET workRequestId = :workRequestId WHERE id = :jobId"
    )
    suspend fun updateWorkRequestId(jobId: Long, workRequestId: String)

    @Query(
        "UPDATE image_generation_jobs SET status = 'PENDING', errorMessage = NULL WHERE status = 'RUNNING'"
    )
    suspend fun resetInterruptedRunningJobsToPending(): Int

    @Query(
        "UPDATE image_generation_jobs SET status = 'CANCELLED', completedAt = :completedAt " +
            "WHERE id = :jobId AND status IN ('PENDING', 'RUNNING')"
    )
    suspend fun markCancelled(jobId: Long, completedAt: Long)
}
