package com.aistorystudio.app.domain.video

import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.SceneImageCandidate
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.TimelineSceneItem
import com.aistorystudio.app.domain.model.TransitionPreset

/**
 * Computes deterministic, non-overlapping timeline placements aligned strictly to
 * actual approved narration audio durations when available, or realistic scene durations.
 */
class TimelineEngine {

    fun buildTimeline(
        projectId: Long,
        scenes: List<StoryScene>,
        sceneImages: List<SceneImageCandidate>,
        sceneAudios: List<SceneAudioCandidate>,
        existingTimeline: List<TimelineSceneItem> = emptyList()
    ): List<TimelineSceneItem> {
        val sortedScenes = scenes.sortedBy { it.sceneNumber }
        val existingBySceneId = existingTimeline.associateBy { it.sceneId }

        var cursorMs = 0L
        return sortedScenes.mapIndexed { index, scene ->
            val approvedImage = sceneImages
                .firstOrNull { it.sceneId == scene.id && it.isApproved && it.isPrimary }
                ?: sceneImages.firstOrNull { it.sceneId == scene.id && it.isPrimary }
                ?: sceneImages.firstOrNull { it.sceneId == scene.id }

            val approvedAudio = sceneAudios
                .firstOrNull { it.sceneId == scene.id && it.isApproved && it.isPrimary }
                ?: sceneAudios.firstOrNull { it.sceneId == scene.id && it.isPrimary }
                ?: sceneAudios.firstOrNull { it.sceneId == scene.id }

            val measuredAudioMs = approvedAudio?.actualDurationMs?.takeIf { it > 0L }
                ?: scene.actualAudioDurationMs.takeIf { it > 0L }
                ?: 0L

            val sceneDurationMs = when {
                measuredAudioMs > 0L -> measuredAudioMs.coerceAtLeast(1500L)
                scene.estimatedDurationSeconds > 0 -> scene.estimatedDurationSeconds * 1000L
                else -> 6000L
            }

            val existing = existingBySceneId[scene.id]
            val motion = existing?.motionPreset ?: defaultMotionForIndex(index)
            val transitionIn = existing?.transitionIn ?: if (index == 0) TransitionPreset.FADE_IN else TransitionPreset.CROSSFADE
            val transitionOut = existing?.transitionOut ?: if (index == sortedScenes.lastIndex) TransitionPreset.FADE_OUT else TransitionPreset.CROSSFADE
            val transitionDuration = (existing?.transitionDurationMs ?: transitionIn.defaultOverlapMs)
                .coerceIn(0L, (sceneDurationMs / 3L).coerceAtLeast(0L))

            val startMs = cursorMs
            val endMs = startMs + sceneDurationMs
            cursorMs = endMs

            TimelineSceneItem(
                id = existing?.id ?: 0L,
                projectId = projectId,
                sceneId = scene.id,
                sceneOrder = index + 1,
                sceneTitle = scene.title,
                imagePath = approvedImage?.localPath,
                audioPath = approvedAudio?.localAudioPath,
                actualAudioDurationMs = measuredAudioMs,
                startMs = startMs,
                endMs = endMs,
                motionPreset = motion,
                customZoomFactor = existing?.customZoomFactor ?: motion.endScale.coerceAtLeast(motion.startScale),
                transitionIn = transitionIn,
                transitionOut = transitionOut,
                transitionDurationMs = transitionDuration
            )
        }
    }

    fun calculateEffectiveTotalDurationMs(items: List<TimelineSceneItem>): Long {
        if (items.isEmpty()) return 0L
        return items.maxOf { it.endMs }.coerceAtLeast(0L)
    }

    fun calculateTransitionOverlapTotalMs(items: List<TimelineSceneItem>): Long {
        if (items.size <= 1) return calculateEffectiveTotalDurationMs(items)
        val rawSum = items.sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
        var overlap = 0L
        for (i in 1 until items.size) {
            val prev = items[i - 1]
            val curr = items[i]
            val trans = curr.transitionIn
            if (trans != TransitionPreset.CUT) {
                val maxAllowed = minOf(prev.durationMs, curr.durationMs) / 3L
                overlap += curr.transitionDurationMs.coerceIn(0L, maxAllowed)
            }
        }
        return (rawSum - overlap).coerceAtLeast(1000L)
    }

    private fun defaultMotionForIndex(index: Int): MotionPreset = when (index % 5) {
        0 -> MotionPreset.SLOW_ZOOM_IN
        1 -> MotionPreset.PAN_RIGHT
        2 -> MotionPreset.CINEMATIC_PUSH_IN
        3 -> MotionPreset.PAN_LEFT
        else -> MotionPreset.SLOW_ZOOM_OUT
    }
}
