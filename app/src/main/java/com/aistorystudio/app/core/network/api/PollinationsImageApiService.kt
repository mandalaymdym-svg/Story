package com.aistorystudio.app.core.network.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface PollinationsImageApiService {
    @GET("prompt/{prompt}")
    suspend fun generateImage(
        @Path("prompt") encodedPrompt: String,
        @Query("model") model: String = "flux",
        @Query("width") width: Int = 720,
        @Query("height") height: Int = 1280,
        @Query("seed") seed: Int = 42,
        @Query("nologo") noLogo: Boolean = true,
        @Query("enhance") enhance: Boolean = false
    ): Response<ResponseBody>
}
