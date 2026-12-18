package com.example.ai

import com.example.domain.ImageProviderType
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ImageGenerationRouter(
    private val pollinationsProvider: ImageGeneratorProvider,
    private val huggingFaceProvider: ImageGeneratorProvider
) {
    private val guardMutex = Mutex()
    private val activeSceneIds = mutableSetOf<Long>()

    fun getProvider(type: ImageProviderType): ImageGeneratorProvider? {
        return when (type) {
            ImageProviderType.POLLINATIONS_FREE -> pollinationsProvider
            ImageProviderType.HUGGING_FACE_FREE -> huggingFaceProvider
            ImageProviderType.MANUAL_UPLOAD -> null
        }
    }

    suspend fun generateImage(
        providerType: ImageProviderType,
        project: StoryProject,
        scene: StoryScene,
        seedOffset: Int = 0
    ): ImageGenerationResult? {
        val provider = getProvider(providerType) ?: return ImageGenerationResult.Error(
            messageMy = "Manual Upload မုဒ်ဖြစ်သောကြောင့် 'ပုံတင်မည်' ခလုတ်ကို နှိပ်၍ ဖုန်းထဲမှ ပုံရွေးချယ်ပါ။"
        )

        val acquired = guardMutex.withLock {
            if (activeSceneIds.contains(scene.id)) {
                false
            } else {
                activeSceneIds.add(scene.id)
                true
            }
        }
        if (!acquired) {
            // Duplicate request blocked
            return null
        }

        return try {
            provider.generateSceneImage(project, scene, seedOffset)
        } finally {
            guardMutex.withLock {
                activeSceneIds.remove(scene.id)
            }
        }
    }
}
