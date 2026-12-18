package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.network.api.PollinationsImageApiService
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.provider.ImageAvailabilityResult
import com.aistorystudio.app.domain.provider.ImageBytesResult
import com.aistorystudio.app.domain.provider.ImageGenerationPayload
import com.aistorystudio.app.domain.provider.ImageGenerationProvider
import kotlinx.coroutines.CancellationException
import java.net.URLEncoder
import kotlin.math.abs

class PollinationsImageProvider(
    private val apiService: PollinationsImageApiService
) : ImageGenerationProvider {

    override val option: ImageProviderOption = ImageProviderOption.POLLINATIONS_FREE
    override val supportsReferenceConditioning: Boolean = false

    override suspend fun checkAvailability(): ImageAvailabilityResult {
        return ImageAvailabilityResult(
            isAvailable = true,
            supportsReferenceInput = false,
            statusMessageMy = "Pollinations AI Keyless Text-to-Image အသင့်ရှိပါသည်။ (Reference Image Conditioning မပါဝင်ပါ — Prompt ဖြင့်သာ ထိန်းသိမ်းသည်)"
        )
    }

    override suspend fun generateCharacterReference(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun generateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override suspend fun regenerateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        executeGenerate(payload)

    override fun cancelGeneration(requestTag: String) {
        // Handled cooperatively by coroutine cancellation / WorkManager stop
    }

    private suspend fun executeGenerate(payload: ImageGenerationPayload): ImageBytesResult {
        return try {
            val encodedPrompt = URLEncoder.encode(payload.prompt.take(900), "UTF-8")
                .replace("+", "%20")
            val seed = if (payload.seed != 0) abs(payload.seed) else (System.currentTimeMillis() % 99999).toInt()
            val response = apiService.generateImage(
                encodedPrompt = encodedPrompt,
                model = "flux",
                width = payload.width.coerceIn(512, 1080),
                height = payload.height.coerceIn(512, 1920),
                seed = seed,
                noLogo = true,
                enhance = false
            )
            if (!response.isSuccessful) {
                return ImageBytesResult.Failure(
                    HttpErrorMapper.mapHttpFailure("Pollinations AI", "flux", response)
                )
            }
            val bytes = response.body()?.bytes() ?: ByteArray(0)
            if (StudioImageStorage.detectMimeAndExtension(bytes) == null) {
                return ImageBytesResult.Failure(
                    StudioError.ProviderUnavailable(
                        "Pollinations AI",
                        "ရရှိလာသော ဒေတာသည် မှန်ကန်သော ပုံဖိုင်မဟုတ်ပါ။ ထပ်မံကြိုးစားပါ သို့မဟုတ် ကိုယ်တိုင်ပုံတင်ပါ။"
                    )
                )
            }
            ImageBytesResult.Success(
                bytes = bytes,
                providerName = option.displayNameMy,
                modelName = "flux",
                usedReferenceImage = false,
                isMock = false
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            ImageBytesResult.Failure(HttpErrorMapper.mapException("Pollinations AI", t))
        }
    }
}
