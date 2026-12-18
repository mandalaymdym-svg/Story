package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.StoryGenerationOutcome
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryGenerationStage
import com.aistorystudio.app.domain.repository.StoryGenerationRepository

class GenerateStoryUseCase(
    private val storyGenerationRepository: StoryGenerationRepository
) {
    suspend operator fun invoke(
        request: StoryGenerationRequest,
        overrideProvider: AiProviderId? = null,
        preserveApprovedScenes: Boolean = false,
        onStageChange: (StoryGenerationStage) -> Unit
    ): StoryGenerationOutcome {
        return storyGenerationRepository.generateFullStory(
            request = request,
            overrideProvider = overrideProvider,
            preserveApprovedScenes = preserveApprovedScenes,
            onStageChange = onStageChange
        )
    }
}
