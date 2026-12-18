package com.aistorystudio.app.domain.repository

import android.net.Uri
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.RenderJobRecord
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.TimelineSceneItem
import com.aistorystudio.app.domain.model.TransitionPreset
import kotlinx.coroutines.flow.Flow

interface VideoStudioRepository {
    fun observeTimeline(projectId: Long): Flow<List<TimelineSceneItem>>
    fun observeSubtitles(projectId: Long): Flow<List<SubtitleSegment>>
    fun observeRenderPreset(projectId: Long): Flow<RenderPresetConfig>
    fun observeRenderJobs(projectId: Long): Flow<List<RenderJobRecord>>

    suspend fun syncAndRecalculateTimeline(projectId: Long): List<TimelineSceneItem>
    suspend fun updateTimelineItem(item: TimelineSceneItem)
    suspend fun applyTransitionToAll(projectId: Long, transition: TransitionPreset)
    suspend fun applyMotionToAll(projectId: Long, motion: MotionPreset)

    suspend fun generateAutoSubtitles(projectId: Long): List<SubtitleSegment>
    suspend fun updateSubtitleSegment(segment: SubtitleSegment)

    suspend fun saveRenderPreset(config: RenderPresetConfig)

    suspend fun enqueueRenderJob(projectId: Long): Result<Long>
    suspend fun cancelRenderJob(jobId: Long)
    suspend fun exportMp4ToUserUri(sourcePath: String, destinationUri: Uri): Result<Unit>
    suspend fun recoverInterruptedRenderJobs()
}
