package com.example.ai

import com.example.domain.StoryGenerationRequest

object StoryPromptBuilder {
    fun buildStoryAndScenePrompt(request: StoryGenerationRequest): String {
        val recommendedSceneCount = when {
            request.targetDurationSeconds <= 35 -> 6
            request.targetDurationSeconds <= 65 -> 8
            request.targetDurationSeconds <= 95 -> 9
            else -> 10
        }

        return """
You are a master Burmese (Myanmar) folk & modern storyteller and cinematic storyboard architect.
Create a complete, engaging story and scene-by-scene video script based strictly on the user's original idea.

USER STORY IDEA:
"${request.promptInput.trim()}"

STORYTELLING & DURATION RULES:
1. Language Instruction: ${request.language.promptInstruction}
2. Voice & Tone: Write like a warm, captivating traditional Burmese storyteller speaking directly to listeners.
3. Structure: Clear Beginning (အစ), Engaging Middle (အလယ်), and Meaningful Ending (အဆုံး).
4. Faithfulness: Preserve the user's core idea completely. Do NOT add unrelated characters, modern gadgets, or off-topic twists.
5. Target Video Duration: ${request.targetDurationSeconds} seconds total. Ensure narration length fits smoothly inside ~${request.targetDurationSeconds} seconds of spoken voiceover.

SCENE BREAKDOWN RULES:
1. Break the story into $recommendedSceneCount sequential scenes (strictly between 6 and 10 scenes).
2. Create ONE detailed "masterCharacterDescription" in English describing the main character's face, hairstyle, age, skin tone, clothing colors/fabrics, and body proportions.
3. Every scene's "imageGenerationPrompt" MUST incorporate the exact "masterCharacterDescription" details so the main character looks 100% consistent across all scenes.
4. For each scene include:
   - sceneNumber (1..$recommendedSceneCount)
   - sceneTitle
   - sceneDescription (visual action happening in the scene)
   - narrationText (spoken voiceover line for this scene)
   - imageGenerationPrompt (detailed visual prompt for image generation with consistent character appearance, setting, lighting, composition, no text overlays)
   - estimatedDurationSeconds (integer seconds; sum of all scenes should be close to ${request.targetDurationSeconds})
   - characterDescription (character appearance & pose in this scene matching masterCharacterDescription)
   - environmentDescription (setting, background props, time of day, weather)
   - cameraDirection (e.g., Wide establishing shot, Medium eye-level shot, Close-up on expression, Gentle pan)
   - moodAndEmotion (emotional tone & lighting atmosphere)

Return valid JSON only matching the requested schema.
        """.trimIndent()
    }
}
