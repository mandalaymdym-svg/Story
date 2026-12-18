package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.SettingsRepository
import com.example.domain.AiProviderConfig
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.ProviderConnectionState
import com.example.domain.ProviderDiagnosticStatus
import com.example.network.GeminiApiService
import com.example.network.GeminiContent
import com.example.network.GeminiGenerateRequest
import com.example.network.GeminiGenerationConfig
import com.example.network.GeminiPart
import com.example.network.GradioCallOutcome
import com.example.network.GradioNaraTtsClient
import com.example.network.GroqApiService
import com.example.network.GroqChatRequest
import com.example.network.GroqMessage
import com.example.network.GroqResponseFormat
import com.example.utils.ProjectMediaStorage
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val TAG = "AiConnectionTester"

data class ProviderTestExecutionResult(
    val diagnostics: ProviderDiagnosticStatus,
    val generationPreviewMy: String = ""
)

class AiConnectionTester(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val groqApiService: GroqApiService,
    private val geminiApiService: GeminiApiService,
    private val gradioTtsClient: GradioNaraTtsClient
) {

    suspend fun testProvider(
        provider: ManagedApiKeyProvider,
        candidateKeyOverride: String? = null
    ): ProviderTestExecutionResult {
        return when (provider) {
            ManagedApiKeyProvider.GROQ -> testGroq(candidateKeyOverride)
            ManagedApiKeyProvider.GEMINI -> testGemini(candidateKeyOverride)
            ManagedApiKeyProvider.HUGGING_FACE -> testHuggingFaceNaraTts(candidateKeyOverride)
        }
    }

    /**
     * 1. Checks Groq /models authentication + Free-tier model availability.
     * 2. Performs a real Burmese story generation request on the verified free model.
     * Only marks CONNECTED when BOTH connection & generation tests pass.
     */
    suspend fun testGroq(candidateKeyOverride: String? = null): ProviderTestExecutionResult =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val settings = settingsRepository.settingsFlow.first()
            val apiKey = candidateKeyOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: settingsRepository.resolveEffectiveKey(ManagedApiKeyProvider.GROQ)

            if (apiKey.isBlank()) {
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GROQ,
                    connectionState = ProviderConnectionState.NOT_CONFIGURED,
                    connectionTestPassed = false,
                    generationTestPassed = false,
                    lastTestedTimeMillis = now,
                    errorMessageMy = "GROQ_API_KEY မထည့်ရသေးပါ။",
                    usageStatusMy = "Key မရှိသေးပါ"
                )
                settingsRepository.saveDiagnostics(diag)
                return@withContext ProviderTestExecutionResult(diag)
            }

            var connectionOk = false
            var generationOk = false
            var chosenModel = AiProviderConfig.GROQ_PRIMARY_FREE_MODEL
            var previewText = ""

            try {
                // Step 1: Real Connection + Available Free Models Check
                val modelsResponse = groqApiService.listModels("Bearer $apiKey")
                if (!modelsResponse.isSuccessful) {
                    val code = modelsResponse.code()
                    val retryAfter = modelsResponse.headers()["Retry-After"]
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 0
                    val msg = when (code) {
                        401, 403 -> "GROQ_API_KEY မှားယွင်းနေပါသည် (HTTP $code)။"
                        429 -> "Groq Rate Limit (429) ပြည့်နေပါသည်။ ${if (retryAfter > 0) "${retryAfter}s စောင့်ပါ။" else ""}"
                        402, 413 -> "Groq Free Quota ကုန်ဆုံးနေပါသည် (HTTP $code)။"
                        else -> "Groq Server ချိတ်ဆက်မှု မအောင်မြင်ပါ (HTTP $code)။"
                    }
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GROQ,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = false,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        errorMessageMy = msg,
                        usageStatusMy = if (code == 429) "Rate Limited (429)" else "HTTP $code",
                        retryAfterSeconds = retryAfter
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val availableModels = modelsResponse.body()?.data?.mapNotNull { it.id }.orEmpty()
                chosenModel = AiProviderConfig.GROQ_ALLOWED_FREE_MODELS.firstOrNull { candidate ->
                    availableModels.any { it.equals(candidate, ignoreCase = true) }
                } ?: AiProviderConfig.GROQ_PRIMARY_FREE_MODEL

                if (!AiProviderConfig.isModelAllowedUnderFreeProtection(
                        ManagedApiKeyProvider.GROQ,
                        chosenModel,
                        settings.freeOnlyMode
                    )
                ) {
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GROQ,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = "Free Only Mode တွင် အခပေး Model ကို ပိတ်ထားပါသည်။",
                        usageStatusMy = "Blocked by Free Only Mode"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                connectionOk = true

                // Step 2: Real Burmese Story Generation Test
                val chatResp = groqApiService.createChatCompletion(
                    authorization = "Bearer $apiKey",
                    request = GroqChatRequest(
                        model = chosenModel,
                        messages = listOf(
                            GroqMessage(
                                role = "system",
                                content = "Reply with valid JSON {\"sampleStory\": \"...\"} in natural Burmese."
                            ),
                            GroqMessage(
                                role = "user",
                                content = "ကြယ်လေးတစ်ပွင့်အကြောင်း မြန်မာပုံပြင် စာကြောင်း ၁ ကြောင်းသာ JSON ဖြင့် ရေးပါ။"
                            )
                        ),
                        temperature = 0.4,
                        maxTokens = 160,
                        responseFormat = GroqResponseFormat("json_object")
                    )
                )

                if (!chatResp.isSuccessful) {
                    val code = chatResp.code()
                    val retryAfter = chatResp.headers()["Retry-After"]
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 0
                    val msg = when (code) {
                        429 -> "ချိတ်ဆက်မှုအောင်မြင်သော်လည်း Groq Generation Rate Limit (429) ထိနေပါသည်။"
                        402, 413 -> "ချိတ်ဆက်မှုအောင်မြင်သော်လည်း Free Quota ပြည့်နေပါသည် (HTTP $code)။"
                        else -> "ချိတ်ဆက်မှုအောင်မြင်သော်လည်း Story Generation စမ်းသပ်မှု မအောင်မြင်ပါ (HTTP $code)။"
                    }
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GROQ,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = msg,
                        usageStatusMy = if (code == 429) "Rate Limited (429)" else "Generation Failed ($code)",
                        retryAfterSeconds = retryAfter
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val text = chatResp.body()?.choices?.firstOrNull()?.message?.content.orEmpty().trim()
                if (text.isBlank()) {
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GROQ,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = "Groq AI မှ စမ်းသပ်စာသား အလွတ်ပြန်လာပါသည်။",
                        usageStatusMy = "Empty Output"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                generationOk = true
                previewText = text.take(140)
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GROQ,
                    connectionState = ProviderConnectionState.CONNECTED,
                    connectionTestPassed = true,
                    generationTestPassed = true,
                    lastTestedTimeMillis = now,
                    detectedModelOrEndpoint = "$chosenModel (Free Tier)",
                    errorMessageMy = "",
                    usageStatusMy = "Free Tier • Story AI အသင့်ဖြစ်"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag, previewText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GROQ,
                    connectionState = ProviderConnectionState.FAILED,
                    connectionTestPassed = connectionOk,
                    generationTestPassed = generationOk,
                    lastTestedTimeMillis = now,
                    detectedModelOrEndpoint = chosenModel,
                    errorMessageMy = "အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။",
                    usageStatusMy = "Network Error"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag)
            } catch (e: Exception) {
                val safe = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage, apiKey)
                Log.e(TAG, "Groq test failed: $safe")
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GROQ,
                    connectionState = ProviderConnectionState.FAILED,
                    connectionTestPassed = connectionOk,
                    generationTestPassed = generationOk,
                    lastTestedTimeMillis = now,
                    errorMessageMy = "Groq စမ်းသပ်မှု မအောင်မြင်ပါ ($safe)။",
                    usageStatusMy = "Error"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag)
            }
        }

    /**
     * 1. Checks Gemini /models endpoint -> verifies Free Text models & Free Image quota availability.
     * 2. Performs a real Burmese text generation request via Free Gemini Flash.
     * Never upgrades to paid tier when quota/model is unavailable.
     */
    suspend fun testGemini(candidateKeyOverride: String? = null): ProviderTestExecutionResult =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val settings = settingsRepository.settingsFlow.first()
            val apiKey = candidateKeyOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: settingsRepository.resolveEffectiveKey(ManagedApiKeyProvider.GEMINI)

            if (apiKey.isBlank()) {
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GEMINI,
                    connectionState = ProviderConnectionState.NOT_CONFIGURED,
                    connectionTestPassed = false,
                    generationTestPassed = false,
                    lastTestedTimeMillis = now,
                    errorMessageMy = "GEMINI_API_KEY မထည့်ရသေးပါ။",
                    usageStatusMy = "Key မရှိသေးပါ"
                )
                settingsRepository.saveDiagnostics(diag)
                return@withContext ProviderTestExecutionResult(diag)
            }

            var connectionOk = false
            var chosenModel = AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL
            try {
                val modelsResponse = geminiApiService.listModels(apiKey)
                if (!modelsResponse.isSuccessful) {
                    val code = modelsResponse.code()
                    val retryAfter = modelsResponse.headers()["Retry-After"]
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 0
                    val msg = when (code) {
                        400, 401, 403 -> "GEMINI_API_KEY မှားယွင်းနေပါသည် (HTTP $code)။"
                        429 -> "Gemini Rate Limit (429) ပြည့်နေပါသည်။"
                        else -> "Gemini Server ချိတ်ဆက်မှု မအောင်မြင်ပါ (HTTP $code)။"
                    }
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GEMINI,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = false,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        errorMessageMy = msg,
                        usageStatusMy = if (code == 429) "Rate Limited (429)" else "HTTP $code",
                        retryAfterSeconds = retryAfter
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val modelNames = modelsResponse.body()?.models
                    ?.mapNotNull { it.name?.removePrefix("models/") }
                    .orEmpty()

                chosenModel = AiProviderConfig.GEMINI_ALLOWED_FREE_TEXT_MODELS.firstOrNull { candidate ->
                    modelNames.any { it.equals(candidate, ignoreCase = true) }
                } ?: AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL

                val hasFreeImageModel = AiProviderConfig.GEMINI_FREE_IMAGE_MODELS.any { candidate ->
                    modelNames.any { it.equals(candidate, ignoreCase = true) }
                }

                if (!AiProviderConfig.isModelAllowedUnderFreeProtection(
                        ManagedApiKeyProvider.GEMINI,
                        chosenModel,
                        settings.freeOnlyMode
                    )
                ) {
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GEMINI,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = "Free Only Mode တွင် Paid Model ကို ပိတ်ထားပါသည်။",
                        usageStatusMy = "Blocked by Free Only Mode"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                connectionOk = true

                // Step 2: Real Text Generation Check
                val genResp = geminiApiService.generateContent(
                    model = chosenModel,
                    apiKey = apiKey,
                    request = GeminiGenerateRequest(
                        contents = listOf(
                            GeminiContent(
                                role = "user",
                                parts = listOf(
                                    GeminiPart("မြန်မာပုံပြင် စာကြောင်းတို ၁ ကြောင်းကို JSON {\"text\":\"...\"} ဖြင့် ရေးပါ။")
                                )
                            )
                        ),
                        generationConfig = GeminiGenerationConfig(
                            temperature = 0.4,
                            maxOutputTokens = 160,
                            responseMimeType = "application/json"
                        )
                    )
                )

                if (!genResp.isSuccessful) {
                    val code = genResp.code()
                    val retryAfter = genResp.headers()["Retry-After"]
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 300) ?: 0
                    val msg = when (code) {
                        429 -> "ချိတ်ဆက်မှုအောင်မြင်သော်လည်း Gemini Free Quota / Rate Limit (429) ပြည့်နေပါသည်။ Paid Tier သို့ မပြောင်းပါ။"
                        402, 413 -> "Gemini Free Quota ကုန်ဆုံးနေပါသည် (HTTP $code)။"
                        else -> "ချိတ်ဆက်မှုအောင်မြင်သော်လည်း Text Generation မအောင်မြင်ပါ (HTTP $code)။"
                    }
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GEMINI,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = msg,
                        usageStatusMy = if (code == 429) "Quota / 429 Limited" else "HTTP $code",
                        retryAfterSeconds = retryAfter
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val outText = genResp.body()?.candidates?.firstOrNull()?.content?.parts
                    ?.joinToString("") { it.text }.orEmpty().trim()
                if (outText.isBlank()) {
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.GEMINI,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = true,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        detectedModelOrEndpoint = chosenModel,
                        errorMessageMy = "Gemini AI မှ စမ်းသပ်စာသား အလွတ်ပြန်လာပါသည်။",
                        usageStatusMy = "Empty Output"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val imageNote = if (hasFreeImageModel) {
                    "Text Free Tier OK • Image Model Listed"
                } else {
                    "Text Free Tier OK • Image Use Pollinations Free"
                }
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GEMINI,
                    connectionState = ProviderConnectionState.CONNECTED,
                    connectionTestPassed = true,
                    generationTestPassed = true,
                    lastTestedTimeMillis = now,
                    detectedModelOrEndpoint = chosenModel,
                    errorMessageMy = "",
                    usageStatusMy = imageNote
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag, outText.take(140))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GEMINI,
                    connectionState = ProviderConnectionState.FAILED,
                    connectionTestPassed = connectionOk,
                    generationTestPassed = false,
                    lastTestedTimeMillis = now,
                    errorMessageMy = "အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။",
                    usageStatusMy = "Network Error"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag)
            } catch (e: Exception) {
                val safe = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage, apiKey)
                Log.e(TAG, "Gemini test failed: $safe")
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.GEMINI,
                    connectionState = ProviderConnectionState.FAILED,
                    connectionTestPassed = connectionOk,
                    generationTestPassed = false,
                    lastTestedTimeMillis = now,
                    errorMessageMy = "Gemini စမ်းသပ်မှု မအောင်မြင်ပါ ($safe)။",
                    usageStatusMy = "Error"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag)
            }
        }

    /**
     * 1. Verifies optional HF_TOKEN via /api/whoami-v2 and inspects Nara Mini V1 /gradio_api/info schema.
     * 2. Performs a real Burmese TTS synthesis ("မင်္ဂလာပါ") and verifies valid audio bytes/duration.
     */
    suspend fun testHuggingFaceNaraTts(candidateTokenOverride: String? = null): ProviderTestExecutionResult =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val token = candidateTokenOverride?.trim()
                ?: settingsRepository.resolveEffectiveKey(ManagedApiKeyProvider.HUGGING_FACE)

            var connectionOk = false
            var discoveredEndpoint = ""

            try {
                // Step 1A: If HF_TOKEN provided, verify token authenticity first
                val whoAmI = gradioTtsClient.verifyHfTokenIfPresent(token.ifBlank { null })
                if (whoAmI.isFailure) {
                    val err = SecuritySanitizer.sanitizeErrorMessage(
                        whoAmI.exceptionOrNull()?.message,
                        token
                    )
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.HUGGING_FACE,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = false,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        errorMessageMy = err.ifBlank { "HF_TOKEN စစ်ဆေးမှု မအောင်မြင်ပါ။" },
                        usageStatusMy = "Invalid HF_TOKEN"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                // Step 1B: Inspect real Gradio API schema on Nara Mini V1 Space
                val schemaResult = gradioTtsClient.getOrFetchSchema(token.ifBlank { null })
                if (schemaResult.isFailure) {
                    val err = SecuritySanitizer.sanitizeErrorMessage(
                        schemaResult.exceptionOrNull()?.message,
                        token
                    )
                    val diag = ProviderDiagnosticStatus(
                        provider = ManagedApiKeyProvider.HUGGING_FACE,
                        connectionState = ProviderConnectionState.FAILED,
                        connectionTestPassed = false,
                        generationTestPassed = false,
                        lastTestedTimeMillis = now,
                        errorMessageMy = err.ifBlank { "Nara Mini V1 Space ချိတ်ဆက်၍မရပါ။" },
                        usageStatusMy = "Space Unavailable"
                    )
                    settingsRepository.saveDiagnostics(diag)
                    return@withContext ProviderTestExecutionResult(diag)
                }

                val schema = schemaResult.getOrThrow()
                discoveredEndpoint = "/gradio_api/call/${schema.apiName}"
                connectionOk = true

                // Step 2: Real Burmese Speech Generation Test
                val ttsOutcome = gradioTtsClient.synthesizeSpeech(
                    text = "မင်္ဂလာပါ။",
                    voiceId = "shoon",
                    speakingSpeed = 1.0f,
                    overrideToken = token.ifBlank { null }
                )

                when (ttsOutcome) {
                    is GradioCallOutcome.RateLimited -> {
                        val diag = ProviderDiagnosticStatus(
                            provider = ManagedApiKeyProvider.HUGGING_FACE,
                            connectionState = ProviderConnectionState.FAILED,
                            connectionTestPassed = true,
                            generationTestPassed = false,
                            lastTestedTimeMillis = now,
                            detectedModelOrEndpoint = "${AiProviderConfig.HF_NARA_MODEL_ID} ($discoveredEndpoint)",
                            errorMessageMy = ttsOutcome.messageMy,
                            usageStatusMy = "Rate Limited (429)",
                            retryAfterSeconds = ttsOutcome.retryAfterSeconds
                        )
                        settingsRepository.saveDiagnostics(diag)
                        ProviderTestExecutionResult(diag)
                    }
                    is GradioCallOutcome.Failure -> {
                        val safeErr = SecuritySanitizer.sanitizeErrorMessage(ttsOutcome.messageMy, token)
                        val diag = ProviderDiagnosticStatus(
                            provider = ManagedApiKeyProvider.HUGGING_FACE,
                            connectionState = ProviderConnectionState.FAILED,
                            connectionTestPassed = true,
                            generationTestPassed = false,
                            lastTestedTimeMillis = now,
                            detectedModelOrEndpoint = "${AiProviderConfig.HF_NARA_MODEL_ID} ($discoveredEndpoint)",
                            errorMessageMy = safeErr,
                            usageStatusMy = "Synthesis Failed"
                        )
                        settingsRepository.saveDiagnostics(diag)
                        ProviderTestExecutionResult(diag)
                    }
                    is GradioCallOutcome.AudioBytes -> {
                        val tempFile = File(context.cacheDir, "nara_test_sample.${ttsOutcome.fileExtension}")
                        FileOutputStream(tempFile).use { out ->
                            out.write(ttsOutcome.bytes)
                            out.flush()
                        }
                        val realDurationMs = ProjectMediaStorage.measureAudioDurationMs(tempFile)
                        tempFile.delete()

                        val hfUserLabel = whoAmI.getOrNull()?.let { "Token: $it" } ?: "Public Free Space"
                        val diag = ProviderDiagnosticStatus(
                            provider = ManagedApiKeyProvider.HUGGING_FACE,
                            connectionState = ProviderConnectionState.CONNECTED,
                            connectionTestPassed = true,
                            generationTestPassed = true,
                            lastTestedTimeMillis = now,
                            detectedModelOrEndpoint = "${AiProviderConfig.HF_NARA_MODEL_ID} • $discoveredEndpoint",
                            errorMessageMy = "",
                            usageStatusMy = "$hfUserLabel • Free Space Active"
                        )
                        settingsRepository.saveDiagnostics(diag)
                        val durationText = if (realDurationMs > 0L) {
                            ProjectMediaStorage.formatDurationMs(realDurationMs)
                        } else {
                            "${ttsOutcome.bytes.size} bytes (${ttsOutcome.fileExtension})"
                        }
                        ProviderTestExecutionResult(
                            diagnostics = diag,
                            generationPreviewMy = "မြန်မာအသံထုတ်လုပ်မှု အောင်မြင် ($durationText)"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safe = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage, token)
                val diag = ProviderDiagnosticStatus(
                    provider = ManagedApiKeyProvider.HUGGING_FACE,
                    connectionState = ProviderConnectionState.FAILED,
                    connectionTestPassed = connectionOk,
                    generationTestPassed = false,
                    lastTestedTimeMillis = now,
                    detectedModelOrEndpoint = discoveredEndpoint,
                    errorMessageMy = "Nara Mini V1 စမ်းသပ်မှု မအောင်မြင်ပါ ($safe)။",
                    usageStatusMy = "Error"
                )
                settingsRepository.saveDiagnostics(diag)
                ProviderTestExecutionResult(diag)
            }
        }
}
