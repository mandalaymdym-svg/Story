package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import kotlinx.coroutines.flow.Flow

class ManageProjectsUseCase(
    private val projectRepository: ProjectRepository
) {
    fun observeProjects(sortOrder: ProjectSortOrder): Flow<List<StoryProject>> =
        projectRepository.observeProjects(sortOrder)

    fun observeProjectCount(): Flow<Int> =
        projectRepository.observeProjectCount()

    fun observeProjectDetails(projectId: Long): Flow<StoryProject?> =
        projectRepository.observeProjectDetails(projectId)

    suspend fun renameProject(projectId: Long, newTitle: String): Result<Unit> {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("ပရောဂျက်အမည် ဗလာမဖြစ်ရပါ။"))
        }
        projectRepository.renameProject(projectId, cleaned)
        return Result.success(Unit)
    }

    suspend fun duplicateProject(projectId: Long): Result<Long> {
        val newId = projectRepository.duplicateProject(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မိတ္တူပွား၍ မရပါ။"))
        return Result.success(newId)
    }

    suspend fun deleteProject(projectId: Long) {
        projectRepository.deleteProject(projectId)
    }
}
