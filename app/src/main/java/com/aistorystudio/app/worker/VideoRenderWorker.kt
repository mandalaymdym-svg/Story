package com.aistorystudio.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aistorystudio.app.core.database.dao.AudioTrackDao
import com.aistorystudio.app.core.database.dao.RenderJobDao
import com.aistorystudio.app.core.database.dao.SceneSoundEffectDao
import com.aistorystudio.app.core.database.dao.SubtitleSegmentDao
import com.aistorystudio.app.data.local.toDomain
import com.aistorystudio.app.domain.model.AudioTrackType
import com.aistorystudio.app.domain.model.RenderJobStatus
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import com.aistorystudio.app.domain.video.ExportManager
import com.aistorystudio.app.domain.video.VideoRenderEngine
import kotlinx.coroutines.flow.first

class VideoRenderWorker(
    appContext: Context,
    params: WorkerParameters,
    private val renderJobDao: RenderJobDao,
    private val videoRepository: VideoStudioRepository,
    private val subtitleDao: SubtitleSegmentDao,
    private val audioTrackDao: AudioTrackDao,
    private val sceneSfxDao: SceneSoundEffectDao,
    private val renderEngine: VideoRenderEngine,
    private val exportManager: ExportManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getLong(StudioWorkScheduler.KEY_JOB_ID, -1L)
        if (jobId <= 0L) return Result.failure()

        val job = renderJobDao.getById(jobId) ?: return Result.failure()
        if (job.status == RenderJobStatus.CANCELLED.name) return Result.success()

        val projectId = job.projectId
        val preset = renderJobDao.getPreset(projectId)?.toDomain() ?: RenderPresetConfig(projectId = projectId)
        val timeline = videoRepository.observeTimeline(projectId).first()
            .ifEmpty { videoRepository.syncAndRecalculateTimeline(projectId) }
        val subtitles = subtitleDao.getByProject(projectId).map { it.toDomain() }
        val allTracks = audioTrackDao.observeByProject(projectId).first().map { it.toDomain() }
        val bgmTracks = allTracks.filter { it.trackType == AudioTrackType.BGM }
        val sfxTracksById = allTracks.filter { it.trackType == AudioTrackType.SFX }.associateBy { it.id }
        val sfxBindings = sceneSfxDao.observeByProject(projectId).first().map { it.toDomain() }

        val outputFile = exportManager.newOutputMp4File(projectId, preset.exportResolution.name)
        val runningLogs = StringBuilder()

        val renderResult = renderEngine.renderProjectToMp4(
            context = applicationContext,
            projectId = projectId,
            timeline = timeline,
            subtitles = subtitles,
            bgmTracks = bgmTracks,
            sfxTracksById = sfxTracksById,
            sfxBindings = sfxBindings,
            preset = preset,
            outputFile = outputFile,
            onStageLog = { status, progress, message ->
                runningLogs.appendLine(message)
                renderJobDao.updateJobStateBlocking(
                    jobId = jobId,
                    status = status,
                    progress = progress,
                    logs = runningLogs.toString()
                )
            }
        )

        return renderResult.fold(
            onSuccess = { meta ->
                renderJobDao.updateJobState(
                    jobId = jobId,
                    status = RenderJobStatus.COMPLETED.name,
                    progress = 1.0f,
                    errorMessage = null,
                    logs = meta.logs,
                    outputPath = meta.outputFile.absolutePath,
                    durationMs = meta.durationMs,
                    fileSize = meta.fileSizeBytes,
                    completedAt = System.currentTimeMillis()
                )
                Result.success()
            },
            onFailure = { error ->
                renderJobDao.updateJobState(
                    jobId = jobId,
                    status = RenderJobStatus.FAILED.name,
                    progress = null,
                    errorMessage = error.message ?: "Video Render မအောင်မြင်ပါ။",
                    logs = runningLogs.appendLine("FAILED: ${error.message}").toString(),
                    outputPath = null,
                    durationMs = job.durationMs,
                    fileSize = 0L,
                    completedAt = System.currentTimeMillis()
                )
                Result.failure()
            }
        )
    }

    private fun RenderJobDao.updateJobStateBlocking(
        jobId: Long,
        status: String,
        progress: Float?,
        logs: String
    ) {
        kotlinx.coroutines.runBlocking {
            val current = getById(jobId) ?: return@runBlocking
            updateJobState(
                jobId = jobId,
                status = status,
                progress = progress,
                errorMessage = null,
                logs = logs,
                outputPath = current.outputPath,
                durationMs = current.durationMs,
                fileSize = current.fileSize,
                completedAt = null
            )
        }
    }
}
