package com.aistorystudio.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.core.database.dao.AudioGenerationJobDao
import com.aistorystudio.app.core.database.dao.SceneAudioDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.entity.SceneAudioEntity
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.AudioJobStatus
import com.aistorystudio.app.domain.provider.TextToSpeechProvider
import com.aistorystudio.app.domain.provider.TtsGenerationRequest
import com.aistorystudio.app.domain.provider.TtsGenerationResult
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository

class TtsGenerationWorker(
    appContext: Context,
    params: WorkerParameters,
    private val audioJobDao: AudioGenerationJobDao,
    private val sceneDao: SceneDao,
    private val sceneAudioDao: SceneAudioDao,
    private val ttsProvider: TextToSpeechProvider,
    private val settingsRepository: ProviderSettingsRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getLong(StudioWorkScheduler.KEY_JOB_ID, -1L)
        if (jobId <= 0L) return Result.failure()

        val job = audioJobDao.getById(jobId) ?: return Result.failure()
        if (job.status == AudioJobStatus.CANCELLED.name) return Result.success()

        val scene = sceneDao.getById(job.sceneId)
        if (scene == null || scene.narration.isBlank()) {
            audioJobDao.updateStatus(jobId, AudioJobStatus.FAILED.name, "ဇာတ်ဝင်ခန်း သို့မဟုတ် Narration စာသား မတွေ့ရှိပါ။", System.currentTimeMillis())
            return Result.failure()
        }

        audioJobDao.updateStatus(jobId, AudioJobStatus.RUNNING.name, null, null)

        val hfToken = settingsRepository.getSecret(AiProviderId.HUGGING_FACE)
        val req = TtsGenerationRequest(
            text = scene.narration,
            voiceId = job.voiceId,
            speakingRate = job.speakingRate,
            requestTag = "audio_job_$jobId"
        )

        return when (val result = ttsProvider.generateSpeech(req, hfToken)) {
            is TtsGenerationResult.Success -> {
                try {
                    val meta = StudioAudioStorage.saveNarrationAudioBytes(
                        context = applicationContext,
                        projectId = job.projectId,
                        sceneId = job.sceneId,
                        bytes = result.audioBytes
                    )
                    val existingPrimary = sceneAudioDao.getPrimaryForScene(job.sceneId)
                    sceneAudioDao.insert(
                        SceneAudioEntity(
                            projectId = job.projectId,
                            sceneId = job.sceneId,
                            narrationText = scene.narration,
                            localAudioPath = meta.file.absolutePath,
                            providerName = result.providerName,
                            voiceId = result.voiceId,
                            actualDurationMs = meta.durationMs,
                            sampleRate = meta.sampleRate,
                            channelCount = meta.channelCount,
                            audioFormat = meta.audioFormat,
                            fileSize = meta.fileSizeBytes,
                            status = "READY",
                            isApproved = false,
                            isPrimary = existingPrimary == null,
                            volume = 1.0f
                        )
                    )
                    if (existingPrimary == null && meta.durationMs > 0L) {
                        sceneDao.update(scene.copy(actualAudioDurationMs = meta.durationMs))
                    }
                    audioJobDao.updateStatus(jobId, AudioJobStatus.COMPLETED.name, null, System.currentTimeMillis())
                    Result.success()
                } catch (e: Throwable) {
                    audioJobDao.updateStatus(
                        jobId,
                        AudioJobStatus.FAILED.name,
                        e.message ?: "အသံဖိုင် သိမ်းဆည်းမှု မအောင်မြင်ပါ။",
                        System.currentTimeMillis()
                    )
                    Result.failure()
                }
            }
            is TtsGenerationResult.Failure -> {
                audioJobDao.updateStatus(jobId, AudioJobStatus.FAILED.name, result.error.userMessageMy, System.currentTimeMillis())
                Result.failure()
            }
        }
    }
}
