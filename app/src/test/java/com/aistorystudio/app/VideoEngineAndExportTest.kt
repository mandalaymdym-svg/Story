package com.aistorystudio.app

import com.aistorystudio.app.domain.model.ExportResolution
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.TransitionPreset
import com.aistorystudio.app.domain.video.AudioSynchronizationEngine
import com.aistorystudio.app.domain.video.FFmpegCommandBuilder
import com.aistorystudio.app.domain.video.SceneMotionEngine
import com.aistorystudio.app.domain.video.SubtitleEngine
import com.aistorystudio.app.domain.video.TimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VideoEngineAndExportTest {

    private val timelineEngine = TimelineEngine()
    private val motionEngine = SceneMotionEngine()
    private val subtitleEngine = SubtitleEngine()
    private val audioSync = AudioSynchronizationEngine()
    private val ffmpegBuilder = FFmpegCommandBuilder()

    @Test
    fun timelineEngine_prioritizesMeasuredAudioDurationOverEstimate() {
        val scene1 = StoryScene(id = 1, projectId = 1, sceneNumber = 1, title = "S1", description = "d1", narration = "n1", estimatedDurationSeconds = 5)
        val scene2 = StoryScene(id = 2, projectId = 1, sceneNumber = 2, title = "S2", description = "d2", narration = "n2", estimatedDurationSeconds = 8)
        val audio1 = SceneAudioCandidate(
            id = 10,
            projectId = 1,
            sceneId = 1,
            narrationText = "n1",
            localAudioPath = "/tmp/s1.wav",
            providerName = "Nara Mini V1",
            voiceId = "shoon",
            actualDurationMs = 7200L,
            isApproved = true,
            isPrimary = true
        )
        val items = timelineEngine.buildTimeline(
            projectId = 1,
            scenes = listOf(scene1, scene2),
            sceneImages = emptyList(),
            sceneAudios = listOf(audio1)
        )
        assertEquals(2, items.size)
        assertEquals(7200L, items[0].durationMs)
        assertEquals(7200L, items[1].startMs)
        assertEquals(8000L, items[1].durationMs)
        assertEquals(15200L, timelineEngine.calculateEffectiveTotalDurationMs(items))

        val overlapTotal = timelineEngine.calculateTransitionOverlapTotalMs(items)
        assertTrue(overlapTotal < 15200L && overlapTotal > 10000L)
    }

    @Test
    fun sceneMotionEngine_clampsTranslationToPreventBlackBorders() {
        MotionPreset.entries.forEach { preset ->
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { progress ->
                val t = motionEngine.computeTransform(preset, progress, customZoomFactor = 1.12f)
                assertTrue("Scale must stay >= 1.0", t.scale >= 1.0f)
                val maxSafe = ((t.scale - 1f) / (2f * t.scale)).coerceAtLeast(0f) + 0.0001f
                assertTrue("Pan X out of bounds for $preset", abs(t.translateXFraction) <= maxSafe)
                assertTrue("Pan Y out of bounds for $preset", abs(t.translateYFraction) <= maxSafe)
            }
        }
    }

    @Test
    fun subtitleEngine_splitsMyanmarTextSafelyByGraphemeClusters() {
        val burmese = "မြန်မာနိုင်ငံ၏ ပုဂံမြေတွင် မနက်ခင်း မြူခိုးများ လွှမ်းခြုံနေပြီး နေရောင်ခြည်နွေးနွေးလေးက ရွှေရောင်တောက်ပနေသည်။"
        val chunks = subtitleEngine.splitIntoReadableChunks(burmese, maxClustersPerChunk = 28)
        assertTrue(chunks.size >= 2)
        // Rejoining all visible text preserves every code unit cleanly
        val originalNoSpaces = burmese.replace(" ", "")
        val joinedNoSpaces = chunks.joinToString("").replace(" ", "")
        assertEquals(originalNoSpaces, joinedNoSpaces)
    }

    @Test
    fun audioSync_softLimiterPreventsClipping() {
        val loud = floatArrayOf(-3.0f, -1.5f, 0f, 1.5f, 4.0f)
        val limited = audioSync.applySoftLimiter(loud)
        limited.forEach { sample ->
            assertTrue(sample in Short.MIN_VALUE..Short.MAX_VALUE)
        }
        assertTrue(limited[0] < 0)
        assertTrue(limited[4] > 0)
        assertEquals(0, limited[2].toInt())
    }

    @Test
    fun ffmpegCommandBuilder_escapesShellQuotesAndBuildsH264AacPreview() {
        val escaped = ffmpegBuilder.escapePathForShell("/storage/my'story/out.mp4")
        assertTrue(escaped.startsWith("'"))
        assertTrue(escaped.endsWith("'"))
        assertTrue(escaped.contains("'\\''"))

        val scene = StoryScene(id = 1, projectId = 1, sceneNumber = 1, title = "S1", description = "d", narration = "n", estimatedDurationSeconds = 6)
        val items = timelineEngine.buildTimeline(1, listOf(scene), emptyList(), emptyList())
        val cmd = ffmpegBuilder.buildPreviewCommand(
            timeline = items,
            preset = RenderPresetConfig(projectId = 1, exportResolution = ExportResolution.HD_720P, frameRate = 30),
            outputMp4Path = "/tmp/final.mp4"
        )
        assertTrue(cmd.contains("libx264"))
        assertTrue(cmd.contains("yuv420p"))
        assertTrue(cmd.contains("aac"))
        assertTrue(cmd.contains("48000"))
        assertTrue(cmd.contains("720:1280"))
        assertFalse(TransitionPreset.CUT.defaultOverlapMs > 0L)
    }
}
