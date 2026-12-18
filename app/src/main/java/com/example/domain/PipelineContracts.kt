package com.example.domain

/**
 * Future pipeline contracts reserved for Part 2 (Scene Image Generation)
 * and Part 3 (Burmese Voiceover TTS & Video Rendering).
 * Part 1 persists all required scene prompts, character consistency metadata,
 * narration text, and timing estimates so Part 2 & Part 3 plug in directly.
 */
interface SceneImageGenerationContract {
    suspend fun generateImageForScene(
        project: StoryProject,
        scene: StoryScene
    ): Result<String>
}

interface VoiceoverSynthesisContract {
    suspend fun synthesizeNarration(
        scene: StoryScene,
        language: StoryLanguage
    ): Result<String>
}

interface VideoRenderContract {
    suspend fun renderStoryVideo(
        project: StoryProject,
        sceneImagePaths: Map<Int, String>,
        sceneAudioPaths: Map<Int, String>
    ): Result<String>
}
