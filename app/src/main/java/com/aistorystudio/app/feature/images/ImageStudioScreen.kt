package com.aistorystudio.app.feature.images

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioEmptyState
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.ImageJobStatus
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.VisualStyleOption
import org.koin.androidx.compose.koinViewModel
import java.io.File

@Composable
fun ImageStudioScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    viewModel: ImageStudioViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingSceneUploadId by remember { mutableStateOf<Long?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val sid = pendingSceneUploadId
        if (uri != null && sid != null) {
            viewModel.uploadSceneImage(sid, uri)
        }
        pendingSceneUploadId = null
    }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "ဇာတ်တော် ပုံကြမ်း စတူဒီယို",
                subtitle = "9:16 ပန်းချီပုံစံ ရွေးချယ်ပြီး အခန်းအလိုက် ပုံထုတ်လုပ်မည်",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("image_studio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.messageMy?.let { item { StudioBannerMessage(it, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { item { StudioBannerMessage(it, isError = true, onDismiss = viewModel::dismissMessages) } }

            item {
                StudioCard {
                    Text("ပန်းချီပုံစံနှင့် ပုံထုတ်စနစ်", style = MaterialTheme.typography.titleMedium)
                    val styleChoices = remember(state.selectedStyle) {
                        if (state.selectedStyle in VisualStyleOption.jatakaPresets) {
                            VisualStyleOption.jatakaPresets
                        } else {
                            listOf(state.selectedStyle) + VisualStyleOption.jatakaPresets
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        styleChoices.forEach { st ->
                            FilterChip(
                                selected = state.selectedStyle == st,
                                onClick = { viewModel.selectArtStyle(st) },
                                label = { Text(st.displayLabelMy) }
                            )
                        }
                    }
                    val providerChoices = remember(state.selectedProvider) {
                        ImageProviderOption.entries.filter {
                            it != ImageProviderOption.MOCK_IMAGE || it == state.selectedProvider
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providerChoices.forEach { opt ->
                            FilterChip(
                                selected = state.selectedProvider == opt,
                                onClick = { viewModel.selectProvider(opt) },
                                label = { Text(opt.displayNameMy) }
                            )
                        }
                    }
                    StudioGoldButton(
                        text = "ပုံမရှိသေးသော အခန်းအားလုံး ထုတ်မည်",
                        onClick = viewModel::generateAllPendingScenes,
                        icon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val scenes = state.project?.scenes.orEmpty().sortedBy { it.sceneNumber }
            if (scenes.isEmpty()) {
                item {
                    StudioEmptyState(
                        icon = Icons.Outlined.Image,
                        titleMy = "ဇာတ်ဝင်ခန်း မရှိသေးပါ",
                        messageMy = "Story Editor တွင် Scene များကို အရင်ဖန်တီးပါ။"
                    )
                }
            } else {
                items(scenes, key = { it.id }) { scene ->
                    val candidates = state.sceneImages.filter { it.sceneId == scene.id }
                    val activeJob = state.jobs.firstOrNull {
                        it.sceneId == scene.id && (it.status == ImageJobStatus.PENDING || it.status == ImageJobStatus.RUNNING)
                    }
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("အခန်း ${scene.sceneNumber}: ${scene.title}", style = MaterialTheme.typography.titleMedium)
                                Text(scene.imagePrompt.take(90), style = MaterialTheme.typography.labelSmall)
                            }
                            StatusBadge(
                                text = when {
                                    activeJob != null -> activeJob.status.displayLabelMy
                                    candidates.any { it.isApproved } -> "Approved"
                                    else -> "Pending"
                                },
                                color = when {
                                    activeJob != null -> StudioColors.WarningAmber
                                    candidates.any { it.isApproved } -> StudioColors.SuccessGreen
                                    else -> StudioColors.SecondaryText
                                }
                            )
                        }

                        candidates.firstOrNull()?.let { img ->
                            if (File(img.localPath).exists()) {
                                AsyncImage(
                                    model = File(img.localPath),
                                    contentDescription = scene.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(260.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${img.sourceType.displayLabelMy} • ${img.width}×${img.height}", style = MaterialTheme.typography.labelSmall)
                                    Row {
                                        if (!img.isApproved) {
                                            StudioOutlinedButton(
                                                text = "Approve",
                                                onClick = { viewModel.approveSceneImage(scene.id, img.id) },
                                                icon = Icons.Outlined.CheckCircle
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteSceneImage(img.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "ဖျက်မည်", tint = StudioColors.DangerRed)
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioOutlinedButton(
                                text = "Upload",
                                onClick = {
                                    pendingSceneUploadId = scene.id
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                icon = Icons.Outlined.Upload,
                                modifier = Modifier.weight(1f)
                            )
                            StudioGoldButton(
                                text = "Generate",
                                onClick = { viewModel.generateSceneImage(scene.id, confirmOverwrite = true) },
                                icon = Icons.Outlined.AutoAwesome,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                StudioGoldButton(
                    text = "Myanmar Voice & Audio Studio သို့ ဆက်သွားမည် →",
                    onClick = onOpenVoiceStudio,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
