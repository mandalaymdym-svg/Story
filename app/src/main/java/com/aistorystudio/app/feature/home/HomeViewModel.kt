package com.aistorystudio.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StudioSettingsState
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.domain.usecase.ManageProjectsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val isLoading: Boolean = true,
    val totalProjects: Int = 0,
    val recentProjects: List<StoryProject> = emptyList(),
    val settings: StudioSettingsState = StudioSettingsState()
)

class HomeViewModel(
    manageProjectsUseCase: ManageProjectsUseCase,
    settingsRepository: ProviderSettingsRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        manageProjectsUseCase.observeProjects(ProjectSortOrder.NEWEST),
        manageProjectsUseCase.observeProjectCount(),
        settingsRepository.observeSettings()
    ) { projects, count, settings ->
        HomeUiState(
            isLoading = false,
            totalProjects = count,
            recentProjects = projects.take(5),
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )
}
