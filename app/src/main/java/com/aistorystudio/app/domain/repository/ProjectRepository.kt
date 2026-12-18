package com.aistorystudio.app.domain.repository

import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.ProjectStatus
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.model.VisualStyleOption
import kotlinx.coroutines.flow.Flow

enum class ProjectSortOrder {
    NEWEST,
    OLDEST
}

interface ProjectRepository {
    fun observeProjects(sortOrder: ProjectSortOrder = ProjectSortOrder.NEWEST): Flow<List<StoryProject>>
    fun observeProjectCount(): Flow<Int>
    fun observeProjectDetails(projectId: Long): Flow<StoryProject?>
    suspend fun getProjectDetails(projectId: Long): StoryProject?

    suspend fun createProject(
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
    ): Long

    suspend fun renameProject(projectId: Long, newTitle: String)
    suspend fun duplicateProject(projectId: Long): Long?
    suspend fun deleteProject(projectId: Long)

    suspend fun saveGeneratedStoryTransaction(
        projectId: Long,
        bundle: GeneratedStoryBundle,
        preserveApprovedScenes: Boolean
    )

    suspend fun updateFullStoryAndSummary(
        projectId: Long,
        fullStory: String,
        storySummary: String
    )

    suspend fun updateProjectStatus(projectId: Long, status: ProjectStatus)
    suspend fun updateStoryApproval(projectId: Long, approved: Boolean)
    suspend fun updateProjectVisualStyle(projectId: Long, visualStyle: VisualStyleOption)

    suspend fun upsertScene(scene: StoryScene)
    suspend fun addBlankScene(projectId: Long): Long
    suspend fun deleteScene(projectId: Long, sceneId: Long)
    suspend fun moveScene(projectId: Long, sceneId: Long, moveUp: Boolean)

    suspend fun upsertCharacter(character: CharacterProfile): Long
    suspend fun replaceCharacters(projectId: Long, characters: List<CharacterProfile>)
}
