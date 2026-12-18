package com.example.ai

import android.util.Log
import com.example.data.SettingsRepository
import com.example.domain.AiProviderConfig
import com.example.domain.AiProviderType
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.StoryGenerationRequest
import com.example.network.GroqApiService
import com.example.network.GroqChatRequest
import com.example.network.GroqMessage
import com.example.utils.SecuritySanitizer
import com.example.utils.StoryJsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.IOException

private const val TAG = "GroqStoryWriter"

class GroqStoryWriterProvider(
    private val groqApiService: GroqApiService,
    private val settingsRepository: SettingsRepository
) : StoryWriterProvider {

    override val providerType: AiProviderType = AiProviderType.GROQ_API

    @Volatile
    private var rateLimitBlockedUntilMillis: Long = 0L

    @Volatile
    private var cachedVerifiedFreeModel: String? = null

    suspend fun resolveAvailableFreeModel(apiKey: String, freeOnlyMode: Boolean): String {
        cachedVerifiedFreeModel?.let { cached ->
            if (AiProviderConfig.isModelAllowedUnderFreeProtection(ManagedApiKeyProvider.GROQ, cached, freeOnlyMode)) {
                return cached
            }
        }
        val availableIds = runCatching {
            val resp = groqApiService.listModels("Bearer $apiKey")
            if (resp.isSuccessful) {
                resp.body()?.data?.mapNotNull { it.id }.orEmpty()
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        val chosen = if (availableIds.isNotEmpty()) {
            AiProviderConfig.GROQ_ALLOWED_FREE_MODELS.firstOrNull { candidate ->
                availableIds.any { it.equals(candidate, ignoreCase = true) }
            } ?: AiProviderConfig.GROQ_PRIMARY_FREE_MODEL
        } else {
            AiProviderConfig.GROQ_PRIMARY_FREE_MODEL
        }
        cachedVerifiedFreeModel = chosen
        return chosen
    }

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingProgress: (String) -> Unit
    ): StoryGenerationResult {
        val now = System.currentTimeMillis()
        if (now < rateLimitBlockedUntilMillis) {
            val remainingSec = ((rateLimitBlockedUntilMillis - now) / 1000L).toInt().coerceAtLeast(1)
            return StoryGenerationResult.RateLimited(
                retryAfterSeconds = remainingSec,
                messageMy = "Groq Rate Limit (429) ကြောင့် $remainingSec စက္ကန့် စောင့်ဆိုင်းပေးပါ။"
            )
        }

        val apiKey = settingsRepository.resolveEffectiveKey(ManagedApiKeyProvider.GROQ)
        if (apiKey.isBlank()) {
            return StoryGenerationResult.Error(
                messageMy = "GROQ_API_KEY မထည့်သွင်းရသေးပါ။ AI Provider Settings တွင် Key ထည့်ပါ သို့မဟုတ် Backup/Demo Mode ကို အသုံးပြုပါ။"
            )
        }

        val settings = settingsRepository.settingsFlow.first()
        val chosenModel = resolveAvailableFreeModel(apiKey, settings.freeOnlyMode)
        if (!AiProviderConfig.isModelAllowedUnderFreeProtection(ManagedApiKeyProvider.GROQ, chosenModel, settings.freeOnlyMode)) {
            return StoryGenerationResult.Error(
                messageMy = "Free Only Mode ဖွင့်ထားသောကြောင့် အခပေး Groq Model ကို ခေါ်ဆိုခြင်း ပိတ်ထားပါသည်။"
            )
        }

        onStreamingProgress("Groq ($chosenModel) ဖြင့် ပုံပြင်နှင့် ဇာတ်ဝင်ခန်းများ ဖန်တီးနေပါသည်...")

        val prompt = StoryPromptBuilder.buildStoryAndScenePrompt(request) +
            "\n\nJSON SCHEMA KEYS REQUIRED:\n" +
            "{ \"title\": string, \"fullStory\": string, \"masterCharacterDescription\": string, " +
            "\"scenes\": [ { \"sceneNumber\": int, \"sceneTitle\": string, \"sceneDescription\": string, " +
            "\"narrationText\": string, \"imageGenerationPrompt\": string, \"estimatedDurationSeconds\": int, " +
            "\"characterDescription\": string, \"environmentDescription\": string, \"cameraDirection\": string, \"moodAndEmotion\": string } ] }"

        return try {
            val response = groqApiService.createChatCompletion(
                authorization = "Bearer $apiKey",
                request = GroqChatRequest(
                    model = chosenModel,
                    messages = listOf(
                        GroqMessage(
                            role = "system",
                            content = "You are a warm Burmese storyteller, story expander, character designer, and storyboard prompt writer. Output strict JSON only."
                        ),
                        GroqMessage(
                            role = "user",
                            content = prompt
                        )
                    )
                )
            )

            if (response.code() == 429) {
                val retryAfterSec = response.headers()["Retry-After"]
                    ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 30
                rateLimitBlockedUntilMillis = System.currentTimeMillis() + (retryAfterSec * 1000L)
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GROQ,
                    httpStatus = 429,
                    retryAfterSeconds = retryAfterSec,
                    usageNoteMy = "Rate Limited (429) • Retry in ${retryAfterSec}s"
                )
                return StoryGenerationResult.RateLimited(
                    retryAfterSeconds = retryAfterSec,
                    messageMy = "Groq Free Rate Limit (429) ပြည့်သွားပါသည်။ $retryAfterSec စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
                )
            }

            if (response.code() == 401 || response.code() == 403) {
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GROQ,
                    httpStatus = response.code(),
                    usageNoteMy = "Auth Failed (HTTP ${response.code()})"
                )
                return StoryGenerationResult.Error(
                    messageMy = "GROQ_API_KEY မှားယွင်းနေပါသည် သို့မဟုတ် ခွင့်ပြုချက်မရှိပါ။ AI Provider Settings တွင် ပြန်လည်စစ်ဆေးပါ။"
                )
            }

            if (response.code() == 402 || response.code() == 413) {
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GROQ,
                    httpStatus = response.code(),
                    usageNoteMy = "Quota Exceeded (HTTP ${response.code()})"
                )
                return StoryGenerationResult.QuotaExceeded(
                    messageMy = "Groq Free Quota ကုန်ဆုံးသွားပါပြီ။ Backup AI (Gemini Free) သို့မဟုတ် Demo Mode ကို အသုံးပြုပါ။"
                )
            }

            if (!response.isSuccessful) {
                Log.e(TAG, "Groq API returned HTTP ${response.code()}")
                settingsRepository.recordUsageOutcome(
                    provider = ManagedApiKeyProvider.GROQ,
                    httpStatus = response.code(),
                    usageNoteMy = "HTTP ${response.code()}"
                )
                return StoryGenerationResult.Error(
                    messageMy = "Groq ဝန်ဆောင်မှုနှင့် ချိတ်ဆက်ရာတွင် အမှားဖြစ်ပွားပါသည် (HTTP ${response.code()})။"
                )
            }

            val content = response.body()?.choices?.firstOrNull()?.message?.content
            if (content.isNullOrBlank()) {
                return StoryGenerationResult.Error(
                    messageMy = "Groq AI မှ ပုံပြင်ရလဒ် အလွတ်ပြန်လာပါသည်။ ထပ်မံကြိုးစားပါ။"
                )
            }

            settingsRepository.recordUsageOutcome(
                provider = ManagedApiKeyProvider.GROQ,
                httpStatus = 200,
                usageNoteMy = "Free Tier • $chosenModel Active"
            )
            val payload = StoryJsonParser.parse(content, request.targetDurationSeconds)
            StoryGenerationResult.Success(
                payload = payload,
                providerUsed = AiProviderType.GROQ_API,
                isDemoResult = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e(TAG, "Network error calling Groq")
            StoryGenerationResult.Error(
                messageMy = "အင်တာနက် ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး ထပ်မံကြိုးစားပါ။"
            )
        } catch (e: Exception) {
            val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage, apiKey)
            Log.e(TAG, "Unexpected error calling Groq: $safeMsg")
            StoryGenerationResult.Error(
                messageMy = "Groq AI ပုံပြင်ဖန်တီးမှု မအောင်မြင်ပါ။ ထပ်မံကြိုးစားပါ။"
            )
        }
    }
}
