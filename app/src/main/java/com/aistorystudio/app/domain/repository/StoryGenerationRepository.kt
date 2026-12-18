package com.aistorystudio.app.domain.repository

import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.StoryGenerationOutcome
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryGenerationStage
import com.aistorystudio.app.domain.model.StoryScene

interface StoryGenerationRepository {
    suspend fun generateFullStory(
        request: StoryGenerationRequest,
        overrideProvider: AiProviderId? = null,
        preserveApprovedScenes: Boolean = false,
        onStageChange: (StoryGenerationStage) -> Unit
    ): StoryGenerationOutcome

    suspend fun regenerateSingleScene(
        projectId: Long,
        scene: StoryScene,
        onStageChange: (StoryGenerationStage) -> Unit
    ): Result<StoryScene>

    suspend fun regenerateCharacters(
        projectId: Long,
        onStageChange: (StoryGenerationStage) -> Unit
    ): Result<List<CharacterProfile>>
}
