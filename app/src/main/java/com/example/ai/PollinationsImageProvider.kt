package com.example.ai

import android.content.Context
import android.util.Log
import com.example.domain.ImageProviderType
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.network.PollinationsImageApi
import com.example.utils.ProjectMediaStorage
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val TAG = "PollinationsImage"

class PollinationsImageProvider(
    private val context: Context,
    private val pollinationsApi: PollinationsImageApi
) : ImageGeneratorProvider {

    override val providerType: ImageProviderType = ImageProviderType.POLLINATIONS_FREE
    override val supportsReferenceImage: Boolean = false

    @Volatile
    private var rateLimitUntilMillis: Long = 0L

    override suspend fun generateSceneImage(
        project: StoryProject,
        scene: StoryScene,
        seedOffset: Int
    ): ImageGenerationResult {
        val now = System.currentTimeMillis()
        if (now < rateLimitUntilMillis) {
            val remaining = ((rateLimitUntilMillis - now) / 1000L).toInt().coerceAtLeast(1)
            return ImageGenerationResult.RateLimited(
                retryAfterSeconds = remaining,
                messageMy = "အခမဲ့ပုံထုတ်လုပ်မှု Rate Limit (429) ကြောင့် $remaining စက္ကန့် စောင့်ဆိုင်းပြီးမှ ပြန်လည်ကြိုးစားပါ။"
            )
        }

        val fullPrompt = ImagePromptEnhancer.buildVerticalScenePrompt(project, scene)
        val encodedPrompt = URLEncoder.encode(fullPrompt, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val url = "https://image.pollinations.ai/prompt/$encodedPrompt"
        val deterministicSeed = ((project.id * 1000L) + scene.sceneNumber + seedOffset).toInt()
            .let { if (it <= 0) 42 + scene.sceneNumber else it }

        return try {
            val response = withContext(Dispatchers.IO) {
                pollinationsApi.generateImage(
                    url = url,
                    width = 768,
                    height = 1344,
                    model = "flux",
                    noLogo = true,
                    seed = deterministicSeed
                )
            }

            if (response.code() == 429) {
                val retryAfter = response.headers()["Retry-After"]
                    ?.trim()
                    ?.toIntOrNull()
                    ?.coerceIn(1, 180)
                    ?: 15
                rateLimitUntilMillis = System.currentTimeMillis() + (retryAfter * 1000L)
                return ImageGenerationResult.RateLimited(
                    retryAfterSeconds = retryAfter,
                    messageMy = "ပုံထုတ်လုပ်မှု Rate Limit (429) ပြည့်သွားပါသည်။ $retryAfter စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
                )
            }

            if (response.code() == 402) {
                return ImageGenerationResult.QuotaExceeded(
                    messageMy = "အခမဲ့ပုံထုတ်လုပ်ခွင့် Quota ပြည့်သွားပါပြီ။ Manual Upload ဖြင့် ပုံထည့်နိုင်ပါသည်။"
                )
            }

            if (!response.isSuccessful) {
                Log.e(TAG, "Pollinations returned HTTP ${response.code()}")
                return ImageGenerationResult.Error(
                    messageMy = "ပုံထုတ်လုပ်သည့် Server ယာယီမအောင်မြင်ပါ (HTTP ${response.code()})။ ထပ်မံကြိုးစားပါ သို့မဟုတ် ပုံတင်ပါ။"
                )
            }

            val bytes = withContext(Dispatchers.IO) {
                response.body()?.bytes()
            } ?: ByteArray(0)

            if (bytes.isEmpty()) {
                return ImageGenerationResult.Error(
                    messageMy = "Server မှ ပုံဒေတာ အလွတ်ပြန်လာပါသည်။ ထပ်မံကြိုးစားပါ။"
                )
            }

            val contentType = response.headers()["Content-Type"].orEmpty().lowercase()
            val ext = if ("jpeg" in contentType || "jpg" in contentType) "jpg" else "png"

            val savedFile = withContext(Dispatchers.IO) {
                ProjectMediaStorage.saveImageBytes(
                    context = context,
                    projectId = project.id,
                    sceneNumber = scene.sceneNumber,
                    bytes = bytes,
                    extension = ext
                )
            }

            ImageGenerationResult.Success(
                filePath = savedFile.absolutePath,
                providerType = ImageProviderType.POLLINATIONS_FREE
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Pollinations image request timed out", e)
            ImageGenerationResult.Error(
                messageMy = "ပုံထုတ်လုပ်ချိန် ကြာမြင့်သွားပါသည်။ Retry နှိပ်၍ ထပ်မံကြိုးစားပါ။"
            )
        } catch (e: IOException) {
            Log.e(TAG, "Network error generating image", e)
            ImageGenerationResult.Error(
                messageMy = "အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး Retry သို့မဟုတ် Manual Upload ကို သုံးပါ။"
            )
        } catch (e: Exception) {
            val safeError = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                .ifBlank { "Unknown" }
            Log.e(TAG, "Unexpected image generation error: $safeError")
            ImageGenerationResult.Error(
                messageMy = "ပုံထုတ်လုပ်ရာတွင် အမှားဖြစ်ပွားပါသည် ($safeError)။"
            )
        }
    }
}
