package com.example.domain

enum class StoryLanguage(
    val displayLabel: String,
    val promptInstruction: String
) {
    MYANMAR(
        displayLabel = "မြန်မာဘာသာ",
        promptInstruction = "Write the title, fullStory, sceneTitle, sceneDescription, and narrationText naturally in Burmese (Myanmar language) like a warm traditional storyteller. Write imageGenerationPrompt, characterDescription, environmentDescription, cameraDirection, and moodAndEmotion in clear descriptive English for best image-generation model accuracy."
    ),
    BILINGUAL(
        displayLabel = "မြန်မာ + English",
        promptInstruction = "Write narrationText and fullStory in natural Burmese (Myanmar language) with clear English subtitles/terms where helpful, and write all visual scene fields (imageGenerationPrompt, characterDescription, environmentDescription, cameraDirection, and moodAndEmotion) in detailed English."
    ),
    ENGLISH(
        displayLabel = "English",
        promptInstruction = "Write all story and scene fields in vivid, warm storytelling English."
    );

    companion object {
        fun fromNameOrDefault(value: String?): StoryLanguage {
            return entries.firstOrNull { it.name == value } ?: MYANMAR
        }
    }
}

enum class ProjectStatus(val displayLabelMy: String) {
    DRAFT("မူကြမ်း"),
    STORY_READY("ပုံပြင်အသင့်ဖြစ်"),
    SCENES_EDITED("ပြင်ဆင်ပြီး"),
    READY_FOR_IMAGES("ပုံထုတ်လုပ်ရန်အသင့်"),
    IMAGES_APPROVED("ပုံများအတည်ပြုပြီး"),
    READY_FOR_VIDEO("ဗီဒီယိုထုတ်လုပ်ရန်အသင့်");

    companion object {
        fun fromNameOrDefault(value: String?): ProjectStatus {
            return entries.firstOrNull { it.name == value } ?: STORY_READY
        }
    }
}

enum class AiProviderType(
    val displayNameMy: String,
    val subtitleMy: String,
    val requiresUserApiKey: Boolean
) {
    GEMINI_FREE(
        displayNameMy = "Gemini API (Free Tier)",
        subtitleMy = "Google Gemini Free Tier • API Key သို့မဟုတ် Demo Mode",
        requiresUserApiKey = true
    ),
    GROQ_API(
        displayNameMy = "Groq Cloud API (Free Tier)",
        subtitleMy = "Llama 3.3 70B • ကိုယ်ပိုင် Free API Key လိုအပ်သည်",
        requiresUserApiKey = true
    ),
    LOCAL_DEMO(
        displayNameMy = "Demo Mode (စမ်းသပ်မုဒ်)",
        subtitleMy = "အင်တာနက်မလိုဘဲ စမ်းသပ်ပုံပြင် နမူနာထုတ်ပေးသည်",
        requiresUserApiKey = false
    );

    companion object {
        fun fromNameOrDefault(value: String?): AiProviderType {
            return entries.firstOrNull { it.name == value } ?: GEMINI_FREE
        }
    }
}

enum class ImageProviderType(
    val displayNameMy: String,
    val subtitleMy: String,
    val supportsReferenceImage: Boolean
) {
    POLLINATIONS_FREE(
        displayNameMy = "Pollinations AI (အခမဲ့ • Key မလို)",
        subtitleMy = "FLUX Vertical 9:16 • Key မလိုဘဲ အခမဲ့ပုံထုတ်ပေးသည်",
        supportsReferenceImage = false
    ),
    HUGGING_FACE_FREE(
        displayNameMy = "Hugging Face Inference (FLUX.1-schnell)",
        subtitleMy = "HF Free Inference • Backend/User Token လိုအပ်နိုင်သည်",
        supportsReferenceImage = false
    ),
    MANUAL_UPLOAD(
        displayNameMy = "ကိုယ်တိုင်ပုံတင်မည် (Manual Upload)",
        subtitleMy = "ဖုန်းထဲမှ ပုံများကို Photo Picker ဖြင့် တိုက်ရိုက်ရွေးချယ်မည်",
        supportsReferenceImage = true
    );

    companion object {
        fun fromNameOrDefault(value: String?): ImageProviderType {
            return entries.firstOrNull { it.name == value } ?: POLLINATIONS_FREE
        }
    }
}

enum class MediaGenerationStatus(val displayLabelMy: String) {
    PENDING("မထုတ်ရသေးပါ"),
    GENERATING("ထုတ်လုပ်နေသည်..."),
    GENERATED("ထုတ်လုပ်ပြီး"),
    UPLOADED("ကိုယ်တိုင်တင်ထားသည်"),
    APPROVED("အတည်ပြုပြီး"),
    FAILED("မအောင်မြင်ပါ");

    companion object {
        fun fromNameOrDefault(value: String?): MediaGenerationStatus {
            return entries.firstOrNull { it.name == value } ?: PENDING
        }
    }
}

enum class NaraVoiceOption(
    val voiceId: String,
    val displayNameMy: String,
    val toneDescriptionMy: String
) {
    SHOON("shoon", "ရွှန်း (Shoon)", "နွေးထွေးကြည်လင်သော အမျိုးသမီး ပုံပြင်ပြောသံ"),
    THAZIN("thazin", "သဇင် (Thazin)", "ညင်သာချိုသာသော ပုံပြင်ပြောသံ"),
    KO_BANYAR("ko-banyar", "ကိုဗညား (Ko Banyar)", "တည်ငြိမ်လေးနက်သော အမျိုးသား ပုံပြင်ပြောသံ"),
    HTET_MYAT("htet-myat", "ထက်မြတ် (Htet Myat)", "တက်ကြွရှင်းလင်းသော ပုံပြင်ပြောသံ");

    companion object {
        fun fromIdOrDefault(id: String?): NaraVoiceOption {
            return entries.firstOrNull { it.voiceId.equals(id, ignoreCase = true) } ?: SHOON
        }
    }
}

data class MasterCharacterProfile(
    val characterName: String = "",
    val age: String = "",
    val gender: String = "",
    val faceDescription: String = "",
    val hairStyle: String = "",
    val clothing: String = "",
    val bodyShape: String = "",
    val skinTone: String = "",
    val distinctiveFeatures: String = ""
) {
    fun toConsistentPromptBlock(): String {
        val parts = buildList {
            if (characterName.isNotBlank()) add("Name: $characterName")
            if (age.isNotBlank()) add("Age: $age")
            if (gender.isNotBlank()) add("Gender: $gender")
            if (skinTone.isNotBlank()) add("Skin tone: $skinTone")
            if (faceDescription.isNotBlank()) add("Face: $faceDescription")
            if (hairStyle.isNotBlank()) add("Hair: $hairStyle")
            if (clothing.isNotBlank()) add("Clothing: $clothing")
            if (bodyShape.isNotBlank()) add("Build: $bodyShape")
            if (distinctiveFeatures.isNotBlank()) add("Distinctive features: $distinctiveFeatures")
        }
        return parts.joinToString(", ")
    }

    fun isPopulated(): Boolean =
        characterName.isNotBlank() ||
            age.isNotBlank() ||
            faceDescription.isNotBlank() ||
            clothing.isNotBlank()

    companion object {
        fun fromMasterDescription(raw: String): MasterCharacterProfile {
            if (raw.isBlank()) return MasterCharacterProfile()
            return MasterCharacterProfile(
                characterName = "Main Character",
                faceDescription = raw.trim(),
                clothing = "Consistent traditional attire as described",
                distinctiveFeatures = "Keep exact face, hairstyle, outfit, and proportions identical across every scene"
            )
        }
    }
}

data class StoryScene(
    val id: Long = 0,
    val projectId: Long = 0,
    val sceneNumber: Int,
    val sceneTitle: String,
    val sceneDescription: String,
    val narrationText: String,
    val imagePrompt: String,
    val estimatedDurationSeconds: Int,
    val characterDescription: String,
    val environmentDescription: String,
    val cameraDirection: String,
    val moodAndEmotion: String,
    // Part 2 Image & Voiceover fields
    val imageFilePath: String? = null,
    val imageStatus: MediaGenerationStatus = MediaGenerationStatus.PENDING,
    val isImageApproved: Boolean = false,
    val audioFilePath: String? = null,
    val audioDurationMs: Long = 0L,
    val voiceStatus: MediaGenerationStatus = MediaGenerationStatus.PENDING,
    val voiceId: String = NaraVoiceOption.SHOON.voiceId,
    val speakingSpeed: Float = 1.0f
) {
    val hasValidImage: Boolean
        get() = !imageFilePath.isNullOrBlank() &&
            (imageStatus == MediaGenerationStatus.GENERATED ||
                imageStatus == MediaGenerationStatus.UPLOADED ||
                imageStatus == MediaGenerationStatus.APPROVED)

    val hasValidAudio: Boolean
        get() = !audioFilePath.isNullOrBlank() &&
            voiceStatus == MediaGenerationStatus.GENERATED &&
            audioDurationMs > 0L
}

data class StoryProject(
    val id: Long = 0,
    val title: String,
    val promptInput: String,
    val storyText: String,
    val masterCharacterDescription: String,
    val characterProfile: MasterCharacterProfile = MasterCharacterProfile.fromMasterDescription(masterCharacterDescription),
    val referenceImagePath: String? = null,
    val language: StoryLanguage,
    val targetDurationSeconds: Int,
    val projectStatus: ProjectStatus,
    val providerUsed: AiProviderType,
    val isDemoResult: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val scenes: List<StoryScene>
) {
    val totalEstimatedDurationSeconds: Int
        get() = scenes.sumOf { it.estimatedDurationSeconds }.takeIf { it > 0 } ?: targetDurationSeconds

    val approvedImagesCount: Int
        get() = scenes.count { it.isImageApproved && !it.imageFilePath.isNullOrBlank() }

    val allImagesApproved: Boolean
        get() = scenes.isNotEmpty() && scenes.all { it.isImageApproved && !it.imageFilePath.isNullOrBlank() }

    val generatedAudioCount: Int
        get() = scenes.count { it.hasValidAudio }

    val allVoicesGenerated: Boolean
        get() = scenes.isNotEmpty() && scenes.all { it.hasValidAudio }

    val totalAudioDurationMs: Long
        get() = scenes.sumOf { it.audioDurationMs }
}

data class StoryGenerationRequest(
    val promptInput: String,
    val targetDurationSeconds: Int = 60,
    val language: StoryLanguage = StoryLanguage.MYANMAR
)

data class GeneratedScenePayload(
    val sceneNumber: Int,
    val sceneTitle: String,
    val sceneDescription: String,
    val narrationText: String,
    val imagePrompt: String,
    val estimatedDurationSeconds: Int,
    val characterDescription: String,
    val environmentDescription: String,
    val cameraDirection: String,
    val moodAndEmotion: String
)

data class GeneratedStoryPayload(
    val title: String,
    val fullStory: String,
    val masterCharacterDescription: String,
    val scenes: List<GeneratedScenePayload>
)

data class AppSettings(
    val selectedProvider: AiProviderType = AiProviderType.GROQ_API,
    val backupProvider: AiProviderType = AiProviderType.GEMINI_FREE,
    val selectedImageProvider: ImageProviderType = ImageProviderType.POLLINATIONS_FREE,
    val defaultDurationSeconds: Int = 60,
    val defaultLanguage: StoryLanguage = StoryLanguage.MYANMAR,
    val defaultVoiceId: String = NaraVoiceOption.SHOON.voiceId,
    val freeOnlyMode: Boolean = true,
    val allowBackupFallback: Boolean = true,
    val geminiApiKey: String = "",
    val groqApiKey: String = "",
    val hfToken: String = "",
    val groqDiagnostics: ProviderDiagnosticStatus = ProviderDiagnosticStatus(ManagedApiKeyProvider.GROQ),
    val geminiDiagnostics: ProviderDiagnosticStatus = ProviderDiagnosticStatus(ManagedApiKeyProvider.GEMINI),
    val hfDiagnostics: ProviderDiagnosticStatus = ProviderDiagnosticStatus(ManagedApiKeyProvider.HUGGING_FACE)
) {
    fun diagnosticsFor(provider: ManagedApiKeyProvider): ProviderDiagnosticStatus {
        return when (provider) {
            ManagedApiKeyProvider.GROQ -> groqDiagnostics
            ManagedApiKeyProvider.GEMINI -> geminiDiagnostics
            ManagedApiKeyProvider.HUGGING_FACE -> hfDiagnostics
        }
    }
}
