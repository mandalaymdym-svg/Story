package com.aistorystudio.app.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.StoryGenerationOutcome
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryGenerationStage
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.repository.AudioStudioRepository
import com.aistorystudio.app.domain.repository.ImageStudioRepository
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.domain.repository.StoryGenerationRepository
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoryEditorUiState(
    val project: StoryProject? = null,
    val isLoading: Boolean = true,
    val isGenerating: Boolean = false,
    val activeStage: StoryGenerationStage? = null,
    val statusMessageMy: String? = null,
    val errorMy: String? = null,
    val hasUnsavedFullStory: Boolean = false
)

class StoryEditorViewModel(
    private val projectRepository: ProjectRepository,
    private val storyGenerationRepository: StoryGenerationRepository,
    private val imageStudioRepository: ImageStudioRepository,
    private val audioStudioRepository: AudioStudioRepository,
    private val videoStudioRepository: VideoStudioRepository,
    private val providerSettingsRepository: ProviderSettingsRepository
) : ViewModel() {

    private val activeProjectId = MutableStateFlow(-1L)
    private val busyState = MutableStateFlow(false)
    private val stageState = MutableStateFlow<StoryGenerationStage?>(null)
    private val statusMsg = MutableStateFlow<String?>(null)
    private val errorMsg = MutableStateFlow<String?>(null)
    private val unsavedFlag = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StoryEditorUiState> = activeProjectId
        .flatMapLatest { pid -> if (pid > 0L) projectRepository.observeProjectDetails(pid) else flowOf(null) }
        .combine(busyState) { proj, busy -> proj to busy }
        .combine(stageState) { pair, st -> Triple(pair.first, pair.second, st) }
        .combine(combine(statusMsg, errorMsg, unsavedFlag) { m, e, u -> Triple(m, e, u) }) { left, right ->
            StoryEditorUiState(
                project = left.first,
                isLoading = activeProjectId.value > 0L && left.first == null,
                isGenerating = left.second,
                activeStage = left.third,
                statusMessageMy = right.first,
                errorMy = right.second,
                hasUnsavedFullStory = right.third
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoryEditorUiState())

    fun loadProject(projectId: Long) {
        activeProjectId.value = projectId
    }

    fun markUnsavedChanges(dirty: Boolean) {
        unsavedFlag.value = dirty
    }

    fun saveFullStory(fullStory: String, summary: String) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            projectRepository.updateFullStoryAndSummary(pid, fullStory, summary)
            unsavedFlag.value = false
            statusMsg.value = "ပုံပြင်စာသားကို သိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun approveWholeStory(approved: Boolean) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            projectRepository.updateStoryApproval(pid, approved)
            statusMsg.value = if (approved) "ပုံပြင်ကို အတည်ပြုပြီးပါပြီ။" else "အတည်ပြုချက် ပြန်လည်ဖယ်ရှားပြီးပါပြီ။"
        }
    }

    fun generateFullStory(overrideProvider: AiProviderId? = null, preserveApproved: Boolean = true) {
        val project = uiState.value.project ?: return
        if (busyState.value) return
        viewModelScope.launch {
            busyState.value = true
            errorMsg.value = null
            statusMsg.value = null
            val req = StoryGenerationRequest(
                projectId = project.id,
                projectTitle = project.title,
                storyIdea = project.storyIdea,
                language = project.language,
                storyStyle = project.storyStyle,
                customStyleLabel = project.customStyleLabel,
                storyTone = project.storyTone,
                targetDurationSeconds = project.targetDurationSeconds,
                targetAudience = project.targetAudience,
                additionalInstructions = project.additionalInstructions
            )
            when (val outcome = storyGenerationRepository.generateFullStory(req, overrideProvider, preserveApproved) {
                stageState.value = it
            }) {
                is StoryGenerationOutcome.Success -> {
                    statusMsg.value = if (outcome.bundle.isMockOutput) {
                        "[MOCK] စမ်းသပ်ဇာတ်ညွှန်း ဖန်တီးပြီးပါပြီ (${outcome.bundle.scenes.size} ခန်း)။"
                    } else {
                        "${outcome.bundle.providerUsed.displayName} ဖြင့် ပုံပြင်အသစ် ဖန်တီးပြီးပါပြီ (${outcome.bundle.scenes.size} ခန်း)။"
                    }
                }
                is StoryGenerationOutcome.Failure -> {
                    errorMsg.value = outcome.error.userMessageMy
                }
            }
            busyState.value = false
            stageState.value = null
        }
    }

    fun saveScene(scene: StoryScene) {
        viewModelScope.launch {
            projectRepository.upsertScene(scene.copy(sceneStatus = if (scene.isApproved) SceneStatus.APPROVED else SceneStatus.EDITED))
            statusMsg.value = "အခန်း ${scene.sceneNumber} ကို သိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun toggleSceneApproval(scene: StoryScene) {
        viewModelScope.launch {
            val next = if (scene.isApproved) SceneStatus.EDITED else SceneStatus.APPROVED
            projectRepository.upsertScene(scene.copy(sceneStatus = next))
        }
    }

    fun addBlankScene() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            projectRepository.addBlankScene(pid)
            statusMsg.value = "အခန်းအသစ် ထည့်သွင်းပြီးပါပြီ။"
        }
    }

    fun deleteScene(sceneId: Long) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            projectRepository.deleteScene(pid, sceneId)
            statusMsg.value = "ဇာတ်ဝင်ခန်း ဖျက်ပြီးပါပြီ။"
        }
    }

    fun moveScene(sceneId: Long, moveUp: Boolean) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch { projectRepository.moveScene(pid, sceneId, moveUp) }
    }

    fun regenerateSingleScene(scene: StoryScene) {
        val pid = activeProjectId.value
        if (pid <= 0L || busyState.value) return
        viewModelScope.launch {
            busyState.value = true
            errorMsg.value = null
            storyGenerationRepository.regenerateSingleScene(pid, scene) { stageState.value = it }
                .onSuccess { statusMsg.value = "အခန်း ${scene.sceneNumber} အသစ်ပြန်လည်ဖန်တီးပြီးပါပြီ။" }
                .onFailure { errorMsg.value = it.message ?: "အခန်း ပြန်ဖန်တီး၍မရပါ။" }
            busyState.value = false
            stageState.value = null
        }
    }

    fun regenerateCharacters() {
        val pid = activeProjectId.value
        if (pid <= 0L || busyState.value) return
        viewModelScope.launch {
            busyState.value = true
            errorMsg.value = null
            storyGenerationRepository.regenerateCharacters(pid) { stageState.value = it }
                .onSuccess { statusMsg.value = "Character Bible အသစ်ဖန်တီးပြီးပါပြီ (${it.size} ဦး)။" }
                .onFailure { errorMsg.value = it.message ?: "Character ပြန်ဖန်တီး၍မရပါ။" }
            busyState.value = false
            stageState.value = null
        }
    }

    fun autoProduceVideoAssets(fullStory: String, summary: String) {
        val project = uiState.value.project ?: return
        if (busyState.value) return
        if (project.scenes.isEmpty()) {
            errorMsg.value = "ပုံကြမ်းနှင့် အသံ ထုတ်ရန် ဇာတ်ဝင်ခန်း Script ကို အရင်ဖန်တီးပါ။"
            return
        }
        viewModelScope.launch {
            busyState.value = true
            errorMsg.value = null
            statusMsg.value = null
            try {
                val pid = project.id
                projectRepository.updateFullStoryAndSummary(pid, fullStory, summary)
                projectRepository.updateStoryApproval(pid, true)
                unsavedFlag.value = false

                val imageProvider = providerSettingsRepository.getCurrentSettings().selectedImageProvider
                val imageSummary = if (imageProvider == ImageProviderOption.MANUAL_UPLOAD) {
                    "ပုံ: ကိုယ်တိုင်တင်ရန် ရွေးထားပါသည်"
                } else {
                    val imgRes = imageStudioRepository.enqueueAllPendingScenes(pid, imageProvider)
                    imgRes.fold(
                        onSuccess = { count -> "ပုံ $count ခန်း Queue တင်ပြီး" },
                        onFailure = { "ပုံ Queue မအောင်မြင်ပါ (${it.message ?: "Error"})" }
                    )
                }

                val ttsRes = audioStudioRepository.enqueueAllPendingSpeech(
                    projectId = pid,
                    voiceId = "shoon",
                    speakingRate = 0.95f
                )
                val ttsSummary = ttsRes.fold(
                    onSuccess = { count -> "မြန်မာအသံ $count ခန်း Queue တင်ပြီး" },
                    onFailure = { "အသံ Queue မအောင်မြင်ပါ (${it.message ?: "Error"})" }
                )

                videoStudioRepository.syncAndRecalculateTimeline(pid)
                val subtitles = videoStudioRepository.generateAutoSubtitles(pid)

                statusMsg.value = "အတည်ပြုပြီး နောက်ကွယ်လုပ်ငန်း စတင်လိုက်ပါပြီ — $imageSummary • $ttsSummary • စာတန်းထိုး ${subtitles.size} ကြောင်း ပြင်ဆင်ပြီး။ ပုံနှင့် အသံပြီးစီးပါက Video Editor မှ MP4 ထုတ်နိုင်ပါသည်။"
            } catch (t: Throwable) {
                errorMsg.value = "အလိုအလျောက် ပြင်ဆင်မှု မအောင်မြင်ပါ: ${t.message ?: "Unknown error"}"
            } finally {
                busyState.value = false
                stageState.value = null
            }
        }
    }

    fun dismissMessages() {
        statusMsg.value = null
        errorMsg.value = null
    }
}
