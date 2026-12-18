package com.aistorystudio.app.domain.model

enum class VisualStyleOption(
    val displayLabelMy: String,
    val promptDirective: String
) {
    CINEMATIC_REALISM(
        displayLabelMy = "Cinematic Realism",
        promptDirective = "cinematic film realism, dramatic moody theatrical lighting, shallow depth of field, rich film grain, photorealistic textures"
    ),
    THREE_D_ANIMATION(
        displayLabelMy = "3D Animation",
        promptDirective = "stylized high-budget 3D animated feature film still, subsurface scattering, soft volumetric cinema lighting, expressive proportions"
    ),
    ANIME(
        displayLabelMy = "Anime",
        promptDirective = "cinematic anime film keyframe, Makoto Shinkai inspired atmospheric lighting, crisp cel-shaded detail, luminous highlights"
    ),
    FANTASY_ILLUSTRATION(
        displayLabelMy = "Fantasy Illustration",
        promptDirective = "painterly fantasy concept art illustration, ethereal golden rim light, intricate environmental storytelling, epic scale"
    ),
    STORYBOOK_ILLUSTRATION(
        displayLabelMy = "Storybook Illustration",
        promptDirective = "cinematic storybook illustration, warm rich brushwork, cozy dramatic chiaroscuro, timeless folklore visual charm"
    ),
    HISTORICAL_CINEMA(
        displayLabelMy = "Historical Cinema",
        promptDirective = "period historical drama cinematography, authentic traditional fabrics and architecture, candlelight and natural sunbeams"
    ),
    CUSTOM_STYLE(
        displayLabelMy = "Custom Style",
        promptDirective = "custom curated artistic cinema style, cohesive color palette, balanced filmic lighting"
    );

    companion object {
        fun fromName(raw: String?): VisualStyleOption =
            entries.firstOrNull { it.name == raw } ?: CINEMATIC_REALISM
    }
}

enum class ImageJobType {
    CHARACTER_REFERENCE,
    SCENE_IMAGE;

    companion object {
        fun fromName(raw: String?): ImageJobType =
            entries.firstOrNull { it.name == raw } ?: SCENE_IMAGE
    }
}

enum class ImageJobStatus(val displayLabelMy: String) {
    PENDING("စောင့်ဆိုင်းနေသည်"),
    RUNNING("ထုတ်လုပ်နေသည်"),
    COMPLETED("ပြီးစီးပါပြီ"),
    FAILED("မအောင်မြင်ပါ"),
    CANCELLED("ရပ်တန့်လိုက်သည်");

    companion object {
        fun fromName(raw: String?): ImageJobStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ImageSourceType(val displayLabelMy: String) {
    GENERATED("AI ထုတ်လုပ်မှု"),
    MANUAL_UPLOAD("ကိုယ်တိုင်တင်ထားသည်"),
    MOCK("Mock စမ်းသပ်ပုံ (AI မဟုတ်ပါ)");

    companion object {
        fun fromName(raw: String?): ImageSourceType =
            entries.firstOrNull { it.name == raw } ?: GENERATED
    }
}

data class CharacterImageCandidate(
    val id: Long = 0L,
    val characterId: Long,
    val projectId: Long,
    val localPath: String,
    val imageUrl: String? = null,
    val providerName: String,
    val modelName: String,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "image/png",
    val sourceType: ImageSourceType = ImageSourceType.GENERATED,
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class SceneImageCandidate(
    val id: Long = 0L,
    val sceneId: Long,
    val projectId: Long,
    val localPath: String,
    val imageUrl: String? = null,
    val providerName: String,
    val modelName: String,
    val prompt: String,
    val negativePrompt: String,
    val artStyle: VisualStyleOption = VisualStyleOption.CINEMATIC_REALISM,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "image/png",
    val sourceType: ImageSourceType = ImageSourceType.GENERATED,
    val status: String = "READY",
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ImageGenerationJobRecord(
    val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long? = null,
    val characterId: Long? = null,
    val jobType: ImageJobType,
    val providerName: String,
    val modelName: String = "",
    val promptUsed: String = "",
    val negativePromptUsed: String = "",
    val artStyle: VisualStyleOption = VisualStyleOption.CINEMATIC_REALISM,
    val workRequestId: String = "",
    val status: ImageJobStatus = ImageJobStatus.PENDING,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
