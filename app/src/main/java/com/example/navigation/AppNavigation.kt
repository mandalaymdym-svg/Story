package com.example.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.R
import com.example.presentation.AiProviderSettingsViewModel
import com.example.presentation.HistoryViewModel
import com.example.presentation.HomeViewModel
import com.example.presentation.ImageGalleryViewModel
import com.example.presentation.PreviewViewModel
import com.example.presentation.SettingsViewModel
import com.example.presentation.VideoExportViewModel
import com.example.presentation.VoiceoverViewModel
import com.example.ui.screens.AiProviderSettingsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageGalleryScreen
import com.example.ui.screens.NextStageRoadmapScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryPreviewScreen
import com.example.ui.screens.VoiceoverScreen
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val AI_PROVIDER_SETTINGS = "ai_provider_settings"
    const val PREVIEW = "preview/{projectId}"
    const val IMAGE_GALLERY = "image_gallery/{projectId}"
    const val VOICEOVER = "voiceover/{projectId}"
    const val ROADMAP = "roadmap/{projectId}"

    fun preview(projectId: Long) = "preview/$projectId"
    fun imageGallery(projectId: Long) = "image_gallery/$projectId"
    fun voiceover(projectId: Long) = "voiceover/$projectId"
    fun roadmap(projectId: Long) = "roadmap/$projectId"
}

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AppNavigation(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val topLevelTabs = listOf(
        BottomTab(
            route = Routes.HOME,
            labelRes = R.string.nav_home,
            selectedIcon = Icons.Filled.AutoAwesome,
            unselectedIcon = Icons.Outlined.AutoAwesome,
            testTag = "tab_home"
        ),
        BottomTab(
            route = Routes.HISTORY,
            labelRes = R.string.nav_history,
            selectedIcon = Icons.Filled.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "tab_history"
        ),
        BottomTab(
            route = Routes.SETTINGS,
            labelRes = R.string.nav_settings,
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "tab_settings"
        )
    )

    val showBottomBar = topLevelTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    topLevelTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = {
                                Text(text = stringResource(tab.labelRes))
                            },
                            modifier = Modifier.testTag(tab.testTag),
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SkyPrimary,
                                selectedTextColor = SkyPrimary,
                                indicatorColor = SkyContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.HOME) {
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(
                        generateStoryUseCase = container.generateStoryUseCase,
                        settingsRepository = container.settingsRepository,
                        projectRepository = container.storyProjectRepository
                    )
                )
                val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                val settings by homeViewModel.settings.collectAsStateWithLifecycle()
                val recentProjects by homeViewModel.recentProjects.collectAsStateWithLifecycle()

                HomeScreen(
                    uiState = uiState,
                    settings = settings,
                    recentProjects = recentProjects,
                    onPromptChange = homeViewModel::onPromptChanged,
                    onApplyExampleIdea = homeViewModel::applyExampleIdea,
                    onDurationSelect = homeViewModel::onDurationSelected,
                    onLanguageSelect = homeViewModel::onLanguageSelected,
                    onStartCreating = {
                        homeViewModel.startCreating(forceDemoMode = false) { projectId ->
                            navController.navigate(Routes.preview(projectId))
                        }
                    },
                    onTryDemoMode = {
                        homeViewModel.startCreating(forceDemoMode = true) { projectId ->
                            navController.navigate(Routes.preview(projectId))
                        }
                    },
                    onDismissError = homeViewModel::dismissError,
                    onOpenProject = { projectId ->
                        navController.navigate(Routes.preview(projectId))
                    },
                    onOpenHistory = {
                        navController.navigate(Routes.HISTORY) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(Routes.SETTINGS) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    contentPadding = innerPadding
                )
            }

            composable(Routes.HISTORY) {
                val historyViewModel: HistoryViewModel = viewModel(
                    factory = HistoryViewModel.Factory(
                        projectRepository = container.storyProjectRepository,
                        appContext = container.appContext
                    )
                )
                val projects by historyViewModel.projects.collectAsStateWithLifecycle()
                val searchQuery by historyViewModel.searchQuery.collectAsStateWithLifecycle()

                HistoryScreen(
                    projects = projects,
                    searchQuery = searchQuery,
                    onSearchQueryChange = historyViewModel::onSearchQueryChanged,
                    onOpenProject = { projectId ->
                        navController.navigate(Routes.preview(projectId))
                    },
                    onDeleteProject = historyViewModel::deleteProject,
                    onCreateNewStory = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    contentPadding = innerPadding
                )
            }

            composable(Routes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(container.settingsRepository)
                )
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
                val feedback by settingsViewModel.savedFeedback.collectAsStateWithLifecycle()

                SettingsScreen(
                    settings = settings,
                    savedFeedback = feedback,
                    onOpenAiProviderSettings = {
                        navController.navigate(Routes.AI_PROVIDER_SETTINGS)
                    },
                    onSelectProvider = settingsViewModel::selectProvider,
                    onSelectImageProvider = settingsViewModel::selectImageProvider,
                    onSelectDefaultVoice = settingsViewModel::selectDefaultVoice,
                    onSetDefaultDuration = settingsViewModel::setDefaultDuration,
                    onSetDefaultLanguage = settingsViewModel::setDefaultLanguage,
                    onSaveGeminiKey = settingsViewModel::saveGeminiApiKey,
                    onSaveGroqKey = settingsViewModel::saveGroqApiKey,
                    onClearFeedback = settingsViewModel::clearFeedback,
                    contentPadding = innerPadding
                )
            }

            composable(Routes.AI_PROVIDER_SETTINGS) {
                val aiSettingsViewModel: AiProviderSettingsViewModel = viewModel(
                    factory = AiProviderSettingsViewModel.Factory(
                        settingsRepository = container.settingsRepository,
                        connectionTester = container.aiConnectionTester
                    )
                )
                val settings by aiSettingsViewModel.settings.collectAsStateWithLifecycle()
                val testingProviders by aiSettingsViewModel.testingProviders.collectAsStateWithLifecycle()
                val generationPreviews by aiSettingsViewModel.generationPreviews.collectAsStateWithLifecycle()
                val feedback by aiSettingsViewModel.feedbackMessage.collectAsStateWithLifecycle()

                AiProviderSettingsScreen(
                    settings = settings,
                    testingProviders = testingProviders,
                    generationPreviews = generationPreviews,
                    isKeystoreActive = aiSettingsViewModel.isAndroidKeystoreActive,
                    feedbackMessage = feedback,
                    onBack = { navController.popBackStack() },
                    onSaveApiKey = aiSettingsViewModel::saveApiKey,
                    onTestProvider = aiSettingsViewModel::testProvider,
                    onSelectPrimaryProvider = aiSettingsViewModel::selectPrimaryProvider,
                    onSelectBackupProvider = aiSettingsViewModel::selectBackupProvider,
                    onSetFreeOnlyMode = aiSettingsViewModel::setFreeOnlyMode,
                    onSetAllowBackupFallback = aiSettingsViewModel::setAllowBackupFallback,
                    onClearFeedback = aiSettingsViewModel::clearFeedback
                )
            }

            composable(
                route = Routes.PREVIEW,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: 0L
                val previewViewModel: PreviewViewModel = viewModel(
                    factory = PreviewViewModel.Factory(
                        projectId = projectId,
                        projectRepository = container.storyProjectRepository,
                        generateStoryUseCase = container.generateStoryUseCase
                    )
                )
                val project by previewViewModel.project.collectAsStateWithLifecycle()
                val actionState by previewViewModel.actionState.collectAsStateWithLifecycle()

                StoryPreviewScreen(
                    project = project,
                    actionState = actionState,
                    onBack = { navController.popBackStack() },
                    onEditStory = { newTitle, newStoryText, newMasterChar ->
                        val current = project
                        previewViewModel.updateStoryText(newTitle, newStoryText)
                        if (current != null && newMasterChar != current.masterCharacterDescription) {
                            previewViewModel.updateMasterCharacter(newMasterChar)
                        }
                    },
                    onUpdateScene = previewViewModel::updateScene,
                    onRegenerate = { forceDemo -> previewViewModel.regenerateStory(forceDemo) },
                    onContinueToImageGeneration = {
                        previewViewModel.markReadyForImageGeneration {
                            navController.navigate(Routes.imageGallery(projectId))
                        }
                    },
                    onClearMessages = previewViewModel::clearMessages
                )
            }

            composable(
                route = Routes.IMAGE_GALLERY,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: 0L
                val galleryViewModel: ImageGalleryViewModel = viewModel(
                    factory = ImageGalleryViewModel.Factory(
                        projectId = projectId,
                        appContext = container.appContext,
                        projectRepository = container.storyProjectRepository,
                        settingsRepository = container.settingsRepository,
                        imageRouter = container.imageGenerationRouter
                    )
                )
                val project by galleryViewModel.project.collectAsStateWithLifecycle()
                val settings by galleryViewModel.settings.collectAsStateWithLifecycle()
                val uiState by galleryViewModel.uiState.collectAsStateWithLifecycle()

                ImageGalleryScreen(
                    project = project,
                    settings = settings,
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSelectProvider = galleryViewModel::selectImageProvider,
                    onGenerateAllMissing = { galleryViewModel.generateAllMissingImages(forceRegenerateAll = false) },
                    onRegenerateScene = galleryViewModel::generateOrRegenerateScene,
                    onUploadSceneImage = galleryViewModel::uploadManualImage,
                    onSetReferenceImage = galleryViewModel::setReferenceImage,
                    onToggleApprove = galleryViewModel::toggleSceneApproval,
                    onApproveAllReady = galleryViewModel::approveAllGeneratedImages,
                    onUpdateCharacterProfile = galleryViewModel::updateMasterCharacterProfile,
                    onContinueToVoiceover = {
                        navController.navigate(Routes.voiceover(projectId))
                    },
                    onClearMessages = galleryViewModel::clearMessages
                )
            }

            composable(
                route = Routes.VOICEOVER,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: 0L
                val voiceoverViewModel: VoiceoverViewModel = viewModel(
                    factory = VoiceoverViewModel.Factory(
                        projectId = projectId,
                        projectRepository = container.storyProjectRepository,
                        settingsRepository = container.settingsRepository,
                        voiceoverProvider = container.voiceoverProvider
                    )
                )
                val project by voiceoverViewModel.project.collectAsStateWithLifecycle()
                val uiState by voiceoverViewModel.uiState.collectAsStateWithLifecycle()
                val playbackState by voiceoverViewModel.playbackState.collectAsStateWithLifecycle()

                VoiceoverScreen(
                    project = project,
                    uiState = uiState,
                    playbackState = playbackState,
                    onBack = {
                        voiceoverViewModel.stopPlayback()
                        navController.popBackStack()
                    },
                    onSelectVoice = voiceoverViewModel::selectVoice,
                    onSpeedChange = voiceoverViewModel::setSpeakingSpeed,
                    onGenerateAllVoices = { voiceoverViewModel.generateAllVoices(forceRegenerateAll = false) },
                    onGenerateSceneVoice = voiceoverViewModel::generateOrRegenerateSceneVoice,
                    onUpdateSceneNarration = voiceoverViewModel::updateSceneNarration,
                    onPlayPauseScene = voiceoverViewModel::togglePlayPause,
                    onReplayScene = voiceoverViewModel::replayScene,
                    onContinueToRoadmap = {
                        voiceoverViewModel.stopPlayback()
                        navController.navigate(Routes.roadmap(projectId))
                    },
                    onClearMessages = voiceoverViewModel::clearMessages
                )
            }

            composable(
                route = Routes.ROADMAP,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: 0L
                val exportViewModel: VideoExportViewModel = viewModel(
                    factory = VideoExportViewModel.Factory(
                        projectId = projectId,
                        appContext = container.appContext,
                        projectRepository = container.storyProjectRepository,
                        videoRenderer = container.storyVideoRenderer
                    )
                )
                val project by exportViewModel.project.collectAsStateWithLifecycle()
                val exportUiState by exportViewModel.uiState.collectAsStateWithLifecycle()

                NextStageRoadmapScreen(
                    project = project,
                    uiState = exportUiState,
                    onBackToPreview = { navController.popBackStack() },
                    onBackToHome = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    },
                    onToggleSubtitles = exportViewModel::setIncludeSubtitles,
                    onStartRender = exportViewModel::startVideoRender,
                    onCancelRender = exportViewModel::cancelVideoRender,
                    onExportVideoToUri = exportViewModel::exportVideoToUri,
                    onClearMessages = exportViewModel::clearMessages
                )
            }
        }
    }
}
