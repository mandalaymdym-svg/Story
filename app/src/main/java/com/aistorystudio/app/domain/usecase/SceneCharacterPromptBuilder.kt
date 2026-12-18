package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.VisualStyleOption

data class ConstructedScenePrompt(
    val positivePrompt: String,
    val negativePrompt: String,
    val primaryReferenceImagePath: String?,
    val resolvedCharacters: List<ResolvedSceneCharacter>,
    val consistencyWarningMy: String?
)

class SceneCharacterPromptBuilder(
    private val resolver: CharacterReferenceResolver = CharacterReferenceResolver()
) {
    fun buildScenePrompt(
        scene: StoryScene,
        resolvedCharacters: List<ResolvedSceneCharacter>,
        artStyle: VisualStyleOption,
        providerOption: ImageProviderOption,
        customPositiveOverride: String? = null,
        customNegativeOverride: String? = null
    ): ConstructedScenePrompt {
        val characterBlock = if (resolvedCharacters.isNotEmpty()) {
            resolvedCharacters.joinToString("; ") { item ->
                "[Character ${item.profile.characterKey}: ${item.identity.toPromptDescriptor()}]"
            }
        } else {
            "Consistent recurring story protagonist"
        }

        val actionBlock = scene.characterActions.ifBlank { scene.visualDescription.ifBlank { scene.description } }
        val environmentBlock = listOfNotNull(
            scene.location.takeIf { it.isNotBlank() },
            scene.environment.takeIf { it.isNotBlank() },
            scene.timeOfDay.takeIf { it.isNotBlank() }?.let { "time: $it" }
        ).joinToString(", ")

        val cameraBlock = listOfNotNull(
            scene.cameraAngle.takeIf { it.isNotBlank() },
            scene.cameraMovement.takeIf { it.isNotBlank() },
            scene.cameraDirection.takeIf { it.isNotBlank() }
        ).distinct().joinToString(", ")

        val lightingMoodBlock = listOfNotNull(
            scene.lighting.takeIf { it.isNotBlank() }?.let { "lighting: $it" },
            scene.mood.takeIf { it.isNotBlank() }?.let { "mood: $it" }
        ).joinToString(", ")

        val baseSceneCore = customPositiveOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: scene.imagePrompt.ifBlank { scene.visualDescription.ifBlank { scene.description } }

        val assembledPositive = buildString {
            append("Vertical 9:16 portrait composition, ")
            append(artStyle.promptDirective).append(". ")
            append("Consistent Character Identity: ").append(characterBlock).append(". ")
            if (actionBlock.isNotBlank()) append("Action: ").append(actionBlock).append(". ")
            if (environmentBlock.isNotBlank()) append("Setting: ").append(environmentBlock).append(". ")
            if (lightingMoodBlock.isNotBlank()) append("Atmosphere: ").append(lightingMoodBlock).append(". ")
            if (cameraBlock.isNotBlank()) append("Camera: ").append(cameraBlock).append(". ")
            append("Scene Focus: ").append(baseSceneCore).append(". ")
            append("High visual detail, natural character anatomy, clean frame with no text, no subtitles, no watermark.")
        }

        val negativePrompt = customNegativeOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: scene.negativeImagePrompt.ifBlank { StoryScene.DEFAULT_NEGATIVE_IMAGE_PROMPT }

        val refPath = resolvedCharacters.firstNotNullOfOrNull { it.validReferencePath }
        val warningMy = if (!providerOption.supportsReferenceConditioning) {
            "သတိပြုရန် — ${providerOption.displayNameMy} သည် Reference Image ကို API ထဲသို့ တိုက်ရိုက်ထည့်သွင်း၍မရပါ။ Text Prompt ဖြင့် Character Identity ကို တတ်နိုင်သမျှ ထိန်းသိမ်းထားသော်လည်း မျက်နှာတစ်ထပ်တည်း တူညီမှုကို ၁၀၀% အာမမခံနိုင်ပါ။"
        } else {
            null
        }

        return ConstructedScenePrompt(
            positivePrompt = assembledPositive,
            negativePrompt = negativePrompt,
            primaryReferenceImagePath = if (providerOption.supportsReferenceConditioning) refPath else null,
            resolvedCharacters = resolvedCharacters,
            consistencyWarningMy = warningMy
        )
    }

    fun buildCharacterReferencePrompt(
        character: CharacterProfile,
        artStyle: VisualStyleOption,
        preferMultiViewSheet: Boolean = true
    ): ConstructedScenePrompt {
        val identity = CharacterVisualIdentity.fromProfile(character)
        val composition = if (preferMultiViewSheet) {
            "Character reference concept portrait and turnaround study (clear face close-up and three-quarter full-body standing pose, neutral calm studio background, even studio lighting)"
        } else {
            "Clear vertical 9:16 portrait concept art, neutral standing pose, calm neutral studio background, crisp facial detail"
        }
        val positive = buildString {
            append(artStyle.promptDirective).append(". ")
            append(composition).append(". ")
            append("Character Master Profile: ").append(identity.toPromptDescriptor()).append(". ")
            append("Exact clothing details preserved, natural anatomy, no text, no labels, no watermark.")
        }
        return ConstructedScenePrompt(
            positivePrompt = positive,
            negativePrompt = StoryScene.DEFAULT_NEGATIVE_IMAGE_PROMPT,
            primaryReferenceImagePath = null,
            resolvedCharacters = emptyList(),
            consistencyWarningMy = null
        )
    }

    fun resolveAndBuild(
        scene: StoryScene,
        allCharacters: List<CharacterProfile>,
        characterImages: List<com.aistorystudio.app.domain.model.CharacterImageCandidate>,
        artStyle: VisualStyleOption,
        providerOption: ImageProviderOption,
        appearanceOverridesByKey: Map<String, String> = emptyMap(),
        customPositiveOverride: String? = null,
        customNegativeOverride: String? = null
    ): ConstructedScenePrompt {
        val resolved = resolver.resolveCharactersForScene(
            scene = scene,
            allCharacters = allCharacters,
            characterImages = characterImages,
            appearanceOverridesByKey = appearanceOverridesByKey
        )
        return buildScenePrompt(
            scene = scene,
            resolvedCharacters = resolved,
            artStyle = artStyle,
            providerOption = providerOption,
            customPositiveOverride = customPositiveOverride,
            customNegativeOverride = customNegativeOverride
        )
    }
}
