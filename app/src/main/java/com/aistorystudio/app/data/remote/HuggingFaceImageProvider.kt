package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.network.api.HuggingFaceHubService
import com.aistorystudio.app.core.network.api.HuggingFaceImageParameters
import com.aistorystudio.app.core.network.api.HuggingFaceImageRequest
import com.aistorystudio.app.core.network.api.HuggingFaceImageService
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.provider.ImageAvailabilityResult
import com.aistorystudio.app.domain.provider.ImageBytesResult
import com.aistorystudio.app.domain.provider.ImageGenerationPayload
import com.aistorystudio.app.domain.provider.ImageGenerationProvider
import kotlinx.coroutines.CancellationException

class HuggingFaceImageProvider(
    private val hubService: HuggingFaceHubService,
    private val imageService: HuggingFaceImageService,
    private val tokenProvider: () -> String,
    private val modelIdProvider: () -> String
) : ImageGenerationProvider {

    override val option: ImageProviderOption = ImageProviderOption.HUGGING_FACE_INFERENCE
    override val supportsReferenceConditioning: Boolean = false

    @Volatile
    private var cancelledTags = mutableSetOf<String>()

    override suspend fun checkAvailability(): ImageAvailabilityResult {
        val token = tokenProvider().trim()
        if (token.isBlank()) {
            return ImageAvailabilityResult(
                isAvailable = false,
                supportsReferenceInput = false,
                statusMessageMy = "Hugging Face Access Token မထည့်ရသေးပါ။ ဆက်တင်တွင် Token ထည့်သွင်းပါ။",
                error = StudioError.Unauthorized("Hugging Face")
            )
        }
        return try {
            val response = hubService.whoAmI("Bearer $token")
            if (!response.isSuccessful) {
                val err = HttpErrorMapper.mapHttpFailure("Hugging Face", modelIdProvider(), response, token)
                ImageAvailabilityResult(
                    isAvailable = false,
                    supportsReferenceInput = false,
                    statusMessageMy = err.userMessageMy,
                    error = err
                )
            } else {
                val name = response.body()?.name.orEmpty().ifBlank { "HF Account" }
                ImageAvailabilityResult(
                    isAvailable = true,
                    supportsReferenceInput = false,
                    statusMessageMy = "HF Token မှန်ကန်ပါသည် ($name) — Free Inference Quota ရှိမှသာ ပုံထုတ်နိုင်ပါမည်။"
                )
            }
        } catch (t: Throwable) {
            val err = HttpErrorMapper.mapException("Hugging Face", t, token)
            ImageAvailabilityResult(
                isAvailable = false,
                supportsReferenceInput = false,
                statusMessageMy = err.userMessageMy,
                error = err
            )
        }
    }

    override suspend fun generateCharacterReference(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun generateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun regenerateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override fun cancelGeneration(requestTag: String) {
        cancelledTags.add(requestTag)
    }

    private suspend fun executeGenerate(payload: ImageGenerationPayload): ImageBytesResult {
        val token = tokenProvider().trim()
        val modelId = modelIdProvider().trim()
        if (token.isBlank()) {
            return ImageBytesResult.Failure(StudioError.Unauthorized("Hugging Face"))
        }
        if (modelId.isBlank()) {
            return ImageBytesResult.Failure(
                StudioError.ProviderUnavailable("Hugging Face", "Image Model ID သတ်မှတ်ထားခြင်းမရှိပါ။")
            )
        }
        return try {
            val body = HuggingFaceImageRequest(
                inputs = payload.prompt,
                parameters = HuggingFaceImageParameters(
                    width = payload.width.coerceIn(512, 1080),
                    height = payload.height.coerceIn(512, 1920),
                    negativePrompt = payload.negativePrompt.takeIf { it.isNotBlank() },
                    numInferenceSteps = 4
                )
            )
            val response = imageService.generateImage(
                modelPath = modelId,
                authorization = "Bearer $token",
                body = body
            )
            if (!response.isSuccessful) {
                return ImageBytesResult.Failure(
                    HttpErrorMapper.mapHttpFailure("Hugging Face", modelId, response, token)
                )
            }
            val bytes = response.body()?.bytes() ?: ByteArray(0)
            if (StudioImageStorage.detectMimeAndExtension(bytes) == null) {
                return ImageBytesResult.Failure(
                    StudioError.ProviderUnavailable(
                        "Hugging Face",
                        "ရရှိလာသော ဒေတာသည် မှန်ကန်သော PNG/JPEG ပုံဖိုင်မဟုတ်ပါ။"
                    )
                )
            }
            ImageBytesResult.Success(
                bytes = bytes,
                providerName = option.displayNameMy,
                modelName = modelId,
                usedReferenceImage = false,
                isMock = false
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            ImageBytesResult.Failure(HttpErrorMapper.mapException("Hugging Face", t, token))
        }
    }
}
