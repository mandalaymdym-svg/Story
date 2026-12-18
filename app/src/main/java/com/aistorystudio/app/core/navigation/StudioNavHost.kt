package com.aistorystudio.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.aistorystudio.app.feature.characters.CharacterStudioScreen
import com.aistorystudio.app.feature.create.CreateProjectScreen
import com.aistorystudio.app.feature.editor.StoryEditorScreen
import com.aistorystudio.app.feature.home.HomeScreen
import com.aistorystudio.app.feature.images.ImageStudioScreen
import com.aistorystudio.app.feature.projects.ProjectsScreen
import com.aistorystudio.app.feature.settings.SettingsScreen
import com.aistorystudio.app.feature.story.AiStudioHubScreen
import com.aistorystudio.app.feature.videoeditor.ExportStudioScreen
import com.aistorystudio.app.feature.videoeditor.VideoEditorScreen
import com.aistorystudio.app.feature.voice.AudioStudioScreen

fun NavHostController.navigateTopLevel(destination: StudioDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun StudioNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = StudioDestination.Home.route,
        modifier = modifier
    ) {
        composable(StudioDestination.Home.route) {
            HomeScreen(
                onCreateClick = { navController.navigateTopLevel(StudioDestination.Create) },
                onProjectsClick = { navController.navigateTopLevel(StudioDestination.Projects) },
                onAiStudioClick = { navController.navigateTopLevel(StudioDestination.AiStudio) },
                onSettingsClick = { navController.navigateTopLevel(StudioDestination.Settings) },
                onOpenProject = { projectId ->
                    navController.navigate(StudioDestination.StoryEditor.createRoute(projectId))
                }
            )
        }

        composable(StudioDestination.Projects.route) {
            ProjectsScreen(
                onCreateNew = { navController.navigateTopLevel(StudioDestination.Create) },
                onOpenEditor = { projectId ->
                    navController.navigate(StudioDestination.StoryEditor.createRoute(projectId))
                },
                onOpenVideoEditor = { projectId ->
                    navController.navigate(StudioDestination.VideoEditor.createRoute(projectId))
                }
            )
        }

        composable(StudioDestination.Create.route) {
            CreateProjectScreen(
                onOpenStoryEditor = { projectId ->
                    navController.navigate(StudioDestination.StoryEditor.createRoute(projectId))
                }
            )
        }

        composable(StudioDestination.AiStudio.route) {
            AiStudioHubScreen(
                onCreateNew = { navController.navigateTopLevel(StudioDestination.Create) },
                onOpenStoryEditor = { projectId ->
                    navController.navigate(StudioDestination.StoryEditor.createRoute(projectId))
                },
                onOpenCharacters = { projectId ->
                    navController.navigate(StudioDestination.CharacterStudio.createRoute(projectId))
                },
                onOpenImages = { projectId ->
                    navController.navigate(StudioDestination.ImageStudio.createRoute(projectId))
                },
                onOpenVoice = { projectId ->
                    navController.navigate(StudioDestination.VoiceStudio.createRoute(projectId))
                },
                onOpenVideoEditor = { projectId ->
                    navController.navigate(StudioDestination.VideoEditor.createRoute(projectId))
                },
                onOpenExport = { projectId ->
                    navController.navigate(StudioDestination.ExportStudio.createRoute(projectId))
                }
            )
        }

        composable(StudioDestination.Settings.route) {
            SettingsScreen()
        }

        composable(
            route = StudioDestination.StoryEditor.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            StoryEditorScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenCharacters = {
                    navController.navigate(StudioDestination.CharacterStudio.createRoute(projectId))
                },
                onOpenImages = {
                    navController.navigate(StudioDestination.ImageStudio.createRoute(projectId))
                },
                onOpenVoice = {
                    navController.navigate(StudioDestination.VoiceStudio.createRoute(projectId))
                },
                onOpenVideoEditor = {
                    navController.navigate(StudioDestination.VideoEditor.createRoute(projectId))
                }
            )
        }

        composable(
            route = StudioDestination.CharacterStudio.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            CharacterStudioScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenImageStudio = {
                    navController.navigate(StudioDestination.ImageStudio.createRoute(projectId))
                }
            )
        }

        composable(
            route = StudioDestination.ImageStudio.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            ImageStudioScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenVoiceStudio = {
                    navController.navigate(StudioDestination.VoiceStudio.createRoute(projectId))
                }
            )
        }

        composable(
            route = StudioDestination.VoiceStudio.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            AudioStudioScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenVideoEditor = {
                    navController.navigate(StudioDestination.VideoEditor.createRoute(projectId))
                }
            )
        }

        composable(
            route = StudioDestination.VideoEditor.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            VideoEditorScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenExport = {
                    navController.navigate(StudioDestination.ExportStudio.createRoute(projectId))
                }
            )
        }

        composable(
            route = StudioDestination.ExportStudio.route,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: return@composable
            ExportStudioScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
