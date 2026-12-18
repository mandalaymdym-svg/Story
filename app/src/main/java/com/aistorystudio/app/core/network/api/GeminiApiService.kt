package com.aistorystudio.app.core.network.api

import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

@JsonClass(generateAdapter = true)
data class GeminiModelsResponse(
    val models: List<GeminiModelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeminiModelItem(
    val name: String = "",
    val supportedGenerationMethods: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeminiPartPayload(
    val text: String = ""
)

@JsonClass(generateAdapter = true)
data class GeminiContentPayload(
    val role: String? = null,
    val parts: List<GeminiPartPayload> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val temperature: Double = 0.7,
    val responseMimeType: String = "application/json",
    val maxOutputTokens: Int = 8192
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateContentRequest(
    val systemInstruction: GeminiContentPayload? = null,
    val contents: List<GeminiContentPayload>,
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContentPayload? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateContentResponse(
    val candidates: List<GeminiCandidate> = emptyList()
)

interface GeminiApiService {
    @GET("models")
    suspend fun listModels(
        @Header("x-goog-api-key") apiKey: String
    ): Response<GeminiModelsResponse>

    @POST("models/{modelId}:generateContent")
    suspend fun generateContent(
        @Path("modelId") modelId: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateContentRequest
    ): Response<GeminiGenerateContentResponse>
}
