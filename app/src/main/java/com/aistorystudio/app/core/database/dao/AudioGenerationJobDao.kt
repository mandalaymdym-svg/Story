package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aistorystudio.app.core.database.entity.AudioGenerationJobEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioGenerationJobDao {

    @Query("SELECT * FROM audio_generation_jobs WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<AudioGenerationJobEntity>>

    @Query("SELECT * FROM audio_generation_jobs WHERE sceneId = :sceneId AND status IN ('PENDING', 'RUNNING') LIMIT 1")
    suspend fun findActiveSceneJob(sceneId: Long): AudioGenerationJobEntity?

    @Query("SELECT * FROM audio_generation_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getById(jobId: Long): AudioGenerationJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: AudioGenerationJobEntity): Long

    @Query("UPDATE audio_generation_jobs SET workRequestId = :workRequestId WHERE id = :jobId")
    suspend fun updateWorkRequestId(jobId: Long, workRequestId: String)

    @Query("UPDATE audio_generation_jobs SET status = :status, errorMessage = :errorMessage, completedAt = :completedAt WHERE id = :jobId")
    suspend fun updateStatus(jobId: Long, status: String, errorMessage: String?, completedAt: Long?)

    @Query("UPDATE audio_generation_jobs SET status = 'PENDING', errorMessage = NULL WHERE status = 'RUNNING'")
    suspend fun resetInterruptedRunningJobsToPending(): Int

    @Query("UPDATE audio_generation_jobs SET status = 'CANCELLED', completedAt = :completedAt WHERE id = :jobId AND status IN ('PENDING', 'RUNNING')")
    suspend fun markCancelled(jobId: Long, completedAt: Long)
}
