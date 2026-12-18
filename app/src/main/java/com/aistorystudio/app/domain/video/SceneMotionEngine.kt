package com.aistorystudio.app.domain.video

import android.graphics.Matrix
import com.aistorystudio.app.domain.model.MotionPreset

data class MotionFrameTransform(
    val scale: Float,
    val translateXFraction: Float,
    val translateYFraction: Float
)

/**
 * Ken Burns cinematic motion engine with smooth ease-in-out interpolation
 * and strict bounds clamping so images never show black borders during zoom/pan.
 */
class SceneMotionEngine {

    fun computeTransform(
        preset: MotionPreset,
        progressFraction: Float,
        customZoomFactor: Float = 1.08f
    ): MotionFrameTransform {
        val t = easeInOutCubic(progressFraction.coerceIn(0f, 1f))
        val targetMaxScale = customZoomFactor.coerceIn(1.02f, 1.30f)

        val rawStartScale = when {
            preset.startScale > preset.endScale -> targetMaxScale
            else -> preset.startScale.coerceAtLeast(1.0f)
        }
        val rawEndScale = when {
            preset.endScale > preset.startScale -> targetMaxScale
            else -> preset.endScale.coerceAtLeast(1.0f)
        }

        val scale = lerp(rawStartScale, rawEndScale, t).coerceAtLeast(1.0f)
        val rawPanX = lerp(-preset.panXDelta, preset.panXDelta, t)
        val rawPanY = lerp(-preset.panYDelta, preset.panYDelta, t)

        // Guarantee image always covers viewport with zero black edges
        val maxSafeOffsetX = ((scale - 1f) / (2f * scale)).coerceAtLeast(0f)
        val maxSafeOffsetY = ((scale - 1f) / (2f * scale)).coerceAtLeast(0f)

        return MotionFrameTransform(
            scale = scale,
            translateXFraction = rawPanX.coerceIn(-maxSafeOffsetX, maxSafeOffsetX),
            translateYFraction = rawPanY.coerceIn(-maxSafeOffsetY, maxSafeOffsetY)
        )
    }

    fun buildCenterCropMotionMatrix(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
        transform: MotionFrameTransform
    ): Matrix {
        val matrix = Matrix()
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) return matrix

        val baseScale = maxOf(
            dstWidth.toFloat() / srcWidth.toFloat(),
            dstHeight.toFloat() / srcHeight.toFloat()
        )
        val totalScale = baseScale * transform.scale.coerceAtLeast(1.0f)

        val scaledW = srcWidth * totalScale
        val scaledH = srcHeight * totalScale

        val dx = (dstWidth - scaledW) * 0.5f + transform.translateXFraction * dstWidth
        val dy = (dstHeight - scaledH) * 0.5f + transform.translateYFraction * dstHeight

        // Clamp translation strictly so src always covers [0, dstWidth] x [0, dstHeight]
        val minDx = dstWidth - scaledW
        val minDy = dstHeight - scaledH
        val clampedDx = dx.coerceIn(minDx, 0f)
        val clampedDy = dy.coerceIn(minDy, 0f)

        matrix.setScale(totalScale, totalScale)
        matrix.postTranslate(clampedDx, clampedDy)
        return matrix
    }

    private fun easeInOutCubic(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - Math.pow((-2f * t + 2f).toDouble(), 3.0).toFloat() / 2f

    private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t
}
