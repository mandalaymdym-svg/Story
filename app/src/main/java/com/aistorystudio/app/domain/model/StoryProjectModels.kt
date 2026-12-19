package com.aistorystudio.app.domain.model

enum class StoryLanguage(
    val displayLabelMy: String,
    val code: String
) {
    MYANMAR("မြန်မာဘာသာ (Burmese)", "my"),
    BILINGUAL("မြန်မာ + English", "my-en"),
    ENGLISH("English", "en");

    companion object {
        fun fromName(raw: String?): StoryLanguage =
            entries.firstOrNull { it.name == raw } ?: MYANMAR
    }
}

enum class StoryStyle(val displayLabelMy: String) {
    JATAKA_TALE("ငါးရာ့ငါးဆယ် ဇာတ်တော်"),
    MORAL_STORY("ကိုယ်ကျင့်တရားပုံပြင်"),
    HISTORICAL("သမိုင်းဝင် ဇာတ်ကြောင်း"),
    EDUCATIONAL("ပညာပေး ဇာတ်လမ်း"),
    FANTASY("စိတ်ကူးယဉ် (Fantasy)"),
    EMOTIONAL("စိတ်ခံစားမှု (Emotional)"),
    ADVENTURE("စွန့်စားခန်း (Adventure)"),
    MYSTERY("လျှို့ဝှက်ဆန်းကြယ် (Mystery)"),
    COMEDY("ဟာသ (Comedy)"),
    HORROR("ထိတ်လန့်ဖွယ် (Horror)"),
    CUSTOM("ကိုယ်တိုင်သတ်မှတ် (Custom)");

    companion object {
        val jatakaFocusedEntries: List<StoryStyle> = listOf(
            JATAKA_TALE,
            MORAL_STORY,
            HISTORICAL,
            EDUCATIONAL
        )

        fun fromName(raw: String?): StoryStyle =
            entries.firstOrNull { it.name == raw } ?: JATAKA_TALE
    }
}

enum class StoryTone(val displayLabelMy: String) {
    CINEMATIC("ရုပ်ရှင်ဆန်သော (Cinematic)"),
    EMOTIONAL("ခံစားချက်ပြင်းထန်သော (Emotional)"),
    SUSPENSEFUL("ရင်ခုန်စိတ်လှုပ်ရှားဖွယ် (Suspenseful)"),
    FUNNY("ပျော်ရွှင်ရယ်မောဖွယ် (Funny)"),
    INSPIRATIONAL("ခွန်အားပေးသော (Inspirational)"),
    REALISTIC("သဘာဝကျသော (Realistic)"),
    MAGICAL("မှော်ဆန်သော (Magical)");

    companion object {
        fun fromName(raw: String?): StoryTone =
            entries.firstOrNull { it.name == raw } ?: CINEMATIC
    }
}

enum class ProjectStatus(val displayLabelMy: String) {
    DRAFT("မူကြမ်း"),
    STORY_GENERATING("ပုံပြင်ဖန်တီးနေသည်"),
    STORY_READY("ပုံပြင်အသင့်ဖြစ်"),
    STORY_APPROVED("ပုံပြင်အတည်ပြုပြီး"),
    MEDIA_PENDING("မီဒီယာအပိုင်းဆက်လက်မည်"),
    EXPORT_READY("ထုတ်လုပ်ရန်အသင့်");

    companion object {
        fun fromName(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class SceneStatus(val displayLabelMy: String) {
    DRAFT("မူကြမ်း"),
    EDITED("ပြင်ဆင်ပြီး"),
    APPROVED("အတည်ပြုပြီး"),
    VISUAL_ONLY("ရုပ်ပုံသီးသန့် (Visual Only)");

    companion object {
        fun fromName(raw: String?): SceneStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class AssetType {
    IMAGE,
    VOICEOVER,
    AUDIO_MIX,
    VIDEO;

    companion object {
        fun fromName(raw: String?): AssetType =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

enum class MediaAssetStatus {
    PENDING,
    READY,
    FAILED;

    companion object {
        fun fromName(raw: String?): MediaAssetStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

data class CharacterProfile(
    val id: Long = 0L,
    val projectId: Long = 0L,
    val characterKey: String = "",
    val name: String,
    val role: String = "Main Character",
    val ageDescription: String = "",
    val genderDescription: String = "",
    val appearance: String = "",
    val skinTone: String = "",
    val faceShape: String = "",
    val eyeDescription: String = "",
    val hairstyle: String = "",
    val bodyShape: String = "",
    val heightDescription: String = "",
    val clothing: String = "",
    val clothingColors: String = "",
    val distinctiveFeatures: String = "",
    val personality: String = "",
    val emotionalCharacteristics: String = "",
    val relationshipsSummary: String = "",
    val referenceImagePath: String? = null
) {
    fun toVisualBibleSnippet(): String {
        val parts = buildList {
            if (name.isNotBlank()) add(name)
            if (ageDescription.isNotBlank()) add(ageDescription)
            if (genderDescription.isNotBlank()) add(genderDescription)
            if (skinTone.isNotBlank()) add("skin: $skinTone")
            if (faceShape.isNotBlank()) add("face: $faceShape")
            if (eyeDescription.isNotBlank()) add("eyes: $eyeDescription")
            if (hairstyle.isNotBlank()) add("hair: $hairstyle")
            if (bodyShape.isNotBlank()) add("build: $bodyShape")
            if (heightDescription.isNotBlank()) add("height: $heightDescription")
            if (clothing.isNotBlank()) add("outfit: $clothing")
            if (clothingColors.isNotBlank()) add("outfit colors: $clothingColors")
            if (distinctiveFeatures.isNotBlank()) add("features: $distinctiveFeatures")
        }
        return parts.joinToString(", ")
    }
}

data class StoryScene(
    val id: Long = 0L,
    val projectId: Long = 0L,
    val sceneNumber: Int,
    val title: String,
    val sceneSummary: String = "",
    val description: String,
    val narration: String,
    val dialogueText: String = "",
    val characterIds: List<String> = emptyList(),
    val characterActions: String = "",
    val environment: String = "",
    val location: String = "",
    val timeOfDay: String = "",
    val mood: String = "",
    val lighting: String = "",
    val cameraDirection: String = "",
    val cameraAngle: String = "",
    val cameraMovement: String = "",
    val visualDescription: String = "",
    val imagePrompt: String = "",
    val negativeImagePrompt: String = DEFAULT_NEGATIVE_IMAGE_PROMPT,
    val estimatedDurationSeconds: Int = 8,
    val actualAudioDurationMs: Long = 0L,
    val transitionSuggestion: String = "Smooth Crossfade",
    val sceneStatus: SceneStatus = SceneStatus.DRAFT,
    val characterProfileJson: String = "{}"
) {
    val isApproved: Boolean
        get() = sceneStatus == SceneStatus.APPROVED

    companion object {
        const val DEFAULT_NEGATIVE_IMAGE_PROMPT =
            "text, subtitles, captions, watermark, signature, logo, blurry, deformed anatomy, extra fingers, extra limbs, inconsistent face, changing outfit"
    }
}

data class MediaAsset(
    val id: Long = 0L,
    val projectId: Long = 0L,
    val sceneId: Long? = null,
    val assetType: AssetType,
    val localPath: String,
    val durationMs: Long = 0L,
    val status: MediaAssetStatus = MediaAssetStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

data class StoryProject(
    val id: Long = 0L,
    val title: String,
    val storyIdea: String,
    val language: StoryLanguage = StoryLanguage.MYANMAR,
    val targetDurationSeconds: Int = 60,
    val aspectRatio: String = "9:16",
    val storyStyle: StoryStyle = StoryStyle.FANTASY,
    val customStyleLabel: String = "",
    val storyTone: StoryTone = StoryTone.CINEMATIC,
    val targetAudience: String = "General Audience",
    val additionalInstructions: String = "",
    val fullStory: String = "",
    val storySummary: String = "",
    val isStoryApproved: Boolean = false,
    val isMockGenerated: Boolean = false,
    val lastGenerationProvider: String = "",
    val lastGenerationModel: String = "",
    val projectStatus: ProjectStatus = ProjectStatus.DRAFT,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val scenes: List<StoryScene> = emptyList(),
    val characters: List<CharacterProfile> = emptyList(),
    val mediaAssets: List<MediaAsset> = emptyList()
) {
    val totalEstimatedSceneDurationSeconds: Int
        get() = scenes.sumOf { it.estimatedDurationSeconds }

    val approvedScenesCount: Int
        get() = scenes.count { it.sceneStatus == SceneStatus.APPROVED }
}
