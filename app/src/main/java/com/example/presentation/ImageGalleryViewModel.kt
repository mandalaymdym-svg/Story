package com.example.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.ImageGenerationResult
import com.example.ai.ImageGenerationRouter
import com.example.data.SettingsRepository
import com.example.data.StoryProjectRepository
import com.example.domain.AppSettings
import com.example.domain.ImageProviderType
import com.example.domain.MasterCharacterProfile
import com.example.domain.MediaGenerationStatus
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.utils.ProjectMediaStorage
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext

data class ImageGalleryUiState(
    val isBatchGenerating: Boolean = false,
    val currentSceneProgressIndex: Int = 0,
    val totalScenesInBatch: Int = 0,
    val activeSceneIds: Set<Long> = emptySet(),
    val statusBannerMy: String? = null,
    val errorMessageMy: String? = null,
    val retryAfterSeconds: Int = 0,
    val infoMessageMy: String? = null
)

class ImageGalleryViewModel(
    private val projectId: Long,
    private val appContext: Context,
    private val projectRepository: StoryProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val imageRouter: ImageGenerationRouter
) : ViewModel() {

    val project: StateFlow<StoryProject?> = projectRepository.observeProjectById(projectId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _uiState = MutableStateFlow(ImageGalleryUiState())
    val uiState: StateFlow<ImageGalleryUiState> = _uiState.asStateFlow()

    private val sceneSeedOffsets = mutableMapOf<Long, Int>()
    private var batchJob: Job? = null
    private var countdownJob: Job? = null

    fun selectImageProvider(provider: ImageProviderType) {
        viewModelScope.launch {
            settingsRepository.updateImageProvider(provider)
            _uiState.update {
                it.copy(
                    infoMessageMy = "${provider.displayNameMy} ကို ရွေးချယ်ပြီးပါပြီ။",
                    errorMessageMy = null
                )
            }
        }
    }

    fun generateAllMissingImages(forceRegenerateAll: Boolean = false) {
        if (batchJob?.isActive == true) return
        batchJob = viewModelScope.launch {
            val currentProject = projectRepository.getProjectById(projectId) ?: return@launch
            val currentSettings = settingsRepository.settingsFlow.first()
            val providerType = currentSettings.selectedImageProvider

            if (providerType == ImageProviderType.MANUAL_UPLOAD) {
                _uiState.update {
                    it.copy(
                        errorMessageMy = "Manual Upload မုဒ်ဖြစ်သောကြောင့် အခန်းတစ်ခုချင်းစီ၏ 'ပုံတင်မည်' ခလုတ်ကို နှိပ်၍ ပုံထည့်ပါ သို့မဟုတ် Pollinations AI ကို ပြောင်းသုံးပါ။"
                    )
                }
                return@launch
            }

            val targets = if (forceRegenerateAll) {
                currentProject.scenes
            } else {
                currentProject.scenes.filter { !it.hasValidImage }
            }

            if (targets.isEmpty()) {
                _uiState.update {
                    it.copy(infoMessageMy = "ဇာတ်ဝင်ခန်းအားလုံးအတွက် ပုံများ ထုတ်လုပ်ပြီးသားဖြစ်ပါသည်။")
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isBatchGenerating = true,
                    currentSceneProgressIndex = 0,
                    totalScenesInBatch = targets.size,
                    statusBannerMy = "0 / ${targets.size} ပုံများ စတင်ထုတ်လုပ်နေသည်...",
                    errorMessageMy = null
                )
            }

            var successCount = 0
            targets.forEachIndexed { idx, scene ->
                val latestProject = projectRepository.getProjectById(projectId) ?: currentProject
                _uiState.update {
                    it.copy(
                        currentSceneProgressIndex = idx + 1,
                        statusBannerMy = "Scene ${idx + 1} / ${targets.size} (${scene.sceneTitle}) ပုံထုတ်လုပ်နေသည်..."
                    )
                }

                val ok = generateSingleSceneInternal(
                    project = latestProject,
                    scene = scene,
                    providerType = providerType,
                    incrementSeed = forceRegenerateAll
                )
                if (ok) {
                    successCount++
                } else {
                    // Stop batch immediately on rate-limit or quota exceeded so we don't spam server
                    val err = _uiState.value.retryAfterSeconds
                    if (err > 0) {
                        _uiState.update { it.copy(isBatchGenerating = false) }
                        return@launch
                    }
                }
            }

            _uiState.update {
                it.copy(
                    isBatchGenerating = false,
                    statusBannerMy = if (successCount == targets.size) {
                        "Image Generation Completed — ပုံ ${targets.size} ပုံလုံး ထုတ်လုပ်ပြီးပါပြီ။"
                    } else {
                        "ပုံ $successCount / ${targets.size} ထုတ်လုပ်ပြီးပါပြီ။"
                    }
                )
            }
        }
    }

    fun generateOrRegenerateScene(scene: StoryScene) {
        if (_uiState.value.activeSceneIds.contains(scene.id)) return
        viewModelScope.launch {
            val latestProject = projectRepository.getProjectById(projectId) ?: return@launch
            val providerType = settingsRepository.settingsFlow.first().selectedImageProvider
            generateSingleSceneInternal(
                project = latestProject,
                scene = scene,
                providerType = providerType,
                incrementSeed = scene.hasValidImage
            )
        }
    }

    private suspend fun generateSingleSceneInternal(
        project: StoryProject,
        scene: StoryScene,
        providerType: ImageProviderType,
        incrementSeed: Boolean
    ): Boolean {
        if (_uiState.value.activeSceneIds.contains(scene.id)) return false

        val seedOffset = if (incrementSeed) {
            val next = (sceneSeedOffsets[scene.id] ?: 0) + 1
            sceneSeedOffsets[scene.id] = next
            next
        } else {
            sceneSeedOffsets[scene.id] ?: 0
        }

        _uiState.update {
            it.copy(
                activeSceneIds = it.activeSceneIds + scene.id,
                errorMessageMy = null
            )
        }

        projectRepository.updateSceneImageState(
            projectId = projectId,
            sceneId = scene.id,
            imagePath = scene.imageFilePath,
            status = MediaGenerationStatus.GENERATING,
            approved = false
        )

        return try {
            when (
                val result = imageRouter.generateImage(
                    providerType = providerType,
                    project = project,
                    scene = scene,
                    seedOffset = seedOffset
                )
            ) {
                null -> false
                is ImageGenerationResult.Success -> {
                    projectRepository.updateSceneImageState(
                        projectId = projectId,
                        sceneId = scene.id,
                        imagePath = result.filePath,
                        status = MediaGenerationStatus.GENERATED,
                        approved = false
                    )
                    true
                }
                is ImageGenerationResult.RateLimited -> {
                    projectRepository.updateSceneImageState(
                        projectId = projectId,
                        sceneId = scene.id,
                        imagePath = scene.imageFilePath,
                        status = if (scene.hasValidImage) scene.imageStatus else MediaGenerationStatus.FAILED,
                        approved = scene.isImageApproved
                    )
                    _uiState.update {
                        it.copy(
                            errorMessageMy = result.messageMy,
                            retryAfterSeconds = result.retryAfterSeconds
                        )
                    }
                    startRetryCountdown(result.retryAfterSeconds)
                    false
                }
                is ImageGenerationResult.QuotaExceeded -> {
                    projectRepository.updateSceneImageState(
                        projectId = projectId,
                        sceneId = scene.id,
                        imagePath = scene.imageFilePath,
                        status = if (scene.hasValidImage) scene.imageStatus else MediaGenerationStatus.FAILED,
                        approved = scene.isImageApproved
                    )
                    _uiState.update { it.copy(errorMessageMy = result.messageMy) }
                    false
                }
                is ImageGenerationResult.Error -> {
                    projectRepository.updateSceneImageState(
                        projectId = projectId,
                        sceneId = scene.id,
                        imagePath = scene.imageFilePath,
                        status = if (scene.hasValidImage) scene.imageStatus else MediaGenerationStatus.FAILED,
                        approved = scene.isImageApproved
                    )
                    _uiState.update { it.copy(errorMessageMy = result.messageMy) }
                    false
                }
            }
        } finally {
            _uiState.update { it.copy(activeSceneIds = it.activeSceneIds - scene.id) }
        }
    }

    fun uploadManualImage(scene: StoryScene, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(activeSceneIds = it.activeSceneIds + scene.id, errorMessageMy = null) }
            try {
                val savedFile = withContext(Dispatchers.IO) {
                    ProjectMediaStorage.copyPickedImageFromUri(
                        context = appContext,
                        uri = uri,
                        projectId = projectId,
                        sceneNumber = scene.sceneNumber
                    )
                }
                projectRepository.updateSceneImageState(
                    projectId = projectId,
                    sceneId = scene.id,
                    imagePath = savedFile.absolutePath,
                    status = MediaGenerationStatus.UPLOADED,
                    approved = false
                )
                _uiState.update {
                    it.copy(infoMessageMy = "အခန်း ${scene.sceneNumber} အတွက် ပုံကို သိမ်းဆည်းပြီးပါပြီ။")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        errorMessageMy = e.message ?: "ပုံတင်ရာတွင် အမှားဖြစ်ပွားပါသည်။"
                    )
                }
            } finally {
                _uiState.update { it.copy(activeSceneIds = it.activeSceneIds - scene.id) }
            }
        }
    }

    fun setReferenceImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val savedFile = withContext(Dispatchers.IO) {
                    ProjectMediaStorage.copyPickedImageFromUri(
                        context = appContext,
                        uri = uri,
                        projectId = projectId,
                        sceneNumber = 0
                    )
                }
                projectRepository.updateProjectReferenceImage(projectId, savedFile.absolutePath)
                _uiState.update {
                    it.copy(infoMessageMy = "ဇာတ်ကောင် Reference Visual ပုံကို သိမ်းဆည်းပြီးပါပြီ။")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessageMy = e.message ?: "Reference ပုံတင်၍မရပါ။")
                }
            }
        }
    }

    fun toggleSceneApproval(scene: StoryScene) {
        if (scene.imageFilePath.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessageMy = "အတည်မပြုမီ အခန်း ${scene.sceneNumber} အတွက် ပုံတစ်ပုံ အရင်ထုတ်လုပ်ပါ သို့မဟုတ် တင်ပါ။")
            }
            return
        }
        viewModelScope.launch {
            projectRepository.updateSceneApproval(
                projectId = projectId,
                sceneId = scene.id,
                approved = !scene.isImageApproved
            )
        }
    }

    fun approveAllGeneratedImages() {
        viewModelScope.launch {
            val current = projectRepository.getProjectById(projectId) ?: return@launch
            val missing = current.scenes.filter { it.imageFilePath.isNullOrBlank() }
            if (missing.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        errorMessageMy = "အခန်း ${missing.joinToString(", ") { s -> s.sceneNumber.toString() }} တို့အတွက် ပုံမရှိသေးပါ။ အခန်းအားလုံး ပုံရှိမှ အတည်ပြုနိုင်ပါမည်။"
                    )
                }
                return@launch
            }
            current.scenes.forEach { scene ->
                if (!scene.isImageApproved) {
                    projectRepository.updateSceneApproval(projectId, scene.id, true)
                }
            }
            _uiState.update {
                it.copy(infoMessageMy = "ဇာတ်ဝင်ခန်းပုံအားလုံးကို အတည်ပြုပြီးပါပြီ။")
            }
        }
    }

    fun updateMasterCharacterProfile(profile: MasterCharacterProfile) {
        viewModelScope.launch {
            projectRepository.updateMasterCharacterProfile(projectId, profile)
            _uiState.update {
                it.copy(infoMessageMy = "Master Character Profile ကို သိမ်းဆည်းပြီးပါပြီ။")
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessageMy = null, infoMessageMy = null) }
    }

    private fun startRetryCountdown(seconds: Int) {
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
        super.onCleared()
    }

    class Factory(
        private val projectId: Long,
        private val appContext: Context,
        private val projectRepository: StoryProjectRepository,
        private val settingsRepository: SettingsRepository,
        private val imageRouter: ImageGenerationRouter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ImageGalleryViewModel(
                projectId = projectId,
                appContext = appContext,
                projectRepository = projectRepository,
                settingsRepository = settingsRepository,
                imageRouter = imageRouter
            ) as T
        }
    }
}
