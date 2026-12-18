package com.example.network

import com.example.domain.AiProviderConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkClientFactory {

    @Volatile
    private var hfTokenResolver: () -> String = { "" }

    fun configureHfTokenResolver(resolver: () -> String) {
        hfTokenResolver = resolver
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply {
            // Never log Authorization, x-api-key, or x-goog-api-key headers
            redactHeader("Authorization")
            redactHeader("x-api-key")
            redactHeader("x-goog-api-key")
            level = HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .addInterceptor(logger)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(55, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Scopes HF_TOKEN strictly to official Hugging Face hosts so tokens can never be sent
     * to unrelated third-party domains.
     */
    private val huggingFaceAuthInterceptor = Interceptor { chain ->
        val original = chain.request()
        val host = original.url.host.lowercase()
        val isOfficialHfHost = host == "huggingface.co" ||
            host.endsWith(".huggingface.co") ||
            host.endsWith(".hf.space")
        val existingAuth = original.header("Authorization")
        val token = if (isOfficialHfHost && existingAuth.isNullOrBlank()) {
            hfTokenResolver().trim()
        } else {
            ""
        }
        val request = if (token.isNotBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        chain.proceed(request)
    }

    val mediaHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .addInterceptor(huggingFaceAuthInterceptor)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    val groqApiService: GroqApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AiProviderConfig.GROQ_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GroqApiService::class.java)
    }

    val geminiApiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AiProviderConfig.GEMINI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    val pollinationsImageApi: PollinationsImageApi by lazy {
        Retrofit.Builder()
            .baseUrl(AiProviderConfig.POLLINATIONS_BASE_URL)
            .client(okHttpClient.newBuilder().readTimeout(120, TimeUnit.SECONDS).build())
            .build()
            .create(PollinationsImageApi::class.java)
    }

    val huggingFaceImageApi: HuggingFaceImageApi by lazy {
        Retrofit.Builder()
            .baseUrl(AiProviderConfig.HF_ROUTER_BASE_URL)
            .client(mediaHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(HuggingFaceImageApi::class.java)
    }
}
