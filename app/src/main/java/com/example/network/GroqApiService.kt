package com.example.network

import com.example.domain.AiProviderConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class GroqMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class GroqResponseFormat(
    val type: String = "json_object"
)

@JsonClass(generateAdapter = true)
data class GroqChatRequest(
    val model: String = AiProviderConfig.GROQ_PRIMARY_FREE_MODEL,
    val messages: List<GroqMessage>,
    val temperature: Double = 0.7,
    @Json(name = "max_tokens") val maxTokens: Int = 4096,
    @Json(name = "response_format") val responseFormat: GroqResponseFormat = GroqResponseFormat()
)

@JsonClass(generateAdapter = true)
data class GroqChoiceMessage(
    val role: String? = null,
    val content: String? = null
)

@JsonClass(generateAdapter = true)
data class GroqChoice(
    val index: Int? = null,
    val message: GroqChoiceMessage? = null
)

@JsonClass(generateAdapter = true)
data class GroqChatResponse(
    val id: String? = null,
    val choices: List<GroqChoice>? = null
)

@JsonClass(generateAdapter = true)
data class GroqModelItem(
    val id: String? = null,
    val active: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class GroqModelsResponse(
    val data: List<GroqModelItem>? = null
)

interface GroqApiService {
    @GET("models")
    suspend fun listModels(
        @Header("Authorization") authorization: String
    ): Response<GroqModelsResponse>

    @POST("chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: GroqChatRequest
    ): Response<GroqChatResponse>
}
