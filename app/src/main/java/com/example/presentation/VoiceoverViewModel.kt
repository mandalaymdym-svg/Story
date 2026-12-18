package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceoverCapabilities
import com.example.ai.VoiceoverGenerationResult
import com.example.ai.VoiceoverGeneratorProvider
import com.example.data.SettingsRepository
import com.example.data.StoryProjectRepository
import com.example.domain.MediaGenerationStatus
import com.example.domain.NaraVoiceOption
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.utils.AudioPlaybackState
import com.example.utils.AudioPlayerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VoiceoverUiState(
    val selectedVoice: NaraVoiceOption = NaraVoiceOption.SHOON,
    val speakingSpeed: Float = 1.0f,
    val capabilities: VoiceoverCapabilities = VoiceoverCapabilities(
        supportsServerSpeed = false,
        availableVoices = NaraVoiceOption.entries,
        endpointName = null
    ),
    val isBatchGenerating: Boolean = false,
    val currentSceneIndex: Int = 0,
    val totalScenesInBatch: Int = 0,
    val activeSceneIds: Set<Long> = emptySet(),
    val statusBannerMy: String? = null,
    val errorMessageMy: String? = null,
    val retryAfterSeconds: Int = 0,
    val infoMessageMy: String? = null
)

class VoiceoverViewModel(
    private val projectId: Long,
    private val projectRepository: StoryProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val voiceoverProvider: VoiceoverGeneratorProvider,
    private val audioPlayerController: AudioPlayerController = AudioPlayerController()
) : ViewModel() {

    val project: StateFlow<StoryProject?> = projectRepository.observeProjectById(projectId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val playbackState: StateFlow<AudioPlaybackState> = audioPlayerController.playbackState

    private val _uiState = MutableStateFlow(VoiceoverUiState())
    val uiState: StateFlow<VoiceoverUiState> = _uiState.asStateFlow()

    private var batchJob: Job? = null
    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            val savedSettings = settingsRepository.settingsFlow.first()
            _uiState.update {
                it.copy(selectedVoice = NaraVoiceOption.fromIdOrDefault(savedSettings.defaultVoiceId))
            }
            val caps = voiceoverProvider.inspectCapabilities()
            _uiState.update { it.copy(capabilities = caps) }
        }
    }

    fun selectVoice(voice: NaraVoiceOption) {
        _uiState.update { it.copy(selectedVoice = voice) }
        viewModelScope.launch {
            settingsRepository.updateDefaultVoiceId(voice.voiceId)
        }
    }

    fun setSpeakingSpeed(speed: Float) {
        val clamped = ((speed * 20).toInt() / 20f).coerceIn(0.8f, 1.4f)
        _uiState.update { it.copy(speakingSpeed = clamped) }
        audioPlayerController.updateSpeed(clamped)
    }

    fun generateAllVoices(forceRegenerateAll: Boolean = false) {
        if (batchJob?.isActive == true) return
        batchJob = viewModelScope.launch {
            val currentProject = projectRepository.getProjectById(projectId) ?: return@launch
            val targets = if (forceRegenerateAll) {
                currentProject.scenes
            } else {
                currentProject.scenes.filter { !it.hasValidAudio }
            }

            if (targets.isEmpty()) {
                _uiState.update {
                    it.copy(infoMessageMy = "ဇာတ်ဝင်ခန်းအားလုံးအတွက် Voiceover အသံဖိုင်များ ရှိပြီးသားဖြစ်ပါသည်။")
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isBatchGenerating = true,
                    currentSceneIndex = 0,
                    totalScenesInBatch = targets.size,
                    statusBannerMy = "0 / ${targets.size} မြန်မာ Voiceover စတင်ထုတ်လုပ်နေသည်...",
                    errorMessageMy = null
                )
            }

            var successCount = 0
            targets.forEachIndexed { idx, scene ->
                _uiState.update {
                    it.copy(
                        currentSceneIndex = idx + 1,
                        statusBannerMy = "Scene ${idx + 1} / ${targets.size} (${scene.sceneTitle}) အသံသွင်းနေသည်..."
                    )
                }

                val ok = generateSingleSceneVoiceInternal(scene)
                if (ok) {
                    successCount++
                } else if (_uiState.value.retryAfterSeconds > 0) {
                    _uiState.update { it.copy(isBatchGenerating = false) }
                    return@launch
                }
            }

            _uiState.update {
                it.copy(
                    isBatchGenerating = false,
                    statusBannerMy = if (successCount == targets.size) {
                        "Voiceover Completed — အခန်း ${targets.size} ခန်းလုံး အသံသွင်းပြီးပါပြီ။"
                    } else {
                        "အခန်း $successCount / ${targets.size} အသံသွင်းပြီးပါပြီ။"
                    }
                )
            }
        }
    }

    fun generateOrRegenerateSceneVoice(scene: StoryScene) {
        if (_uiState.value.activeSceneIds.contains(scene.id)) return
        viewModelScope.launch {
            generateSingleSceneVoiceInternal(scene)
        }
    }

    private suspend fun generateSingleSceneVoiceInternal(scene: StoryScene): Boolean {
        if (_uiState.value.activeSceneIds.contains(scene.id)) return false

        val voice = _uiState.value.selectedVoice
        val speed = _uiState.value.speakingSpeed

        if (playbackState.value.activeSceneId == scene.id) {
            audioPlayerController.stop()
        }

        _uiState.update {
            it.copy(
                activeSceneIds = it.activeSceneIds + scene.id,
                errorMessageMy = null
            )
        }

        projectRepository.updateSceneVoiceState(
            projectId = projectId,
            sceneId = scene.id,
            audioFilePath = scene.audioFilePath,
            durationMs = scene.audioDurationMs,
            voiceStatus = MediaGenerationStatus.GENERATING,
            voiceId = voice.voiceId,
            speakingSpeed = speed
        )

        return try {
            when (
                val result = voiceoverProvider.generateSceneVoiceover(
                    projectId = projectId,
                    scene = scene,
                    voiceId = voice.voiceId,
                    speakingSpeed = speed
                )
            ) {
                null -> false
                is VoiceoverGenerationResult.Success -> {
                    projectRepository.updateSceneVoiceState(
                        projectId = projectId,
                        sceneId = scene.id,
                        audioFilePath = result.audioFilePath,
                        durationMs = result.measuredDurationMs,
                        voiceStatus = MediaGenerationStatus.GENERATED,
                        voiceId = result.voiceId,
                        speakingSpeed = result.speakingSpeed
                    )
                    true
                }
                is VoiceoverGenerationResult.RateLimited -> {
                    projectRepository.updateSceneVoiceState(
                        projectId = projectId,
                        sceneId = scene.id,
                        audioFilePath = scene.audioFilePath,
                        durationMs = scene.audioDurationMs,
                        voiceStatus = if (scene.hasValidAudio) MediaGenerationStatus.GENERATED else MediaGenerationStatus.FAILED,
                        voiceId = voice.voiceId,
                        speakingSpeed = speed
                    )
                    _uiState.update {
                        it.copy(
                            errorMessageMy = result.messageMy,
                            retryAfterSeconds = result.retryAfterSeconds
                        )
                    }
                    startCountdown(result.retryAfterSeconds)
                    false
                }
                is VoiceoverGenerationResult.Error -> {
                    projectRepository.updateSceneVoiceState(
                        projectId = projectId,
                        sceneId = scene.id,
                        audioFilePath = scene.audioFilePath,
                        durationMs = scene.audioDurationMs,
                        voiceStatus = if (scene.hasValidAudio) MediaGenerationStatus.GENERATED else MediaGenerationStatus.FAILED,
                        voiceId = voice.voiceId,
                        speakingSpeed = speed
                    )
                    _uiState.update { it.copy(errorMessageMy = result.messageMy) }
                    false
                }
            }
        } finally {
            _uiState.update { it.copy(activeSceneIds = it.activeSceneIds - scene.id) }
        }
    }

    fun updateSceneNarration(scene: StoryScene, newNarration: String) {
        if (newNarration.isBlank()) return
        viewModelScope.launch {
            projectRepository.updateSceneNarration(projectId, scene.id, newNarration)
            _uiState.update {
                it.copy(
                    infoMessageMy = "အခန်း ${scene.sceneNumber} စာသားကို ပြင်ဆင်ပြီးပါပြီ။ အသံအသစ်ပြန်ထုတ်နိုင်ပါသည်။"
                )
            }
        }
    }

    fun togglePlayPause(scene: StoryScene) {
        val path = scene.audioFilePath ?: return
        val current = playbackState.value
        if (current.activeSceneId == scene.id && current.isPlaying) {
            audioPlayerController.pause()
        } else {
            audioPlayerController.play(
                sceneId = scene.id,
                filePath = path,
                playbackSpeed = _uiState.value.speakingSpeed
            )
        }
    }

    fun replayScene(scene: StoryScene) {
        val path = scene.audioFilePath ?: return
        audioPlayerController.replay(
            sceneId = scene.id,
            filePath = path,
            playbackSpeed = _uiState.value.speakingSpeed
        )
    }

    fun stopPlayback() {
        audioPlayerController.stop()
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessageMy = null, infoMessageMy = null) }
        audioPlayerController.clearError()
    }

    private fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000)
                remaining--
                _uiState.update { it.copy(retryAfterSeconds = remaining) }
            }
        }
    }

    override fun onCleared() {
        batchJob?.cancel()
        countdownJob?.cancel()
        audioPlayerController.release()
        super.onCleared()
    }

    class Factory(
        private val projectId: Long,
        private val projectRepository: StoryProjectRepository,
        private val settingsRepository: SettingsRepository,
        private val voiceoverProvider: VoiceoverGeneratorProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VoiceoverViewModel(
                projectId = projectId,
                projectRepository = projectRepository,
                settingsRepository = settingsRepository,
                voiceoverProvider = voiceoverProvider
            ) as T
        }
    }
}
