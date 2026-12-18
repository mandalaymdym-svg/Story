package com.aistorystudio.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistorystudio.app.core.database.StudioDatabase
import com.aistorystudio.app.core.database.entity.CharacterEntity
import com.aistorystudio.app.core.database.entity.ProjectEntity
import com.aistorystudio.app.core.database.entity.ProviderConfigEntity
import com.aistorystudio.app.core.database.entity.SceneEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomMigrationsAndPersistenceTest {

    private lateinit var db: StudioDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StudioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun database_persistsMyanmarProjectScenesAndCascadesOnDelete() = runTest {
        val now = System.currentTimeMillis()
        val projectId = db.projectDao().insert(
            ProjectEntity(
                title = "ရွှေတိဂုံ မနက်ခင်း",
                storyIdea = "A peaceful sunrise story",
                language = "MYANMAR",
                targetDuration = 60,
                aspectRatio = "9:16",
                storyStyle = "EMOTIONAL",
                projectStatus = "DRAFT",
                createdAt = now,
                updatedAt = now
            )
        )
        assertTrue(projectId > 0L)

        db.characterDao().insertAll(
            listOf(
                CharacterEntity(
                    projectId = projectId,
                    name = "မေသဉ္ဇာ",
                    ageDescription = "24",
                    appearance = "Warm smile",
                    hairstyle = "Long black hair",
                    clothing = "Traditional Burmese jacket",
                    skinTone = "Golden tan",
                    bodyShape = "Slim",
                    distinctiveFeatures = "White jasmine flower",
                    referenceImagePath = null,
                    characterKey = "char_may"
                )
            )
        )

        db.sceneDao().insertAll(
            listOf(
                SceneEntity(
                    projectId = projectId,
                    sceneNumber = 1,
                    title = "အစပိုင်း",
                    description = "Morning bells",
                    narration = "မနက်ခင်း ခေါင်းလောင်းသံလေးတွေ ပျံ့လွင့်နေပါတယ်။",
                    imagePrompt = "Golden pagoda sunrise courtyard",
                    duration = 12,
                    characterProfileJson = "{}",
                    environment = "Temple courtyard",
                    mood = "Peaceful",
                    cameraDirection = "Slow push in",
                    sceneStatus = "DRAFT"
                )
            )
        )

        val fetchedProject = db.projectDao().getById(projectId)
        assertNotNull(fetchedProject)
        assertEquals("ရွှေတိဂုံ မနက်ခင်း", fetchedProject?.title)

        val scenesBefore = db.sceneDao().observeByProject(projectId).first()
        assertEquals(1, scenesBefore.size)

        db.projectDao().deleteById(projectId)
        val scenesAfter = db.sceneDao().observeByProject(projectId).first()
        assertTrue("Expected cascade delete to remove scenes", scenesAfter.isEmpty())
        val charsAfter = db.characterDao().observeByProject(projectId).first()
        assertTrue("Expected cascade delete to remove characters", charsAfter.isEmpty())
    }

    @Test
    fun providerConfigsTable_hasNoPlaintextApiKeyColumns() = runTest {
        db.providerConfigDao().upsert(
            ProviderConfigEntity(
                providerName = "GROQ",
                selectedModel = "llama-3.3-70b-versatile",
                enabled = true,
                lastTestedAt = 0L,
                connectionStatus = "NOT_TESTED"
            )
        )
        val cursor = db.openHelper.readableDatabase.query("PRAGMA table_info(provider_configs)")
        val columns = mutableSetOf<String>()
        cursor.use {
            val nameIdx = it.getColumnIndex("name")
            while (it.moveToNext()) {
                columns += it.getString(nameIdx).lowercase()
            }
        }
        assertFalse("Room must never store raw apiKey column", columns.contains("apikey"))
        assertFalse("Room must never store raw api_key column", columns.contains("api_key"))
        assertFalse("Room must never store raw secret column", columns.contains("secret"))
        assertFalse("Room must never store raw token column", columns.contains("token"))
        assertTrue(columns.contains("providername"))
    }

    @Test
    fun database_versionFiveContainsAllExpectedStudioTables() {
        val cursor = db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type='table'"
        )
        val tables = mutableSetOf<String>()
        cursor.use {
            while (it.moveToNext()) {
                tables += it.getString(0)
            }
        }
        val expectedTables = listOf(
            "projects", "scenes", "characters", "media_assets", "provider_configs",
            "character_images", "scene_images", "image_generation_jobs",
            "scene_audio", "audio_tracks", "scene_sound_effects", "audio_generation_jobs",
            "video_timeline", "subtitle_segments", "render_jobs", "render_presets"
        )
        expectedTables.forEach { table ->
            assertTrue("Missing table $table in Room v5 database", tables.contains(table))
        }
    }
}
