package com.example.ai

import com.example.domain.StoryProject
import com.example.domain.StoryScene

object ImagePromptEnhancer {
    private const val STORYBOOK_STYLE_SUFFIX =
        "Cinematic Storybook Illustration, vertical 9:16 composition, high quality, detailed environment, realistic warm lighting, beautiful framing, consistent character design, professional storytelling visuals, no text, no watermark, no speech bubbles"

    fun buildVerticalScenePrompt(
        project: StoryProject,
        scene: StoryScene
    ): String {
        val characterBlock = project.characterProfile.toConsistentPromptBlock()
            .ifBlank { project.masterCharacterDescription }
            .ifBlank { scene.characterDescription }

        val segments = buildList {
            if (characterBlock.isNotBlank()) {
                add("Main Character (keep appearance strictly identical across scenes): $characterBlock")
            }
            add("Scene Action: ${scene.imagePrompt.ifBlank { scene.sceneDescription }}")
            if (scene.environmentDescription.isNotBlank()) {
                add("Environment: ${scene.environmentDescription}")
            }
            if (scene.cameraDirection.isNotBlank()) {
                add("Camera: ${scene.cameraDirection}")
            }
            if (scene.moodAndEmotion.isNotBlank()) {
                add("Mood & Lighting: ${scene.moodAndEmotion}")
            }
            add("Style: $STORYBOOK_STYLE_SUFFIX")
        }
        return segments.joinToString(". ")
    }
}
