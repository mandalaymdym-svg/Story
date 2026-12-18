package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.domain.StoryProject
import com.example.presentation.VideoExportUiState
import com.example.ui.components.SkyPrimaryButton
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
import com.example.utils.ProjectMediaStorage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextStageRoadmapScreen(
    project: StoryProject?,
    uiState: VideoExportUiState = VideoExportUiState(),
    onBackToPreview: () -> Unit,
    onBackToHome: () -> Unit,
    onToggleSubtitles: (Boolean) -> Unit = {},
    onStartRender: () -> Unit = {},
    onCancelRender: () -> Unit = {},
    onExportVideoToUri: (Uri) -> Unit = {},
    onClearMessages: () -> Unit = {}
) {
    val context = LocalContext.current
    var isVideoPlaying by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    BackHandler {
        runCatching { videoViewRef?.stopPlayback() }
        if (uiState.isRendering) {
            onCancelRender()
        } else {
            onBackToPreview()
        }
    }

    DisposableEffect(uiState.renderedFilePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            isVideoPlaying = false
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        if (uri != null) {
            onExportVideoToUri(uri)
        }
    }

    val totalScenes = project?.scenes?.size ?: 0
    val readyImagesCount = project?.scenes?.count {
        !it.imageFilePath.isNullOrBlank() && File(it.imageFilePath).exists()
    } ?: 0
    val approvedImagesCount = project?.approvedImagesCount ?: 0
    val generatedAudioCount = project?.generatedAudioCount ?: 0
    val hasAllSceneImages = totalScenes > 0 && readyImagesCount == totalScenes
    val renderedFile = uiState.renderedFilePath?.let { path ->
        File(path).takeIf { it.exists() && it.length() > 1024L }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "ဗီဒီယို ထုတ်လုပ်သိမ်းဆည်းမည် (MP4)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            runCatching { videoViewRef?.stopPlayback() }
                            if (uiState.isRendering) onCancelRender() else onBackToPreview()
                        }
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
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Status Summary Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(SkySurfaceTint, Color.White)
                                )
                            )
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = if (renderedFile != null) EmeraldRealBg else SkyContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (renderedFile != null) Icons.Outlined.CheckCircle else Icons.Outlined.Movie,
                                        contentDescription = null,
                                        tint = if (renderedFile != null) EmeraldRealText else SkyPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = project?.title ?: "AI ပုံပြင်ဗီဒီယို Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (renderedFile != null) {
                                        "Part 3: 9:16 MP4 ဗီဒီယို အသင့်ဖြစ်ပါပြီ"
                                    } else {
                                        "9:16 MP4 (Ken Burns + Voiceover) ထုတ်လုပ်ရန် အသင့်"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (project != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusPillChip(
                                    icon = Icons.Outlined.Image,
                                    label = "ပုံ $approvedImagesCount/$totalScenes",
                                    isComplete = readyImagesCount == totalScenes,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPillChip(
                                    icon = Icons.Outlined.RecordVoiceOver,
                                    label = "အသံ $generatedAudioCount/$totalScenes",
                                    isComplete = generatedAudioCount == totalScenes && totalScenes > 0,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPillChip(
                                    icon = Icons.Outlined.Movie,
                                    label = ProjectMediaStorage.formatDurationMs(
                                        if (uiState.renderedDurationMs > 0L) uiState.renderedDurationMs else project.totalAudioDurationMs
                                    ),
                                    isComplete = renderedFile != null,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Messages (Error / Success)
                AnimatedVisibility(visible = !uiState.errorMessageMy.isNullOrBlank()) {
                    Surface(
                        color = ErrorContainerLight,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = ErrorRed
                            )
                            Text(
                                text = uiState.errorMessageMy.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = !uiState.infoMessageMy.isNullOrBlank()) {
                    Surface(
                        color = EmeraldRealBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldRealText
                            )
                            Text(
                                text = uiState.infoMessageMy.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldRealText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Render Options & Controls Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = SkyContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Subtitles,
                                            contentDescription = null,
                                            tint = SkyPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "မြန်မာစာတန်းထိုး (Subtitles)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Noto Sans Myanmar ဖြင့် ဗီဒီယိုအောက်ခြေတွင် စာတန်းထည့်မည်",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.includeSubtitles,
                                onCheckedChange = onToggleSubtitles,
                                enabled = !uiState.isRendering,
                                modifier = Modifier.testTag("include_subtitles_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = SkyPrimary,
                                    checkedThumbColor = Color.White
                                )
                            )
                        }

                        if (!hasAllSceneImages && project != null) {
                            Surface(
                                color = AmberDemoBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "ဗီဒီယိုထုတ်လုပ်ရန် ဇာတ်ဝင်ခန်း $totalScenes ခန်းလုံးအတွက် ပုံများ ပြည့်စုံရန် လိုအပ်ပါသည် (လက်ရှိ $readyImagesCount/$totalScenes ပုံ)။",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberDemoText,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (uiState.isRendering) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LinearProgressIndicator(
                                    progress = { uiState.progressFraction.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = SkyPrimary,
                                    trackColor = SkyContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = uiState.statusMessageMy.ifBlank { "Render ထုတ်နေသည်..." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkyPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${(uiState.progressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = SkyPrimary
                                    )
                                }
                                OutlinedButton(
                                    onClick = onCancelRender,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("cancel_render_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("ရပ်တန့်မည်")
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    onClearMessages()
                                    runCatching { videoViewRef?.stopPlayback() }
                                    isVideoPlaying = false
                                    onStartRender()
                                },
                                enabled = project != null && hasAllSceneImages,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("render_video_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SkyPrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Movie,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (renderedFile != null) {
                                        "MP4 ဗီဒီယို အသစ်ပြန်ထုတ်မည်"
                                    } else {
                                        "9:16 MP4 ဗီဒီယို ထုတ်လုပ်မည်"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Rendered MP4 Preview, Save & Share Card
                if (renderedFile != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rendered_video_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "ထုတ်လုပ်ပြီးသော 9:16 MP4 ဗီဒီယို",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${ProjectMediaStorage.formatDurationMs(uiState.renderedDurationMs)} • ${ProjectMediaStorage.formatFileSize(uiState.renderedSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = EmeraldRealBg,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "720x1280 MP4",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldRealText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .aspectRatio(9f / 16f)
                                    .align(Alignment.CenterHorizontally)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setOnCompletionListener {
                                                isVideoPlaying = false
                                            }
                                            setOnErrorListener { _, _, _ ->
                                                isVideoPlaying = false
                                                true
                                            }
                                            setOnPreparedListener { mp: MediaPlayer ->
                                                mp.isLooping = false
                                            }
                                            setVideoPath(renderedFile.absolutePath)
                                            videoViewRef = this
                                        }
                                    },
                                    update = { view ->
                                        videoViewRef = view
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                IconButton(
                                    onClick = {
                                        val view = videoViewRef ?: return@IconButton
                                        if (view.isPlaying) {
                                            view.pause()
                                            isVideoPlaying = false
                                        } else {
                                            view.setVideoPath(renderedFile.absolutePath)
                                            view.start()
                                            isVideoPlaying = true
                                        }
                                    },
                                    modifier = Modifier
                                        .size(64.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                        .testTag("toggle_video_play_button")
                                ) {
                                    Icon(
                                        imageVector = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isVideoPlaying) "ခေတ္တရပ်" else "ဖွင့်ကြည့်",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val safeSlug = (project?.title ?: "ai_story")
                                            .replace(Regex("[^a-zA-Z0-9\\u1000-\\u109F_-]"), "_")
                                            .take(24)
                                            .ifBlank { "ai_story" }
                                        createDocumentLauncher.launch("${safeSlug}_${project?.id ?: 0L}.mp4")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_video_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ဖုန်းထဲသိမ်းမည်")
                                }

                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val authority = "${context.packageName}.fileprovider"
                                            val contentUri = FileProvider.getUriForFile(
                                                context,
                                                authority,
                                                renderedFile
                                            )
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "video/mp4"
                                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    project?.title ?: "AI Story Maker Video"
                                                )
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "MP4 ဗီဒီယို မျှဝေမည်")
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("share_video_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("မျှဝေမည်")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                SkyPrimaryButton(
                    text = "ပင်မစာမျက်နှာသို့ ပြန်သွားမည်",
                    enabled = !uiState.isRendering,
                    onClick = {
                        runCatching { videoViewRef?.stopPlayback() }
                        onBackToHome()
                    },
                    testTag = "roadmap_home_button"
                )
            }
        }
    }
}

@Composable
private fun StatusPillChip(
    icon: ImageVector,
    label: String,
    isComplete: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isComplete) EmeraldRealBg else SkyContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isComplete) EmeraldRealText else SkyPrimary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isComplete) EmeraldRealText else SkyPrimary,
                maxLines = 1
            )
        }
    }
}
