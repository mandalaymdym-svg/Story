package com.aistorystudio.app.core.navigation

sealed class StudioDestination(val route: String) {
    // 5 Primary Bottom Navigation Tabs
    data object Home : StudioDestination("home")
    data object Projects : StudioDestination("projects")
    data object Create : StudioDestination("create")
    data object AiStudio : StudioDestination("ai_studio")
    data object Settings : StudioDestination("settings")

    // Project Production Sub-Routes
    data object StoryEditor : StudioDestination("story_editor/{projectId}") {
        fun createRoute(projectId: Long) = "story_editor/$projectId"
    }

    data object CharacterStudio : StudioDestination("character_studio/{projectId}") {
        fun createRoute(projectId: Long) = "character_studio/$projectId"
    }

    data object ImageStudio : StudioDestination("image_studio/{projectId}") {
        fun createRoute(projectId: Long) = "image_studio/$projectId"
    }

    data object VoiceStudio : StudioDestination("voice_studio/{projectId}") {
        fun createRoute(projectId: Long) = "voice_studio/$projectId"
    }

    data object VideoEditor : StudioDestination("video_editor/{projectId}") {
        fun createRoute(projectId: Long) = "video_editor/$projectId"
    }

    data object ExportStudio : StudioDestination("export_studio/{projectId}") {
        fun createRoute(projectId: Long) = "export_studio/$projectId"
    }
}
