package com.aistorystudio.app.feature.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.StoryGenerationOutcome
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryGenerationStage
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.usecase.CreateProjectUseCase
import com.aistorystudio.app.domain.usecase.GenerateStoryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreateProjectUiState(
    val title: String = "",
    val storyIdea: String = "",
    val language: StoryLanguage = StoryLanguage.MYANMAR,
    val storyStyle: StoryStyle = StoryStyle.JATAKA_TALE,
    val customStyleLabel: String = "",
    val storyTone: StoryTone = StoryTone.INSPIRATIONAL,
    val targetDurationSeconds: Int = 60,
    val targetAudience: String = "မြန်မာ ဇာတ်တော် နားဆင်သူများ",
    val additionalInstructions: String = "",
    val isSubmitting: Boolean = false,
    val activeStage: StoryGenerationStage? = null,
    val errorMy: String? = null,
    val warningsMy: List<String> = emptyList(),
    val createdProjectId: Long? = null,
    val openEditorReady: Boolean = false
)

class CreateProjectViewModel(
    private val createProjectUseCase: CreateProjectUseCase,
    private val generateStoryUseCase: GenerateStoryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateProjectUiState())
    val uiState: StateFlow<CreateProjectUiState> = _uiState.asStateFlow()

    fun onTitleChange(v: String) = _uiState.update { it.copy(title = v, errorMy = null) }
    fun onIdeaChange(v: String) = _uiState.update { it.copy(storyIdea = v, errorMy = null) }
    fun onLanguageSelect(v: StoryLanguage) = _uiState.update { it.copy(language = v) }
    fun onStyleSelect(v: StoryStyle) = _uiState.update { it.copy(storyStyle = v) }
    fun onCustomStyleChange(v: String) = _uiState.update { it.copy(customStyleLabel = v) }
    fun onToneSelect(v: StoryTone) = _uiState.update { it.copy(storyTone = v) }
    fun onDurationSelect(sec: Int) = _uiState.update { it.copy(targetDurationSeconds = sec) }
    fun onAudienceChange(v: String) = _uiState.update { it.copy(targetAudience = v) }
    fun onInstructionsChange(v: String) = _uiState.update { it.copy(additionalInstructions = v) }

    fun createDraftOnly() {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMy = null) }
            createProjectUseCase(
                title = state.title,
                storyIdea = state.storyIdea,
                language = state.language,
                targetDurationSeconds = state.targetDurationSeconds,
                storyStyle = state.storyStyle,
                customStyleLabel = state.customStyleLabel,
                storyTone = state.storyTone,
                targetAudience = state.targetAudience,
                additionalInstructions = state.additionalInstructions
            ).onSuccess { pid ->
                _uiState.update { it.copy(isSubmitting = false, createdProjectId = pid, openEditorReady = true) }
            }.onFailure { err ->
                _uiState.update { it.copy(isSubmitting = false, errorMy = err.message ?: "ပရောဂျက် ဖန်တီး၍မရပါ။") }
            }
        }
    }

    fun createAndGenerateStory(overrideProvider: AiProviderId? = null) {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMy = null, warningsMy = emptyList()) }
            val projectId = createProjectUseCase(
                title = state.title,
                storyIdea = state.storyIdea,
                language = state.language,
                targetDurationSeconds = state.targetDurationSeconds,
                storyStyle = state.storyStyle,
                customStyleLabel = state.customStyleLabel,
                storyTone = state.storyTone,
                targetAudience = state.targetAudience,
                additionalInstructions = state.additionalInstructions
            ).getOrElse { err ->
                _uiState.update { it.copy(isSubmitting = false, errorMy = err.message) }
                return@launch
            }

            val req = StoryGenerationRequest(
                projectId = projectId,
                projectTitle = state.title.ifBlank { state.storyIdea.take(36) },
                storyIdea = state.storyIdea,
                language = state.language,
                storyStyle = state.storyStyle,
                customStyleLabel = state.customStyleLabel,
                storyTone = state.storyTone,
                targetDurationSeconds = state.targetDurationSeconds,
                targetAudience = state.targetAudience,
                additionalInstructions = state.additionalInstructions
            )

            when (val outcome = generateStoryUseCase(req, overrideProvider = overrideProvider) { stage ->
                _uiState.update { it.copy(activeStage = stage) }
            }) {
                is StoryGenerationOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            activeStage = null,
                            warningsMy = outcome.validationWarningsMy,
                            createdProjectId = projectId,
                            openEditorReady = true
                        )
                    }
                }
                is StoryGenerationOutcome.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            activeStage = null,
                            createdProjectId = projectId,
                            errorMy = outcome.error.userMessageMy
                        )
                    }
                }
            }
        }
    }

    fun consumeNavigation() {
        _uiState.update { it.copy(openEditorReady = false) }
    }

    fun clearError() = _uiState.update { it.copy(errorMy = null) }
}
