package com.example.network

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class HfImageParameters(
    val width: Int = 768,
    val height: Int = 1344,
    val num_inference_steps: Int = 4
)

@JsonClass(generateAdapter = true)
data class HfImageRequest(
    val inputs: String,
    val parameters: HfImageParameters = HfImageParameters()
)

interface PollinationsImageApi {
    @Streaming
    @GET
    suspend fun generateImage(
        @Url url: String,
        @Query("width") width: Int = 768,
        @Query("height") height: Int = 1344,
        @Query("model") model: String = "flux",
        @Query("nologo") noLogo: Boolean = true,
        @Query("seed") seed: Int
    ): Response<ResponseBody>
}

interface HuggingFaceImageApi {
    @Streaming
    @POST("hf-inference/models/{modelPath}")
    suspend fun generateImage(
        @Path(value = "modelPath", encoded = true) modelPath: String = "black-forest-labs/FLUX.1-schnell",
        @Body request: HfImageRequest
    ): Response<ResponseBody>
}
