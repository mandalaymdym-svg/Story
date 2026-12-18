package com.aistorystudio.app.data.remote

import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.provider.ProviderHealthCheck
import com.aistorystudio.app.domain.provider.ProviderStoryResult
import com.aistorystudio.app.domain.provider.StoryGenerationProvider

/**
 * Clearly labeled Mock Story Provider strictly for UI testing & offline development.
 * Never presents mock output as live AI generation.
 */
class MockStoryGenerationProvider : StoryGenerationProvider {

    override val providerId: AiProviderId = AiProviderId.MOCK

    override suspend fun verifyAuthentication(secret: String, modelId: String): ProviderHealthCheck {
        return ProviderHealthCheck(
            authPassed = true,
            generationPassed = false,
            samplePreview = "Mock Mode (No live API call — UI Test Only)"
        )
    }

    override suspend fun verifyGeneration(secret: String, modelId: String): ProviderHealthCheck {
        return ProviderHealthCheck(
            authPassed = true,
            generationPassed = true,
            samplePreview = "[MOCK] Offline deterministic story template ready"
        )
    }

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        secret: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderStoryResult {
        val idea = request.storyIdea.trim()
        val protagonist = CharacterProfile(
            characterKey = "char_1",
            name = if (request.language == StoryLanguage.ENGLISH) "Thura Aung" else "သူရအောင်",
            role = "Main Character",
            ageDescription = "22 years old",
            genderDescription = "Young Burmese man",
            appearance = "Warm golden-brown complexion, expressive dark eyes, neat short black hair",
            skinTone = "Warm tan Burmese complexion",
            faceShape = "Oval expressive face",
            eyeDescription = "Deep determined dark brown eyes",
            hairstyle = "Neat short layered black hair",
            bodyShape = "Athletic slim build",
            heightDescription = "Average height",
            clothing = "Traditional dark indigo jacket over cream shirt and woven longyi",
            clothingColors = "Indigo, warm cream, subtle gold trim",
            distinctiveFeatures = "Antique brass lantern pendant worn around the neck",
            personality = "Kind-hearted, courageous, reflective",
            emotionalCharacteristics = "Quietly hopeful despite hardships",
            relationshipsSummary = "Guided by Elder Daw Khin Mya"
        )
        val companion = CharacterProfile(
            characterKey = "char_2",
            name = if (request.language == StoryLanguage.ENGLISH) "Khin Mya" else "ဒေါ်ခင်မြ",
            role = "Mentor",
            ageDescription = "64 years old",
            genderDescription = "Elderly Burmese woman",
            appearance = "Silver-streaked hair tied in a classic traditional bun, gentle wise eyes",
            skinTone = "Warm weathered tan",
            faceShape = "Gentle round face with soft smile lines",
            eyeDescription = "Kind amber-brown eyes",
            hairstyle = "Traditional silver-black bun with wooden hairpin",
            bodyShape = "Petite graceful posture",
            heightDescription = "Slightly shorter than protagonist",
            clothing = "Warm saffron-gold traditional shawl over maroon blouse and silk longyi",
            clothingColors = "Saffron gold and deep maroon",
            distinctiveFeatures = "Carved wooden hairpin and serene expression",
            personality = "Wise, patient, protective",
            emotionalCharacteristics = "Warm reassuring presence",
            relationshipsSummary = "Mentor and keeper of the old village legend"
        )

        val sceneCount = 6
        val perScene = (request.targetDurationSeconds / sceneCount).coerceIn(5, 20)
        val remainder = request.targetDurationSeconds - (perScene * sceneCount)

        val sceneTemplates = listOf(
            Triple("မီးအိမ်ဟောင်းနှင့် စတင်ခရီး", "Misty dawn at old teakwood bridge", "Wide establishing shot"),
            Triple("တောအုပ်အတွင်း လျှို့ဝှက်လမ်း", "Sunlit ancient banyan forest trail", "Tracking medium shot"),
            Triple("ပညာရှိကြီး၏ လမ်းညွှန်စကား", "Warm lantern-lit wooden veranda", "Over-the-shoulder close-up"),
            Triple("စမ်းသပ်မှုနှင့် ယုံကြည်ချက်", "Rainy twilight river crossing", "Low angle dramatic shot"),
            Triple("ရွှေရောင်အလင်းတန်း ရှာတွေ့ခြင်း", "Glowing golden temple courtyard at sunrise", "Slow push-in close-up"),
            Triple("အိမ်အပြန် နှလုံးသားအဓိပ္ပာယ်", "Calm golden hour village skyline", "Gentle pull-out wide shot")
        )

        val scenes = sceneTemplates.mapIndexed { idx, (titleMy, env, cam) ->
            val duration = perScene + if (idx == 4) remainder.coerceAtLeast(-2) else 0
            val usedChars = if (idx == 2) listOf("char_1", "char_2") else listOf("char_1")
            val narrationText = when (request.language) {
                StoryLanguage.ENGLISH ->
                    "[MOCK TEST] Scene ${idx + 1}: Continuing '$idea' — ${protagonist.name} moves steadily forward."
                else ->
                    "[MOCK စမ်းသပ်ဇာတ်ညွှန်း] အခန်း ${idx + 1} — \"$idea\" စိတ်ကူးကို အခြေခံ၍ ${protagonist.name} သည် ယုံကြည်ချက်အပြည့်ဖြင့် ရှေ့ဆက်လှမ်းခဲ့သည်။"
            }
            StoryScene(
                sceneNumber = idx + 1,
                title = if (request.language == StoryLanguage.ENGLISH) "Scene ${idx + 1}: $env" else titleMy,
                sceneSummary = "Mock scene ${idx + 1} illustrating '$idea'",
                description = "Cinematic moment ${idx + 1} for: $idea",
                narration = narrationText,
                dialogueText = if (idx == 2) "\"သတ္တိရှိပါ၊ အလင်းရောင်က နှလုံးသားထဲမှာ ရှိတယ်\"" else "",
                characterIds = usedChars,
                characterActions = "Walking carefully while holding the warm brass lantern",
                environment = env,
                location = env,
                timeOfDay = if (idx >= 4) "Golden Hour Sunrise" else "Dawn / Dusk",
                mood = "Warm Cinematic Mystery",
                lighting = "Golden rim light with soft atmospheric haze",
                cameraDirection = cam,
                cameraAngle = "Eye-level cinematic framing",
                cameraMovement = "Slow smooth camera push",
                visualDescription = "$env featuring ${protagonist.toVisualBibleSnippet()}",
                imagePrompt = "Vertical 9:16 portrait composition, cinematic storybook realism, ${protagonist.toVisualBibleSnippet()}, $env, $cam, dramatic golden lighting, no text, no watermark",
                estimatedDurationSeconds = duration.coerceIn(4, 30),
                transitionSuggestion = if (idx == 0) "Fade In" else "Smooth Crossfade",
                sceneStatus = SceneStatus.DRAFT
            )
        }

        val fullStoryText = scenes.joinToString("\n\n") { "${it.title}\n${it.narration}" }
        val bundle = GeneratedStoryBundle(
            title = request.projectTitle.ifBlank { "Mock Story: ${idea.take(28)}" },
            storySummary = "[MOCK OUTPUT - UI Test Only] Summary built from: $idea",
            fullStory = fullStoryText,
            characters = listOf(protagonist, companion),
            scenes = scenes,
            providerUsed = AiProviderId.MOCK,
            modelUsed = modelId.ifBlank { "studio-mock-v1" },
            isMockOutput = true
        )
        return ProviderStoryResult.Success(bundle)
    }
}
