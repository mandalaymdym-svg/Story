package com.example.ai

import com.example.domain.AiProviderType
import com.example.domain.GeneratedStoryPayload
import com.example.domain.StoryGenerationRequest

sealed interface StoryGenerationResult {
    data class Success(
        val payload: GeneratedStoryPayload,
        val providerUsed: AiProviderType,
        val isDemoResult: Boolean
    ) : StoryGenerationResult

    data class QuotaExceeded(
        val messageMy: String,
        val canUseDemoOption: Boolean = true
    ) : StoryGenerationResult

    data class RateLimited(
        val retryAfterSeconds: Int,
        val messageMy: String
    ) : StoryGenerationResult

    data class Error(
        val messageMy: String,
        val canUseDemoOption: Boolean = true
    ) : StoryGenerationResult
}

interface StoryWriterProvider {
    val providerType: AiProviderType
    suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingProgress: (String) -> Unit = {}
    ): StoryGenerationResult
}
