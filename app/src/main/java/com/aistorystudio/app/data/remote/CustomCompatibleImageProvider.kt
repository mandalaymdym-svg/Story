package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.provider.ImageAvailabilityResult
import com.aistorystudio.app.domain.provider.ImageBytesResult
import com.aistorystudio.app.domain.provider.ImageGenerationPayload
import com.aistorystudio.app.domain.provider.ImageGenerationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Allows advanced users to point to any compatible HTTPS text-to-image endpoint
 * without inventing undocumented vendor URLs.
 */
class CustomCompatibleImageProvider(
    private val okHttpClient: OkHttpClient,
    private val endpointProvider: () -> String,
    private val modelIdProvider: () -> String
) : ImageGenerationProvider {

    override val option: ImageProviderOption = ImageProviderOption.CUSTOM_COMPATIBLE_API
    override val supportsReferenceConditioning: Boolean = false

    override suspend fun checkAvailability(): ImageAvailabilityResult {
        val url = endpointProvider().trim()
        return if (url.startsWith("https://")) {
            ImageAvailabilityResult(
                isAvailable = true,
                supportsReferenceInput = false,
                statusMessageMy = "Custom HTTPS Endpoint သတ်မှတ်ထားပြီးဖြစ်သည်။"
            )
        } else {
            ImageAvailabilityResult(
                isAvailable = false,
                supportsReferenceInput = false,
                statusMessageMy = "Custom HTTPS Image Endpoint URL ထည့်သွင်းရန် လိုအပ်ပါသည်။",
                error = StudioError.ProviderUnavailable("Custom Image API", "HTTPS URL မထည့်ရသေးပါ။")
            )
        }
    }

    override suspend fun generateCharacterReference(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun generateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun regenerateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override fun cancelGeneration(requestTag: String) = Unit

    private suspend fun executeGenerate(payload: ImageGenerationPayload): ImageBytesResult =
        withContext(Dispatchers.IO) {
            val url = endpointProvider().trim()
            val model = modelIdProvider().trim().ifBlank { "custom-model" }
            if (!url.startsWith("https://")) {
                return@withContext ImageBytesResult.Failure(
                    StudioError.ProviderUnavailable("Custom Image API", "HTTPS Endpoint URL မှန်ကန်စွာ ထည့်သွင်းပါ။")
                )
            }
            val bodyJson = JSONObject().apply {
                put("model", model)
                put("prompt", payload.prompt)
                put("negative_prompt", payload.negativePrompt)
                put("width", payload.width)
                put("height", payload.height)
            }.toString()

            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext ImageBytesResult.Failure(
                            StudioError.ServerFailure("Custom Image API", resp.code)
                        )
                    }
                    val bytes = resp.body?.bytes() ?: ByteArray(0)
                    if (StudioImageStorage.detectMimeAndExtension(bytes) == null) {
                        return@withContext ImageBytesResult.Failure(
                            StudioError.ProviderUnavailable(
                                "Custom Image API",
                                "Response သည် မှန်ကန်သော ပုံဖိုင် (PNG/JPEG/WebP) မဟုတ်ပါ။"
                            )
                        )
                    }
                    ImageBytesResult.Success(
                        bytes = bytes,
                        providerName = option.displayNameMy,
                        modelName = model,
                        usedReferenceImage = false,
                        isMock = false
                    )
                }
            } catch (t: Throwable) {
                ImageBytesResult.Failure(HttpErrorMapper.mapException("Custom Image API", t))
            }
        }
}
