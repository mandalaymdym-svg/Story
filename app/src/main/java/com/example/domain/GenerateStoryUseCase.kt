package com.example.domain

import com.example.ai.StoryGenerationResult
import com.example.ai.StoryWriterRouter
import com.example.data.SettingsRepository
import com.example.data.StoryProjectRepository
import kotlinx.coroutines.flow.first

sealed interface GenerateStoryOutcome {
    data class Created(val projectId: Long, val isDemoResult: Boolean) : GenerateStoryOutcome
    data class QuotaExceeded(val messageMy: String) : GenerateStoryOutcome
    data class RateLimited(val retryAfterSeconds: Int, val messageMy: String) : GenerateStoryOutcome
    data class Failure(val messageMy: String, val canTryDemo: Boolean = true) : GenerateStoryOutcome
}

class GenerateStoryUseCase(
    private val router: StoryWriterRouter,
    private val projectRepository: StoryProjectRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(
        request: StoryGenerationRequest,
        existingProjectId: Long = 0L,
        forceProvider: AiProviderType? = null,
        onStreamingProgress: (String) -> Unit = {}
    ): GenerateStoryOutcome {
        if (request.promptInput.isBlank()) {
            return GenerateStoryOutcome.Failure(
                messageMy = "ပုံပြင်ဖန်တီးရန် စိတ်ကူးတစ်ခုခုကို ဦးစွာရေးသားပေးပါ။",
                canTryDemo = false
            )
        }

        val currentSettings = settingsRepository.settingsFlow.first()
        val activeProvider = forceProvider ?: currentSettings.selectedProvider
        val backupProvider = if (forceProvider == null && currentSettings.allowBackupFallback) {
            currentSettings.backupProvider
        } else {
            null
        }
        return when (
            val result = router.generateStory(
                providerType = activeProvider,
                request = request,
                backupProviderType = backupProvider,
                onStreamingProgress = onStreamingProgress
            )
        ) {
            is StoryGenerationResult.Success -> {
                val savedId = projectRepository.createOrReplaceProjectFromGeneration(
                    existingProjectId = existingProjectId,
                    request = request,
                    payload = result.payload,
                    providerUsed = result.providerUsed,
                    isDemoResult = result.isDemoResult
                )
                GenerateStoryOutcome.Created(
                    projectId = savedId,
                    isDemoResult = result.isDemoResult
                )
            }
            is StoryGenerationResult.QuotaExceeded -> {
                GenerateStoryOutcome.QuotaExceeded(result.messageMy)
            }
            is StoryGenerationResult.RateLimited -> {
                GenerateStoryOutcome.RateLimited(result.retryAfterSeconds, result.messageMy)
            }
            is StoryGenerationResult.Error -> {
                GenerateStoryOutcome.Failure(result.messageMy, result.canUseDemoOption)
            }
        }
    }
}
