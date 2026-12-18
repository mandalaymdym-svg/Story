package com.aistorystudio.app.core.network.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class GroqModelsResponse(
    val data: List<GroqModelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GroqModelItem(
    val id: String = "",
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class GroqMessagePayload(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class GroqResponseFormat(
    val type: String = "json_object"
)

@JsonClass(generateAdapter = true)
data class GroqChatCompletionRequest(
    val model: String,
    val messages: List<GroqMessagePayload>,
    val temperature: Double = 0.65,
    @Json(name = "max_completion_tokens") val maxTokens: Int = 6144,
    @Json(name = "response_format") val responseFormat: GroqResponseFormat? = GroqResponseFormat()
)

@JsonClass(generateAdapter = true)
data class GroqChoice(
    val index: Int = 0,
    val message: GroqMessagePayload? = null
)

@JsonClass(generateAdapter = true)
data class GroqChatCompletionResponse(
    val id: String = "",
    val choices: List<GroqChoice> = emptyList()
)

interface GroqApiService {
    @GET("models")
    suspend fun listModels(
        @Header("Authorization") authorization: String
    ): Response<GroqModelsResponse>

    @POST("chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: GroqChatCompletionRequest
    ): Response<GroqChatCompletionResponse>
}
