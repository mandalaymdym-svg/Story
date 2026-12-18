package com.aistorystudio.app.domain.video

import com.aistorystudio.app.domain.model.TransitionPreset

data class TransitionAlphaState(
    val sceneAlpha: Float,
    val blackOverlayAlpha: Float
)

class TransitionEngine {

    fun evaluateFrameAlpha(
        localTimeMs: Long,
        sceneDurationMs: Long,
        transitionIn: TransitionPreset,
        transitionOut: TransitionPreset,
        transitionDurationMs: Long
    ): TransitionAlphaState {
        val safeDuration = sceneDurationMs.coerceAtLeast(1L)
        val safeTrans = transitionDurationMs.coerceIn(0L, safeDuration / 3L)
        if (safeTrans <= 0L) {
            return TransitionAlphaState(sceneAlpha = 1f, blackOverlayAlpha = 0f)
        }

        var alpha = 1f
        var blackOverlay = 0f

        // Incoming transition
        if (localTimeMs < safeTrans) {
            val t = (localTimeMs.toFloat() / safeTrans.toFloat()).coerceIn(0f, 1f)
            when (transitionIn) {
                TransitionPreset.CUT -> Unit
                TransitionPreset.FADE_THROUGH_BLACK, TransitionPreset.FADE_IN -> {
                    blackOverlay = maxOf(blackOverlay, 1f - t)
                }
                TransitionPreset.CROSSFADE, TransitionPreset.GENTLE_DISSOLVE -> {
                    alpha = minOf(alpha, t)
                }
                TransitionPreset.FADE_OUT -> Unit
            }
        }

        // Outgoing transition
        val remainingMs = safeDuration - localTimeMs
        if (remainingMs < safeTrans) {
            val t = (remainingMs.toFloat() / safeTrans.toFloat()).coerceIn(0f, 1f)
            when (transitionOut) {
                TransitionPreset.CUT -> Unit
                TransitionPreset.FADE_THROUGH_BLACK, TransitionPreset.FADE_OUT -> {
                    blackOverlay = maxOf(blackOverlay, 1f - t)
                }
                TransitionPreset.CROSSFADE, TransitionPreset.GENTLE_DISSOLVE -> {
                    alpha = minOf(alpha, t)
                }
                TransitionPreset.FADE_IN -> Unit
            }
        }

        return TransitionAlphaState(
            sceneAlpha = alpha.coerceIn(0f, 1f),
            blackOverlayAlpha = blackOverlay.coerceIn(0f, 1f)
        )
    }
}
