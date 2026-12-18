package com.aistorystudio.app.feature.images

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.ImageGenerationJobRecord
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.SceneImageCandidate
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.repository.ImageStudioRepository
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImageStudioUiState(
    val project: StoryProject? = null,
    val sceneImages: List<SceneImageCandidate> = emptyList(),
    val jobs: List<ImageGenerationJobRecord> = emptyList(),
    val selectedProvider: ImageProviderOption = ImageProviderOption.POLLINATIONS_FREE,
    val selectedStyle: VisualStyleOption = VisualStyleOption.CINEMATIC_REALISM,
    val messageMy: String? = null,
    val errorMy: String? = null
)

class ImageStudioViewModel(
    private val projectRepository: ProjectRepository,
    private val imageStudioRepository: ImageStudioRepository,
    private val settingsRepository: ProviderSettingsRepository
) : ViewModel() {

    private val activeProjectId = MutableStateFlow(-1L)
    private val selectedStyle = MutableStateFlow(VisualStyleOption.CINEMATIC_REALISM)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ImageStudioUiState> = activeProjectId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(ImageStudioUiState())
            else combine(
                projectRepository.observeProjectDetails(pid),
                imageStudioRepository.observeSceneImages(pid),
                imageStudioRepository.observeJobs(pid),
                settingsRepository.observeSettings(),
                combine(selectedStyle, messageFlow, errorFlow) { s, m, e -> Triple(s, m, e) }
            ) { project, imgs, jobs, settings, (style, msg, err) ->
                ImageStudioUiState(
                    project = project,
                    sceneImages = imgs,
                    jobs = jobs,
                    selectedProvider = settings.selectedImageProvider,
                    selectedStyle = style,
                    messageMy = msg,
                    errorMy = err
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImageStudioUiState())

    fun loadProject(projectId: Long) {
        activeProjectId.value = projectId
    }

    fun selectArtStyle(style: VisualStyleOption) {
        selectedStyle.value = style
        val pid = activeProjectId.value
        if (pid > 0L) {
            viewModelScope.launch { projectRepository.updateProjectVisualStyle(pid, style) }
        }
    }

    fun selectProvider(option: ImageProviderOption) {
        viewModelScope.launch { settingsRepository.setSelectedImageProvider(option) }
    }

    fun generateSceneImage(sceneId: Long, confirmOverwrite: Boolean = false) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            imageStudioRepository.enqueueSceneImageGeneration(
                projectId = pid,
                sceneId = sceneId,
                artStyleOverride = selectedStyle.value,
                providerOption = uiState.value.selectedProvider,
                confirmOverwriteApproved = confirmOverwrite
            ).onSuccess {
                messageFlow.value = "Scene ပုံထုတ်လုပ်မှု Queue ထဲသို့ ထည့်သွင်းပြီးပါပြီ။"
            }.onFailure {
                errorFlow.value = it.message
            }
        }
    }

    fun generateAllPendingScenes() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            imageStudioRepository.enqueueAllPendingScenes(pid, uiState.value.selectedProvider)
                .onSuccess { count ->
                    messageFlow.value = "Pending Scene ပေါင်း $count ခုအတွက် Queue တင်ပြီးပါပြီ။"
                }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun uploadSceneImage(sceneId: Long, uri: Uri) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            imageStudioRepository.uploadSceneImageFromUri(pid, sceneId, uri, setAsApprovedPrimary = true)
                .onSuccess { messageFlow.value = "Scene ပုံကို အောင်မြင်စွာ သိမ်းဆည်းအတည်ပြုပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun approveSceneImage(sceneId: Long, imageId: Long) {
        viewModelScope.launch {
            imageStudioRepository.approveSceneImage(sceneId, imageId)
            messageFlow.value = "Final Video Timeline အတွက် အတည်ပြုပြီးပါပြီ။"
        }
    }

    fun deleteSceneImage(imageId: Long) {
        viewModelScope.launch {
            imageStudioRepository.deleteSceneImage(imageId)
            messageFlow.value = "ပုံဖျက်ပြီးပါပြီ။"
        }
    }

    fun cancelJob(jobId: Long) {
        viewModelScope.launch { imageStudioRepository.cancelJob(jobId) }
    }

    fun retryJob(jobId: Long) {
        viewModelScope.launch {
            imageStudioRepository.retryJob(jobId)
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun dismissMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }
}
