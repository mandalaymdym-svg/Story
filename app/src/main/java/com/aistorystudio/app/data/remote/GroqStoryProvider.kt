package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.network.api.GroqApiService
import com.aistorystudio.app.core.network.api.GroqChatCompletionRequest
import com.aistorystudio.app.core.network.api.GroqMessagePayload
import com.aistorystudio.app.core.network.api.GroqResponseFormat
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.provider.ProviderHealthCheck
import com.aistorystudio.app.domain.provider.ProviderStoryResult
import com.aistorystudio.app.domain.provider.StoryGenerationProvider
import com.aistorystudio.app.domain.usecase.StoryResponseParser

class GroqStoryProvider(
    private val groqApiService: GroqApiService,
    private val parser: StoryResponseParser = StoryResponseParser()
) : StoryGenerationProvider {

    override val providerId: AiProviderId = AiProviderId.GROQ

    private fun isChatCapableModelId(id: String): Boolean {
        val lower = id.lowercase()
        if (lower.isBlank()) return false
        return !lower.contains("whisper") &&
            !lower.contains("tts") &&
            !lower.contains("playai") &&
            !lower.contains("orpheus") &&
            !lower.contains("safeguard") &&
            !lower.contains("prompt-guard") &&
            !lower.contains("llama-guard")
    }

    private fun rankPreferredModel(id: String): Int = when {
        id == "openai/gpt-oss-120b" -> 0
        id == "openai/gpt-oss-20b" -> 1
        id.startsWith("meta-llama/llama-4") -> 2
        id.contains("qwen") -> 3
        id.contains("llama") -> 4
        else -> 5
    }

    override suspend fun verifyAuthentication(secret: String, modelId: String): ProviderHealthCheck {
        val cleanKey = secret.trim()
        val effectiveModel = com.aistorystudio.app.domain.model.SupportedModelsConfig
            .normalizeLegacyModelId(AiProviderId.GROQ, modelId)
        if (cleanKey.isBlank()) {
            return ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = StudioError.Unauthorized(providerId.displayName)
            )
        }
        return try {
            val response = groqApiService.listModels("Bearer $cleanKey")
            if (!response.isSuccessful) {
                return ProviderHealthCheck(
                    authPassed = false,
                    generationPassed = false,
                    error = HttpErrorMapper.mapHttpFailure(providerId.displayName, effectiveModel, response, cleanKey)
                )
            }
            val allModels = response.body()?.data.orEmpty().map { it.id }.filter { it.isNotBlank() }
            val chatModels = allModels.filter(::isChatCapableModelId).sortedBy(::rankPreferredModel)
            val displaySuggestions = if (chatModels.isNotEmpty()) chatModels else allModels
            val modelAvailable = allModels.contains(effectiveModel)
            val preview = if (modelAvailable) {
                "Auth OK • Model '$effectiveModel' ကို Groq တွင် အသုံးပြုနိုင်သည် (${chatModels.size} chat models)"
            } else {
                "Auth OK • သတိပြုရန်: '$effectiveModel' မတွေ့ပါ • အသုံးပြုနိုင်သော models: ${displaySuggestions.take(5).joinToString()}"
            }
            ProviderHealthCheck(
                authPassed = true,
                generationPassed = false,
                samplePreview = preview
            )
        } catch (t: Throwable) {
            ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = HttpErrorMapper.mapException(providerId.displayName, t, cleanKey)
            )
        }
    }

    override suspend fun verifyGeneration(secret: String, modelId: String): ProviderHealthCheck {
        val cleanKey = secret.trim()
        val effectiveModel = com.aistorystudio.app.domain.model.SupportedModelsConfig
            .normalizeLegacyModelId(AiProviderId.GROQ, modelId)
        if (cleanKey.isBlank()) {
            return ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = StudioError.Unauthorized(providerId.displayName)
            )
        }
        return try {
            val req = GroqChatCompletionRequest(
                model = effectiveModel,
                messages = listOf(
                    GroqMessagePayload("system", "Return concise valid JSON only: {\"status\":\"ready\",\"note\":\"burmese ok\"}"),
                    GroqMessagePayload("user", "Confirm readiness in one short JSON object.")
                ),
                temperature = 0.1,
                maxTokens = 512,
                responseFormat = GroqResponseFormat("json_object")
            )
            var usedModel = effectiveModel
            var response = groqApiService.createChatCompletion("Bearer $cleanKey", req)
            if (response.code() == 404) {
                val fallbackModel = findAccessibleChatModel(cleanKey, excluded = effectiveModel)
                if (fallbackModel != null) {
                    usedModel = fallbackModel
                    response = groqApiService.createChatCompletion(
                        "Bearer $cleanKey",
                        req.copy(model = fallbackModel)
                    )
                }
            }
            if (!response.isSuccessful) {
                val err = HttpErrorMapper.mapHttpFailure(providerId.displayName, usedModel, response, cleanKey)
                return ProviderHealthCheck(
                    authPassed = err !is StudioError.Unauthorized,
                    generationPassed = false,
                    error = err
                )
            }
            val text = response.body()?.choices?.firstOrNull()?.message?.content?.trim().orEmpty()
            if (text.isBlank()) {
                return ProviderHealthCheck(
                    authPassed = true,
                    generationPassed = false,
                    error = StudioError.ProviderUnavailable(
                        providerId.displayName,
                        "Groq မှ တုံ့ပြန်မှု ဗလာပြန်လာပါသည်။"
                    )
                )
            }
            ProviderHealthCheck(
                authPassed = true,
                generationPassed = true,
                samplePreview = "Generation OK ($usedModel): ${text.take(80)}"
            )
        } catch (t: Throwable) {
            ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = HttpErrorMapper.mapException(providerId.displayName, t, cleanKey)
            )
        }
    }

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderStoryResult {
        val rawResult = executeRawCompletion(secret, modelId, systemPrompt, userPrompt)
        return rawResult.fold(
            onSuccess = { (raw, usedModel) ->
                parser.parseStoryBundle(
                    rawText = raw,
                    providerUsed = AiProviderId.GROQ,
                    modelUsed = usedModel,
                    isMockOutput = false
                ).fold(
                    onSuccess = { ProviderStoryResult.Success(it) },
                    onFailure = { err ->
                        ProviderStoryResult.Failure(
                            StudioError.ValidationFailed(
                                listOf(err.message ?: "Groq မှ JSON ပုံစံ မမှန်ကန်ပါ။")
                            )
                        )
                    }
                )
            },
            onFailure = { studioError ->
                ProviderStoryResult.Failure(
                    (studioError as? StudioErrorException)?.studioError
                        ?: HttpErrorMapper.mapException(providerId.displayName, studioError, secret)
                )
            }
        )
    }

    suspend fun generateSingleScene(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        fallbackSceneNumber: Int,
        characters: List<CharacterProfile>
    ): Result<StoryScene> {
        return executeRawCompletion(secret, modelId, systemPrompt, userPrompt).mapCatching { (raw, _) ->
            parser.parseSingleScene(raw, fallbackSceneNumber, characters).getOrThrow()
        }
    }

    suspend fun generateCharactersList(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<List<CharacterProfile>> {
        return executeRawCompletion(secret, modelId, systemPrompt, userPrompt).mapCatching { (raw, _) ->
            parser.parseCharactersList(raw).getOrThrow()
        }
    }

    private suspend fun findAccessibleChatModel(cleanKey: String, excluded: String): String? {
        return runCatching {
            val modelsResp = groqApiService.listModels("Bearer $cleanKey")
            if (!modelsResp.isSuccessful) return null
            modelsResp.body()?.data.orEmpty()
                .map { it.id }
                .filter { it != excluded && isChatCapableModelId(it) }
                .sortedBy(::rankPreferredModel)
                .firstOrNull()
        }.getOrNull()
    }

    private suspend fun executeRawCompletion(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<Pair<String, String>> {
        val cleanKey = secret.trim()
        val effectiveModel = com.aistorystudio.app.domain.model.SupportedModelsConfig
            .normalizeLegacyModelId(AiProviderId.GROQ, modelId)
        if (cleanKey.isBlank()) {
            return Result.failure(StudioErrorException(StudioError.Unauthorized(providerId.displayName)))
        }
        return try {
            val req = GroqChatCompletionRequest(
                model = effectiveModel,
                messages = listOf(
                    GroqMessagePayload("system", systemPrompt),
                    GroqMessagePayload("user", userPrompt)
                ),
                temperature = 0.65,
                maxTokens = 6144,
                responseFormat = GroqResponseFormat("json_object")
            )
            var usedModel = effectiveModel
            var response = groqApiService.createChatCompletion("Bearer $cleanKey", req)
            if (response.code() == 404) {
                val fallbackModel = findAccessibleChatModel(cleanKey, excluded = effectiveModel)
                if (fallbackModel != null) {
                    usedModel = fallbackModel
                    response = groqApiService.createChatCompletion(
                        "Bearer $cleanKey",
                        req.copy(model = fallbackModel)
                    )
                }
            }
            if (!response.isSuccessful) {
                val mapped = HttpErrorMapper.mapHttpFailure(providerId.displayName, usedModel, response, cleanKey)
                val extraHint = if (response.code() == 404) {
                    val available = runCatching {
                        groqApiService.listModels("Bearer $cleanKey").body()?.data.orEmpty()
                            .map { it.id }
                            .filter(::isChatCapableModelId)
                            .sortedBy(::rankPreferredModel)
                            .take(5)
                    }.getOrDefault(emptyList())
                    if (available.isNotEmpty()) {
                        " • သင့် API Key တွင် ရရှိနိုင်သော chat models: ${available.joinToString()}"
                    } else {
                        " • သင့် Groq API Key တွင် chat completion model ဖွင့်ထားခြင်း ရှိ/မရှိ စစ်ဆေးပါ။"
                    }
                } else {
                    ""
                }
                return Result.failure(
                    StudioErrorException(
                        if (extraHint.isNotEmpty()) {
                            StudioError.ProviderUnavailable(
                                providerId.displayName,
                                mapped.userMessageMy + extraHint
                            )
                        } else {
                            mapped
                        }
                    )
                )
            }
            val content = response.body()?.choices?.firstOrNull()?.message?.content.orEmpty()
            if (content.isBlank()) {
                return Result.failure(
                    StudioErrorException(
                        StudioError.ProviderUnavailable(providerId.displayName, "Groq မှ ဇာတ်ညွှန်းဒေတာ ဗလာပြန်လာပါသည်။")
                    )
                )
            }
            Result.success(content to usedModel)
        } catch (t: Throwable) {
            Result.failure(StudioErrorException(HttpErrorMapper.mapException(providerId.displayName, t, cleanKey)))
        }
    }
}

class StudioErrorException(val studioError: StudioError) : Exception(studioError.userMessageMy)
