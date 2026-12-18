package com.aistorystudio.app.data.repository

import android.content.Context
import android.net.Uri
import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.core.database.dao.AudioGenerationJobDao
import com.aistorystudio.app.core.database.dao.AudioTrackDao
import com.aistorystudio.app.core.database.dao.SceneAudioDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.dao.SceneSoundEffectDao
import com.aistorystudio.app.core.database.entity.AudioGenerationJobEntity
import com.aistorystudio.app.core.database.entity.AudioTrackEntity
import com.aistorystudio.app.core.database.entity.SceneSoundEffectEntity
import com.aistorystudio.app.data.local.toDomain
import com.aistorystudio.app.data.local.toEntity
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.AudioGenerationJobRecord
import com.aistorystudio.app.domain.model.AudioJobStatus
import com.aistorystudio.app.domain.model.AudioTimelineSegment
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.AudioTrackType
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.SfxCategory
import com.aistorystudio.app.domain.provider.TextToSpeechProvider
import com.aistorystudio.app.domain.provider.TtsAvailabilityResult
import com.aistorystudio.app.domain.repository.AudioStudioRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.worker.StudioWorkScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class AudioStudioRepositoryImpl(
    private val context: Context,
    private val sceneDao: SceneDao,
    private val sceneAudioDao: SceneAudioDao,
    private val audioTrackDao: AudioTrackDao,
    private val sceneSoundEffectDao: SceneSoundEffectDao,
    private val audioJobDao: AudioGenerationJobDao,
    private val ttsProvider: TextToSpeechProvider,
    private val settingsRepository: ProviderSettingsRepository,
    private val workScheduler: StudioWorkScheduler
) : AudioStudioRepository {

    override fun observeSceneAudio(projectId: Long): Flow<List<SceneAudioCandidate>> =
        sceneAudioDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeAudioTracks(projectId: Long): Flow<List<AudioTrackItem>> =
        audioTrackDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeSceneSfx(projectId: Long): Flow<List<SceneSoundEffectBinding>> =
        sceneSoundEffectDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeAudioJobs(projectId: Long): Flow<List<AudioGenerationJobRecord>> =
        audioJobDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun inspectTtsAvailability(): TtsAvailabilityResult {
        val hfToken = settingsRepository.getSecret(AiProviderId.HUGGING_FACE)
        return ttsProvider.checkAvailability(hfToken)
    }

    override suspend fun enqueueSceneSpeechGeneration(
        projectId: Long,
        sceneId: Long,
        voiceId: String,
        speakingRate: Float,
        confirmOverwriteApproved: Boolean
    ): Result<Long> {
        val activeJob = audioJobDao.findActiveSceneJob(sceneId)
        if (activeJob != null) {
            return Result.failure(IllegalStateException("ဤအခန်းအတွက် မြန်မာအသံထုတ်လုပ်မှု လုပ်ဆောင်နေဆဲဖြစ်ပါသည်။"))
        }
        val existingApproved = sceneAudioDao.getPrimaryForScene(sceneId)
        if (existingApproved?.isApproved == true && !confirmOverwriteApproved) {
            return Result.failure(IllegalStateException("အတည်ပြုပြီး အသံဖိုင်ရှိနေပါသည်။ ထပ်မံထုတ်လုပ်ရန် အတည်ပြုချက်ပေးပါ။"))
        }
        val scene = sceneDao.getById(sceneId)
            ?: return Result.failure(IllegalStateException("ဇာတ်ဝင်ခန်း မတွေ့ရှိပါ။"))
        if (scene.narration.isBlank()) {
            return Result.failure(IllegalArgumentException("ဤအခန်းတွင် Narration စာသား ဗလာဖြစ်နေပါသည်။"))
        }
        val jobId = audioJobDao.insert(
            AudioGenerationJobEntity(
                projectId = projectId,
                sceneId = sceneId,
                voiceId = voiceId.ifBlank { "shoon" },
                speakingRate = speakingRate.coerceIn(0.7f, 1.4f),
                providerName = ttsProvider.providerName,
                status = AudioJobStatus.PENDING.name
            )
        )
        val reqId = workScheduler.enqueueTtsJob(jobId)
        audioJobDao.updateWorkRequestId(jobId, reqId)
        return Result.success(jobId)
    }

    override suspend fun enqueueAllPendingSpeech(
        projectId: Long,
        voiceId: String,
        speakingRate: Float
    ): Result<Int> {
        val scenes = sceneDao.getByProject(projectId).sortedBy { it.sceneNumber }
        var count = 0
        scenes.forEach { scene ->
            if (scene.narration.isNotBlank()) {
                val primary = sceneAudioDao.getPrimaryForScene(scene.id)
                if (primary == null || !primary.isApproved) {
                    val res = enqueueSceneSpeechGeneration(
                        projectId = projectId,
                        sceneId = scene.id,
                        voiceId = voiceId,
                        speakingRate = speakingRate,
                        confirmOverwriteApproved = false
                    )
                    if (res.isSuccess) count++
                }
            }
        }
        return Result.success(count)
    }

    override suspend fun approveSceneAudio(sceneId: Long, audioId: Long, projectId: Long) {
        sceneAudioDao.approvePrimaryAudio(sceneId, audioId)
        val audio = sceneAudioDao.getById(audioId) ?: return
        val scene = sceneDao.getById(sceneId) ?: return
        if (audio.actualDurationMs > 0L) {
            sceneDao.update(scene.copy(actualAudioDurationMs = audio.actualDurationMs))
        }
    }

    override suspend fun deleteSceneAudio(audioId: Long) {
        sceneAudioDao.getById(audioId)?.let { audio ->
            runCatching { File(audio.localAudioPath).delete() }
        }
        sceneAudioDao.deleteById(audioId)
    }

    override suspend fun importBackgroundMusic(
        projectId: Long,
        uri: Uri,
        displayName: String
    ): Result<AudioTrackItem> = runCatching {
        val meta = StudioAudioStorage.importAudioFromUri(context, uri, projectId, isMusic = true)
        val entity = AudioTrackEntity(
            projectId = projectId,
            trackType = AudioTrackType.BGM.name,
            category = SfxCategory.AMBIENT.name,
            localPath = meta.file.absolutePath,
            displayName = displayName.ifBlank { meta.file.nameWithoutExtension },
            sourceLicenseInfo = "User Imported Audio",
            durationMs = meta.durationMs,
            startPositionMs = 0L,
            endPositionMs = 0L,
            volume = 0.22f, // Kept politely quieter beneath narration
            fadeInMs = 1000L,
            fadeOutMs = 1500L,
            isLooping = true,
            isMuted = false
        )
        val id = audioTrackDao.insert(entity)
        entity.copy(id = id).toDomain()
    }

    override suspend fun importSoundEffect(
        projectId: Long,
        uri: Uri,
        displayName: String,
        category: SfxCategory
    ): Result<AudioTrackItem> = runCatching {
        val meta = StudioAudioStorage.importAudioFromUri(context, uri, projectId, isMusic = false)
        val entity = AudioTrackEntity(
            projectId = projectId,
            trackType = AudioTrackType.SFX.name,
            category = category.name,
            localPath = meta.file.absolutePath,
            displayName = displayName.ifBlank { meta.file.nameWithoutExtension },
            sourceLicenseInfo = "User Imported SFX",
            durationMs = meta.durationMs,
            volume = 0.60f,
            fadeInMs = 100L,
            fadeOutMs = 200L,
            isLooping = false,
            isMuted = false
        )
        val id = audioTrackDao.insert(entity)
        entity.copy(id = id).toDomain()
    }

    override suspend fun updateAudioTrack(track: AudioTrackItem) {
        audioTrackDao.update(track.toEntity())
    }

    override suspend fun deleteAudioTrack(trackId: Long) {
        audioTrackDao.getById(trackId)?.let { runCatching { File(it.localPath).delete() } }
        audioTrackDao.deleteById(trackId)
    }

    override suspend fun assignSfxToScene(
        projectId: Long,
        sceneId: Long,
        audioTrackId: Long,
        positionMs: Long
    ): Long {
        return sceneSoundEffectDao.insert(
            SceneSoundEffectEntity(
                projectId = projectId,
                sceneId = sceneId,
                audioTrackId = audioTrackId,
                timelinePositionMs = positionMs.coerceAtLeast(0L),
                volume = 0.60f,
                enabled = true
            )
        )
    }

    override suspend fun updateSfxBinding(binding: SceneSoundEffectBinding) {
        sceneSoundEffectDao.update(binding.toEntity())
    }

    override suspend fun deleteSfxBinding(bindingId: Long) {
        sceneSoundEffectDao.deleteById(bindingId)
    }

    override suspend fun buildAudioTimeline(projectId: Long): List<AudioTimelineSegment> {
        val scenes = sceneDao.getByProject(projectId).sortedBy { it.sceneNumber }
        var cursorMs = 0L
        return scenes.mapNotNull { scene ->
            val primary = sceneAudioDao.getPrimaryForScene(scene.id) ?: return@mapNotNull null
            val dur = primary.actualDurationMs.coerceAtLeast(500L)
            val start = cursorMs
            val end = start + dur
            cursorMs = end
            AudioTimelineSegment(
                sceneId = scene.id,
                sceneNumber = scene.sceneNumber,
                localAudioPath = primary.localAudioPath,
                actualDurationMs = dur,
                timelineStartMs = start,
                timelineEndMs = end,
                voiceProvider = primary.providerName,
                voiceId = primary.voiceId,
                isApproved = primary.isApproved,
                volume = primary.volume,
                generatedAt = primary.createdAt
            )
        }
    }

    override suspend fun cancelAudioJob(jobId: Long) {
        audioJobDao.getById(jobId)?.let { job ->
            workScheduler.cancelWorkById(job.workRequestId)
            audioJobDao.markCancelled(jobId, System.currentTimeMillis())
        }
    }

    override suspend fun recoverInterruptedAudioJobs() {
        audioJobDao.resetInterruptedRunningJobsToPending()
    }
}
