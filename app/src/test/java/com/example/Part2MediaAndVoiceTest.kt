package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ImageGenerationResult
import com.example.ai.ImageGenerationRouter
import com.example.ai.ImageGeneratorProvider
import com.example.ai.ImagePromptEnhancer
import com.example.data.StoryProjectRepository
import com.example.database.StoryMakerDatabase
import com.example.domain.AiProviderType
import com.example.domain.ImageProviderType
import com.example.domain.MasterCharacterProfile
import com.example.domain.MediaGenerationStatus
import com.example.domain.ProjectStatus
import com.example.domain.StoryLanguage
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.network.GradioSchemaParser
import com.example.utils.ProjectMediaStorage
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part2MediaAndVoiceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `room migration 1 to 2 preserves existing story projects and scenes`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"

        // Create version 1 schema manually and insert Part 1 rows
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `story_projects` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `promptInput` TEXT NOT NULL,
                            `storyText` TEXT NOT NULL,
                            `masterCharacterDescription` TEXT NOT NULL,
                            `language` TEXT NOT NULL,
                            `targetDurationSeconds` INTEGER NOT NULL,
                            `projectStatus` TEXT NOT NULL,
                            `providerUsed` TEXT NOT NULL,
                            `isDemoResult` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `story_scenes` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `projectId` INTEGER NOT NULL,
                            `sceneNumber` INTEGER NOT NULL,
                            `sceneTitle` TEXT NOT NULL,
                            `sceneDescription` TEXT NOT NULL,
                            `narrationText` TEXT NOT NULL,
                            `imagePrompt` TEXT NOT NULL,
                            `estimatedDurationSeconds` INTEGER NOT NULL,
                            `characterDescription` TEXT NOT NULL,
                            `environmentDescription` TEXT NOT NULL,
                            `cameraDirection` TEXT NOT NULL,
                            `moodAndEmotion` TEXT NOT NULL,
                            FOREIGN KEY(`projectId`) REFERENCES `story_projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_story_scenes_projectId` ON `story_scenes` (`projectId`)")
                }

                override fun onUpgrade(
                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()

        val v1Helper = factory.create(config)
        val v1Db = v1Helper.writableDatabase
        v1Db.execSQL(
            """
            INSERT INTO story_projects (id, title, promptInput, storyText, masterCharacterDescription, language, targetDurationSeconds, projectStatus, providerUsed, isDemoResult, createdAt, updatedAt)
            VALUES (1, 'ရွှေကြွက်ပုံပြင်', 'ကြွက်သေ', 'ပုံပြင်စာသား', 'Young Burmese boy in blue shirt', 'MYANMAR', 60, 'STORY_READY', 'LOCAL_DEMO', 1, 1000, 1000)
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO story_scenes (id, projectId, sceneNumber, sceneTitle, sceneDescription, narrationText, imagePrompt, estimatedDurationSeconds, characterDescription, environmentDescription, cameraDirection, moodAndEmotion)
            VALUES (10, 1, 1, 'အခန်း ၁', 'အစပိုင်း', 'တစ်ခါတုန်းက...', 'Boy in village', 8, 'Young boy', 'Village', 'Wide shot', 'Hopeful')
            """.trimIndent()
        )
        v1Db.close()

        // Open with Room v2 + MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, StoryMakerDatabase::class.java, dbName)
            .addMigrations(StoryMakerDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        val repo = StoryProjectRepository(migratedDb.storyProjectDao())
        val restored = repo.getProjectById(1L)
        assertNotNull(restored)
        assertEquals("ရွှေကြွက်ပုံပြင်", restored!!.title)
        assertEquals(1, restored.scenes.size)
        assertEquals(MediaGenerationStatus.PENDING, restored.scenes.first().imageStatus)
        assertFalse(restored.scenes.first().isImageApproved)
        assertEquals("shoon", restored.scenes.first().voiceId)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `gradio schema parser discovers endpoint, voice choices, speed capability, and SSE audio url`() {
        val sampleInfoJson = """
            {
              "named_endpoints": {
                "/synthesize": {
                  "parameters": [
                    {"parameter_name": "text", "label": "Text", "type": {"type": "string"}, "parameter_has_default": false},
                    {"parameter_name": "voice", "label": "Voice", "type": {"type": "string", "enum": ["shoon", "thazin", "ko-banyar", "htet-myat"]}, "parameter_has_default": true, "parameter_default": "shoon"},
                    {"parameter_name": "speed", "label": "Speed", "type": {"type": "number"}, "parameter_has_default": true, "parameter_default": 1.0}
                  ]
                }
              }
            }
        """.trimIndent()

        val schema = GradioSchemaParser.parseEndpointSchema(sampleInfoJson)
        assertNotNull(schema)
        assertEquals("synthesize", schema!!.apiName)
        assertTrue(schema.supportsServerSpeed)
        assertEquals(listOf("shoon", "thazin", "ko-banyar", "htet-myat"), schema.discoveredVoices)

        val payload = GradioSchemaParser.buildPayloadData(
            schema = schema,
            text = "မင်္ဂလာပါ",
            voiceId = "ko-banyar",
            speakingSpeed = 1.15f
        )
        assertEquals("မင်္ဂလာပါ", payload.getString(0))
        assertEquals("ko-banyar", payload.getString(1))
        assertEquals(1.15, payload.getDouble(2), 0.01)

        val sseJson = """[{"path": "/tmp/gradio/abc/audio.wav", "orig_name": "audio.wav"}]"""
        val resolvedUrl = GradioSchemaParser.extractAudioUrlFromSseData(
            sseDataJson = sseJson,
            baseUrl = "https://hugging-apps-nara-mini-v1-tts.hf.space"
        )
        assertEquals(
            "https://hugging-apps-nara-mini-v1-tts.hf.space/gradio_api/file=/tmp/gradio/abc/audio.wav",
            resolvedUrl
        )
        assertEquals("wav", GradioSchemaParser.detectAudioExtension("RIFF1234".toByteArray(), resolvedUrl, null))
    }

    @Test
    fun `image prompt enhancer injects master character profile and router blocks duplicate concurrent requests`() = runTest {
        val profile = MasterCharacterProfile(
            characterName = "Maung Ba",
            age = "18",
            gender = "Male",
            faceDescription = "Warm determined eyes",
            hairStyle = "Short neat black hair",
            clothing = "Blue cotton shirt and dark green longyi",
            bodyShape = "Slim",
            skinTone = "Warm tan",
            distinctiveFeatures = "Small silver amulet necklace"
        )
        val scene = StoryScene(
            id = 5L,
            projectId = 1L,
            sceneNumber = 1,
            sceneTitle = "Scene 1",
            sceneDescription = "Walking to market",
            narrationText = "မောင်ဘ ဈေးသို့သွားနေသည်။",
            imagePrompt = "Walking along a sunlit dusty village road",
            estimatedDurationSeconds = 7,
            characterDescription = "Maung Ba holding basket",
            environmentDescription = "Myanmar morning village road",
            cameraDirection = "Medium shot",
            moodAndEmotion = "Hopeful"
        )
        val project = StoryProject(
            id = 1L,
            title = "Test",
            promptInput = "Test",
            storyText = "Story",
            masterCharacterDescription = profile.toConsistentPromptBlock(),
            characterProfile = profile,
            language = StoryLanguage.MYANMAR,
            targetDurationSeconds = 60,
            projectStatus = ProjectStatus.READY_FOR_IMAGES,
            providerUsed = AiProviderType.LOCAL_DEMO,
            isDemoResult = true,
            createdAt = 0L,
            updatedAt = 0L,
            scenes = listOf(scene)
        )

        val prompt = ImagePromptEnhancer.buildVerticalScenePrompt(project, scene)
        assertTrue(prompt.contains("Maung Ba"))
        assertTrue(prompt.contains("Blue cotton shirt and dark green longyi"))
        assertTrue(prompt.contains("vertical 9:16", ignoreCase = true))
        assertTrue(prompt.contains("Cinematic Storybook Illustration", ignoreCase = true))

        val slowProvider = object : ImageGeneratorProvider {
            override val providerType = ImageProviderType.POLLINATIONS_FREE
            override val supportsReferenceImage = false
            override suspend fun generateSceneImage(
                project: StoryProject,
                scene: StoryScene,
                seedOffset: Int
            ): ImageGenerationResult {
                delay(150)
                return ImageGenerationResult.Success("/tmp/scene_01.png", providerType)
            }
        }
        val router = ImageGenerationRouter(slowProvider, slowProvider)
        val first = async { router.generateImage(ImageProviderType.POLLINATIONS_FREE, project, scene) }
        delay(20)
        val duplicate = router.generateImage(ImageProviderType.POLLINATIONS_FREE, project, scene)
        assertNull(duplicate)
        assertTrue(first.await() is ImageGenerationResult.Success)
    }

    @Test
    fun `project media storage validates image bytes and deletes project folder cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val projectId = 9999L

        // Invalid bytes must fail instead of writing corrupt image
        var threw = false
        try {
            ProjectMediaStorage.saveImageBytes(context, projectId, 1, "not an image".toByteArray())
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)

        // Valid PNG bytes save properly
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        val saved = ProjectMediaStorage.saveImageBytes(context, projectId, 1, out.toByteArray(), "png")
        assertTrue(saved.exists() && saved.length() > 0L)
        assertEquals(0L, ProjectMediaStorage.measureAudioDurationMs(File(saved.parentFile, "missing.wav")))

        ProjectMediaStorage.deleteProjectMedia(context, projectId)
        assertFalse(saved.exists())
    }

    @Test
    fun `gallery gates voiceover until all scenes are approved then navigates to voiceover screen`() = runTest {
        composeRule.waitForIdle()

        // Switch to Demo Mode in Settings
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_local_demo").performClick()
        composeRule.waitForIdle()

        // Generate Demo story on Home
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasText("Demo Mode (စမ်းသပ်မုဒ်)"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("example_idea_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_creating_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onAllNodesWithTag("continue_image_gen_button")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to Image Gallery
        composeRule.onNodeWithTag("continue_image_gen_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("continue_voiceover_button")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Voiceover button MUST be disabled before scenes are approved
        composeRule.onNodeWithTag("continue_voiceover_button").assertIsNotEnabled()

        // Simulate saved valid images + approvals for all scenes via Room repository
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer.getInstance(context)
        val projectsSnapshot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            var found: StoryProject? = null
            for (id in 1L..20L) {
                val p = container.storyProjectRepository.getProjectById(id)
                if (p != null) found = p
            }
            found!!
        }

        val bmp = Bitmap.createBitmap(16, 28, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val imgBytes = baos.toByteArray()

        projectsSnapshot.scenes.forEach { scene ->
            val file = ProjectMediaStorage.saveImageBytes(
                context = context,
                projectId = projectsSnapshot.id,
                sceneNumber = scene.sceneNumber,
                bytes = imgBytes
            )
            container.storyProjectRepository.updateSceneImageState(
                projectId = projectsSnapshot.id,
                sceneId = scene.id,
                imagePath = file.absolutePath,
                status = MediaGenerationStatus.GENERATED,
                approved = false
            )
            container.storyProjectRepository.updateSceneApproval(
                projectId = projectsSnapshot.id,
                sceneId = scene.id,
                approved = true
            )
        }

        composeRule.waitUntil(timeoutMillis = 8000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.mainClock.advanceTimeByFrame()
            runCatching {
                composeRule.onNodeWithTag("continue_voiceover_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }

        // Navigate to Voiceover screen and verify Nara Mini V1 voices & speed slider
        composeRule.onNodeWithTag("continue_voiceover_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("voice_chip_shoon").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("voice_chip_shoon").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_chip_thazin").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_chip_ko-banyar").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_chip_htet-myat").assertIsDisplayed()
        composeRule.onNodeWithTag("speaking_speed_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("continue_roadmap_button").assertIsNotEnabled()
    }
}
