package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.StoryProjectRepository
import com.example.domain.AiProviderType
import com.example.domain.GenerateStoryOutcome
import com.example.domain.GenerateStoryUseCase
import com.example.domain.ProjectStatus
import com.example.domain.StoryGenerationRequest
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PreviewActionState(
    val isRegenerating: Boolean = false,
    val regenerateStatusMessage: String = "",
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class PreviewViewModel(
    private val projectId: Long,
    private val projectRepository: StoryProjectRepository,
    private val generateStoryUseCase: GenerateStoryUseCase
) : ViewModel() {

    val project: StateFlow<StoryProject?> = projectRepository.observeProjectById(projectId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _actionState = MutableStateFlow(PreviewActionState())
    val actionState: StateFlow<PreviewActionState> = _actionState.asStateFlow()

    fun updateStoryText(newTitle: String, newStoryText: String) {
        val current = project.value ?: return
        viewModelScope.launch {
            projectRepository.updateStoryText(current, newTitle, newStoryText)
            _actionState.update { it.copy(infoMessage = "ပုံပြင်စာသားကို သိမ်းဆည်းပြီးပါပြီ။") }
        }
    }

    fun updateMasterCharacter(newDescription: String) {
        val current = project.value ?: return
        viewModelScope.launch {
            projectRepository.updateMasterCharacterDescription(current, newDescription)
            _actionState.update { it.copy(infoMessage = "အဓိကဇာတ်ကောင်ပုံစံကို သိမ်းဆည်းပြီးပါပြီ။") }
        }
    }

    fun updateScene(updatedScene: StoryScene) {
        val current = project.value ?: return
        viewModelScope.launch {
            projectRepository.updateScene(current, updatedScene)
            _actionState.update {
                it.copy(infoMessage = "အခန်း ${updatedScene.sceneNumber} ကို ပြင်ဆင်သိမ်းဆည်းပြီးပါပြီ။")
            }
        }
    }

    fun regenerateStory(forceDemoMode: Boolean = false) {
        val current = project.value ?: return
        if (_actionState.value.isRegenerating) return

        viewModelScope.launch {
            _actionState.update {
                it.copy(
                    isRegenerating = true,
                    regenerateStatusMessage = "ပုံပြင်နှင့် ဇာတ်ဝင်ခန်းအသစ် ပြန်လည်ဖန်တီးနေပါသည်...",
                    errorMessage = null,
                    infoMessage = null
                )
            }
            try {
                val outcome = generateStoryUseCase(
                    request = StoryGenerationRequest(
                        promptInput = current.promptInput,
                        targetDurationSeconds = current.targetDurationSeconds,
                        language = current.language
                    ),
                    existingProjectId = current.id,
                    forceProvider = if (forceDemoMode) AiProviderType.LOCAL_DEMO else null
                )

                when (outcome) {
                    is GenerateStoryOutcome.Created -> {
                        _actionState.update {
                            it.copy(
                                isRegenerating = false,
                                infoMessage = if (outcome.isDemoResult) {
                                    "Demo Mode ဖြင့် ပုံပြင်အသစ် ပြန်လည်ဖန်တီးပြီးပါပြီ။"
                                } else {
                                    "ပုံပြင်နှင့် ဇာတ်ဝင်ခန်းအသစ် ပြန်လည်ဖန်တီးပြီးပါပြီ။"
                                }
                            )
                        }
                    }
                    is GenerateStoryOutcome.QuotaExceeded -> {
                        _actionState.update {
                            it.copy(isRegenerating = false, errorMessage = outcome.messageMy)
                        }
                    }
                    is GenerateStoryOutcome.RateLimited -> {
                        _actionState.update {
                            it.copy(isRegenerating = false, errorMessage = outcome.messageMy)
                        }
                    }
                    is GenerateStoryOutcome.Failure -> {
                        _actionState.update {
                            it.copy(isRegenerating = false, errorMessage = outcome.messageMy)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                    .ifBlank { "ပြန်လည်ဖန်တီးမှု မအောင်မြင်ပါ။" }
                _actionState.update {
                    it.copy(
                        isRegenerating = false,
                        errorMessage = safeMsg
                    )
                }
            }
        }
    }

    fun markReadyForImageGeneration(onReady: () -> Unit) {
        val current = project.value ?: return
        viewModelScope.launch {
            projectRepository.updateProjectStatus(current, ProjectStatus.READY_FOR_IMAGES)
            onReady()
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    class Factory(
        private val projectId: Long,
        private val projectRepository: StoryProjectRepository,
        private val generateStoryUseCase: GenerateStoryUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PreviewViewModel(projectId, projectRepository, generateStoryUseCase) as T
        }
    }
}
