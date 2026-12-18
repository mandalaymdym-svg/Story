package com.aistorystudio.app.domain.model

enum class AudioTrackType {
    BGM,
    SFX;

    companion object {
        fun fromName(raw: String?): AudioTrackType =
            entries.firstOrNull { it.name == raw } ?: BGM
    }
}

enum class SfxCategory(val displayLabelMy: String) {
    AMBIENT("ပတ်ဝန်းကျင်အသံ (Ambient)"),
    NATURE("သဘာဝအသံ (Nature)"),
    FOOTSTEPS("ခြေသံ (Footsteps)"),
    IMPACT("ထိခိုက်သံ (Impact)"),
    TRANSITION("ကူးပြောင်းသံ (Transition)"),
    CINEMATIC("ရုပ်ရှင်အသံ (Cinematic)"),
    EMOTIONAL("စိတ်ခံစားမှုအသံ (Emotional)"),
    OTHER("အခြား (Other)");

    companion object {
        fun fromName(raw: String?): SfxCategory =
            entries.firstOrNull { it.name == raw } ?: AMBIENT
    }
}

enum class AudioJobStatus(val displayLabelMy: String) {
    PENDING("စောင့်ဆိုင်းနေသည်"),
    RUNNING("အသံသွင်းနေသည်"),
    COMPLETED("ပြီးစီးပါပြီ"),
    FAILED("မအောင်မြင်ပါ"),
    CANCELLED("ရပ်တန့်လိုက်သည်");

    companion object {
        fun fromName(raw: String?): AudioJobStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

data class SceneAudioCandidate(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val narrationText: String,
    val localAudioPath: String,
    val providerName: String,
    val voiceId: String,
    val actualDurationMs: Long = 0L,
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val audioFormat: String = "audio/wav",
    val fileSizeBytes: Long = 0L,
    val status: String = "READY",
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val volume: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis()
)

data class AudioTrackItem(
    val id: Long = 0L,
    val projectId: Long,
    val trackType: AudioTrackType,
    val category: SfxCategory = SfxCategory.AMBIENT,
    val localPath: String,
    val displayName: String,
    val sourceLicenseInfo: String = "User Local Asset",
    val durationMs: Long = 0L,
    val startPositionMs: Long = 0L,
    val endPositionMs: Long = 0L,
    val volume: Float = 0.25f,
    val fadeInMs: Long = 1000L,
    val fadeOutMs: Long = 1500L,
    val isLooping: Boolean = true,
    val isMuted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class SceneSoundEffectBinding(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val audioTrackId: Long,
    val timelinePositionMs: Long = 0L,
    val volume: Float = 0.65f,
    val enabled: Boolean = true
)

data class AudioTimelineSegment(
    val sceneId: Long,
    val sceneNumber: Int,
    val localAudioPath: String,
    val actualDurationMs: Long,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val voiceProvider: String,
    val voiceId: String,
    val isApproved: Boolean,
    val volume: Float,
    val generatedAt: Long
)

data class AudioGenerationJobRecord(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val voiceId: String,
    val speakingRate: Float,
    val providerName: String,
    val workRequestId: String = "",
    val status: AudioJobStatus = AudioJobStatus.PENDING,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
