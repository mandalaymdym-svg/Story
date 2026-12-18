package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.data.StoryProjectRepository
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.GenerateStoryOutcome
import com.example.domain.GenerateStoryUseCase
import com.example.domain.StoryGenerationRequest
import com.example.domain.StoryLanguage
import com.example.domain.StoryProject
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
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

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(
        val progressMessage: String,
        val isDemoRun: Boolean = false
    ) : GenerationUiState

    data class Error(
        val messageMy: String,
        val canTryDemo: Boolean = true,
        val retryAfterSeconds: Int = 0
    ) : GenerationUiState
}

data class HomeUiState(
    val promptInput: String = "",
    val selectedDurationSeconds: Int = 60,
    val selectedLanguage: StoryLanguage = StoryLanguage.MYANMAR,
    val generationState: GenerationUiState = GenerationUiState.Idle
)

class HomeViewModel(
    private val generateStoryUseCase: GenerateStoryUseCase,
    private val settingsRepository: SettingsRepository,
    projectRepository: StoryProjectRepository
) : ViewModel() {

    companion object {
        const val EXAMPLE_STORY_IDEA =
            "ကြွက်သေတစ်ကောင်ကို အရင်းပြုပြီး ချမ်းသာသွားတဲ့ ဆင်းရဲသားကောင်လေး"
        val DURATION_OPTIONS = listOf(30, 60, 90, 120)
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val recentProjects: StateFlow<List<StoryProject>> = projectRepository.observeAllProjects()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = settingsRepository.settingsFlow.first()
            _uiState.update {
                it.copy(
                    selectedDurationSeconds = saved.defaultDurationSeconds,
                    selectedLanguage = saved.defaultLanguage
                )
            }
        }
    }

    fun onPromptChanged(newText: String) {
        _uiState.update {
            it.copy(
                promptInput = newText,
                generationState = if (it.generationState is GenerationUiState.Error) {
                    GenerationUiState.Idle
                } else {
                    it.generationState
                }
            )
        }
    }

    fun applyExampleIdea() {
        _uiState.update {
            it.copy(
                promptInput = EXAMPLE_STORY_IDEA,
                generationState = GenerationUiState.Idle
            )
        }
    }

    fun onDurationSelected(seconds: Int) {
        _uiState.update { it.copy(selectedDurationSeconds = seconds) }
    }

    fun onLanguageSelected(language: StoryLanguage) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun dismissError() {
        countdownJob?.cancel()
        _uiState.update { it.copy(generationState = GenerationUiState.Idle) }
    }

    fun startCreating(
        forceDemoMode: Boolean = false,
        onCreated: (Long) -> Unit
    ) {
        val current = _uiState.value
        if (current.generationState is GenerationUiState.Loading) return

        val trimmed = current.promptInput.trim()
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(
                    generationState = GenerationUiState.Error(
                        messageMy = "ပုံပြင်စိတ်ကူး စာသားတစ်ခုခုကို အရင်ရေးသားပေးပါ။",
                        canTryDemo = false
                    )
                )
            }
            return
        }

        countdownJob?.cancel()
        viewModelScope.launch {
            val providerOverride = if (forceDemoMode) AiProviderType.LOCAL_DEMO else null
            val activeProvider = providerOverride ?: settingsRepository.settingsFlow.first().selectedProvider
            val isDemo = activeProvider == AiProviderType.LOCAL_DEMO

            _uiState.update {
                it.copy(
                    generationState = GenerationUiState.Loading(
                        progressMessage = if (isDemo) {
                            "Demo ပုံပြင်နှင့် ဇာတ်ဝင်ခန်းများ ပြင်ဆင်နေပါသည်..."
                        } else {
                            "AI မှ မြန်မာပုံပြင်နှင့် ဇာတ်ဝင်ခန်းများ ဖန်တီးနေပါသည်..."
                        },
                        isDemoRun = isDemo
                    )
                )
            }

            try {
                val request = StoryGenerationRequest(
                    promptInput = trimmed,
                    targetDurationSeconds = current.selectedDurationSeconds,
                    language = current.selectedLanguage
                )

                val outcome = generateStoryUseCase(
                    request = request,
                    forceProvider = providerOverride,
                    onStreamingProgress = { streamed ->
                        val hint = when {
                            streamed.contains("Groq") || streamed.contains("Gemini") || streamed.contains("Backup") -> streamed
                            streamed.contains("scenes") -> "ဇာတ်ဝင်ခန်း (Scene Breakdown) များ ခွဲခြမ်းစိတ်ဖြာနေပါသည်..."
                            else -> "ပုံပြင်ဇာတ်လမ်း စာသားများ ရေးဖွဲ့နေပါသည်..."
                        }
                        _uiState.update { state ->
                            if (state.generationState is GenerationUiState.Loading) {
                                state.copy(
                                    generationState = state.generationState.copy(progressMessage = hint)
                                )
                            } else {
                                state
                            }
                        }
                    }
                )

                when (outcome) {
                    is GenerateStoryOutcome.Created -> {
                        _uiState.update { it.copy(generationState = GenerationUiState.Idle) }
                        onCreated(outcome.projectId)
                    }
                    is GenerateStoryOutcome.QuotaExceeded -> {
                        _uiState.update {
                            it.copy(
                                generationState = GenerationUiState.Error(
                                    messageMy = outcome.messageMy,
                                    canTryDemo = true
                                )
                            )
                        }
                    }
                    is GenerateStoryOutcome.RateLimited -> {
                        startRateLimitCountdown(outcome.retryAfterSeconds, outcome.messageMy)
                    }
                    is GenerateStoryOutcome.Failure -> {
                        _uiState.update {
                            it.copy(
                                generationState = GenerationUiState.Error(
                                    messageMy = outcome.messageMy,
                                    canTryDemo = outcome.canTryDemo
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                    .ifBlank { "ပုံပြင်ဖန်တီးမှု မအောင်မြင်ပါ။" }
                _uiState.update {
                    it.copy(
                        generationState = GenerationUiState.Error(
                            messageMy = safeMsg,
                            canTryDemo = true
                        )
                    )
                }
            }
        }
    }

    private fun startRateLimitCountdown(initialSeconds: Int, baseMessage: String) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = initialSeconds
            while (remaining > 0) {
                _uiState.update {
                    it.copy(
                        generationState = GenerationUiState.Error(
                            messageMy = "$baseMessage\n(ကျန်ရှိချိန် - $remaining စက္ကန့်)",
                            canTryDemo = true,
                            retryAfterSeconds = remaining
                        )
                    )
                }
                delay(1000L)
                remaining--
            }
            _uiState.update {
                it.copy(
                    generationState = GenerationUiState.Error(
                        messageMy = "ပြန်လည်ကြိုးစားနိုင်ပါပြီ။",
                        canTryDemo = true,
                        retryAfterSeconds = 0
                    )
                )
            }
        }
    }

    class Factory(
        private val generateStoryUseCase: GenerateStoryUseCase,
        private val settingsRepository: SettingsRepository,
        private val projectRepository: StoryProjectRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(generateStoryUseCase, settingsRepository, projectRepository) as T
        }
    }
}
