package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.network.api.GeminiApiService
import com.aistorystudio.app.core.network.api.GeminiContentPayload
import com.aistorystudio.app.core.network.api.GeminiGenerateContentRequest
import com.aistorystudio.app.core.network.api.GeminiGenerationConfig
import com.aistorystudio.app.core.network.api.GeminiPartPayload
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.provider.ProviderHealthCheck
import com.aistorystudio.app.domain.provider.ProviderStoryResult
import com.aistorystudio.app.domain.provider.StoryGenerationProvider
import com.aistorystudio.app.domain.usecase.StoryResponseParser

class GeminiStoryProvider(
    private val geminiApiService: GeminiApiService,
    private val parser: StoryResponseParser = StoryResponseParser()
) : StoryGenerationProvider {

    override val providerId: AiProviderId = AiProviderId.GEMINI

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
            val response = geminiApiService.listModels(cleanKey)
            if (!response.isSuccessful) {
                return ProviderHealthCheck(
                    authPassed = false,
                    generationPassed = false,
                    error = HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
                )
            }
            val models = response.body()?.models.orEmpty()
            val normalizedTarget = "models/$modelId"
            val matched = models.any { it.name == normalizedTarget || it.name == modelId }
            val preview = if (matched) {
                "Auth OK • Model '$modelId' ကို Gemini တွင် အသုံးပြုနိုင်သည်"
            } else {
                "Auth OK • ရရှိနိုင်သော models: ${models.take(3).joinToString { it.name.removePrefix("models/") }}"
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
            val req = GeminiGenerateContentRequest(
                systemInstruction = GeminiContentPayload(
                    parts = listOf(GeminiPartPayload("Return concise JSON: {\"status\":\"ready\"}"))
                ),
                contents = listOf(
                    GeminiContentPayload(
                        role = "user",
                        parts = listOf(GeminiPartPayload("Reply with ready JSON."))
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    temperature = 0.1,
                    responseMimeType = "application/json",
                    maxOutputTokens = 64
                )
            )
            val response = geminiApiService.generateContent(modelId, cleanKey, req)
            if (!response.isSuccessful) {
                val err = HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
                return ProviderHealthCheck(
                    authPassed = err !is StudioError.Unauthorized,
                    generationPassed = false,
                    error = err
                )
            }
            val text = response.body()?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
            if (text.isBlank()) {
                return ProviderHealthCheck(
                    authPassed = true,
                    generationPassed = false,
                    error = StudioError.ProviderUnavailable(
                        providerId.displayName,
                        "Gemini မှ တုံ့ပြန်မှု ဗလာပြန်လာပါသည်။"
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
        val rawResult = executeRawGeneration(secret, modelId, systemPrompt, userPrompt)
        return rawResult.fold(
            onSuccess = { raw ->
                parser.parseStoryBundle(
                    rawText = raw,
                    providerUsed = AiProviderId.GEMINI,
                    modelUsed = modelId,
                    isMockOutput = false
                ).fold(
                    onSuccess = { ProviderStoryResult.Success(it) },
                    onFailure = { err ->
                        ProviderStoryResult.Failure(
                            StudioError.ValidationFailed(
                                listOf(err.message ?: "Gemini မှ JSON ပုံစံ မမှန်ကန်ပါ။")
                            )
                        )
                    }
                )
            },
            onFailure = { throwable ->
                ProviderStoryResult.Failure(
                    (throwable as? StudioErrorException)?.studioError
                        ?: HttpErrorMapper.mapException(providerId.displayName, throwable, secret)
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
        return executeRawGeneration(secret, modelId, systemPrompt, userPrompt).mapCatching { raw ->
            parser.parseSingleScene(raw, fallbackSceneNumber, characters).getOrThrow()
        }
    }

    suspend fun generateCharactersList(
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<List<CharacterProfile>> {
        return executeRawGeneration(secret, modelId, systemPrompt, userPrompt).mapCatching { raw ->
            parser.parseCharactersList(raw).getOrThrow()
        }
    }

    private suspend fun executeRawGeneration(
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
            val req = GeminiGenerateContentRequest(
                systemInstruction = GeminiContentPayload(
                    parts = listOf(GeminiPartPayload(systemPrompt))
                ),
                contents = listOf(
                    GeminiContentPayload(
                        role = "user",
                        parts = listOf(GeminiPartPayload(userPrompt))
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    temperature = 0.7,
                    responseMimeType = "application/json",
                    maxOutputTokens = 8192
                )
            )
            val response = geminiApiService.generateContent(modelId, cleanKey, req)
            if (!response.isSuccessful) {
                return Result.failure(
                    StudioErrorException(
                        HttpErrorMapper.mapHttpFailure(providerId.displayName, modelId, response, cleanKey)
                    )
                )
            }
            val text = response.body()?.candidates?.firstOrNull()?.content?.parts
                ?.joinToString("\n") { it.text }.orEmpty()
            if (text.isBlank()) {
                return Result.failure(
                    StudioErrorException(
                        StudioError.ProviderUnavailable(providerId.displayName, "Gemini မှ ဇာတ်ညွှန်းဒေတာ ဗလာပြန်လာပါသည်။")
                    )
                )
            }
            Result.success(text)
        } catch (t: Throwable) {
            Result.failure(StudioErrorException(HttpErrorMapper.mapException(providerId.displayName, t, cleanKey)))
        }
    }
}
