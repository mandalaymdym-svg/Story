package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.domain.AiProviderType
import com.example.domain.MediaGenerationStatus
import com.example.domain.ProjectStatus
import com.example.domain.StoryLanguage
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.presentation.VideoExportUiState
import com.example.ui.screens.NextStageRoadmapScreen
import com.example.ui.theme.AIStoryMakerTheme
import com.example.utils.ProjectMediaStorage
import com.example.video.StoryVideoRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppAuditAndVideoRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `computeSceneTimeline uses measured voiceover duration plus gap or fallback estimate`() {
        val scenes = listOf(
            sampleScene(1, audioDurationMs = 4200L, estimatedDurationSeconds = 8),
            sampleScene(2, audioDurationMs = 0L, estimatedDurationSeconds = 6),
            sampleScene(3, audioDurationMs = 1000L, estimatedDurationSeconds = 5)
        )

        val timeline = StoryVideoRenderer.computeSceneTimeline(scenes)
        assertEquals(3, timeline.size)

        // Scene 1: 4200 + 350 = 4550ms
        assertEquals(0L, timeline[0].startTimeMs)
        assertEquals(4550L, timeline[0].durationMs)

        // Scene 2: 6s fallback -> 6000ms
        assertEquals(4550L, timeline[1].startTimeMs)
        assertEquals(6000L, timeline[1].durationMs)

        // Scene 3: minimum 2500ms floor applied when 1000 + 350 < 2500
        assertEquals(10550L, timeline[2].startTimeMs)
        assertEquals(2500L, timeline[2].durationMs)
    }

    @Test
    fun `audio resampler downmixes stereo and upsamples to 44100hz mono accurately`() {
        // 0.1s stereo at 22050Hz -> 2205 frames * 2 channels = 4410 samples
        val srcFrames = 2205
        val stereo = ShortArray(srcFrames * 2) { idx ->
            if (idx % 2 == 0) 1000 else 3000 // avg should be ~2000
        }

        val mono44k = StoryVideoRenderer.resamplePcmMono16(
            samples = stereo,
            sourceSampleRate = 22_050,
            sourceChannels = 2,
            targetSampleRate = StoryVideoRenderer.AUDIO_SAMPLE_RATE
        )

        assertEquals(4410, mono44k.size)
        assertTrue(mono44k.all { it in 1995..2005 })

        val aligned = StoryVideoRenderer.alignPcmToDuration(
            monoSamples = mono44k,
            durationMs = 200L,
            sampleRate = StoryVideoRenderer.AUDIO_SAMPLE_RATE
        )
        assertEquals(8820, aligned.size)
        assertEquals(2000.toShort(), aligned[100])
        assertEquals(0.toShort(), aligned[8000])
    }

    @Test
    fun `wav decoder parses valid 16bit pcm header and rejects corrupt files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validWav = File(context.cacheDir, "audit_test_tone.wav")
        val pcmSamples = shortArrayOf(120, -340, 560, -780, 1024)
        writeMinimalWavFile(validWav, sampleRate = 24_000, channels = 1, samples = pcmSamples)

        val decoded = StoryVideoRenderer.decodeWavToPcm16(validWav)
        assertNotNull(decoded)
        assertEquals(24_000, decoded!!.second.first)
        assertEquals(1, decoded.second.second)
        assertEquals(pcmSamples.toList(), decoded.first.toList())
        validWav.delete()

        val corrupt = File(context.cacheDir, "audit_corrupt.wav").apply {
            writeText("NOT_A_WAVE_FILE_1234567890_PADDING_BYTES")
        }
        assertNull(StoryVideoRenderer.decodeWavToPcm16(corrupt))
        corrupt.delete()
    }

    @Test
    fun `manifest registers scoped fileprovider and excludes storage permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PROVIDERS or PackageManager.GET_PERMISSIONS
        )

        val providerAuthorities = pkgInfo.providers?.map { it.authority }.orEmpty()
        assertTrue(providerAuthorities.contains("${context.packageName}.fileprovider"))

        val requestedPermissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(requestedPermissions.contains(android.Manifest.permission.INTERNET))
        assertTrue(!requestedPermissions.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
        assertTrue(!requestedPermissions.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }

    @Test
    fun `video export studio renders controls and shows save share when mp4 exists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val projectId = 909L

        val img1 = ProjectMediaStorage.createSceneImageFile(context, projectId, 1, "png").apply {
            writeBytes(ByteArray(32) { 1 })
        }
        val exportMp4 = ProjectMediaStorage.createExportVideoFile(context, projectId).apply {
            writeBytes(ByteArray(2048) { 7 })
        }

        val project = StoryProject(
            id = projectId,
            title = "ရွှေငါးလေး ပုံပြင်",
            promptInput = "ရွှေငါးလေး",
            storyText = "တစ်ခါတုန်းက",
            masterCharacterDescription = "Young fisher boy",
            language = StoryLanguage.MYANMAR,
            targetDurationSeconds = 60,
            projectStatus = ProjectStatus.READY_FOR_VIDEO,
            providerUsed = AiProviderType.LOCAL_DEMO,
            isDemoResult = true,
            createdAt = 1000L,
            updatedAt = 2000L,
            scenes = listOf(
                sampleScene(
                    number = 1,
                    audioDurationMs = 4500L,
                    estimatedDurationSeconds = 6,
                    imageFilePath = img1.absolutePath
                )
            )
        )

        var subtitleToggledTo: Boolean? = null
        var renderClicked = false

        composeRule.setContent {
            AIStoryMakerTheme {
                NextStageRoadmapScreen(
                    project = project,
                    uiState = VideoExportUiState(
                        includeSubtitles = true,
                        isRendering = false,
                        renderedFilePath = exportMp4.absolutePath,
                        renderedDurationMs = 4850L,
                        renderedSizeBytes = exportMp4.length()
                    ),
                    onBackToPreview = {},
                    onBackToHome = {},
                    onToggleSubtitles = { subtitleToggledTo = it },
                    onStartRender = { renderClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("include_subtitles_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("include_subtitles_switch").performClick()
        assertEquals(false, subtitleToggledTo)

        composeRule.onNodeWithTag("render_video_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("render_video_button").performClick()
        assertTrue(renderClicked)

        composeRule.onNodeWithTag("rendered_video_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_video_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_video_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roadmap_home_button").performScrollTo().assertIsEnabled()

        ProjectMediaStorage.deleteProjectMedia(context, projectId)
    }

    @Test
    fun `video export studio disables home button while render is in progress`() {
        val project = StoryProject(
            id = 910L,
            title = "စမ်းသပ်",
            promptInput = "စမ်းသပ်",
            storyText = "စမ်းသပ်",
            masterCharacterDescription = "Hero",
            language = StoryLanguage.MYANMAR,
            targetDurationSeconds = 60,
            projectStatus = ProjectStatus.IMAGES_APPROVED,
            providerUsed = AiProviderType.LOCAL_DEMO,
            isDemoResult = true,
            createdAt = 1L,
            updatedAt = 1L,
            scenes = listOf(sampleScene(1, 3000L, 5))
        )

        composeRule.setContent {
            AIStoryMakerTheme {
                NextStageRoadmapScreen(
                    project = project,
                    uiState = VideoExportUiState(
                        isRendering = true,
                        progressFraction = 0.45f,
                        statusMessageMy = "Scene 1/1 Render ထုတ်နေသည်..."
                    ),
                    onBackToPreview = {},
                    onBackToHome = {}
                )
            }
        }

        composeRule.onNodeWithTag("cancel_render_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roadmap_home_button").performScrollTo().assertIsNotEnabled()
    }

    private fun sampleScene(
        number: Int,
        audioDurationMs: Long,
        estimatedDurationSeconds: Int,
        imageFilePath: String? = null
    ): StoryScene {
        return StoryScene(
            id = number.toLong(),
            projectId = 1L,
            sceneNumber = number,
            sceneTitle = "အခန်း $number",
            sceneDescription = "desc",
            narrationText = "စမ်းသပ် စာသား $number",
            imagePrompt = "storybook scene $number",
            estimatedDurationSeconds = estimatedDurationSeconds,
            characterDescription = "Boy",
            environmentDescription = "Village",
            cameraDirection = "Wide",
            moodAndEmotion = "Warm",
            imageFilePath = imageFilePath,
            imageStatus = MediaGenerationStatus.APPROVED,
            isImageApproved = imageFilePath != null,
            audioFilePath = null,
            audioDurationMs = audioDurationMs,
            voiceStatus = if (audioDurationMs > 0L) MediaGenerationStatus.GENERATED else MediaGenerationStatus.PENDING
        )
    }

    private fun writeMinimalWavFile(file: File, sampleRate: Int, channels: Int, samples: ShortArray) {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * channels * 2
        val blockAlign = channels * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataSize)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1) // PCM
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign.toShort())
        buf.putShort(16) // bits per sample
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataSize)
        samples.forEach { buf.putShort(it) }
        FileOutputStream(file).use { it.write(buf.array()) }
    }
}
