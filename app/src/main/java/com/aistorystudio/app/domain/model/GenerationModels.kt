package com.aistorystudio.app.domain.model

import com.aistorystudio.app.core.common.StudioError

data class StoryGenerationRequest(
    val projectId: Long,
    val projectTitle: String,
    val storyIdea: String,
    val language: StoryLanguage = StoryLanguage.MYANMAR,
    val storyStyle: StoryStyle = StoryStyle.FANTASY,
    val customStyleLabel: String = "",
    val storyTone: StoryTone = StoryTone.CINEMATIC,
    val targetDurationSeconds: Int = 60,
    val targetAudience: String = "General Audience",
    val additionalInstructions: String = "",
    val aspectRatio: String = "9:16"
)

enum class StoryGenerationStage(val titleMy: String, val detailMy: String) {
    VALIDATING_PROVIDER(
        titleMy = "AI Provider စစ်ဆေးနေသည်",
        detailMy = "API Key, Free Tier မူဝါဒနှင့် Model ရရှိနိုင်မှုကို စစ်ဆေးနေပါသည်..."
    ),
    BUILDING_PROMPT(
        titleMy = "ဇာတ်ညွှန်း Prompt တည်ဆောက်နေသည်",
        detailMy = "ဇာတ်ကောင် Character Bible နှင့် 9:16 Scene Breakdown လမ်းညွှန်ကို ပြင်ဆင်နေပါသည်..."
    ),
    CALLING_PROVIDER(
        titleMy = "AI ဖြင့် ပုံပြင်ဖန်တီးနေသည်",
        detailMy = "ဇာတ်လမ်း၊ ဇာတ်ကောင်များနှင့် ရုပ်ပုံ Prompt များကို ရေးသားနေပါသည်..."
    ),
    PARSING_RESPONSE(
        titleMy = "ဇာတ်ဝင်ခန်းများ စီစဉ်နေသည်",
        detailMy = "JSON ဒေတာမှ Character Profile နှင့် Scene 6-10 ခန်းကို ခွဲထုတ်နေပါသည်..."
    ),
    VALIDATING_QUALITY(
        titleMy = "ဇာတ်ညွှန်းအရည်အသွေး စစ်ဆေးနေသည်",
        detailMy = "ဇာတ်ကောင်တူညီမှု၊ အခန်းစဉ်လိုက်ရှိမှုနှင့် ကြာချိန်ကိုက်ညီမှုကို စစ်ဆေးနေပါသည်..."
    ),
    SAVING_TO_DATABASE(
        titleMy = "Room Database သို့ သိမ်းဆည်းနေသည်",
        detailMy = "ပရောဂျက်၊ Character Bible နှင့် Scene များကို Transaction ဖြင့် သိမ်းဆည်းနေပါသည်..."
    )
}

data class GeneratedStoryBundle(
    val title: String,
    val storySummary: String,
    val fullStory: String,
    val characters: List<CharacterProfile>,
    val scenes: List<StoryScene>,
    val providerUsed: AiProviderId,
    val modelUsed: String,
    val isMockOutput: Boolean
)

data class StoryValidationResult(
    val isValid: Boolean,
    val errorsMy: List<String> = emptyList(),
    val warningsMy: List<String> = emptyList()
)

sealed interface StoryGenerationOutcome {
    data class Success(
        val bundle: GeneratedStoryBundle,
        val validationWarningsMy: List<String> = emptyList()
    ) : StoryGenerationOutcome

    data class Failure(
        val error: StudioError
    ) : StoryGenerationOutcome
}
