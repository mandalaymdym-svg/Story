package com.aistorystudio.app.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.StoryScene
import org.koin.androidx.compose.koinViewModel

@Composable
fun StoryEditorScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenImages: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenVideoEditor: () -> Unit,
    viewModel: StoryEditorViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val project = state.project

    var fullStoryDraft by remember(project?.id, project?.fullStory) { mutableStateOf(project?.fullStory.orEmpty()) }
    var summaryDraft by remember(project?.id, project?.storySummary) { mutableStateOf(project?.storySummary.orEmpty()) }
    var editingScene by remember { mutableStateOf<StoryScene?>(null) }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = project?.title ?: "ဇာတ်ညွှန်း ပြင်ဆင်ရန်",
                subtitle = "ဇာတ်လမ်း • အခန်းခွဲ • ပုံကြမ်းနှင့် အသံ ပြင်ဆင်မည်",
                onBack = onBack,
                actions = {
                    IconButton(onClick = viewModel::addBlankScene, modifier = Modifier.testTag("editor_add_scene")) {
                        Icon(Icons.Outlined.Add, contentDescription = "အခန်းထည့်မည်", tint = StudioColors.PrimaryGold)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("story_editor_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.statusMessageMy?.let { msg -> item { StudioBannerMessage(msg, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { err -> item { StudioBannerMessage(err, isError = true, onDismiss = viewModel::dismissMessages) } }

            if (state.hasUnsavedFullStory) {
                item {
                    StudioBannerMessage(
                        messageMy = "သိမ်းဆည်းမထားသေးသော ပုံပြင်ပြင်ဆင်မှုများ ရှိနေပါသည်။",
                        isWarning = true
                    )
                }
            }

            state.activeStage?.let { stage ->
                item {
                    StudioCard(borderColor = StudioColors.PrimaryGold) {
                        Text(stage.titleMy, style = MaterialTheme.typography.titleMedium, color = StudioColors.PrimaryGold)
                        Text(stage.detailMy, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = StudioColors.PrimaryGold)
                    }
                }
            }

            // Pipeline Shortcuts
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton("ဇာတ်ကောင်", onOpenCharacters, modifier = Modifier.weight(1f))
                    StudioOutlinedButton("ပုံများ", onOpenImages, modifier = Modifier.weight(1f))
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton("မြန်မာအသံ", onOpenVoice, modifier = Modifier.weight(1f))
                    StudioOutlinedButton("Video Editor", onOpenVideoEditor, modifier = Modifier.weight(1f))
                }
            }

            // AI Story Generation & One-Tap Auto-Produce Controls
            item {
                StudioCard {
                    Text("ဇာတ်တော် Script နှင့် အလိုအလျောက် ပြင်ဆင်မှု", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "လက်ရှိ: ${project?.scenes?.size ?: 0} ခန်း • ${project?.characters?.size ?: 0} ဇာတ်ကောင် • ခန့်မှန်း ${project?.totalEstimatedSceneDurationSeconds ?: 0}s",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!project?.scenes.isNullOrEmpty()) {
                        StudioGoldButton(
                            text = "ပုံကြမ်း • အသံ • စာတန်းထိုး တစ်ခါတည်းပြင်ဆင်မည်",
                            onClick = { viewModel.autoProduceVideoAssets(fullStoryDraft, summaryDraft) },
                            loading = state.isGenerating,
                            icon = Icons.Outlined.MovieCreation,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "editor_auto_produce_button"
                        )
                    }
                    StudioOutlinedButton(
                        text = "AI ဖြင့် Script အသစ်ပြန်ထုတ်မည်",
                        onClick = { viewModel.generateFullStory(overrideProvider = null, preserveApproved = true) },
                        enabled = !state.isGenerating,
                        icon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "editor_regenerate_story_button"
                    )
                    StudioOutlinedButton(
                        text = "ဇာတ်ကောင် စာရင်း ပြန်ထုတ်မည်",
                        onClick = viewModel::regenerateCharacters,
                        enabled = !state.isGenerating,
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Full Story & Summary Editor
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ပုံပြင်အပြည့်အစုံ", style = MaterialTheme.typography.titleMedium)
                        StatusBadge(
                            text = if (project?.isStoryApproved == true) "အတည်ပြုပြီး" else "မူကြမ်း",
                            color = if (project?.isStoryApproved == true) StudioColors.SuccessGreen else StudioColors.SecondaryGold
                        )
                    }
                    OutlinedTextField(
                        value = summaryDraft,
                        onValueChange = {
                            summaryDraft = it
                            viewModel.markUnsavedChanges(true)
                        },
                        label = { Text("အကျဉ်းချုပ်") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fullStoryDraft,
                        onValueChange = {
                            fullStoryDraft = it
                            viewModel.markUnsavedChanges(true)
                        },
                        label = { Text("ဇာတ်လမ်းစာသား") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioGoldButton(
                            text = "သိမ်းဆည်းမည်",
                            onClick = { viewModel.saveFullStory(fullStoryDraft, summaryDraft) },
                            icon = Icons.Outlined.Save,
                            modifier = Modifier.weight(1f)
                        )
                        StudioOutlinedButton(
                            text = if (project?.isStoryApproved == true) "Unapprove" else "Approve",
                            onClick = { viewModel.approveWholeStory(project?.isStoryApproved != true) },
                            icon = Icons.Outlined.CheckCircle
                        )
                    }
                }
            }

            // Scenes List
            item {
                Text("ဇာတ်ဝင်ခန်းများ (${project?.scenes?.size ?: 0})", style = MaterialTheme.typography.titleLarge)
            }

            val scenes = project?.scenes.orEmpty().sortedBy { it.sceneNumber }
            items(scenes, key = { it.id }) { scene ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("အခန်း ${scene.sceneNumber}: ${scene.title}", style = MaterialTheme.typography.titleMedium)
                            Text("${scene.estimatedDurationSeconds}s • ${scene.sceneStatus.displayLabelMy}", style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryGold)
                        }
                        Row {
                            IconButton(onClick = { viewModel.moveScene(scene.id, moveUp = true) }) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "အပေါ်ရွှေ့", tint = StudioColors.PrimaryGold)
                            }
                            IconButton(onClick = { viewModel.moveScene(scene.id, moveUp = false) }) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "အောက်ရွှေ့", tint = StudioColors.PrimaryGold)
                            }
                        }
                    }
                    Text(scene.narration.ifBlank { "(Narration မရှိသေးပါ)" }, style = MaterialTheme.typography.bodyMedium, color = StudioColors.PrimaryText)
                    if (scene.imagePrompt.isNotBlank()) {
                        Text("Prompt: ${scene.imagePrompt}", style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioOutlinedButton("ပြင်မည်", { editingScene = scene }, modifier = Modifier.weight(1f))
                        StudioOutlinedButton(
                            if (scene.isApproved) "Approved" else "Approve",
                            { viewModel.toggleSceneApproval(scene) },
                            borderColor = if (scene.isApproved) StudioColors.SuccessGreen else StudioColors.SecondaryGold
                        )
                        IconButton(onClick = { viewModel.regenerateSingleScene(scene) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "ပြန်ထုတ်မည်", tint = StudioColors.PrimaryGold)
                        }
                        IconButton(onClick = { viewModel.deleteScene(scene.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "ဖျက်မည်", tint = StudioColors.DangerRed)
                        }
                    }
                }
            }
        }
    }

    editingScene?.let { scene ->
        var titleDraft by remember(scene) { mutableStateOf(scene.title) }
        var narrationDraft by remember(scene) { mutableStateOf(scene.narration) }
        var promptDraft by remember(scene) { mutableStateOf(scene.imagePrompt) }
        var durationDraft by remember(scene) { mutableStateOf(scene.estimatedDurationSeconds.toString()) }

        AlertDialog(
            onDismissRequest = { editingScene = null },
            containerColor = StudioColors.CardSurface,
            title = { Text("အခန်း ${scene.sceneNumber} ပြင်ဆင်မည်") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = { Text("ခေါင်းစဉ်") })
                    OutlinedTextField(value = narrationDraft, onValueChange = { narrationDraft = it }, label = { Text("Narration (မြန်မာ)") }, minLines = 3)
                    OutlinedTextField(value = promptDraft, onValueChange = { promptDraft = it }, label = { Text("Image Prompt (English)") }, minLines = 3)
                    OutlinedTextField(value = durationDraft, onValueChange = { durationDraft = it }, label = { Text("ကြာချိန် (စက္ကန့်)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val dur = durationDraft.toIntOrNull()?.coerceIn(2, 60) ?: scene.estimatedDurationSeconds
                    viewModel.saveScene(
                        scene.copy(
                            title = titleDraft.trim(),
                            narration = narrationDraft.trim(),
                            imagePrompt = promptDraft.trim(),
                            estimatedDurationSeconds = dur
                        )
                    )
                    editingScene = null
                }) { Text("သိမ်းမည်", color = StudioColors.PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { editingScene = null }) { Text("ပယ်ဖျက်", color = StudioColors.SecondaryText) }
            }
        )
    }
}
