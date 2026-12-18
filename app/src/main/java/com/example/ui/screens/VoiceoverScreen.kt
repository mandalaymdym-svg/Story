package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.MediaGenerationStatus
import com.example.domain.NaraVoiceOption
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.presentation.VoiceoverUiState
import com.example.ui.components.BurmeseErrorCard
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.components.SkySelectionChip
import com.example.ui.theme.AmberDemoBg
import com.example.ui.theme.AmberDemoText
import com.example.ui.theme.EmeraldRealBg
import com.example.ui.theme.EmeraldRealText
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint
import com.example.utils.AudioPlaybackState
import com.example.utils.ProjectMediaStorage
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceoverScreen(
    project: StoryProject?,
    uiState: VoiceoverUiState,
    playbackState: AudioPlaybackState,
    onBack: () -> Unit,
    onSelectVoice: (NaraVoiceOption) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onGenerateAllVoices: () -> Unit,
    onGenerateSceneVoice: (StoryScene) -> Unit,
    onUpdateSceneNarration: (StoryScene, String) -> Unit,
    onPlayPauseScene: (StoryScene) -> Unit,
    onReplayScene: (StoryScene) -> Unit,
    onContinueToRoadmap: () -> Unit,
    onClearMessages: () -> Unit
) {
    BackHandler(onBack = onBack)

    var editingNarrationScene by remember { mutableStateOf<StoryScene?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.infoMessageMy, playbackState.errorMessage) {
        val msg = uiState.infoMessageMy ?: playbackState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearMessages()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.voiceover_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (project != null) {
                            Text(
                                text = "${project.generatedAudioCount} / ${project.scenes.size} ခန်း အသံသွင်းပြီး • ${ProjectMediaStorage.formatDurationMs(project.totalAudioDurationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyPrimary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("voiceover_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "နောက်သို့"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (project != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, OutlineHairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!project.allVoicesGenerated) {
                            Text(
                                text = "အခန်းအားလုံး (${project.scenes.size} ခန်း) အတွက် Voiceover အသံဖိုင်ထုတ်လုပ်ပြီးမှ နောက်တစ်ဆင့်သို့ ဆက်သွားနိုင်ပါသည်။",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SkyPrimaryButton(
                            text = "ဗီဒီယို Render ရန် အဆင်သင့်ဖြစ်မှုကြည့်မည်",
                            enabled = project.allVoicesGenerated && !uiState.isBatchGenerating,
                            onClick = onContinueToRoadmap,
                            testTag = "continue_roadmap_button",
                            modifier = Modifier.widthIn(max = 600.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (project == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SkyPrimary)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Nara Mini V1 Voice Selection & Speed Control
                    item {
                        Surface(
                            color = SkySurfaceTint,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = SkyPrimary
                                    )
                                    Column {
                                        Text(
                                            text = "Nara Mini V1 — မြန်မာ AI ပုံပြင်ပြောသံ",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "YeeNyunn/nara-mini-v1 (Free Gradio Space)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.capabilities.availableVoices.forEach { voice ->
                                        SkySelectionChip(
                                            label = voice.displayNameMy,
                                            selected = uiState.selectedVoice == voice,
                                            onClick = { onSelectVoice(voice) },
                                            testTag = "voice_chip_${voice.voiceId}"
                                        )
                                    }
                                }

                                Text(
                                    text = uiState.selectedVoice.toneDescriptionMy,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Speaking Speed Slider
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "စကားပြောနှုန်း (Speaking Speed)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.2fx", uiState.speakingSpeed),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SkyPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = uiState.speakingSpeed,
                                        onValueChange = onSpeedChange,
                                        valueRange = 0.8f..1.4f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = SkyPrimary,
                                            activeTrackColor = SkyPrimary
                                        ),
                                        modifier = Modifier.testTag("speaking_speed_slider")
                                    )
                                    Text(
                                        text = if (uiState.capabilities.supportsServerSpeed) {
                                            "Nara TTS Server Schema မှ Speed Parameter ကို တိုက်ရိုက်ပံ့ပိုးပါသည်။"
                                        } else {
                                            "Nara Space Schema တွင် Server Speed မပါဝင်သော်လည်း Preview Playback တွင် စကားပြောနှုန်းကို ချိန်ညှိနားထောင်နိုင်ပါသည်။"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (uiState.isBatchGenerating) {
                                    val fraction = if (uiState.totalScenesInBatch > 0) {
                                        uiState.currentSceneIndex.toFloat() / uiState.totalScenesInBatch.toFloat()
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = SkyPrimary,
                                        trackColor = SkyContainer
                                    )
                                }

                                if (!uiState.statusBannerMy.isNullOrBlank()) {
                                    Text(
                                        text = uiState.statusBannerMy,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkyPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("voice_batch_status_text")
                                    )
                                }

                                SkyPrimaryButton(
                                    text = if (uiState.isBatchGenerating) {
                                        "အသံသွင်းနေသည်..."
                                    } else {
                                        "အခန်းအားလုံး အသံသွင်းမည်"
                                    },
                                    enabled = !uiState.isBatchGenerating,
                                    onClick = onGenerateAllVoices,
                                    testTag = "generate_all_voices_button",
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.GraphicEq,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Burmese Error Card
                    if (!uiState.errorMessageMy.isNullOrBlank()) {
                        item {
                            BurmeseErrorCard(
                                message = uiState.errorMessageMy,
                                canTryDemo = false,
                                retryAfterSeconds = uiState.retryAfterSeconds,
                                onTryDemo = {},
                                onDismiss = onClearMessages
                            )
                        }
                    }

                    // Scene Voiceover Cards
                    items(
                        items = project.scenes,
                        key = { it.id.takeIf { id -> id > 0 } ?: it.sceneNumber.toLong() }
                    ) { scene ->
                        val isGeneratingThisScene = uiState.activeSceneIds.contains(scene.id) ||
                            scene.voiceStatus == MediaGenerationStatus.GENERATING
                        val isPlayingThisScene = playbackState.activeSceneId == scene.id && playbackState.isPlaying
                        val isActiveThisScene = playbackState.activeSceneId == scene.id

                        SceneVoiceoverCard(
                            scene = scene,
                            isGenerating = isGeneratingThisScene,
                            isPlaying = isPlayingThisScene,
                            playbackPositionMs = if (isActiveThisScene) playbackState.positionMs else 0L,
                            playbackDurationMs = if (isActiveThisScene && playbackState.durationMs > 0L) {
                                playbackState.durationMs
                            } else {
                                scene.audioDurationMs
                            },
                            onPlayPauseClick = { onPlayPauseScene(scene) },
                            onReplayClick = { onReplayScene(scene) },
                            onRegenerateVoiceClick = { onGenerateSceneVoice(scene) },
                            onEditNarrationClick = { editingNarrationScene = scene }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(10.dp)) }
                }
            }
        }
    }

    editingNarrationScene?.let { scene ->
        EditNarrationDialog(
            scene = scene,
            onDismiss = { editingNarrationScene = null },
            onSave = { updatedText ->
                onUpdateSceneNarration(scene, updatedText)
                editingNarrationScene = null
            }
        )
    }
}

@Composable
private fun SceneVoiceoverCard(
    scene: StoryScene,
    isGenerating: Boolean,
    isPlaying: Boolean,
    playbackPositionMs: Long,
    playbackDurationMs: Long,
    onPlayPauseClick: () -> Unit,
    onReplayClick: () -> Unit,
    onRegenerateVoiceClick: () -> Unit,
    onEditNarrationClick: () -> Unit
) {
    val audioFile = scene.audioFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_scene_card_${scene.sceneNumber}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (scene.hasValidAudio) 1.3.dp else 1.dp,
            color = if (scene.hasValidAudio) SkyPrimary.copy(alpha = 0.4f) else OutlineHairline
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = SkyContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${scene.sceneNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                color = SkyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column {
                        Text(
                            text = scene.sceneTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val durationText = if (scene.audioDurationMs > 0L) {
                            "အသံကြာချိန်: ${ProjectMediaStorage.formatDurationMs(scene.audioDurationMs)}"
                        } else {
                            "ခန့်မှန်းချိန်: ${scene.estimatedDurationSeconds} စက္ကန့်"
                        }
                        Text(
                            text = durationText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VoiceStatusPill(
                    status = if (isGenerating) MediaGenerationStatus.GENERATING else scene.voiceStatus
                )
            }

            // Narration Text Preview + Edit
            Surface(
                color = SkySurfaceTint,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = scene.narrationText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onEditNarrationClick,
                        modifier = Modifier.testTag("edit_narration_${scene.sceneNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "စာသားပြင်မည်",
                            tint = SkyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Audio Player Controls when valid file exists
            if (audioFile != null && scene.audioDurationMs > 0L) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onPlayPauseClick,
                                modifier = Modifier.testTag("play_pause_voice_${scene.sceneNumber}")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "ရပ်နားမည်" else "နားထောင်မည်",
                                    tint = SkyPrimary
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                val progress = if (playbackDurationMs > 0L) {
                                    (playbackPositionMs.toFloat() / playbackDurationMs.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = SkyPrimary,
                                    trackColor = SkyContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${audioFile.name} • ${NaraVoiceOption.fromIdOrDefault(scene.voiceId).displayNameMy}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ProjectMediaStorage.formatDurationMs(playbackDurationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            IconButton(
                                onClick = onReplayClick,
                                modifier = Modifier.testTag("replay_voice_${scene.sceneNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Replay,
                                    contentDescription = "အစမှပြန်ဖွင့်မည်",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onRegenerateVoiceClick,
                enabled = !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("regenerate_voice_${scene.sceneNumber}"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SkyPrimary)
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = SkyPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nara Mini V1 အသံထုတ်နေသည်...", color = SkyPrimary)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (audioFile == null) {
                            "မြန်မာ Voiceover ထုတ်မည်"
                        } else {
                            "အသံအသစ်ပြန်ထုတ်မည်"
                        },
                        color = SkyPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceStatusPill(status: MediaGenerationStatus) {
    val (bg, fg) = when (status) {
        MediaGenerationStatus.GENERATED, MediaGenerationStatus.APPROVED -> EmeraldRealBg to EmeraldRealText
        MediaGenerationStatus.GENERATING -> AmberDemoBg to AmberDemoText
        MediaGenerationStatus.FAILED -> ErrorContainerLight to ErrorRed
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Text(
            text = status.displayLabelMy,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EditNarrationDialog(
    scene: StoryScene,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var narration by remember(scene) { mutableStateOf(scene.narrationText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "အခန်း ${scene.sceneNumber} အသံသွင်းစာသားပြင်ရန်",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = narration,
                onValueChange = { narration = it },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_narration_input"),
                shape = RoundedCornerShape(14.dp)
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(narration) },
                enabled = narration.isNotBlank(),
                modifier = Modifier.testTag("save_narration_button")
            ) {
                Text("သိမ်းဆည်းမည်", color = SkyPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ပယ်ဖျက်မည်")
            }
        }
    )
}
