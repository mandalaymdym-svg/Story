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

    override suspend fun verifyAuthentication(secret: String, modelId: String): ProviderHealthCheck {
        val cleanKey = secret.trim()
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
                    error = HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
                )
            }
            val models = response.body()?.data.orEmpty()
            val modelAvailable = models.any { it.id == modelId }
            val preview = if (modelAvailable) {
                "Auth OK • Model '$modelId' ကို Groq တွင် အသုံးပြုနိုင်သည် (${models.size} models)"
            } else {
                "Auth OK • သတိပြုရန်: '$modelId' မတွေ့ပါ (${models.take(3).joinToString { it.id }})"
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
        if (cleanKey.isBlank()) {
            return ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = StudioError.Unauthorized(providerId.displayName)
            )
        }
        return try {
            val req = GroqChatCompletionRequest(
                model = modelId,
                messages = listOf(
                    GroqMessagePayload("system", "Return concise valid JSON only: {\"status\":\"ready\",\"note\":\"burmese ok\"}"),
                    GroqMessagePayload("user", "Confirm readiness in one short JSON object.")
                ),
                temperature = 0.1,
                maxTokens = 64,
                responseFormat = GroqResponseFormat("json_object")
            )
            val response = groqApiService.createChatCompletion("Bearer $cleanKey", req)
            if (!response.isSuccessful) {
                val err = HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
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
                samplePreview = "Generation OK ($modelId): ${text.take(80)}"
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
            onSuccess = { raw ->
                parser.parseStoryBundle(
                    rawText = raw,
                    providerUsed = AiProviderId.GROQ,
                    modelUsed = modelId,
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
        return executeRawCompletion(secret, modelId, systemPrompt, userPrompt).mapCatching { raw ->
            parser.parseSingleScene(raw, fallbackSceneNumber, characters).getOrThrow()
        }
    }

    suspend fun generateCharactersList(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<List<CharacterProfile>> {
        return executeRawCompletion(secret, modelId, systemPrompt, userPrompt).mapCatching { raw ->
            parser.parseCharactersList(raw).getOrThrow()
        }
    }

    private suspend fun executeRawCompletion(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> {
        val cleanKey = secret.trim()
        if (cleanKey.isBlank()) {
            return Result.failure(StudioErrorException(StudioError.Unauthorized(providerId.displayName)))
        }
        return try {
            val req = GroqChatCompletionRequest(
                model = modelId,
                messages = listOf(
                    GroqMessagePayload("system", systemPrompt),
                    GroqMessagePayload("user", userPrompt)
                ),
                temperature = 0.65,
                maxTokens = 4096,
                responseFormat = GroqResponseFormat("json_object")
            )
            val response = groqApiService.createChatCompletion("Bearer $cleanKey", req)
            if (!response.isSuccessful) {
                return Result.failure(
                    StudioErrorException(
                        HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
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
            Result.success(content)
        } catch (t: Throwable) {
            Result.failure(StudioErrorException(HttpErrorMapper.mapException(providerId.displayName, t, cleanKey)))
        }
    }
}

class StudioErrorException(val studioError: StudioError) : Exception(studioError.userMessageMy)
