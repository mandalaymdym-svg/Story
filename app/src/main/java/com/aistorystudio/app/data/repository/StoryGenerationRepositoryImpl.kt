package com.aistorystudio.app.data.repository

import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.data.remote.GeminiStoryProvider
import com.aistorystudio.app.data.remote.GroqStoryProvider
import com.aistorystudio.app.data.remote.MockStoryGenerationProvider
import com.aistorystudio.app.data.remote.StudioErrorException
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.ProjectStatus
import com.aistorystudio.app.domain.model.StoryGenerationOutcome
import com.aistorystudio.app.domain.model.StoryGenerationRequest
import com.aistorystudio.app.domain.model.StoryGenerationStage
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import com.aistorystudio.app.domain.provider.ProviderStoryResult
import com.aistorystudio.app.domain.provider.StoryGenerationProvider
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.domain.repository.StoryGenerationRepository
import com.aistorystudio.app.domain.usecase.StoryPromptEngine
import com.aistorystudio.app.domain.usecase.StoryQualityValidator

class StoryGenerationRepositoryImpl(
    private val projectRepository: ProjectRepository,
    private val settingsRepository: ProviderSettingsRepository,
    private val groqProvider: GroqStoryProvider,
    private val geminiProvider: GeminiStoryProvider,
    private val mockProvider: MockStoryGenerationProvider,
    private val validator: StoryQualityValidator = StoryQualityValidator()
) : StoryGenerationRepository {

    override suspend fun generateFullStory(
        request: StoryGenerationRequest,
        overrideProvider: AiProviderId?,
        preserveApprovedScenes: Boolean,
        onStageChange: (StoryGenerationStage) -> Unit
    ): StoryGenerationOutcome {
        onStageChange(StoryGenerationStage.VALIDATING_PROVIDER)
        val settings = settingsRepository.getCurrentSettings()
        val primaryId = overrideProvider ?: settings.primaryStoryProvider

        val candidateIds = buildList {
            add(primaryId)
            val backup = settings.backupStoryProvider
            if (overrideProvider == null && settings.allowAutoFallback &&
                backup != null && backup != primaryId && backup != AiProviderId.HUGGING_FACE
            ) {
                add(backup)
            }
        }

        projectRepository.updateProjectStatus(request.projectId, ProjectStatus.STORY_GENERATING)

        onStageChange(StoryGenerationStage.BUILDING_PROMPT)
        val systemPrompt = StoryPromptEngine.buildSystemPrompt(request.language)
        val userPrompt = StoryPromptEngine.buildUserPrompt(request)

        var lastError: StudioError? = null

        for (providerId in candidateIds) {
            val config = settings.configFor(providerId)
            val modelId = config.selectedModel.ifBlank { SupportedModelsConfig.defaultModelFor(providerId) }

            if (!SupportedModelsConfig.isAllowedUnderFreeOnlyMode(providerId, modelId, settings.freeOnlyMode)) {
                lastError = StudioError.FreePolicyBlocked(providerId.displayName, modelId)
                continue
            }

            val secret = if (providerId.requiresSecret) settingsRepository.getSecret(providerId) else ""
            if (providerId.requiresSecret && secret.isBlank()) {
                lastError = StudioError.Unauthorized(providerId.displayName)
                continue
            }

            onStageChange(StoryGenerationStage.CALLING_PROVIDER)
            val result = providerFor(providerId).generateStory(
                request = request,
                secret = secret,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt
            )

            when (result) {
                is ProviderStoryResult.Success -> {
                    onStageChange(StoryGenerationStage.PARSING_RESPONSE)
                    val bundle = result.bundle
                    onStageChange(StoryGenerationStage.VALIDATING_QUALITY)
                    val validation = validator.validate(
                        bundle = bundle,
                        originalIdea = request.storyIdea,
                        targetDurationSeconds = request.targetDurationSeconds
                    )
                    if (!validation.isValid) {
                        lastError = StudioError.ValidationFailed(validation.errorsMy)
                        continue
                    }

                    onStageChange(StoryGenerationStage.SAVING_TO_DATABASE)
                    projectRepository.saveGeneratedStoryTransaction(
                        projectId = request.projectId,
                        bundle = bundle,
                        preserveApprovedScenes = preserveApprovedScenes
                    )
                    return StoryGenerationOutcome.Success(
                        bundle = bundle,
                        validationWarningsMy = validation.warningsMy
                    )
                }
                is ProviderStoryResult.Failure -> {
                    lastError = result.error
                    // Only fallback when user explicitly enabled allowAutoFallback and next provider is eligible
                    if (result.error is StudioError.FreePolicyBlocked) break
                }
            }
        }

        projectRepository.updateProjectStatus(request.projectId, ProjectStatus.DRAFT)
        return StoryGenerationOutcome.Failure(
            lastError ?: StudioError.ProviderUnavailable(
                "AI Story Engine",
                "အသုံးပြုနိုင်သော Story Provider မရှိသေးပါ။ ဆက်တင်တွင် API Key ထည့်သွင်းပါ။"
            )
        )
    }

    override suspend fun regenerateSingleScene(
        projectId: Long,
        scene: StoryScene,
        onStageChange: (StoryGenerationStage) -> Unit
    ): Result<StoryScene> {
        val project = projectRepository.getProjectDetails(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မတွေ့ရှိပါ။"))
        val settings = settingsRepository.getCurrentSettings()
        val providerId = settings.primaryStoryProvider
        val modelId = settings.configFor(providerId).selectedModel
            .ifBlank { SupportedModelsConfig.defaultModelFor(providerId) }

        if (!SupportedModelsConfig.isAllowedUnderFreeOnlyMode(providerId, modelId, settings.freeOnlyMode)) {
            return Result.failure(StudioErrorException(StudioError.FreePolicyBlocked(providerId.displayName, modelId)))
        }
        val secret = settingsRepository.getSecret(providerId)
        if (providerId.requiresSecret && secret.isBlank()) {
            return Result.failure(StudioErrorException(StudioError.Unauthorized(providerId.displayName)))
        }

        onStageChange(StoryGenerationStage.BUILDING_PROMPT)
        val systemPrompt = StoryPromptEngine.buildSystemPrompt(project.language)
        val userPrompt = StoryPromptEngine.buildSingleSceneRegeneratePrompt(
            projectTitle = project.title,
            storyIdea = project.storyIdea,
            fullStory = project.fullStory,
            characters = project.characters,
            scene = scene
        )

        onStageChange(StoryGenerationStage.CALLING_PROVIDER)
        val res: Result<StoryScene> = when (providerId) {
            AiProviderId.GROQ -> groqProvider.generateSingleScene(
                secret, modelId, systemPrompt, userPrompt, scene.sceneNumber, project.characters
            )
            AiProviderId.GEMINI -> geminiProvider.generateSingleScene(
                secret, modelId, systemPrompt, userPrompt, scene.sceneNumber, project.characters
            )
            else -> Result.success(
                scene.copy(
                    narration = "[MOCK REGEN] ${scene.title} — ${project.storyIdea}",
                    description = "Regenerated mock scene description"
                )
            )
        }

        return res.mapCatching { regenerated ->
            onStageChange(StoryGenerationStage.SAVING_TO_DATABASE)
            val saved = regenerated.copy(
                id = scene.id,
                projectId = projectId,
                sceneNumber = scene.sceneNumber,
                actualAudioDurationMs = scene.actualAudioDurationMs
            )
            projectRepository.upsertScene(saved)
            saved
        }
    }

    override suspend fun regenerateCharacters(
        projectId: Long,
        onStageChange: (StoryGenerationStage) -> Unit
    ): Result<List<CharacterProfile>> {
        val project = projectRepository.getProjectDetails(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မတွေ့ရှိပါ။"))
        val settings = settingsRepository.getCurrentSettings()
        val providerId = settings.primaryStoryProvider
        val modelId = settings.configFor(providerId).selectedModel
            .ifBlank { SupportedModelsConfig.defaultModelFor(providerId) }

        val secret = settingsRepository.getSecret(providerId)
        if (providerId.requiresSecret && secret.isBlank()) {
            return Result.failure(StudioErrorException(StudioError.Unauthorized(providerId.displayName)))
        }

        onStageChange(StoryGenerationStage.BUILDING_PROMPT)
        val systemPrompt = StoryPromptEngine.buildSystemPrompt(project.language)
        val userPrompt = StoryPromptEngine.buildCharactersRegeneratePrompt(
            projectTitle = project.title,
            fullStory = project.fullStory.ifBlank { project.storyIdea }
        )

        onStageChange(StoryGenerationStage.CALLING_PROVIDER)
        val result: Result<List<CharacterProfile>> = when (providerId) {
            AiProviderId.GROQ -> groqProvider.generateCharactersList(secret, modelId, systemPrompt, userPrompt)
            AiProviderId.GEMINI -> geminiProvider.generateCharactersList(secret, modelId, systemPrompt, userPrompt)
            else -> Result.success(project.characters)
        }

        return result.mapCatching { characters ->
            if (characters.isEmpty()) throw IllegalStateException("Character Bible ဗလာပြန်လာပါသည်။")
            onStageChange(StoryGenerationStage.SAVING_TO_DATABASE)
            projectRepository.replaceCharacters(projectId, characters)
            characters
        }
    }

    private fun providerFor(providerId: AiProviderId): StoryGenerationProvider = when (providerId) {
        AiProviderId.GROQ -> groqProvider
        AiProviderId.GEMINI -> geminiProvider
        AiProviderId.MOCK -> mockProvider
        AiProviderId.HUGGING_FACE -> mockProvider
    }
}
