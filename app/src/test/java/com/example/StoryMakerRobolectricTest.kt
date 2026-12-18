package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.LocalMockStoryProvider
import com.example.data.StoryProjectRepository
import com.example.database.StoryMakerDatabase
import com.example.domain.AiProviderType
import com.example.domain.StoryGenerationRequest
import com.example.domain.StoryLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryMakerRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `home screen displays burmese title, inputs, duration chips, and example fill works`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithText("AI ပုံပြင်ဖန်တီးစက်").assertIsDisplayed()
        composeRule.onNodeWithTag("story_prompt_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("start_creating_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duration_chip_60").performScrollTo().assertIsDisplayed()

        // Tap example idea button and verify prompt populates
        composeRule.onNodeWithTag("example_idea_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("story_prompt_input").performScrollTo()
        composeRule.onNodeWithText(
            "ကြွက်သေတစ်ကောင်ကို အရင်းပြုပြီး ချမ်းသာသွားတဲ့ ဆင်းရဲသားကောင်လေး"
        ).assertIsDisplayed()
    }

    @Test
    fun `demo mode end to end flow opens preview screen with scenes and allows editing`() {
        composeRule.waitForIdle()

        // Switch provider to Demo Mode in Settings
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_local_demo").performClick()
        composeRule.waitForIdle()

        // Return to Home, wait until Demo Mode is active, fill example idea, and start creating
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasText("Demo Mode (စမ်းသပ်မုဒ်)"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("example_idea_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_creating_button").performScrollTo().performClick()

        // Advance Robolectric main looper past the 650ms mock generation delay & Room callback
        composeRule.waitUntil(timeoutMillis = 10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onAllNodesWithTag("preview_project_title")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("preview_scene_count").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_estimated_duration").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_story_button").assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_story_button").assertIsDisplayed()
        composeRule.onNodeWithTag("continue_image_gen_button").assertIsDisplayed()
    }

    @Test
    fun `demo story provider generates 6 to 10 scenes and persists across room restart`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_story_persistence_${System.nanoTime()}.db"

        // 1. Open DB instance 1, generate Demo story, save & edit scene
        val db1 = Room.databaseBuilder(context, StoryMakerDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo1 = StoryProjectRepository(db1.storyProjectDao())

        val mockProvider = LocalMockStoryProvider()
        val request = StoryGenerationRequest(
            promptInput = "ကြွက်သေတစ်ကောင်ကို အရင်းပြုပြီး ချမ်းသာသွားတဲ့ ဆင်းရဲသားကောင်လေး",
            targetDurationSeconds = 60,
            language = StoryLanguage.MYANMAR
        )
        val genResult = mockProvider.generateStory(request)
        assertTrue(genResult is com.example.ai.StoryGenerationResult.Success)
        val success = genResult as com.example.ai.StoryGenerationResult.Success
        assertTrue(success.isDemoResult)
        assertTrue(success.payload.scenes.size in 6..10)

        val savedId = repo1.createOrReplaceProjectFromGeneration(
            request = request,
            payload = success.payload,
            providerUsed = AiProviderType.LOCAL_DEMO,
            isDemoResult = true
        )
        assertTrue(savedId > 0L)

        val loaded1 = repo1.getProjectById(savedId)!!
        val editedScene = loaded1.scenes.first().copy(sceneTitle = "ပြင်ဆင်ထားသော အခန်း ၁")
        repo1.updateScene(loaded1, editedScene)
        db1.close()

        // 2. Re-open DB instance 2 (simulating app restart) and verify history + scene edit survived
        val db2 = Room.databaseBuilder(context, StoryMakerDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo2 = StoryProjectRepository(db2.storyProjectDao())
        val allAfterRestart = repo2.observeAllProjects().first()
        assertEquals(1, allAfterRestart.size)
        val restored = allAfterRestart.first()
        assertEquals(savedId, restored.id)
        assertEquals("ပြင်ဆင်ထားသော အခန်း ၁", restored.scenes.first().sceneTitle)
        assertTrue(restored.scenes.size in 6..10)
        db2.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `bottom navigation switches between home, history, and settings`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_gemini_free").assertIsDisplayed()
        composeRule.onNodeWithTag("provider_option_groq_api").assertIsDisplayed()
        composeRule.onNodeWithTag("provider_option_local_demo").assertIsDisplayed()
    }
}
