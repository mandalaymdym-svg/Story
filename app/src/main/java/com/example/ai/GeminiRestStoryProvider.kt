package com.example.ai

import android.util.Log
import com.example.data.SettingsRepository
import com.example.domain.AiProviderConfig
import com.example.domain.AiProviderType
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.StoryGenerationRequest
import com.example.network.GeminiApiService
import com.example.network.GeminiContent
import com.example.network.GeminiGenerateRequest
import com.example.network.GeminiGenerationConfig
import com.example.network.GeminiPart
import com.example.utils.SecuritySanitizer
import com.example.utils.StoryJsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.net.SocketTimeoutException

private const val TAG = "GeminiRestProvider"

class GeminiRestStoryProvider(
    private val geminiApiService: GeminiApiService,
    private val settingsRepository: SettingsRepository
) : StoryWriterProvider {

    override val providerType: AiProviderType = AiProviderType.GEMINI_FREE

    @Volatile
    private var rateLimitBlockedUntilMillis: Long = 0L

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingProgress: (String) -> Unit
    ): StoryGenerationResult {
        val now = System.currentTimeMillis()
        if (now < rateLimitBlockedUntilMillis) {
            val remainingSec = ((rateLimitBlockedUntilMillis - now) / 1000L).toInt().coerceAtLeast(1)
            return StoryGenerationResult.RateLimited(
                retryAfterSeconds = remainingSec,
                messageMy = "Gemini Free Rate Limit (429) ကြောင့် $remainingSec စက္ကန့် စောင့်ဆိုင်းပေးပါ။"
            )
        }

        val apiKey = settingsRepository.resolveEffectiveKey(ManagedApiKeyProvider.GEMINI)
        if (apiKey.isBlank()) {
            return StoryGenerationResult.Error(
                messageMy = "GEMINI_API_KEY မထည့်သွင်းရသေးပါ။ AI Provider Settings တွင် Free API Key ထည့်ပါ သို့မဟုတ် Demo Mode ဖြင့် စမ်းသပ်ပါ။"
            )
        }

        val settings = settingsRepository.settingsFlow.first()
        if (!AiProviderConfig.isModelAllowedUnderFreeProtection(
                ManagedApiKeyProvider.GEMINI,
                AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL,
                settings.freeOnlyMode
            )
        ) {
            return StoryGenerationResult.Error(
                messageMy = "Free Only Mode ကြောင့် အခပေး Gemini Model ခေါ်ဆိုမှုကို တားမြစ်ထားပါသည်။"
            )
        }

        onStreamingProgress("Gemini Free (${AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL}) ဖြင့် ပုံပြင်ဖန်တီးနေပါသည်...")

        val prompt = StoryPromptBuilder.buildStoryAndScenePrompt(request) +
            "\n\nJSON SCHEMA KEYS REQUIRED:\n" +
            "{ \"title\": string, \"fullStory\": string, \"masterCharacterDescription\": string, " +
            "\"scenes\": [ { \"sceneNumber\": int, \"sceneTitle\": string, \"sceneDescription\": string, " +
            "\"narrationText\": string, \"imageGenerationPrompt\": string, \"estimatedDurationSeconds\": int, " +
            "\"characterDescription\": string, \"environmentDescription\": string, \"cameraDirection\": string, \"moodAndEmotion\": string } ] }"

        val apiRequest = GeminiGenerateRequest(
            systemInstruction = GeminiContent(
                parts = listOf(
                    GeminiPart(
                        "You are a warm Burmese (Myanmar) storyteller and film storyboard planner. " +
                            "Output strict raw JSON only matching the requested keys. Keep character appearance consistent across all scenes."
                    )
                )
            ),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(prompt))
                )
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.7,
                maxOutputTokens = 8192,
                responseMimeType = "application/json"
            )
        )

        return executeWithFreeFallback(apiKey, apiRequest, request.targetDurationSeconds, settings.freeOnlyMode)
    }

    private suspend fun executeWithFreeFallback(
        apiKey: String,
        apiRequest: GeminiGenerateRequest,
        targetDurationSeconds: Int,
        freeOnlyMode: Boolean
    ): StoryGenerationResult {
        val primaryResult = callModel(AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL, apiKey, apiRequest, targetDurationSeconds)
        if (primaryResult !is CallOutcome.TransientFailure) {
            return primaryResult.toStoryResult()
        }

        // Only fall back to the free-tier lite model; never upgrade to paid models
        val fallbackModel = AiProviderConfig.GEMINI_FALLBACK_FREE_MODEL
        if (!AiProviderConfig.isModelAllowedUnderFreeProtection(ManagedApiKeyProvider.GEMINI, fallbackModel, freeOnlyMode)) {
            return primaryResult.toStoryResult()
        }
        Log.w(TAG, "Primary free Gemini model transient failure; trying free fallback model $fallbackModel")
        val fallbackResult = callModel(fallbackModel, apiKey, apiRequest, targetDurationSeconds)
        return fallbackResult.toStoryResult()
    }

    private sealed interface CallOutcome {
        data class Done(val result: StoryGenerationResult) : CallOutcome
        data class TransientFailure(val result: StoryGenerationResult) : CallOutcome

        fun toStoryResult(): StoryGenerationResult = when (this) {
            is Done -> result
            is TransientFailure -> result
        }
    }

    private suspend fun callModel(
        model: String,
        apiKey: String,
        apiRequest: GeminiGenerateRequest,
        targetDurationSeconds: Int
    ): CallOutcome {
        return try {
            val response = geminiApiService.generateContent(
                model = model,
                apiKey = apiKey,
                request = apiRequest
            )

            if (response.code() == 429) {
                val retryAfterSec = response.headers()["Retry-After"]
                    ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 30
                rateLimitBlockedUntilMillis = System.currentTimeMillis() + (retryAfterSec * 1000L)
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GEMINI,
                    httpStatus = 429,
                    retryAfterSeconds = retryAfterSec,
                    usageNoteMy = "Rate Limited (429) • Retry in ${retryAfterSec}s"
                )
                return CallOutcome.Done(
                    StoryGenerationResult.RateLimited(
                        retryAfterSeconds = retryAfterSec,
                        messageMy = "Gemini Free Rate Limit (429) ပြည့်သွားပါသည်။ $retryAfterSec စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
                    )
                )
            }

            if (response.code() == 401 || response.code() == 403) {
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GEMINI,
                    httpStatus = response.code(),
                    usageNoteMy = "Auth Failed (HTTP ${response.code()})"
                )
                return CallOutcome.Done(
                    StoryGenerationResult.Error(
                        messageMy = "GEMINI_API_KEY မှားယွင်းနေပါသည် သို့မဟုတ် ခွင့်ပြုချက်မရှိပါ။ AI Provider Settings တွင် ပြန်လည်စစ်ဆေးပါ။"
                    )
                )
            }

            if (response.code() == 402 || response.code() == 413) {
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GEMINI,
                    httpStatus = response.code(),
                    usageNoteMy = "Quota Exceeded (HTTP ${response.code()})"
                )
                return CallOutcome.Done(
                    StoryGenerationResult.QuotaExceeded(
                        messageMy = "Gemini Free Tier Quota ပြည့်သွားပါပြီ။ Paid Tier သို့ အလိုအလျောက် မပြောင်းပါ။ Demo Mode ဖြင့် စမ်းသပ်ကြည့်နိုင်ပါသည်။"
                    )
                )
            }

            if (response.code() == 503 || response.code() == 504) {
                return CallOutcome.TransientFailure(
                    StoryGenerationResult.Error(
                        messageMy = "Gemini ဝန်ဆောင်မှု ယာယီအလုပ်များနေပါသည် (HTTP ${response.code()})။ ခေတ္တစောင့်ပြီး ထပ်မံကြိုးစားပါ။"
                    )
                )
            }

            if (!response.isSuccessful) {
                Log.e(TAG, "Gemini API returned HTTP ${response.code()}")
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GEMINI,
                    httpStatus = response.code(),
                    usageNoteMy = "HTTP ${response.code()}"
                )
                return CallOutcome.Done(
                    StoryGenerationResult.Error(
                        messageMy = "Gemini AI နှင့် ချိတ်ဆက်ရာတွင် အမှားဖြစ်ပွားပါသည် (HTTP ${response.code()})။"
                    )
                )
            }

            val rawText = response.body()
                ?.candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.joinToString("") { it.text }
                .orEmpty()

            if (rawText.isBlank()) {
                return CallOutcome.Done(
                    StoryGenerationResult.Error(
                        messageMy = "Gemini AI မှ ပုံပြင်ရလဒ် အလွတ်ပြန်လာပါသည်။ ထပ်မံကြိုးစားပါ။"
                    )
                )
            }

            settingsRepository.recordUsageOutcome(
                provider = ManagedApiKeyProvider.GEMINI,
                httpStatus = 200,
                usageNoteMy = "Free Tier • $model Active"
            )
            val payload = StoryJsonParser.parse(rawText, targetDurationSeconds)
            CallOutcome.Done(
                StoryGenerationResult.Success(
                    payload = payload,
                    providerUsed = AiProviderType.GEMINI_FREE,
                    isDemoResult = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            CallOutcome.TransientFailure(
                StoryGenerationResult.Error(
                    messageMy = "AI ချိတ်ဆက်ချိန် ကြာမြင့်သွားပါသည်။ အင်တာနက်လိုင်းကို စစ်ဆေးပြီး ထပ်မံကြိုးစားပါ။"
                )
            )
        } catch (e: IOException) {
            CallOutcome.Done(
                StoryGenerationResult.Error(
                    messageMy = "အင်တာနက် ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး ထပ်မံကြိုးစားပါ။"
                )
            )
        } catch (e: Exception) {
            val safe = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage, apiKey)
            Log.e(TAG, "Unexpected error calling Gemini API: $safe")
            CallOutcome.Done(
                StoryGenerationResult.Error(
                    messageMy = "Gemini AI ပုံပြင်ဖန်တီးရာတွင် အမှားတစ်ခု ဖြစ်ပွားခဲ့ပါသည်။"
                )
            )
        }
    }
}
