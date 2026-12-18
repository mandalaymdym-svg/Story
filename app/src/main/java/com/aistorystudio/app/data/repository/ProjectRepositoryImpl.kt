package com.aistorystudio.app.data.repository

import com.aistorystudio.app.data.local.ProjectLocalDataSource
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.ProjectStatus
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import kotlinx.coroutines.flow.Flow

class ProjectRepositoryImpl(
    private val localDataSource: ProjectLocalDataSource
) : ProjectRepository {

    override fun observeProjects(sortOrder: ProjectSortOrder): Flow<List<StoryProject>> =
        localDataSource.observeProjects(sortOrder)

    override fun observeProjectCount(): Flow<Int> =
        localDataSource.observeProjectCount()

    override fun observeProjectDetails(projectId: Long): Flow<StoryProject?> =
        localDataSource.observeProjectDetails(projectId)

    override suspend fun getProjectDetails(projectId: Long): StoryProject? =
        localDataSource.getProjectDetails(projectId)

    override suspend fun createProject(
        title: String,
        storyIdea: String,
        language: StoryLanguage,
        targetDurationSeconds: Int,
        aspectRatio: String,
        storyStyle: StoryStyle,
        customStyleLabel: String,
        storyTone: StoryTone,
        targetAudience: String,
        additionalInstructions: String
    ): Long = localDataSource.createProject(
        title = title,
        storyIdea = storyIdea,
        language = language,
        targetDurationSeconds = targetDurationSeconds,
        aspectRatio = aspectRatio,
        storyStyle = storyStyle,
        customStyleLabel = customStyleLabel,
        storyTone = storyTone,
        targetAudience = targetAudience,
        additionalInstructions = additionalInstructions
    )

    override suspend fun renameProject(projectId: Long, newTitle: String) =
        localDataSource.renameProject(projectId, newTitle)

    override suspend fun duplicateProject(projectId: Long): Long? =
        localDataSource.duplicateProject(projectId)

    override suspend fun deleteProject(projectId: Long) =
        localDataSource.deleteProject(projectId)

    override suspend fun saveGeneratedStoryTransaction(
        projectId: Long,
        bundle: GeneratedStoryBundle,
        preserveApprovedScenes: Boolean
    ) = localDataSource.saveGeneratedStoryTransaction(projectId, bundle, preserveApprovedScenes)

    override suspend fun updateFullStoryAndSummary(
        projectId: Long,
        fullStory: String,
        storySummary: String
    ) = localDataSource.updateFullStoryAndSummary(projectId, fullStory, storySummary)

    override suspend fun updateProjectStatus(projectId: Long, status: ProjectStatus) =
        localDataSource.updateProjectStatus(projectId, status)

    override suspend fun updateStoryApproval(projectId: Long, approved: Boolean) =
        localDataSource.updateStoryApproval(projectId, approved)

    override suspend fun updateProjectVisualStyle(projectId: Long, visualStyle: VisualStyleOption) =
        localDataSource.updateProjectVisualStyle(projectId, visualStyle)

    override suspend fun upsertScene(scene: StoryScene) =
        localDataSource.upsertScene(scene)

    override suspend fun addBlankScene(projectId: Long): Long =
        localDataSource.addBlankScene(projectId)

    override suspend fun deleteScene(projectId: Long, sceneId: Long) =
        localDataSource.deleteScene(projectId, sceneId)

    override suspend fun moveScene(projectId: Long, sceneId: Long, moveUp: Boolean) =
        localDataSource.moveScene(projectId, sceneId, moveUp)

    override suspend fun upsertCharacter(character: CharacterProfile): Long =
        localDataSource.upsertCharacter(character)

    override suspend fun replaceCharacters(projectId: Long, characters: List<CharacterProfile>) =
        localDataSource.replaceCharacters(projectId, characters)
}
