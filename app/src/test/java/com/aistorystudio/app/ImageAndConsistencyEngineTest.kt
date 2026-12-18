package com.aistorystudio.app

import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.usecase.CharacterReferenceResolver
import com.aistorystudio.app.domain.usecase.SceneCharacterPromptBuilder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAndConsistencyEngineTest {

    private val resolver = CharacterReferenceResolver()
    private val promptBuilder = SceneCharacterPromptBuilder(resolver)

    private val lead = CharacterProfile(
        id = 1L,
        projectId = 10L,
        characterKey = "char_thura",
        name = "သူရ",
        ageDescription = "25 years old Burmese man",
        faceShape = "Oval",
        hairstyle = "Short neat black hair",
        clothing = "Crimson jacket",
        clothingColors = "crimson and black",
        distinctiveFeatures = "Silver compass pendant"
    )

    private val scene = StoryScene(
        id = 100L,
        projectId = 10L,
        sceneNumber = 2,
        title = "တောအုပ်အတွင်း ခရီး",
        description = "Walking through foggy mountain forest",
        narration = "သူရသည် မြူခိုးဝေနေသော တောအုပ်ထဲသို့ လျှောက်ဝင်သွားသည်။",
        characterIds = listOf("char_thura"),
        location = "Shan highlands",
        timeOfDay = "Dawn",
        lighting = "Soft golden rays",
        cameraAngle = "Medium shot",
        imagePrompt = "Burmese explorer walking along misty forest trail"
    )

    @Test
    fun resolveAndBuild_preservesCharacterIdentityAcrossScenes() {
        val built = promptBuilder.resolveAndBuild(
            scene = scene,
            allCharacters = listOf(lead),
            characterImages = emptyList(),
            artStyle = VisualStyleOption.CINEMATIC_REALISM,
            providerOption = ImageProviderOption.HUGGING_FACE_INFERENCE
        )
        assertTrue(built.positivePrompt.contains("9:16"))
        assertTrue(built.positivePrompt.contains("char_thura"))
        assertTrue(built.positivePrompt.contains("Crimson jacket"))
        assertTrue(built.positivePrompt.contains("Silver compass pendant"))
        assertTrue(built.negativePrompt.isNotBlank())
    }

    @Test
    fun nonConditioningProvider_emitsHonestBurmeseConsistencyWarning() {
        val pollinationsPrompt = promptBuilder.resolveAndBuild(
            scene = scene,
            allCharacters = listOf(lead),
            characterImages = emptyList(),
            artStyle = VisualStyleOption.ANIME,
            providerOption = ImageProviderOption.POLLINATIONS_FREE
        )
        assertNotNull(pollinationsPrompt.consistencyWarningMy)
        assertNull(pollinationsPrompt.primaryReferenceImagePath)
    }

    @Test
    fun characterReferencePrompt_excludesWatermarksAndIncludesMasterIdentity() {
        val refPrompt = promptBuilder.buildCharacterReferencePrompt(
            character = lead,
            artStyle = VisualStyleOption.CINEMATIC_REALISM,
            preferMultiViewSheet = true
        )
        assertTrue(refPrompt.positivePrompt.contains("Silver compass pendant"))
        assertTrue(refPrompt.positivePrompt.contains("no watermark"))
        assertFalse(refPrompt.positivePrompt.isBlank())
    }
}
