package com.example.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.StoryProjectRepository
import com.example.domain.StoryProject
import com.example.utils.ProjectMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryViewModel(
    private val projectRepository: StoryProjectRepository,
    private val appContext: Context? = null
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val projects: StateFlow<List<StoryProject>> = combine(
        projectRepository.observeAllProjects(),
        _searchQuery
    ) { allProjects, query ->
        if (query.isBlank()) {
            allProjects
        } else {
            val q = query.trim().lowercase()
            allProjects.filter { project ->
                project.title.lowercase().contains(q) ||
                    project.promptInput.lowercase().contains(q) ||
                    project.storyText.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
            appContext?.let { ctx ->
                withContext(Dispatchers.IO) {
                    ProjectMediaStorage.deleteProjectMedia(ctx, projectId)
                }
            }
        }
    }

    class Factory(
        private val projectRepository: StoryProjectRepository,
        private val appContext: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(projectRepository, appContext) as T
        }
    }
}
