package com.aistorystudio.app.feature.voice

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.core.audio.AudioPlaybackState
import com.aistorystudio.app.core.audio.StudioAudioPlayer
import com.aistorystudio.app.data.remote.GradioSchemaInspector
import com.aistorystudio.app.domain.model.AudioGenerationJobRecord
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.SfxCategory
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.provider.TtsAvailabilityResult
import com.aistorystudio.app.domain.provider.TtsVoiceDescriptor
import com.aistorystudio.app.domain.repository.AudioStudioRepository
import com.aistorystudio.app.domain.repository.ProjectRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AudioStudioUiState(
    val project: StoryProject? = null,
    val sceneAudios: List<SceneAudioCandidate> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val sfxBindings: List<SceneSoundEffectBinding> = emptyList(),
    val jobs: List<AudioGenerationJobRecord> = emptyList(),
    val voices: List<TtsVoiceDescriptor> = GradioSchemaInspector.DEFAULT_NARA_VOICES,
    val selectedVoiceId: String = "shoon",
    val speakingRate: Float = 1.0f,
    val isCheckingAvailability: Boolean = false,
    val availability: TtsAvailabilityResult? = null,
    val playback: AudioPlaybackState = AudioPlaybackState(),
    val messageMy: String? = null,
    val errorMy: String? = null
)

class AudioStudioViewModel(
    private val projectRepository: ProjectRepository,
    private val audioStudioRepository: AudioStudioRepository,
    private val audioPlayer: StudioAudioPlayer
) : ViewModel() {

    private val activeProjectId = MutableStateFlow(-1L)
    private val selectedVoice = MutableStateFlow("shoon")
    private val speakingRate = MutableStateFlow(1.0f)
    private val voicesFlow = MutableStateFlow(GradioSchemaInspector.DEFAULT_NARA_VOICES)
    private val checkingFlow = MutableStateFlow(false)
    private val availabilityFlow = MutableStateFlow<TtsAvailabilityResult?>(null)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AudioStudioUiState> = activeProjectId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(AudioStudioUiState())
            else combine(
                projectRepository.observeProjectDetails(pid),
                audioStudioRepository.observeSceneAudio(pid),
                audioStudioRepository.observeAudioTracks(pid),
                audioStudioRepository.observeSceneSfx(pid),
                audioStudioRepository.observeAudioJobs(pid)
            ) { project, audios, tracks, bindings, jobs ->
                AudioStudioUiState(
                    project = project,
                    sceneAudios = audios,
                    audioTracks = tracks,
                    sfxBindings = bindings,
                    jobs = jobs
                )
            }
        }
        .combine(
            combine(selectedVoice, speakingRate, voicesFlow, checkingFlow, availabilityFlow) { v, r, vs, ch, av ->
                listOf(v, r, vs, ch, av)
            }
        ) { base, meta ->
            @Suppress("UNCHECKED_CAST")
            base.copy(
                selectedVoiceId = meta[0] as String,
                speakingRate = meta[1] as Float,
                voices = meta[2] as List<TtsVoiceDescriptor>,
                isCheckingAvailability = meta[3] as Boolean,
                availability = meta[4] as TtsAvailabilityResult?
            )
        }
        .combine(
            combine(audioPlayer.state, messageFlow, errorFlow) { p, m, e -> Triple(p, m, e) }
        ) { base, (playback, msg, err) ->
            base.copy(playback = playback, messageMy = msg, errorMy = err)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AudioStudioUiState())

    fun loadProject(projectId: Long) {
        activeProjectId.value = projectId
    }

    fun selectVoice(voiceId: String) {
        selectedVoice.value = voiceId
    }

    fun updateSpeakingRate(rate: Float) {
        speakingRate.value = rate.coerceIn(0.7f, 1.4f)
    }

    fun checkNaraMiniAvailability() {
        viewModelScope.launch {
            checkingFlow.value = true
            errorFlow.value = null
            val result = audioStudioRepository.inspectTtsAvailability()
            availabilityFlow.value = result
            result.capabilities?.voices?.takeIf { it.isNotEmpty() }?.let { discovered ->
                voicesFlow.value = discovered
                if (discovered.none { it.voiceId == selectedVoice.value }) {
                    selectedVoice.value = discovered.first().voiceId
                }
            }
            if (!result.isAvailable) errorFlow.value = result.statusMessageMy
            else messageFlow.value = result.statusMessageMy
            checkingFlow.value = false
        }
    }

    fun generateSceneSpeech(sceneId: Long, confirmOverwrite: Boolean = false) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            audioStudioRepository.enqueueSceneSpeechGeneration(
                pid, sceneId, selectedVoice.value, speakingRate.value, confirmOverwrite
            ).onSuccess {
                messageFlow.value = "Nara Mini V1 အသံထုတ်လုပ်မှု Queue ထဲသို့ ထည့်သွင်းပြီးပါပြီ။"
            }.onFailure {
                errorFlow.value = it.message
            }
        }
    }

    fun generateAllPendingSpeech() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            audioStudioRepository.enqueueAllPendingSpeech(pid, selectedVoice.value, speakingRate.value)
                .onSuccess { count ->
                    messageFlow.value = "Scene $count ခုအတွက် မြန်မာအသံ Queue တင်ပြီးပါပြီ။"
                }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun approveAudio(sceneId: Long, audioId: Long) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            audioStudioRepository.approveSceneAudio(sceneId, audioId, pid)
            messageFlow.value = "Narration အသံကို အတည်ပြုပြီး ကြာချိန်ကို Timeline သို့ ချိတ်ဆက်ပြီးပါပြီ။"
        }
    }

    fun togglePlayback(path: String, volume: Float = 1.0f) {
        audioPlayer.playOrToggle(path, volume)
    }

    fun stopPlayback() = audioPlayer.stop()

    fun importBgm(uri: Uri, name: String) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            audioStudioRepository.importBackgroundMusic(pid, uri, name)
                .onSuccess { messageFlow.value = "နောက်ခံတေးဂီတ ထည့်သွင်းပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun importSfx(uri: Uri, name: String, category: SfxCategory) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            audioStudioRepository.importSoundEffect(pid, uri, name, category)
                .onSuccess { messageFlow.value = "Sound Effect ထည့်သွင်းပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun updateTrack(track: AudioTrackItem) {
        viewModelScope.launch { audioStudioRepository.updateAudioTrack(track) }
    }

    fun deleteTrack(trackId: Long) {
        viewModelScope.launch { audioStudioRepository.deleteAudioTrack(trackId) }
    }

    fun bindSfxToScene(sceneId: Long, trackId: Long) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            audioStudioRepository.assignSfxToScene(pid, sceneId, trackId, 0L)
            messageFlow.value = "SFX ကို Scene ထဲသို့ ချိတ်ဆက်ပြီးပါပြီ။"
        }
    }

    fun updateSfxBinding(binding: SceneSoundEffectBinding) {
        viewModelScope.launch { audioStudioRepository.updateSfxBinding(binding) }
    }

    fun deleteSfxBinding(bindingId: Long) {
        viewModelScope.launch { audioStudioRepository.deleteSfxBinding(bindingId) }
    }

    fun cancelJob(jobId: Long) {
        viewModelScope.launch { audioStudioRepository.cancelAudioJob(jobId) }
    }

    fun dismissMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }

    override fun onCleared() {
        audioPlayer.release()
        super.onCleared()
    }
}
