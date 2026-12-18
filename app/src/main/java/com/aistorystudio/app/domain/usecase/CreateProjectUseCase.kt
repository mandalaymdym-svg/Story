package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.repository.ProjectRepository

class CreateProjectUseCase(
    private val projectRepository: ProjectRepository
) {
    suspend operator fun invoke(
        title: String,
        storyIdea: String,
        language: StoryLanguage = StoryLanguage.MYANMAR,
        targetDurationSeconds: Int = 60,
        aspectRatio: String = "9:16",
        storyStyle: StoryStyle = StoryStyle.FANTASY,
        customStyleLabel: String = "",
        storyTone: StoryTone = StoryTone.CINEMATIC,
        targetAudience: String = "General Audience",
        additionalInstructions: String = ""
    ): Result<Long> {
        val cleanIdea = storyIdea.trim()
        if (cleanIdea.length < 4) {
            return Result.failure(
                IllegalArgumentException("ကျေးဇူးပြု၍ ပုံပြင်စိတ်ကူး (Story Idea) ကို အနည်းဆုံး စာလုံး ၄ လုံး ထည့်သွင်းပါ။")
            )
        }
        val cleanTitle = title.trim().ifBlank {
            cleanIdea.take(36).let { if (cleanIdea.length > 36) "$it..." else it }
        }
        val safeDuration = targetDurationSeconds.coerceIn(15, 300)
        val projectId = projectRepository.createProject(
            title = cleanTitle,
            storyIdea = cleanIdea,
            language = language,
            targetDurationSeconds = safeDuration,
            aspectRatio = aspectRatio.ifBlank { "9:16" },
            storyStyle = storyStyle,
            customStyleLabel = customStyleLabel.trim(),
            storyTone = storyTone,
            targetAudience = targetAudience.trim().ifBlank { "General Audience" },
            additionalInstructions = additionalInstructions.trim()
        )
        return Result.success(projectId)
    }
}
