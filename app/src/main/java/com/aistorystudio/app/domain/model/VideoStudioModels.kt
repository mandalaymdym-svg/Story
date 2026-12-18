package com.aistorystudio.app.domain.model

enum class MotionPreset(
    val displayNameMy: String,
    val startScale: Float,
    val endScale: Float,
    val panXDelta: Float,
    val panYDelta: Float
) {
    SLOW_ZOOM_IN("Slow Zoom In", 1.00f, 1.09f, 0f, 0f),
    SLOW_ZOOM_OUT("Slow Zoom Out", 1.09f, 1.00f, 0f, 0f),
    PAN_LEFT("Pan Left", 1.08f, 1.08f, 0.04f, -0.04f),
    PAN_RIGHT("Pan Right", 1.08f, 1.08f, -0.04f, 0.04f),
    PAN_UP("Pan Up", 1.08f, 1.08f, 0f, 0.04f),
    PAN_DOWN("Pan Down", 1.08f, 1.08f, 0f, -0.04f),
    CINEMATIC_PUSH_IN("Cinematic Push In", 1.00f, 1.13f, 0f, -0.01f),
    CINEMATIC_PULL_OUT("Cinematic Pull Out", 1.13f, 1.00f, 0f, 0.01f),
    GENTLE_PARALLAX("Gentle Parallax", 1.06f, 1.11f, -0.025f, -0.015f);

    companion object {
        fun fromName(raw: String?): MotionPreset =
            entries.firstOrNull { it.name == raw } ?: SLOW_ZOOM_IN
    }
}

enum class TransitionPreset(val displayNameMy: String, val defaultOverlapMs: Long) {
    CUT("Cut (တိုက်ရိုက်ကူး)", 0L),
    CROSSFADE("Crossfade (ပျော်ဝင်ကူး)", 420L),
    FADE_THROUGH_BLACK("Fade Through Black", 480L),
    FADE_IN("Fade In", 400L),
    FADE_OUT("Fade Out", 400L),
    GENTLE_DISSOLVE("Gentle Dissolve", 520L);

    companion object {
        fun fromName(raw: String?): TransitionPreset =
            entries.firstOrNull { it.name == raw } ?: CROSSFADE
    }
}

enum class ColorEffectPreset(
    val displayNameMy: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val vignette: Float
) {
    NATURAL_FILM("Natural Film", 0f, 1.0f, 1.0f, 0f, 0.12f),
    CINEMATIC_WARM("Cinematic Warm", 0.02f, 1.06f, 1.05f, 0.12f, 0.25f),
    COOL_DRAMA("Cool Drama", -0.02f, 1.08f, 0.92f, -0.10f, 0.28f),
    GOLDEN_HOUR("Golden Hour", 0.03f, 1.04f, 1.12f, 0.18f, 0.20f),
    DARK_MYSTERY("Dark Mystery", -0.05f, 1.12f, 0.85f, -0.06f, 0.40f);

    companion object {
        fun fromName(raw: String?): ColorEffectPreset =
            entries.firstOrNull { it.name == raw } ?: CINEMATIC_WARM
    }
}

enum class ExportResolution(val label: String, val width: Int, val height: Int, val bitrate: Int) {
    HD_720P("720p (720×1280)", 720, 1280, 3_200_000),
    FHD_1080P("1080p (1080×1920)", 1080, 1920, 5_500_000);

    companion object {
        fun fromLabel(raw: String?): ExportResolution =
            entries.firstOrNull { it.name == raw || it.label == raw } ?: HD_720P
    }
}

enum class RenderJobStatus(val displayLabelMy: String) {
    WAITING("စောင့်ဆိုင်းနေသည်"),
    PREPARING("မီဒီယာ ပြင်ဆင်နေသည်"),
    RENDERING("MP4 Render ထုတ်နေသည်"),
    FINALIZING("ဖိုင်အတည်ပြုနေသည်"),
    COMPLETED("ပြီးစီးပါပြီ"),
    FAILED("မအောင်မြင်ပါ"),
    CANCELLED("ရပ်တန့်လိုက်သည်");

    companion object {
        fun fromName(raw: String?): RenderJobStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

data class SubtitleStyleConfig(
    val enabled: Boolean = true,
    val textColorArgb: Int = 0xFFF5F1E8.toInt(),
    val outlineColorArgb: Int = 0xFF000000.toInt(),
    val fontSizeSp: Float = 22f,
    val bottomMarginFraction: Float = 0.09f,
    val outlineWidthPx: Float = 4f,
    val backgroundOpacity: Float = 0.25f,
    val lineSpacingExtra: Float = 6f,
    val fontChoice: String = "noto_sans_myanmar"
)

data class SubtitleSegment(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val style: SubtitleStyleConfig = SubtitleStyleConfig()
)

data class TimelineSceneItem(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val sceneOrder: Int,
    val sceneTitle: String = "",
    val imagePath: String? = null,
    val audioPath: String? = null,
    val actualAudioDurationMs: Long = 0L,
    val startMs: Long,
    val endMs: Long,
    val motionPreset: MotionPreset = MotionPreset.SLOW_ZOOM_IN,
    val customZoomFactor: Float = 1.08f,
    val transitionIn: TransitionPreset = TransitionPreset.CROSSFADE,
    val transitionOut: TransitionPreset = TransitionPreset.CROSSFADE,
    val transitionDurationMs: Long = 400L
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1000L)
}

data class RenderPresetConfig(
    val projectId: Long,
    val colorPreset: ColorEffectPreset = ColorEffectPreset.CINEMATIC_WARM,
    val effectsEnabled: Boolean = true,
    val brightnessOffset: Float = 0.0f,
    val contrastFactor: Float = 1.04f,
    val saturationFactor: Float = 1.02f,
    val warmthOffset: Float = 0.06f,
    val vignetteStrength: Float = 0.20f,
    val exportResolution: ExportResolution = ExportResolution.HD_720P,
    val frameRate: Int = 30,
    val includeSubtitles: Boolean = true,
    val includeNarration: Boolean = true,
    val includeBgm: Boolean = true,
    val includeSfx: Boolean = true,
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig()
)

data class RenderJobRecord(
    val id: Long = 0L,
    val projectId: Long,
    val workRequestId: String = "",
    val status: RenderJobStatus = RenderJobStatus.WAITING,
    val outputPath: String? = null,
    val resolution: String = "720x1280",
    val frameRate: Int = 30,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val progressFraction: Float? = null,
    val errorMessage: String? = null,
    val renderLogs: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
