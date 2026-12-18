package com.example.ai

import android.content.Context
import android.util.Log
import com.example.domain.ImageProviderType
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.network.HfImageParameters
import com.example.network.HfImageRequest
import com.example.network.HuggingFaceImageApi
import com.example.utils.ProjectMediaStorage
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException

private const val TAG = "HuggingFaceImage"

/**
 * Modular Hugging Face Free Inference provider (FLUX.1-schnell).
 * Per security rules, no Hugging Face Access Token is stored or hardcoded inside the Android APK.
 * If the router rejects unauthenticated requests (401/403) or returns 503/429, clear Burmese
 * guidance is surfaced so the user can retry, switch to Pollinations Free, or upload manually.
 */
class HuggingFaceImageProvider(
    private val context: Context,
    private val huggingFaceApi: HuggingFaceImageApi
) : ImageGeneratorProvider {

    override val providerType: ImageProviderType = ImageProviderType.HUGGING_FACE_FREE
    override val supportsReferenceImage: Boolean = false

    override suspend fun generateSceneImage(
        project: StoryProject,
        scene: StoryScene,
        seedOffset: Int
    ): ImageGenerationResult {
        val fullPrompt = ImagePromptEnhancer.buildVerticalScenePrompt(project, scene)
        return try {
            val response = withContext(Dispatchers.IO) {
                huggingFaceApi.generateImage(
                    request = HfImageRequest(
                        inputs = fullPrompt,
                        parameters = HfImageParameters(
                            width = 768,
                            height = 1344,
                            num_inference_steps = 4
                        )
                    )
                )
            }

            when (response.code()) {
                401, 403 -> {
                    Log.w(TAG, "HF Inference unauthorized (HTTP ${response.code()})")
                    return ImageGenerationResult.Error(
                        messageMy = "Hugging Face Inference အတွက် မှန်ကန်သော HF_TOKEN လိုအပ်ပါသည်။ AI Provider Settings တွင် HF_TOKEN ထည့်သွင်းစစ်ဆေးပါ သို့မဟုတ် Pollinations AI / Manual Upload ကို ရွေးချယ်အသုံးပြုပါ။"
                    )
                }
                429 -> {
                    val retryAfter = response.headers()["Retry-After"]
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 180) ?: 20
                    return ImageGenerationResult.RateLimited(
                        retryAfterSeconds = retryAfter,
                        messageMy = "Hugging Face Rate Limit (429) ပြည့်သွားပါသည်။ $retryAfter စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
                    )
                }
                402 -> {
                    return ImageGenerationResult.QuotaExceeded(
                        messageMy = "Hugging Face Free Quota ကုန်ဆုံးသွားပါပြီ။ Pollinations AI သို့မဟုတ် Manual Upload ကို အသုံးပြုပါ။"
                    )
                }
                503 -> {
                    return ImageGenerationResult.Error(
                        messageMy = "Hugging Face Model စတင်နိုးထနေဆဲဖြစ်ပါသည် (503)။ ခေတ္တစောင့်ပြီး Retry နှိပ်ပါ။"
                    )
                }
            }

            if (!response.isSuccessful) {
                return ImageGenerationResult.Error(
                    messageMy = "Hugging Face မှ ပုံထုတ်လုပ်မှု မအောင်မြင်ပါ (HTTP ${response.code()})။"
                )
            }

            val bytes = withContext(Dispatchers.IO) { response.body()?.bytes() } ?: ByteArray(0)
            if (bytes.isEmpty()) {
                return ImageGenerationResult.Error(
                    messageMy = "Hugging Face မှ ပုံဒေတာ အလွတ်ပြန်လာပါသည်။"
                )
            }

            val savedFile = withContext(Dispatchers.IO) {
                ProjectMediaStorage.saveImageBytes(
                    context = context,
                    projectId = project.id,
                    sceneNumber = scene.sceneNumber,
                    bytes = bytes,
                    extension = "png"
                )
            }

            ImageGenerationResult.Success(
                filePath = savedFile.absolutePath,
                providerType = ImageProviderType.HUGGING_FACE_FREE
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            ImageGenerationResult.Error("Hugging Face ချိတ်ဆက်ချိန် ကြာမြင့်သွားပါသည်။ Retry နှိပ်ပါ။")
        } catch (e: IOException) {
            ImageGenerationResult.Error("အင်တာနက် ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး ထပ်မံကြိုးစားပါ။")
        } catch (e: Exception) {
            val safeError = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                .ifBlank { "Unknown" }
            ImageGenerationResult.Error("ပုံထုတ်လုပ်ရာတွင် အမှားဖြစ်ပွားပါသည် ($safeError)။")
        }
    }
}
