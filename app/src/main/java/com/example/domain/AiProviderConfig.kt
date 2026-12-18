package com.example.domain

enum class ManagedApiKeyProvider(
    val id: String,
    val envVarName: String,
    val displayNameMy: String,
    val roleLabelMy: String,
    val keyPrefixHint: String
) {
    GROQ(
        id = "groq",
        envVarName = "GROQ_API_KEY",
        displayNameMy = "Groq Cloud AI",
        roleLabelMy = "Primary Story AI (ဇာတ်လမ်းနှင့် Scene Breakdown)",
        keyPrefixHint = "gsk_..."
    ),
    GEMINI(
        id = "gemini",
        envVarName = "GEMINI_API_KEY",
        displayNameMy = "Google Gemini AI",
        roleLabelMy = "Backup Story AI (အရန် ပုံပြင်နှင့် Prompt)",
        keyPrefixHint = "AIza..."
    ),
    HUGGING_FACE(
        id = "hugging_face",
        envVarName = "HF_TOKEN",
        displayNameMy = "Hugging Face / Nara Mini V1",
        roleLabelMy = "Myanmar Voice AI (YeeNyunn/nara-mini-v1 TTS)",
        keyPrefixHint = "hf_..."
    );

    companion object {
        fun fromIdOrNull(id: String?): ManagedApiKeyProvider? {
            return entries.firstOrNull { it.id == id }
        }
    }
}

enum class ProviderConnectionState(val displayLabelMy: String) {
    NOT_CONFIGURED("Key မထည့်ရသေးပါ"),
    SAVED_UNTESTED("Key သိမ်းပြီး (မစစ်ဆေးရသေး)"),
    TESTING("စစ်ဆေးနေသည်..."),
    CONNECTED("ချိတ်ဆက်ပြီး (Connected)"),
    FAILED("မအောင်မြင်ပါ");

    companion object {
        fun fromNameOrDefault(value: String?, fallback: ProviderConnectionState = NOT_CONFIGURED): ProviderConnectionState {
            return entries.firstOrNull { it.name == value } ?: fallback
        }
    }
}

data class ProviderDiagnosticStatus(
    val provider: ManagedApiKeyProvider,
    val connectionState: ProviderConnectionState = ProviderConnectionState.NOT_CONFIGURED,
    val connectionTestPassed: Boolean = false,
    val generationTestPassed: Boolean = false,
    val lastTestedTimeMillis: Long = 0L,
    val detectedModelOrEndpoint: String = "",
    val errorMessageMy: String = "",
    val usageStatusMy: String = "Free Tier Only",
    val retryAfterSeconds: Int = 0,
    val requestsCountSession: Int = 0
)

/**
 * Centralized API Configuration and Free-Plan Protection rules.
 * All base URLs and default model IDs are managed here without hardcoding secrets.
 */
object AiProviderConfig {
    const val GROQ_BASE_URL = "https://api.groq.com/openai/v1/"
    const val GROQ_PRIMARY_FREE_MODEL = "llama-3.3-70b-versatile"
    val GROQ_ALLOWED_FREE_MODELS = listOf(
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant",
        "gemma2-9b-it"
    )

    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/"
    const val GEMINI_PRIMARY_FREE_MODEL = "gemini-2.5-flash"
    const val GEMINI_FALLBACK_FREE_MODEL = "gemini-2.5-flash-lite"
    val GEMINI_ALLOWED_FREE_TEXT_MODELS = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash"
    )
    val GEMINI_FREE_IMAGE_MODELS = listOf(
        "gemini-2.0-flash-exp-image-generation",
        "imagen-3.0-generate-002"
    )

    const val HF_ROUTER_BASE_URL = "https://router.huggingface.co/"
    const val HF_WHOAMI_URL = "https://huggingface.co/api/whoami-v2"
    const val HF_NARA_SPACE_BASE_URL = "https://hugging-apps-nara-mini-v1-tts.hf.space"
    const val HF_NARA_MODEL_ID = "YeeNyunn/nara-mini-v1"
    const val HF_FREE_IMAGE_MODEL = "black-forest-labs/FLUX.1-schnell"

    const val POLLINATIONS_BASE_URL = "https://image.pollinations.ai/"

    val FREE_ONLY_BLOCKED_MODEL_KEYWORDS = listOf(
        "ultra", "pro-exp-paid", "imagen-4", "veo", "paid"
    )

    fun isModelAllowedUnderFreeProtection(
        provider: ManagedApiKeyProvider,
        modelId: String,
        freeOnlyMode: Boolean
    ): Boolean {
        if (!freeOnlyMode) return true
        val normalized = modelId.trim().lowercase()
        if (FREE_ONLY_BLOCKED_MODEL_KEYWORDS.any { normalized.contains(it) }) {
            return false
        }
        return when (provider) {
            ManagedApiKeyProvider.GROQ -> GROQ_ALLOWED_FREE_MODELS.any { it.equals(normalized, ignoreCase = true) }
            ManagedApiKeyProvider.GEMINI -> GEMINI_ALLOWED_FREE_TEXT_MODELS.any { it.equals(normalized, ignoreCase = true) } ||
                GEMINI_FREE_IMAGE_MODELS.any { it.equals(normalized, ignoreCase = true) }
            ManagedApiKeyProvider.HUGGING_FACE -> normalized == HF_NARA_MODEL_ID.lowercase() ||
                normalized == HF_FREE_IMAGE_MODEL.lowercase()
        }
    }
}
