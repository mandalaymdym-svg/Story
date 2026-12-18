package com.aistorystudio.app.feature.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import com.aistorystudio.app.domain.usecase.ManageProjectsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProjectsUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val sortOrder: ProjectSortOrder = ProjectSortOrder.NEWEST,
    val projects: List<StoryProject> = emptyList(),
    val feedbackMy: String? = null
)

class ProjectsViewModel(
    private val manageProjectsUseCase: ManageProjectsUseCase
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(ProjectSortOrder.NEWEST)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ProjectsUiState> = sortOrder
        .flatMapLatest { order -> manageProjectsUseCase.observeProjects(order) }
        .combine(searchQuery) { list, q -> list to q }
        .combine(feedbackMessage) { (list, q), msg ->
            val filtered = if (q.isBlank()) list else {
                val needle = q.trim().lowercase()
                list.filter {
                    it.title.lowercase().contains(needle) ||
                        it.storyIdea.lowercase().contains(needle)
                }
            }
            ProjectsUiState(
                isLoading = false,
                query = q,
                sortOrder = sortOrder.value,
                projects = filtered,
                feedbackMy = msg
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProjectsUiState()
        )

    fun updateSearch(value: String) {
        searchQuery.value = value
    }

    fun toggleSortOrder() {
        sortOrder.value = if (sortOrder.value == ProjectSortOrder.NEWEST) {
            ProjectSortOrder.OLDEST
        } else {
            ProjectSortOrder.NEWEST
        }
    }

    fun renameProject(projectId: Long, newTitle: String) {
        viewModelScope.launch {
            manageProjectsUseCase.renameProject(projectId, newTitle)
                .onSuccess { feedbackMessage.value = "ပရောဂျက်အမည် ပြင်ဆင်ပြီးပါပြီ။" }
                .onFailure { feedbackMessage.value = it.message }
        }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch {
            manageProjectsUseCase.duplicateProject(projectId)
                .onSuccess { feedbackMessage.value = "ပရောဂျက် မိတ္တူပွားပြီးပါပြီ။" }
                .onFailure { feedbackMessage.value = it.message }
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            manageProjectsUseCase.deleteProject(projectId)
            feedbackMessage.value = "ပရောဂျက် ဖျက်ပြီးပါပြီ။"
        }
    }

    fun dismissFeedback() {
        feedbackMessage.value = null
    }
}
