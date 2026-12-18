package com.aistorystudio.app.feature.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.ColorEffectPreset
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.TransitionPreset
import org.koin.androidx.compose.koinViewModel

@Composable
fun VideoEditorScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenExport: () -> Unit,
    viewModel: VideoEditorViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "Video Timeline & Subtitles",
                subtitle = "စုစုပေါင်း ${StudioAudioStorage.formatDurationMs(state.totalDurationMs)} • 9:16 • 30 FPS",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("video_editor_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.messageMy?.let { item { StudioBannerMessage(it, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { item { StudioBannerMessage(it, isError = true, onDismiss = viewModel::dismissMessages) } }

            item {
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioOutlinedButton(
                            text = "Timeline ပြန်ချိန်မည်",
                            onClick = viewModel::syncTimeline,
                            icon = Icons.Outlined.Refresh,
                            modifier = Modifier.weight(1f)
                        )
                        StudioGoldButton(
                            text = "Auto Subtitles",
                            onClick = viewModel::generateSubtitles,
                            icon = Icons.Outlined.Subtitles,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Color Grading Preset", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ColorEffectPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.renderPreset.colorPreset == preset,
                                onClick = { viewModel.selectColorPreset(preset) },
                                label = { Text(preset.displayNameMy) }
                            )
                        }
                    }
                    Text("Motion Preset (Apply All)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotionPreset.entries.take(5).forEach { m ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.applyMotionToAll(m) },
                                label = { Text(m.displayNameMy) }
                            )
                        }
                    }
                    Text("Transition Preset (Apply All)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransitionPreset.entries.forEach { t ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.applyTransitionToAll(t) },
                                label = { Text(t.displayNameMy) }
                            )
                        }
                    }
                }
            }

            item { Text("Timeline Scenes (${state.timeline.size})", style = MaterialTheme.typography.titleLarge) }
            items(state.timeline, key = { it.sceneId }) { item ->
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("အခန်း ${item.sceneOrder}: ${item.sceneTitle}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusBadge(
                            text = "${StudioAudioStorage.formatDurationMs(item.durationMs)}",
                            color = StudioColors.PrimaryGold
                        )
                    }
                    Text(
                        "${item.startMs / 1000.0}s → ${item.endMs / 1000.0}s • ${item.motionPreset.displayNameMy} • ${item.transitionIn.displayNameMy}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "ပုံ: ${if (item.imagePath != null) "အသင့်ရှိ" else "မရှိသေး"} • အသံ: ${if (item.audioPath != null) "အသင့်ရှိ" else "မရှိသေး"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryGold
                    )
                }
            }

            item { Text("မြန်မာ Unicode Subtitles (${state.subtitles.size})", style = MaterialTheme.typography.titleLarge) }
            items(state.subtitles, key = { it.id }) { sub ->
                var draft by remember(sub.id, sub.text) { mutableStateOf(sub.text) }
                StudioCard {
                    Text(
                        "${sub.startMs / 1000.0}s – ${sub.endMs / 1000.0}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryGold
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it
                            viewModel.updateSubtitleText(sub, it)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                StudioGoldButton(
                    text = "MP4 Render & Export Studio သို့ ဆက်သွားမည် →",
                    onClick = onOpenExport,
                    icon = Icons.Outlined.VideoFile,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
