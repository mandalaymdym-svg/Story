package com.aistorystudio.app.domain.video

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.TimelineSceneItem
import java.io.File

data class RenderedVideoMetadata(
    val outputFile: File,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val videoCodec: String,
    val audioCodec: String,
    val logs: String
)

interface VideoRenderEngine {
    suspend fun renderProjectToMp4(
        context: Context,
        projectId: Long,
        timeline: List<TimelineSceneItem>,
        subtitles: List<SubtitleSegment>,
        bgmTracks: List<AudioTrackItem>,
        sfxTracksById: Map<Long, AudioTrackItem>,
        sfxBindings: List<SceneSoundEffectBinding>,
        preset: RenderPresetConfig,
        outputFile: File,
        onStageLog: (status: String, progressFraction: Float?, message: String) -> Unit
    ): Result<RenderedVideoMetadata>
}

class VideoCompositionEngine {

    fun buildColorMatrixFilter(preset: RenderPresetConfig): ColorMatrixColorFilter? {
        if (!preset.effectsEnabled) return null
        val matrix = ColorMatrix()

        // Saturation
        matrix.setSaturation(preset.saturationFactor.coerceIn(0.4f, 1.6f))

        // Contrast & Brightness
        val contrast = preset.contrastFactor.coerceIn(0.75f, 1.4f)
        val brightness = (preset.brightnessOffset.coerceIn(-0.25f, 0.25f) * 255f) + 128f * (1f - contrast)
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, brightness,
                0f, contrast, 0f, 0f, brightness,
                0f, 0f, contrast, 0f, brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(contrastMatrix)

        // Warmth (shifts R up / B down smoothly)
        val warmth = preset.warmthOffset.coerceIn(-0.25f, 0.25f) * 40f
        val warmthMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, warmth,
                0f, 1f, 0f, 0f, warmth * 0.25f,
                0f, 0f, 1f, 0f, -warmth,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(warmthMatrix)

        return ColorMatrixColorFilter(matrix)
    }
}
