package com.example.ai

import com.example.domain.AiProviderType
import com.example.domain.StoryGenerationRequest

class StoryWriterRouter(
    private val geminiProvider: StoryWriterProvider,
    private val groqProvider: StoryWriterProvider,
    private val localDemoProvider: StoryWriterProvider
) {
    private fun providerFor(type: AiProviderType): StoryWriterProvider {
        return when (type) {
            AiProviderType.GEMINI_FREE -> geminiProvider
            AiProviderType.GROQ_API -> groqProvider
            AiProviderType.LOCAL_DEMO -> localDemoProvider
        }
    }

    /**
     * Generates a story using [providerType]. If [backupProviderType] is supplied (distinct from
     * primary and not LOCAL_DEMO) and the primary fails without succeeding, falls back ONLY to the
     * designated Free-Tier Backup Provider (never to a paid tier or silent Demo fallback).
     */
    suspend fun generateStory(
        providerType: AiProviderType,
        request: StoryGenerationRequest,
        backupProviderType: AiProviderType? = null,
        onStreamingProgress: (String) -> Unit = {}
    ): StoryGenerationResult {
        val primaryResult = providerFor(providerType).generateStory(request, onStreamingProgress)
        if (primaryResult is StoryGenerationResult.Success) {
            return primaryResult
        }

        val backup = backupProviderType
        if (backup != null &&
            backup != providerType &&
            backup != AiProviderType.LOCAL_DEMO &&
            providerType != AiProviderType.LOCAL_DEMO
        ) {
            onStreamingProgress("Primary (${providerType.displayNameMy}) မအောင်မြင်သဖြင့် Backup (${backup.displayNameMy}) ဖြင့် စမ်းသပ်နေပါသည်...")
            val backupResult = providerFor(backup).generateStory(request, onStreamingProgress)
            if (backupResult is StoryGenerationResult.Success) {
                return backupResult
            }
            // Return informative combined error if backup also failed cleanly
            val primaryMsg = extractMessage(primaryResult)
            val backupMsg = extractMessage(backupResult)
            if (primaryMsg.isNotBlank() && backupMsg.isNotBlank()) {
                return StoryGenerationResult.Error(
                    messageMy = "Primary (${providerType.displayNameMy}): $primaryMsg\n\nBackup (${backup.displayNameMy}): $backupMsg"
                )
            }
        }

        return primaryResult
    }

    private fun extractMessage(result: StoryGenerationResult): String = when (result) {
        is StoryGenerationResult.Success -> ""
        is StoryGenerationResult.Error -> result.messageMy
        is StoryGenerationResult.QuotaExceeded -> result.messageMy
        is StoryGenerationResult.RateLimited -> result.messageMy
    }
}
