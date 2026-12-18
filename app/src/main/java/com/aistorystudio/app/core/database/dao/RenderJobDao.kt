package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aistorystudio.app.core.database.entity.RenderJobEntity
import com.aistorystudio.app.core.database.entity.RenderPresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RenderJobDao {

    @Query("SELECT * FROM render_jobs WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<RenderJobEntity>>

    @Query("SELECT * FROM render_jobs WHERE projectId = :projectId AND status IN ('WAITING', 'PREPARING', 'RENDERING', 'FINALIZING') LIMIT 1")
    suspend fun findActiveRenderJob(projectId: Long): RenderJobEntity?

    @Query("SELECT * FROM render_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getById(jobId: Long): RenderJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: RenderJobEntity): Long

    @Query("UPDATE render_jobs SET workRequestId = :workRequestId WHERE id = :jobId")
    suspend fun updateWorkRequestId(jobId: Long, workRequestId: String)

    @Query(
        "UPDATE render_jobs SET status = :status, progress = :progress, errorMessage = :errorMessage, " +
            "renderLogs = :logs, outputPath = :outputPath, durationMs = :durationMs, fileSize = :fileSize, completedAt = :completedAt " +
            "WHERE id = :jobId"
    )
    suspend fun updateJobState(
        jobId: Long,
        status: String,
        progress: Float?,
        errorMessage: String?,
        logs: String,
        outputPath: String?,
        durationMs: Long,
        fileSize: Long,
        completedAt: Long?
    )

    @Query("UPDATE render_jobs SET status = 'WAITING', progress = NULL WHERE status IN ('PREPARING', 'RENDERING', 'FINALIZING')")
    suspend fun resetInterruptedRenderJobsToWaiting(): Int

    @Query("UPDATE render_jobs SET status = 'CANCELLED', completedAt = :completedAt WHERE id = :jobId AND status IN ('WAITING', 'PREPARING', 'RENDERING', 'FINALIZING')")
    suspend fun markCancelled(jobId: Long, completedAt: Long)

    @Query("SELECT * FROM render_presets WHERE projectId = :projectId LIMIT 1")
    fun observePreset(projectId: Long): Flow<RenderPresetEntity?>

    @Query("SELECT * FROM render_presets WHERE projectId = :projectId LIMIT 1")
    suspend fun getPreset(projectId: Long): RenderPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: RenderPresetEntity): Long
}
