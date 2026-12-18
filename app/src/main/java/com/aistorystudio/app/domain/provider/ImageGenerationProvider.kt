package com.aistorystudio.app.domain.provider

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.VisualStyleOption

data class ImageGenerationPayload(
    val projectId: Long,
    val prompt: String,
    val negativePrompt: String,
    val artStyle: VisualStyleOption,
    val aspectRatio: String = "9:16",
    val width: Int = 720,
    val height: Int = 1280,
    val seed: Int = 0,
    val referenceImageLocalPath: String? = null
)

data class ImageAvailabilityResult(
    val isAvailable: Boolean,
    val supportsReferenceInput: Boolean,
    val statusMessageMy: String,
    val error: StudioError? = null
)

sealed interface ImageBytesResult {
    data class Success(
        val bytes: ByteArray,
        val providerName: String,
        val modelName: String,
        val sourceUrl: String? = null,
        val usedReferenceImage: Boolean = false,
        val isMock: Boolean = false
    ) : ImageBytesResult

    data class Failure(val error: StudioError) : ImageBytesResult
}

interface ImageGenerationProvider {
    val option: ImageProviderOption
    val supportsReferenceConditioning: Boolean

    suspend fun checkAvailability(): ImageAvailabilityResult

    suspend fun generateCharacterReference(payload: ImageGenerationPayload): ImageBytesResult

    suspend fun generateSceneImage(payload: ImageGenerationPayload): ImageBytesResult

    suspend fun regenerateSceneImage(payload: ImageGenerationPayload): ImageBytesResult

    fun cancelGeneration(requestTag: String)
}
