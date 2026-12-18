package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryScene

object StoryPromptEngine {

    fun recommendedSceneRange(targetDurationSeconds: Int): IntRange = when {
        targetDurationSeconds <= 35 -> 6..7
        targetDurationSeconds <= 75 -> 6..8
        targetDurationSeconds <= 105 -> 7..9
        else -> 8..10
    }

    fun buildSystemPrompt(language: StoryLanguage): String {
        val languageDirectives = when (language) {
            StoryLanguage.MYANMAR -> """
                - Write title, storySummary, fullStory, scene title, sceneSummary, description, narration, and dialogueText in natural, warm everyday Burmese using strict Myanmar Unicode (never Zawgyi, never awkward literal translation).
                - Write ALL character visual attributes and ALL scene visual fields (imagePrompt, negativeImagePrompt, visualDescription, environment, location, lighting, cameraAngle, cameraMovement, mood) in clear, detailed English.
            """.trimIndent()
            StoryLanguage.BILINGUAL -> """
                - Write narration and fullStory in natural Myanmar Unicode with helpful concise English phrases where natural, and write all visual attributes & image prompts in detailed English.
            """.trimIndent()
            StoryLanguage.ENGLISH -> """
                - Write all story, narration, character bible, and visual prompt fields in vivid, emotional cinematic English.
            """.trimIndent()
        }

        return """
            You are an award-winning Film Director, Screenplay Writer, Character Designer, and Visual Prompt Architect for AI Story Studio.
            Return ONLY valid JSON matching the exact schema below — no markdown fences, no commentary outside JSON.

            LANGUAGE & QUALITY RULES:
            $languageDirectives
            - Craft a cohesive story with a strong opening, clear progression, compelling middle, and meaningful ending directly honoring the user's storyIdea.
            - Never invent unrelated events or contradict the user's premise.
            - Build a Master Character Bible with unique characterKey IDs (e.g. "char_1", "char_2"). Every scene appearing with a character MUST reference the exact same characterKey and keep identical face, hairstyle, clothing, skin tone, body shape, age, and distinctive features unless a specific story event explicitly transforms them.
            - All imagePrompt fields MUST specify vertical 9:16 composition, cinematic storybook realism, detailed lighting/camera/depth, and NO text, subtitles, watermarks, or logos.
            - Plan scene estimatedDurationSeconds realistically according to narration length and dramatic weight (do NOT give every scene identical duration), so the sum closely matches targetDurationSeconds.

            REQUIRED JSON SCHEMA:
            {
              "title": "string",
              "storySummary": "string",
              "fullStory": "string",
              "characters": [
                {
                  "characterKey": "char_1",
                  "name": "string",
                  "role": "Main Character / Supporting / Antagonist",
                  "ageDescription": "string",
                  "genderDescription": "string",
                  "skinTone": "string",
                  "faceShape": "string",
                  "eyeDescription": "string",
                  "hairstyle": "string (include style & color)",
                  "bodyShape": "string",
                  "heightDescription": "string",
                  "clothing": "string",
                  "clothingColors": "string",
                  "distinctiveFeatures": "string",
                  "appearance": "concise combined English visual summary",
                  "personality": "string",
                  "emotionalCharacteristics": "string",
                  "relationshipsSummary": "string"
                }
              ],
              "scenes": [
                {
                  "sceneNumber": 1,
                  "title": "string",
                  "sceneSummary": "string",
                  "description": "string",
                  "narration": "string",
                  "dialogueText": "string",
                  "characterIds": ["char_1"],
                  "characterActions": "string (English)",
                  "environment": "string (English)",
                  "location": "string (English)",
                  "timeOfDay": "string (English)",
                  "mood": "string",
                  "lighting": "string (English)",
                  "cameraAngle": "string (English)",
                  "cameraMovement": "string (English)",
                  "cameraDirection": "string (English)",
                  "visualDescription": "string (English)",
                  "imagePrompt": "Vertical 9:16 portrait, cinematic storybook realism, ...",
                  "negativeImagePrompt": "text, subtitles, captions, watermark, logo, blurry, extra limbs, inconsistent face",
                  "estimatedDurationSeconds": 10,
                  "transitionSuggestion": "Smooth Crossfade",
                  "isVisualOnly": false
                }
              ]
            }
        """.trimIndent()
    }

    fun buildUserPrompt(request: StoryGenerationRequest): String {
        val sceneRange = recommendedSceneRange(request.targetDurationSeconds)
        val styleText = if (request.customStyleLabel.isNotBlank()) {
            "${request.storyStyle.name} (${request.customStyleLabel})"
        } else {
            request.storyStyle.displayLabelMy
        }
        return """
            Create a complete cinematic short-film story package from this premise:
            - Project Title Hint: ${request.projectTitle}
            - Story Idea: ${request.storyIdea}
            - Language: ${request.language.displayLabelMy}
            - Genre / Style: $styleText
            - Tone: ${request.storyTone.displayLabelMy}
            - Target Video Duration: ${request.targetDurationSeconds} seconds (keep sum of scene estimatedDurationSeconds within +/- 15% of ${request.targetDurationSeconds}s)
            - Target Scene Count: ${sceneRange.first} to ${sceneRange.last} cinematic scenes
            - Aspect Ratio: ${request.aspectRatio} vertical
            - Target Audience: ${request.targetAudience}
            - Additional Instructions: ${request.additionalInstructions.ifBlank { "None" }}

            Remember: output strictly valid JSON only.
        """.trimIndent()
    }

    fun buildSingleSceneRegeneratePrompt(
        projectTitle: String,
        storyIdea: String,
        fullStory: String,
        characters: List<CharacterProfile>,
        scene: StoryScene
    ): String {
        val charBible = characters.joinToString("\n") {
            "- ${it.characterKey}: ${it.name} (${it.role}) -> ${it.toVisualBibleSnippet()}"
        }
        return """
            Regenerate ONLY Scene #${scene.sceneNumber} for the story "$projectTitle" while preserving chronology, character consistency, and the Master Character Bible below.
            Story Idea: $storyIdea
            Full Story Context: $fullStory
            Master Character Bible:
            $charBible

            Existing Scene Context:
            - Title: ${scene.title}
            - Target Duration: ${scene.estimatedDurationSeconds} seconds
            - Current Summary: ${scene.sceneSummary}

            Return ONLY a single JSON object matching the exact scene schema ("sceneNumber": ${scene.sceneNumber}, "title", "sceneSummary", "description", "narration", "dialogueText", "characterIds", "characterActions", "environment", "location", "timeOfDay", "mood", "lighting", "cameraAngle", "cameraMovement", "cameraDirection", "visualDescription", "imagePrompt", "negativeImagePrompt", "estimatedDurationSeconds", "transitionSuggestion", "isVisualOnly").
        """.trimIndent()
    }

    fun buildCharactersRegeneratePrompt(
        projectTitle: String,
        fullStory: String
    ): String {
        return """
            Analyze the story below and extract a complete, visually consistent Master Character Bible for every important character.
            Title: $projectTitle
            Story: $fullStory

            Return ONLY a JSON object: {"characters": [ ... ]} using the exact character object schema with characterKey ("char_1", "char_2", ...), name, role, ageDescription, genderDescription, skinTone, faceShape, eyeDescription, hairstyle, bodyShape, heightDescription, clothing, clothingColors, distinctiveFeatures, appearance, personality, emotionalCharacteristics, relationshipsSummary.
        """.trimIndent()
    }
}
