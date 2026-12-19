package com.aistorystudio.app.feature.videoeditor

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.ExportResolution
import com.aistorystudio.app.domain.model.RenderJobStatus
import org.koin.androidx.compose.koinViewModel
import java.io.File

@Composable
fun ExportStudioScreen(
    projectId: Long,
    onBack: () -> Unit,
    viewModel: VideoEditorViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingSavePath by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        val src = pendingSavePath
        if (uri != null && !src.isNullOrBlank()) {
            viewModel.saveExportToUri(src, uri)
        }
        pendingSavePath = null
    }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "Export & Render Studio",
                subtitle = "H.264 / AAC MP4 ဗီဒီယို ထုတ်လုပ်သိမ်းဆည်းမည်",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("export_studio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.messageMy?.let { item { StudioBannerMessage(it, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { item { StudioBannerMessage(it, isError = true, onDismiss = viewModel::dismissMessages) } }

            item {
                StudioCard(borderColor = StudioColors.PrimaryGold) {
                    Text("Export Configuration", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Engine: Native Android MediaCodec (H.264 / yuv420p surface + AAC 48 kHz) • Device FFmpeg Binary: ${if (state.isDeviceFfmpegAvailable) "Available" else "Not installed (using MediaCodec)"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryGold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = state.renderPreset.exportResolution == res,
                                onClick = { viewModel.selectResolution(res) },
                                label = { Text(res.label) }
                            )
                        }
                    }
                    StudioGoldButton(
                        text = "MP4 Render စတင်မည် (${state.renderPreset.exportResolution.label})",
                        onClick = viewModel::startRender,
                        icon = Icons.Outlined.MovieCreation,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_render_button"
                    )
                }
            }

            items(state.renderJobs, key = { it.id }) { job ->
                val validFile = job.outputPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 1024L }
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${job.resolution} @ ${job.frameRate} FPS", style = MaterialTheme.typography.titleMedium)
                        StatusBadge(
                            text = job.status.displayLabelMy,
                            color = when (job.status) {
                                RenderJobStatus.COMPLETED -> StudioColors.SuccessGreen
                                RenderJobStatus.FAILED, RenderJobStatus.CANCELLED -> StudioColors.DangerRed
                                else -> StudioColors.WarningAmber
                            }
                        )
                    }
                    val progress = job.progressFraction
                    if (job.status == RenderJobStatus.PREPARING || job.status == RenderJobStatus.RENDERING || job.status == RenderJobStatus.FINALIZING) {
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = StudioColors.PrimaryGold
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = StudioColors.PrimaryGold)
                        }
                        StudioOutlinedButton(text = "Cancel", onClick = { viewModel.cancelRender(job.id) })
                    }

                    if (job.status == RenderJobStatus.COMPLETED && validFile != null) {
                        Text(
                            "Duration: ${StudioAudioStorage.formatDurationMs(job.durationMs)} • Size: ${StudioImageStorage.formatFileSize(job.fileSizeBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioColors.SuccessGreen
                        )
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                                    setVideoURI(Uri.fromFile(validFile))
                                    seekTo(100)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioGoldButton(
                                text = "Gallery သိမ်းမည်",
                                onClick = {
                                    pendingSavePath = validFile.absolutePath
                                    saveLauncher.launch(validFile.name)
                                },
                                icon = Icons.Outlined.Download,
                                modifier = Modifier.weight(1f)
                            )
                            StudioOutlinedButton(
                                text = "Share",
                                onClick = {
                                    viewModel.buildShareIntent(validFile.absolutePath, "AI Story Studio MP4")
                                        ?.let { intent -> context.startActivity(Intent.createChooser(intent, "Share MP4")) }
                                },
                                icon = Icons.Outlined.Share,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    job.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = StudioColors.DangerRed)
                    }
                    if (job.renderLogs.isNotBlank()) {
                        Text(job.renderLogs.takeLast(400), style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryText)
                    }
                }
            }

            if (state.ffmpegCommandPreview.isNotBlank()) {
                item {
                    StudioCard {
                        Text("FFmpeg Equivalent Filter-Graph Preview", style = MaterialTheme.typography.titleMedium)
                        Text(state.ffmpegCommandPreview, style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryText)
                    }
                }
            }
        }
    }
}
