package com.example.ai

import com.example.domain.ImageProviderType
import com.example.domain.StoryProject
import com.example.domain.StoryScene

sealed interface ImageGenerationResult {
    data class Success(
        val filePath: String,
        val providerType: ImageProviderType
    ) : ImageGenerationResult

    data class RateLimited(
        val retryAfterSeconds: Int,
        val messageMy: String
    ) : ImageGenerationResult

    data class QuotaExceeded(
        val messageMy: String
    ) : ImageGenerationResult

    data class Error(
        val messageMy: String
    ) : ImageGenerationResult
}

interface ImageGeneratorProvider {
    val providerType: ImageProviderType
    val supportsReferenceImage: Boolean

    suspend fun generateSceneImage(
        project: StoryProject,
        scene: StoryScene,
        seedOffset: Int = 0
    ): ImageGenerationResult
}
