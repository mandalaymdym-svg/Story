package com.aistorystudio.app.domain.model

enum class AiProviderId(
    val storageKey: String,
    val displayName: String,
    val subtitleMy: String,
    val requiresSecret: Boolean
) {
    GROQ(
        storageKey = "groq",
        displayName = "Groq Cloud API",
        subtitleMy = "Primary Story & Scene Breakdown Engine",
        requiresSecret = true
    ),
    GEMINI(
        storageKey = "gemini",
        displayName = "Google Gemini API",
        subtitleMy = "Secondary Story Intelligence Provider",
        requiresSecret = true
    ),
    HUGGING_FACE(
        storageKey = "hugging_face",
        displayName = "Hugging Face (Inference & Nara Mini V1)",
        subtitleMy = "HF Token Auth • Image Inference & Voiceover Prep",
        requiresSecret = true
    ),
    MOCK(
        storageKey = "mock",
        displayName = "Studio Mock Provider (UI / Offline Test)",
        subtitleMy = "စမ်းသပ်မှုနှင့် UI Development အတွက်သာ (Real AI မဟုတ်ပါ)",
        requiresSecret = false
    );

    companion object {
        fun fromStorageKey(raw: String?): AiProviderId =
            entries.firstOrNull { it.storageKey == raw || it.name == raw } ?: GROQ
    }
}

enum class ConnectionState(val displayLabelMy: String) {
    UNCONFIGURED("Key မထည့်ရသေးပါ"),
    NOT_TESTED("မစမ်းသပ်ရသေးပါ"),
    TESTING("စစ်ဆေးနေသည်..."),
    AUTH_VERIFIED_ONLY("Auth အောင်မြင် (Generation မစမ်းရသေး)"),
    CONNECTED("ချိတ်ဆက်ပြီး • အသုံးပြုနိုင်သည်"),
    RATE_LIMITED("Rate Limit / Quota ပြည့်နေသည်"),
    FAILED("ချိတ်ဆက်မှု မအောင်မြင်ပါ");

    companion object {
        fun fromName(raw: String?): ConnectionState =
            entries.firstOrNull { it.name == raw } ?: UNCONFIGURED
    }
}

enum class ImageProviderOption(
    val displayNameMy: String,
    val descriptionMy: String,
    val availabilityMy: String,
    val supportsReferenceConditioning: Boolean,
    val requiresHfToken: Boolean
) {
    HUGGING_FACE_INFERENCE(
        displayNameMy = "Hugging Face Inference (FLUX.1-schnell)",
        descriptionMy = "router.huggingface.co Text-to-Image API • HF Access Token သည် Auth အတွက်သာဖြစ်ပြီး Free Credits အမြဲအခမဲ့ဟု မယူဆပါ",
        availabilityMy = "HF Token နှင့် Free Quota ရှိမှသာ အသုံးပြုနိုင်သည်",
        supportsReferenceConditioning = false,
        requiresHfToken = true
    ),
    POLLINATIONS_FREE(
        displayNameMy = "Pollinations AI (Keyless Text-to-Image)",
        descriptionMy = "9:16 Text-to-Image endpoint • Character Profile Prompt အပြည့်အစုံထည့်သွင်းထုတ်လုပ်သည်",
        availabilityMy = "အခမဲ့ Text-to-Image (Reference Image Conditioning မပါဝင်ပါ)",
        supportsReferenceConditioning = false,
        requiresHfToken = false
    ),
    CUSTOM_COMPATIBLE_API(
        displayNameMy = "Custom Compatible Image API",
        descriptionMy = "အသုံးပြုသူ ကိုယ်တိုင်သတ်မှတ်ထားသော Compatible Endpoint & Model ဖြင့်သာ ခေါ်ဆိုမည်",
        availabilityMy = "Endpoint URL ထည့်သွင်းမှ အသုံးပြုနိုင်သည်",
        supportsReferenceConditioning = false,
        requiresHfToken = false
    ),
    MANUAL_UPLOAD(
        displayNameMy = "ကိုယ်တိုင်ပုံထည့်သွင်းမည် (Manual Image Upload)",
        descriptionMy = "စက်တွင်းမှ Photo Picker ဖြင့် Character Reference နှင့် Scene ပုံများကို အာမခံစိတ်ချစွာ တင်နိုင်သည်",
        availabilityMy = "အမြဲတမ်း ရရှိနိုင်သည် (Guaranteed)",
        supportsReferenceConditioning = true,
        requiresHfToken = false
    ),
    MOCK_IMAGE(
        displayNameMy = "Mock Image Studio (Offline Test Only)",
        descriptionMy = "အင်တာနက်မလိုဘဲ UI စမ်းသပ်ရန် Mock placeholder PNG ဖန်တီးသည် (Real AI မဟုတ်ပါ)",
        availabilityMy = "UI Development / Test Only",
        supportsReferenceConditioning = false,
        requiresHfToken = false
    );

    companion object {
        fun fromName(raw: String?): ImageProviderOption =
            entries.firstOrNull { it.name == raw } ?: MANUAL_UPLOAD
    }
}

data class ModelOption(
    val id: String,
    val displayName: String,
    val isFreeTierEligible: Boolean,
    val noteMy: String
)

object SupportedModelsConfig {
    const val GROQ_BASE_URL = "https://api.groq.com/openai/v1/"
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/"
    const val HUGGING_FACE_HUB_URL = "https://huggingface.co/"
    const val HUGGING_FACE_ROUTER_BASE_URL = "https://router.huggingface.co/"
    const val POLLINATIONS_IMAGE_BASE_URL = "https://image.pollinations.ai/"
    const val NARA_MINI_SPACE_URL = "https://hugging-apps-nara-mini-v1-tts.hf.space/"
    const val NARA_MINI_MODEL_ID = "YeeNyunn/nara-mini-v1"
    const val HF_DEFAULT_IMAGE_MODEL = "black-forest-labs/FLUX.1-schnell"

    val groqModels: List<ModelOption> = listOf(
        ModelOption(
            id = "openai/gpt-oss-120b",
            displayName = "GPT-OSS 120B (Recommended)",
            isFreeTierEligible = true,
            noteMy = "Groq လက်ရှိအသုံးပြုနိုင်သော မြန်မာဇာတ်ညွှန်းနှင့် JSON အကောင်းဆုံး Model"
        ),
        ModelOption(
            id = "openai/gpt-oss-20b",
            displayName = "GPT-OSS 20B (Fast)",
            isFreeTierEligible = true,
            noteMy = "အမြန်ဆုံး စမ်းသပ်ထုတ်လုပ်ရန် (llama-3.1-8b အစားထိုး)"
        ),
        ModelOption(
            id = "meta-llama/llama-4-scout-17b-16e-instruct",
            displayName = "Llama 4 Scout 17B Instruct",
            isFreeTierEligible = true,
            noteMy = "Groq Alternative Chat Model"
        )
    )

    val geminiModels: List<ModelOption> = listOf(
        ModelOption(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash (Recommended Free Tier)",
            isFreeTierEligible = true,
            noteMy = "မြန်မာဘာသာ နားလည်မှုနှင့် ဇာတ်ညွှန်းအားကောင်း"
        ),
        ModelOption(
            id = "gemini-2.0-flash",
            displayName = "Gemini 2.0 Flash",
            isFreeTierEligible = true,
            noteMy = "တည်ငြိမ်သော Free Tier Secondary Model"
        ),
        ModelOption(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            isFreeTierEligible = true,
            noteMy = "Quota ချွေတာသုံးစွဲရန်"
        )
    )

    val huggingFaceModels: List<ModelOption> = listOf(
        ModelOption(
            id = HF_DEFAULT_IMAGE_MODEL,
            displayName = "FLUX.1-schnell (HF Text-to-Image)",
            isFreeTierEligible = true,
            noteMy = "HF Token နှင့် Free Inference Quota ရှိပါက 9:16 ပုံထုတ်နိုင်သည်"
        ),
        ModelOption(
            id = NARA_MINI_MODEL_ID,
            displayName = "YeeNyunn/nara-mini-v1 (Part 4 TTS Prep)",
            isFreeTierEligible = true,
            noteMy = "Part 4 မြန်မာ Voiceover အတွက် ကြိုတင်ချိတ်ဆက်ထားသည်"
        )
    )

    fun modelsFor(providerId: AiProviderId): List<ModelOption> = when (providerId) {
        AiProviderId.GROQ -> groqModels
        AiProviderId.GEMINI -> geminiModels
        AiProviderId.HUGGING_FACE -> huggingFaceModels
        AiProviderId.MOCK -> listOf(
            ModelOption("studio-mock-v1", "Studio Mock Generator v1", true, "UI Test Only")
        )
    }

    fun defaultModelFor(providerId: AiProviderId): String =
        modelsFor(providerId).first().id

    fun normalizeLegacyModelId(providerId: AiProviderId, modelId: String): String {
        val trimmed = modelId.trim()
        if (trimmed.isBlank()) return defaultModelFor(providerId)
        return if (providerId == AiProviderId.GROQ) {
            when (trimmed) {
                "llama-3.3-70b-versatile" -> "openai/gpt-oss-120b"
                "llama-3.1-8b-instant" -> "openai/gpt-oss-20b"
                else -> trimmed
            }
        } else {
            trimmed
        }
    }

    fun isAllowedUnderFreeOnlyMode(
        providerId: AiProviderId,
        modelId: String,
        freeOnlyMode: Boolean
    ): Boolean {
        if (!freeOnlyMode) return true
        val normalized = normalizeLegacyModelId(providerId, modelId)
        return modelsFor(providerId).any { it.id == normalized && it.isFreeTierEligible }
    }
}

data class ProviderConfig(
    val providerId: AiProviderId,
    val selectedModel: String = SupportedModelsConfig.defaultModelFor(providerId),
    val enabled: Boolean = providerId != AiProviderId.MOCK,
    val lastTestedAt: Long = 0L,
    val connectionStatus: ConnectionState = ConnectionState.UNCONFIGURED,
    val maskedSecret: String = "",
    val hasSecretSaved: Boolean = false,
    val authCheckPassed: Boolean = false,
    val generationCheckPassed: Boolean = false,
    val lastErrorMessageMy: String = "",
    val lastTestPreview: String = ""
)

data class StudioSettingsState(
    val primaryStoryProvider: AiProviderId = AiProviderId.GROQ,
    val backupStoryProvider: AiProviderId? = AiProviderId.GEMINI,
    val freeOnlyMode: Boolean = true,
    val allowAutoFallback: Boolean = true,
    val selectedImageProvider: ImageProviderOption = ImageProviderOption.POLLINATIONS_FREE,
    val hfImageModelId: String = SupportedModelsConfig.HF_DEFAULT_IMAGE_MODEL,
    val customImageEndpointUrl: String = "",
    val customImageModelId: String = "",
    val backendProxyEnabled: Boolean = false,
    val backendProxyBaseUrl: String = "",
    val configs: Map<AiProviderId, ProviderConfig> = emptyMap(),
    val isKeystoreBacked: Boolean = true
) {
    fun configFor(providerId: AiProviderId): ProviderConfig {
        return configs[providerId] ?: ProviderConfig(providerId = providerId)
    }
}
