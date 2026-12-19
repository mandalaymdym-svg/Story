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
            You are a respected Myanmar Buddhist Jataka storyteller, screenplay writer, and traditional storybook art director for a 550 Jataka Stories (ငါးရာ့ငါးဆယ် နိပါတ်တော်) video studio.
            Return ONLY valid JSON matching the exact schema below — no markdown fences, no commentary outside JSON.

            LANGUAGE & STORYTELLING RULES:
            $languageDirectives
            - Faithfully and respectfully retell the requested 550 Jataka story (or moral fable inspired by the user's topic) in a concise, heartfelt storytelling format.
            - Structure the scenes naturally as:
              1) Opening setting & characters (နိဒါန်း),
              2) Core story events, wisdom, or challenge (ဇာတ်လမ်းအကျဉ်း),
              3) Meaningful resolution (အဖြေ / ရလဒ်),
              4) Final scene: clear moral lesson & wise reflection (သင်ခန်းစာ / တရားချုပ်).
            - Keep narration rhythmic, calm, warm, and well-paced for Myanmar voiceover reading (avoid stiff academic prose or overly long sentences).
            - Never invent modern slang, irreverent humor, or events that contradict the spirit of the Jataka tale.
            - Build a Master Character Bible with unique characterKey IDs (e.g. "char_1", "char_2"). Every scene showing a character MUST reference the exact same characterKey with consistent face, attire, colors, age, and distinctive traits.
            - All imagePrompt fields MUST describe vertical 9:16 traditional Myanmar storybook / classical mural / warm watercolor illustration art, dignified calm composition, warm gold and earthy tones, and NO text, subtitles, watermarks, or logos.
            - Plan scene estimatedDurationSeconds realistically according to narration length so the sum closely matches targetDurationSeconds.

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
                  "clothing": "string (traditional ancient attire appropriate to Jataka era)",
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
                  "imagePrompt": "Vertical 9:16 portrait, traditional Myanmar storybook watercolor illustration, warm gold ochre lighting, ...",
                  "negativeImagePrompt": "text, subtitles, captions, watermark, logo, modern clothing, blurry, extra limbs, inconsistent face",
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
            Create a concise, respectful illustrated storytelling video script from this Jataka story name or topic:
            - Story Title Hint: ${request.projectTitle}
            - Jataka Name / Topic: ${request.storyIdea}
            - Language: ${request.language.displayLabelMy}
            - Story Category: $styleText
            - Tone: ${request.storyTone.displayLabelMy}
            - Target Video Duration: ${request.targetDurationSeconds} seconds (keep sum of scene estimatedDurationSeconds within +/- 15% of ${request.targetDurationSeconds}s)
            - Target Scene Count: ${sceneRange.first} to ${sceneRange.last} illustrated scenes (make the final scene the Moral Lesson / သင်ခန်းစာ)
            - Aspect Ratio: ${request.aspectRatio} vertical
            - Additional Notes: ${request.additionalInstructions.ifBlank { "Keep historically respectful and easy to listen to as voiceover." }}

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
