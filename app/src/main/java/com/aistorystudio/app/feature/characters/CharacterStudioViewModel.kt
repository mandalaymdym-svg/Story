package com.aistorystudio.app.feature.characters

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.CharacterImageCandidate
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.ImageGenerationJobRecord
import com.aistorystudio.app.domain.model.ImageProviderOption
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

data class CharacterStudioUiState(
    val characters: List<CharacterProfile> = emptyList(),
    val characterImages: List<CharacterImageCandidate> = emptyList(),
    val jobs: List<ImageGenerationJobRecord> = emptyList(),
    val selectedProvider: ImageProviderOption = ImageProviderOption.POLLINATIONS_FREE,
    val messageMy: String? = null,
    val errorMy: String? = null
)

class CharacterStudioViewModel(
    private val projectRepository: ProjectRepository,
    private val imageStudioRepository: ImageStudioRepository,
    private val settingsRepository: ProviderSettingsRepository
) : ViewModel() {

    private val activeProjectId = MutableStateFlow(-1L)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<CharacterStudioUiState> = activeProjectId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(CharacterStudioUiState())
            else combine(
                projectRepository.observeProjectDetails(pid),
                imageStudioRepository.observeCharacterImages(pid),
                imageStudioRepository.observeJobs(pid),
                settingsRepository.observeSettings(),
                combine(messageFlow, errorFlow) { m, e -> m to e }
            ) { project, imgs, jobs, settings, (msg, err) ->
                CharacterStudioUiState(
                    characters = project?.characters.orEmpty(),
                    characterImages = imgs,
                    jobs = jobs,
                    selectedProvider = settings.selectedImageProvider,
                    messageMy = msg,
                    errorMy = err
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CharacterStudioUiState())

    fun loadProject(projectId: Long) {
        activeProjectId.value = projectId
    }

    fun generateReference(characterId: Long, providerOption: ImageProviderOption) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            imageStudioRepository.enqueueCharacterReferenceGeneration(pid, characterId, providerOption = providerOption)
                .onSuccess { messageFlow.value = "Character Reference ပုံထုတ်လုပ်မှု Queue ထဲသို့ ထည့်သွင်းပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun uploadReferencePhoto(characterId: Long, uri: Uri) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            imageStudioRepository.uploadCharacterReferenceFromUri(pid, characterId, uri, setAsApprovedPrimary = true)
                .onSuccess { messageFlow.value = "Reference ပုံကို အောင်မြင်စွာ သိမ်းဆည်းအတည်ပြုပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun approveImage(characterId: Long, imageId: Long) {
        viewModelScope.launch {
            imageStudioRepository.approveCharacterImage(characterId, imageId)
            messageFlow.value = "Primary Character Reference အဖြစ် အတည်ပြုပြီးပါပြီ။"
        }
    }

    fun updateCharacter(profile: CharacterProfile) {
        viewModelScope.launch {
            projectRepository.upsertCharacter(profile)
            messageFlow.value = "${profile.name} Profile ကို သိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun dismissMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }
}
