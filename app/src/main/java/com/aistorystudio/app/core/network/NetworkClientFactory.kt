package com.aistorystudio.app.core.network

import com.aistorystudio.app.core.common.SecuritySanitizer
import com.aistorystudio.app.core.network.api.BackendProxyService
import com.aistorystudio.app.core.network.api.GeminiApiService
import com.aistorystudio.app.core.network.api.GroqApiService
import com.aistorystudio.app.core.network.api.HuggingFaceHubService
import com.aistorystudio.app.core.network.api.HuggingFaceImageService
import com.aistorystudio.app.core.network.api.PollinationsImageApiService
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class NetworkClientFactory {

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val redactedLogger = HttpLoggingInterceptor { message ->
        // Sanitize every log line so API keys/tokens can never leak into Logcat
        @Suppress("UNUSED_VARIABLE")
        val safe = SecuritySanitizer.sanitizeMessage(message)
        // Intentionally quiet in release; safe redacted string prevents secret exposure
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
        redactHeader("Authorization")
        redactHeader("x-goog-api-key")
        redactHeader("Cookie")
    }

    val standardOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .addInterceptor(redactedLogger)
        .build()

    val mediaOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .addInterceptor(redactedLogger)
        .build()

    val groqApiService: GroqApiService by lazy {
        Retrofit.Builder()
            .baseUrl(SupportedModelsConfig.GROQ_BASE_URL)
            .client(standardOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GroqApiService::class.java)
    }

    val geminiApiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(SupportedModelsConfig.GEMINI_BASE_URL)
            .client(standardOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    val huggingFaceHubService: HuggingFaceHubService by lazy {
        Retrofit.Builder()
            .baseUrl(SupportedModelsConfig.HUGGING_FACE_HUB_URL)
            .client(standardOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(HuggingFaceHubService::class.java)
    }

    val huggingFaceImageService: HuggingFaceImageService by lazy {
        Retrofit.Builder()
            .baseUrl(SupportedModelsConfig.HUGGING_FACE_ROUTER_BASE_URL)
            .client(mediaOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(HuggingFaceImageService::class.java)
    }

    val pollinationsImageApiService: PollinationsImageApiService by lazy {
        Retrofit.Builder()
            .baseUrl(SupportedModelsConfig.POLLINATIONS_IMAGE_BASE_URL)
            .client(mediaOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PollinationsImageApiService::class.java)
    }

    fun createBackendProxy(baseUrl: String): BackendProxyService {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(standardOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BackendProxyService::class.java)
    }
}
