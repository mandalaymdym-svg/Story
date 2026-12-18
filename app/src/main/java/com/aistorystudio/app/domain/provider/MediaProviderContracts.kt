package com.aistorystudio.app.domain.provider

import com.aistorystudio.app.core.common.StudioError
import java.io.File

data class TtsVoiceDescriptor(
    val voiceId: String,
    val displayName: String,
    val descriptionMy: String,
    val supportsSpeed: Boolean = true,
    val supportsPitch: Boolean = false
)

data class TtsSchemaCapabilities(
    val endpointName: String,
    val voices: List<TtsVoiceDescriptor>,
    val parameterNames: List<String>,
    val supportsSpeed: Boolean,
    val supportsPitch: Boolean,
    val minSpeed: Float = 0.7f,
    val maxSpeed: Float = 1.4f,
    val isSpaceHealthy: Boolean,
    val schemaSummary: String
)

data class TtsAvailabilityResult(
    val isAvailable: Boolean,
    val capabilities: TtsSchemaCapabilities? = null,
    val statusMessageMy: String,
    val error: StudioError? = null
)

data class TtsGenerationRequest(
    val text: String,
    val voiceId: String,
    val speakingRate: Float = 1.0f,
    val pitch: Float? = null,
    val requestTag: String = ""
)

sealed interface TtsGenerationResult {
    data class Success(
        val audioBytes: ByteArray,
        val providerName: String,
        val voiceId: String,
        val detectedMimeType: String = "audio/wav",
        val isMock: Boolean = false
    ) : TtsGenerationResult

    data class Failure(val error: StudioError) : TtsGenerationResult
}

interface TextToSpeechProvider {
    val providerName: String

    suspend fun checkAvailability(secret: String): TtsAvailabilityResult

    suspend fun getSupportedVoices(secret: String): Result<List<TtsVoiceDescriptor>>

    suspend fun generateSpeech(
        request: TtsGenerationRequest,
        secret: String
    ): TtsGenerationResult

    suspend fun regenerateSpeech(
        request: TtsGenerationRequest,
        secret: String
    ): TtsGenerationResult

    fun cancelGeneration(requestTag: String)
}

interface AudioProvider {
    val providerName: String
    suspend fun measureDurationMs(audioFile: File): Long
}
