package com.example.ai

import android.content.Context
import com.example.domain.NaraVoiceOption
import com.example.domain.StoryScene
import com.example.network.GradioCallOutcome
import com.example.network.GradioNaraTtsClient
import com.example.utils.ProjectMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

data class VoiceoverCapabilities(
    val supportsServerSpeed: Boolean,
    val availableVoices: List<NaraVoiceOption>,
    val endpointName: String?
)

sealed interface VoiceoverGenerationResult {
    data class Success(
        val audioFilePath: String,
        val measuredDurationMs: Long,
        val voiceId: String,
        val speakingSpeed: Float,
        val speedAppliedOnServer: Boolean
    ) : VoiceoverGenerationResult

    data class RateLimited(
        val retryAfterSeconds: Int,
        val messageMy: String
    ) : VoiceoverGenerationResult

    data class Error(
        val messageMy: String
    ) : VoiceoverGenerationResult
}

interface VoiceoverGeneratorProvider {
    val providerNameMy: String
    suspend fun inspectCapabilities(): VoiceoverCapabilities
    suspend fun generateSceneVoiceover(
        projectId: Long,
        scene: StoryScene,
        voiceId: String,
        speakingSpeed: Float
    ): VoiceoverGenerationResult?
}

class NaraMiniTtsProvider(
    private val context: Context,
    private val gradioClient: GradioNaraTtsClient
) : VoiceoverGeneratorProvider {

    override val providerNameMy: String = "Nara Mini V1 (မြန်မာ AI အသံ)"

    private val guardMutex = Mutex()
    private val activeSceneIds = mutableSetOf<Long>()

    override suspend fun inspectCapabilities(): VoiceoverCapabilities {
        val schema = gradioClient.getOrFetchSchema().getOrNull()
        val voices = if (schema != null && schema.discoveredVoices.isNotEmpty()) {
            schema.discoveredVoices.mapNotNull { id ->
                NaraVoiceOption.entries.firstOrNull { it.voiceId.equals(id, ignoreCase = true) }
            }.ifEmpty { NaraVoiceOption.entries }
        } else {
            NaraVoiceOption.entries
        }
        return VoiceoverCapabilities(
            supportsServerSpeed = schema?.supportsServerSpeed == true,
            availableVoices = voices,
            endpointName = schema?.apiName
        )
    }

    override suspend fun generateSceneVoiceover(
        projectId: Long,
        scene: StoryScene,
        voiceId: String,
        speakingSpeed: Float
    ): VoiceoverGenerationResult? {
        val acquired = guardMutex.withLock {
            if (activeSceneIds.contains(scene.id)) {
                false
            } else {
                activeSceneIds.add(scene.id)
                true
            }
        }
        if (!acquired) {
            return null
        }

        return try {
            when (
                val outcome = gradioClient.synthesizeSpeech(
                    text = scene.narrationText,
                    voiceId = voiceId,
                    speakingSpeed = speakingSpeed
                )
            ) {
                is GradioCallOutcome.RateLimited -> {
                    VoiceoverGenerationResult.RateLimited(
                        retryAfterSeconds = outcome.retryAfterSeconds,
                        messageMy = outcome.messageMy
                    )
                }
                is GradioCallOutcome.Failure -> {
                    VoiceoverGenerationResult.Error(outcome.messageMy)
                }
                is GradioCallOutcome.AudioBytes -> {
                    val savedFile = withContext(Dispatchers.IO) {
                        val target = ProjectMediaStorage.createSceneAudioFile(
                            context = context,
                            projectId = projectId,
                            sceneNumber = scene.sceneNumber,
                            extension = outcome.fileExtension
                        )
                        FileOutputStream(target).use { out ->
                            out.write(outcome.bytes)
                            out.flush()
                        }
                        target
                    }

                    val realDurationMs = withContext(Dispatchers.IO) {
                        ProjectMediaStorage.measureAudioDurationMs(savedFile)
                    }

                    if (realDurationMs <= 0L) {
                        withContext(Dispatchers.IO) { savedFile.delete() }
                        return VoiceoverGenerationResult.Error(
                            messageMy = "ရရှိလာသော အသံဖိုင်၏ ကြာချိန်ကို စစ်ဆေး၍မရပါ။ ထပ်မံကြိုးစားပါ။"
                        )
                    }

                    VoiceoverGenerationResult.Success(
                        audioFilePath = savedFile.absolutePath,
                        measuredDurationMs = realDurationMs,
                        voiceId = voiceId,
                        speakingSpeed = speakingSpeed,
                        speedAppliedOnServer = outcome.schema.supportsServerSpeed
                    )
                }
            }
        } finally {
            guardMutex.withLock {
                activeSceneIds.remove(scene.id)
            }
        }
    }
}
