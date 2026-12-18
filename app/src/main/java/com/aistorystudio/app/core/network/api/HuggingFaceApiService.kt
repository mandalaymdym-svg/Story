package com.aistorystudio.app.core.network.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class HuggingFaceWhoAmIResponse(
    val name: String? = null,
    val type: String? = null
)

@JsonClass(generateAdapter = true)
data class HuggingFaceImageParameters(
    val width: Int = 720,
    val height: Int = 1280,
    @Json(name = "negative_prompt") val negativePrompt: String? = null,
    @Json(name = "num_inference_steps") val numInferenceSteps: Int? = null
)

@JsonClass(generateAdapter = true)
data class HuggingFaceImageRequest(
    val inputs: String,
    val parameters: HuggingFaceImageParameters? = null
)

interface HuggingFaceHubService {
    @GET("api/whoami-v2")
    suspend fun whoAmI(
        @Header("Authorization") authorization: String
    ): Response<HuggingFaceWhoAmIResponse>

    @GET
    suspend fun inspectGradioInfo(
        @Url fullUrl: String,
        @Header("Authorization") authorization: String? = null
    ): Response<ResponseBody>
}

interface HuggingFaceImageService {
    @Headers(
        "Accept: image/png",
        "Content-Type: application/json"
    )
    @POST("hf-inference/models/{modelPath}")
    suspend fun generateImage(
        @Path(value = "modelPath", encoded = true) modelPath: String,
        @Header("Authorization") authorization: String,
        @Body body: HuggingFaceImageRequest
    ): Response<ResponseBody>
}
