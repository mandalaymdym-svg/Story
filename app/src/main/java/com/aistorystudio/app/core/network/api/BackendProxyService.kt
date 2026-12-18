package com.aistorystudio.app.core.network.api

import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class ProxyHealthResponse(
    val status: String = "",
    val version: String = ""
)

@JsonClass(generateAdapter = true)
data class ProxyStoryRequest(
    val provider: String,
    val model: String,
    val systemPrompt: String,
    val userPrompt: String
)

@JsonClass(generateAdapter = true)
data class ProxyStoryResponse(
    val rawJsonContent: String = ""
)

/**
 * Clean Backend Proxy Integration Point for future production deployment
 * where API credentials reside server-side instead of on-device.
 */
interface BackendProxyService {
    @GET("v1/proxy/health")
    suspend fun health(): Response<ProxyHealthResponse>

    @POST("v1/proxy/story")
    suspend fun generateStory(@Body request: ProxyStoryRequest): Response<ProxyStoryResponse>
}
