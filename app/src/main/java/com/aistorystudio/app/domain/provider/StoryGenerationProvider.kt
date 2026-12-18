package com.aistorystudio.app.domain.provider

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.StoryGenerationRequest

sealed interface ProviderStoryResult {
    data class Success(val bundle: GeneratedStoryBundle) : ProviderStoryResult
    data class Failure(val error: StudioError) : ProviderStoryResult
}

data class ProviderHealthCheck(
    val authPassed: Boolean,
    val generationPassed: Boolean,
    val samplePreview: String = "",
    val error: StudioError? = null
)

interface StoryGenerationProvider {
    val providerId: AiProviderId

    suspend fun verifyAuthentication(secret: String, modelId: String): ProviderHealthCheck

    suspend fun verifyGeneration(secret: String, modelId: String): ProviderHealthCheck

    suspend fun generateStory(
        request: StoryGenerationRequest,
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderStoryResult
}
