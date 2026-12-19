package com.aistorystudio.app.feature.voice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.aistorystudio.app.domain.model.AudioJobStatus
import com.aistorystudio.app.domain.model.AudioTrackType
import com.aistorystudio.app.domain.model.SfxCategory
import org.koin.androidx.compose.koinViewModel

@Composable
fun AudioStudioScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenVideoEditor: () -> Unit,
    viewModel: AudioStudioViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val bgmPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importBgm(uri, "Background Music")
    }
    val sfxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importSfx(uri, "Sound Effect", SfxCategory.CINEMATIC)
    }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "Myanmar Voice & Audio Studio",
                subtitle = "Nara Mini V1 မြန်မာ Voiceover နှင့် နောက်ခံတေးသံ",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("audio_studio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.messageMy?.let { item { StudioBannerMessage(it, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { item { StudioBannerMessage(it, isError = true, onDismiss = viewModel::dismissMessages) } }

            // Nara Mini V1 Controls
            item {
                StudioCard(borderColor = StudioColors.PrimaryGold) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Nara Mini V1 (YeeNyunn/nara-mini-v1)", style = MaterialTheme.typography.titleMedium)
                            Text("Official Space Gradio API discovery ဖြင့် ချိတ်ဆက်ထားသည်", style = MaterialTheme.typography.labelSmall)
                        }
                        StatusBadge(
                            text = when (state.availability?.isAvailable) {
                                true -> "Online"
                                false -> "Unavailable"
                                null -> "Not Checked"
                            },
                            color = when (state.availability?.isAvailable) {
                                true -> StudioColors.SuccessGreen
                                false -> StudioColors.DangerRed
                                null -> StudioColors.SecondaryText
                            }
                        )
                    }
                    StudioOutlinedButton(
                        text = if (state.isCheckingAvailability) "စစ်ဆေးနေသည်..." else "Space & Gradio Schema စစ်ဆေးမည်",
                        onClick = viewModel::checkNaraMiniAvailability,
                        enabled = !state.isCheckingAvailability,
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("အသံရွေးချယ်မှု (Voices)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.voices.forEach { v ->
                            FilterChip(
                                selected = state.selectedVoiceId == v.voiceId,
                                onClick = { viewModel.selectVoice(v.voiceId) },
                                label = { Text(v.displayName) }
                            )
                        }
                    }
                    Text("စကားပြောနှုန်း: ${String.format(java.util.Locale.US, "%.2fx", state.speakingRate)}", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = state.speakingRate,
                        onValueChange = viewModel::updateSpeakingRate,
                        valueRange = 0.7f..1.4f
                    )
                    StudioGoldButton(
                        text = "Pending Scene အားလုံး အသံထုတ်မည်",
                        onClick = viewModel::generateAllPendingSpeech,
                        icon = Icons.Outlined.GraphicEq,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Per-scene narration audio cards
            val scenes = state.project?.scenes.orEmpty().sortedBy { it.sceneNumber }
            items(scenes, key = { it.id }) { scene ->
                val audio = state.sceneAudios.firstOrNull { it.sceneId == scene.id && it.isPrimary }
                    ?: state.sceneAudios.firstOrNull { it.sceneId == scene.id }
                val activeJob = state.jobs.firstOrNull {
                    it.sceneId == scene.id && (it.status == AudioJobStatus.PENDING || it.status == AudioJobStatus.RUNNING)
                }
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("အခန်း ${scene.sceneNumber}: ${scene.title}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusBadge(
                            text = when {
                                activeJob != null -> activeJob.status.displayLabelMy
                                audio?.isApproved == true -> "Approved"
                                audio != null -> StudioAudioStorage.formatDurationMs(audio.actualDurationMs)
                                else -> "No Audio"
                            },
                            color = if (audio?.isApproved == true) StudioColors.SuccessGreen else StudioColors.SecondaryGold
                        )
                    }
                    Text(scene.narration, style = MaterialTheme.typography.bodyMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (audio != null) {
                            val isPlayingThis = state.playback.activePath == audio.localAudioPath && state.playback.isPlaying
                            StudioOutlinedButton(
                                text = if (isPlayingThis) "Pause" else "Play",
                                onClick = { viewModel.togglePlayback(audio.localAudioPath, audio.volume) },
                                icon = if (isPlayingThis) Icons.Outlined.Pause else Icons.Outlined.PlayArrow
                            )
                            if (!audio.isApproved) {
                                StudioOutlinedButton(
                                    text = "Approve",
                                    onClick = { viewModel.approveAudio(scene.id, audio.id) },
                                    icon = Icons.Outlined.CheckCircle
                                )
                            }
                        }
                        StudioGoldButton(
                            text = if (audio == null) "Generate" else "Regen",
                            onClick = { viewModel.generateSceneSpeech(scene.id, confirmOverwrite = true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Music & SFX Studio
            item {
                StudioCard {
                    Text("Background Music & Sound Effects Mixer", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Narration အသံကို အဓိကထားပြီး BGM Volume ကို အလိုအလျောက် နိမ့်ထားပေးပါသည်။",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioOutlinedButton(
                            text = "+ BGM ထည့်မည်",
                            onClick = { bgmPicker.launch(arrayOf("audio/*")) },
                            icon = Icons.Outlined.LibraryMusic,
                            modifier = Modifier.weight(1f)
                        )
                        StudioOutlinedButton(
                            text = "+ SFX ထည့်မည်",
                            onClick = { sfxPicker.launch(arrayOf("audio/*")) },
                            icon = Icons.Outlined.GraphicEq,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    state.audioTracks.forEach { track ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${track.trackType.name}: ${track.displayName}", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${StudioAudioStorage.formatDurationMs(track.durationMs)} • Vol ${(track.volume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Slider(
                                    value = track.volume,
                                    onValueChange = { viewModel.updateTrack(track.copy(volume = it)) },
                                    valueRange = 0f..(if (track.trackType == AudioTrackType.BGM) 0.45f else 1.0f)
                                )
                            }
                            IconButton(onClick = { viewModel.deleteTrack(track.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "ဖျက်မည်", tint = StudioColors.DangerRed)
                            }
                        }
                    }
                }
            }

            item {
                StudioGoldButton(
                    text = "Video Timeline & Subtitles သို့ ဆက်သွားမည် →",
                    onClick = onOpenVideoEditor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
