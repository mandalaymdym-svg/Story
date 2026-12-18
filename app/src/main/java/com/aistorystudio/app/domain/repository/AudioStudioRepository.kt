package com.aistorystudio.app.domain.repository

import android.net.Uri
import com.aistorystudio.app.domain.model.AudioGenerationJobRecord
import com.aistorystudio.app.domain.model.AudioTimelineSegment
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.SfxCategory
import com.aistorystudio.app.domain.provider.TtsAvailabilityResult
import kotlinx.coroutines.flow.Flow

interface AudioStudioRepository {
    fun observeSceneAudio(projectId: Long): Flow<List<SceneAudioCandidate>>
    fun observeAudioTracks(projectId: Long): Flow<List<AudioTrackItem>>
    fun observeSceneSfx(projectId: Long): Flow<List<SceneSoundEffectBinding>>
    fun observeAudioJobs(projectId: Long): Flow<List<AudioGenerationJobRecord>>

    suspend fun inspectTtsAvailability(): TtsAvailabilityResult

    suspend fun enqueueSceneSpeechGeneration(
        projectId: Long,
        sceneId: Long,
        voiceId: String,
        speakingRate: Float,
        confirmOverwriteApproved: Boolean = false
    ): Result<Long>

    suspend fun enqueueAllPendingSpeech(
        projectId: Long,
        voiceId: String,
        speakingRate: Float
    ): Result<Int>

    suspend fun approveSceneAudio(sceneId: Long, audioId: Long, projectId: Long)
    suspend fun deleteSceneAudio(audioId: Long)

    suspend fun importBackgroundMusic(projectId: Long, uri: Uri, displayName: String): Result<AudioTrackItem>
    suspend fun importSoundEffect(projectId: Long, uri: Uri, displayName: String, category: SfxCategory): Result<AudioTrackItem>
    suspend fun updateAudioTrack(track: AudioTrackItem)
    suspend fun deleteAudioTrack(trackId: Long)

    suspend fun assignSfxToScene(projectId: Long, sceneId: Long, audioTrackId: Long, positionMs: Long): Long
    suspend fun updateSfxBinding(binding: SceneSoundEffectBinding)
    suspend fun deleteSfxBinding(bindingId: Long)

    suspend fun buildAudioTimeline(projectId: Long): List<AudioTimelineSegment>
    suspend fun cancelAudioJob(jobId: Long)
    suspend fun recoverInterruptedAudioJobs()
}
