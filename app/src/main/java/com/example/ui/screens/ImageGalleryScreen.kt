package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ai.ImagePromptEnhancer
import com.example.domain.AppSettings
import com.example.domain.ImageProviderType
import com.example.domain.MasterCharacterProfile
import com.example.domain.MediaGenerationStatus
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.presentation.ImageGalleryUiState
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
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGalleryScreen(
    project: StoryProject?,
    settings: AppSettings,
    uiState: ImageGalleryUiState,
    onBack: () -> Unit,
    onSelectProvider: (ImageProviderType) -> Unit,
    onGenerateAllMissing: () -> Unit,
    onRegenerateScene: (StoryScene) -> Unit,
    onUploadSceneImage: (StoryScene, android.net.Uri) -> Unit,
    onSetReferenceImage: (android.net.Uri) -> Unit,
    onToggleApprove: (StoryScene) -> Unit,
    onApproveAllReady: () -> Unit,
    onUpdateCharacterProfile: (MasterCharacterProfile) -> Unit,
    onContinueToVoiceover: () -> Unit,
    onClearMessages: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showCharacterDialog by remember { mutableStateOf(false) }
    var previewScene by remember { mutableStateOf<StoryScene?>(null) }
    var pendingUploadScene by remember { mutableStateOf<StoryScene?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val scenePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingUploadScene
        pendingUploadScene = null
        if (uri != null && target != null) {
            onUploadSceneImage(target, uri)
        }
    }

    val referencePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSetReferenceImage(uri)
        }
    }

    LaunchedEffect(uiState.infoMessageMy) {
        val msg = uiState.infoMessageMy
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
                            text = stringResource(R.string.image_gallery_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (project != null) {
                            Text(
                                text = "${project.approvedImagesCount} / ${project.scenes.size} ပုံ အတည်ပြုပြီး",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyPrimary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gallery_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "နောက်သို့"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCharacterDialog = true },
                        modifier = Modifier.testTag("open_character_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Face,
                            contentDescription = "Master Character Profile",
                            tint = SkyPrimary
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
                        if (!project.allImagesApproved) {
                            Text(
                                text = "Voiceover သို့သွားရန် ဇာတ်ဝင်ခန်းပုံ ${project.scenes.size} ပုံလုံးကို အတည်ပြုပေးပါ (${project.approvedImagesCount}/${project.scenes.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SkyPrimaryButton(
                            text = stringResource(R.string.continue_voiceover),
                            enabled = project.allImagesApproved && !uiState.isBatchGenerating,
                            onClick = onContinueToVoiceover,
                            testTag = "continue_voiceover_button",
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
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 280.dp),
                    modifier = Modifier
                        .widthIn(max = 960.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header Controls & Progress
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Provider Selection Strip
                            Text(
                                text = "Image Provider (9:16 Vertical Storybook)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ImageProviderType.entries.forEach { provider ->
                                    SkySelectionChip(
                                        label = provider.displayNameMy,
                                        selected = settings.selectedImageProvider == provider,
                                        onClick = { onSelectProvider(provider) },
                                        testTag = "gallery_provider_${provider.name.lowercase()}"
                                    )
                                }
                            }

                            // Action & Progress Summary Card
                            Surface(
                                color = SkySurfaceTint,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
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
                                        Text(
                                            text = "ဇာတ်ဝင်ခန်း ${project.scenes.size} ခန်း",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        OutlinedButton(
                                            onClick = { showCharacterDialog = true },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("edit_character_profile_inline"),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, SkyPrimary)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Face,
                                                contentDescription = null,
                                                tint = SkyPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Character Lock", color = SkyPrimary)
                                        }
                                    }

                                    if (uiState.isBatchGenerating) {
                                        val fraction = if (uiState.totalScenesInBatch > 0) {
                                            uiState.currentSceneProgressIndex.toFloat() / uiState.totalScenesInBatch.toFloat()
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
                                            modifier = Modifier.testTag("image_batch_status_text")
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SkyPrimaryButton(
                                            text = if (uiState.isBatchGenerating) {
                                                "ပုံထုတ်နေသည်..."
                                            } else {
                                                "အားလုံး ပုံထုတ်မည်"
                                            },
                                            enabled = !uiState.isBatchGenerating,
                                            onClick = onGenerateAllMissing,
                                            testTag = "generate_all_images_button",
                                            modifier = Modifier.weight(1f),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )

                                        val allHaveFiles = project.scenes.isNotEmpty() &&
                                            project.scenes.all { !it.imageFilePath.isNullOrBlank() }
                                        OutlinedButton(
                                            onClick = onApproveAllReady,
                                            enabled = allHaveFiles && !project.allImagesApproved,
                                            modifier = Modifier
                                                .heightIn(min = 54.dp)
                                                .testTag("approve_all_images_button"),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (allHaveFiles) SkyPrimary else OutlineHairline
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DoneAll,
                                                contentDescription = null,
                                                tint = if (allHaveFiles) SkyPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "အားလုံးအတည်ပြု",
                                                color = if (allHaveFiles) SkyPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Burmese Error Card
                    if (!uiState.errorMessageMy.isNullOrBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            BurmeseErrorCard(
                                message = uiState.errorMessageMy,
                                canTryDemo = false,
                                retryAfterSeconds = uiState.retryAfterSeconds,
                                onTryDemo = {},
                                onDismiss = onClearMessages
                            )
                        }
                    }

                    // Scene 9:16 Gallery Cards
                    items(
                        items = project.scenes,
                        key = { it.id.takeIf { id -> id > 0 } ?: it.sceneNumber.toLong() }
                    ) { scene ->
                        val isGeneratingThisScene = uiState.activeSceneIds.contains(scene.id) ||
                            scene.imageStatus == MediaGenerationStatus.GENERATING
                        SceneGalleryCard(
                            scene = scene,
                            isGenerating = isGeneratingThisScene,
                            onPreviewClick = {
                                if (!scene.imageFilePath.isNullOrBlank()) {
                                    previewScene = scene
                                }
                            },
                            onRegenerateClick = { onRegenerateScene(scene) },
                            onUploadClick = {
                                pendingUploadScene = scene
                                scenePhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onApproveToggle = { onToggleApprove(scene) }
                        )
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    if (showCharacterDialog && project != null) {
        CharacterProfileDialog(
            initialProfile = project.characterProfile,
            referenceImagePath = project.referenceImagePath,
            selectedProvider = settings.selectedImageProvider,
            onPickReferenceImage = {
                referencePhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showCharacterDialog = false },
            onSave = { updatedProfile ->
                onUpdateCharacterProfile(updatedProfile)
                showCharacterDialog = false
            }
        )
    }

    val activePreview = previewScene
    if (activePreview != null && project != null) {
        // Keep preview synced with latest project scene updates
        val liveScene = project.scenes.firstOrNull { it.id == activePreview.id } ?: activePreview
        FullScreenImagePreviewDialog(
            project = project,
            scene = liveScene,
            onDismiss = { previewScene = null },
            onRegenerate = { onRegenerateScene(liveScene) },
            onToggleApprove = { onToggleApprove(liveScene) }
        )
    }
}

@Composable
private fun SceneGalleryCard(
    scene: StoryScene,
    isGenerating: Boolean,
    onPreviewClick: () -> Unit,
    onRegenerateClick: () -> Unit,
    onUploadClick: () -> Unit,
    onApproveToggle: () -> Unit
) {
    val context = LocalContext.current
    val imageFile = scene.imageFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_scene_card_${scene.sceneNumber}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (scene.isImageApproved) 1.5.dp else 1.dp,
            color = if (scene.isImageApproved) EmeraldRealText.copy(alpha = 0.6f) else OutlineHairline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = SkyContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${scene.sceneNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = scene.sceneTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ImageStatusPill(
                    status = if (isGenerating) MediaGenerationStatus.GENERATING else scene.imageStatus,
                    isApproved = scene.isImageApproved
                )
            }

            // 9:16 Vertical Image Preview Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SkySurfaceTint)
                    .clickable(enabled = imageFile != null && !isGenerating, onClick = onPreviewClick)
                    .testTag("scene_image_preview_${scene.sceneNumber}"),
                contentAlignment = Alignment.Center
            ) {
                if (imageFile != null) {
                    val cacheKey = "${imageFile.absolutePath}_${imageFile.lastModified()}"
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageFile)
                            .memoryCacheKey(cacheKey)
                            .diskCacheKey(cacheKey)
                            .crossfade(true)
                            .build(),
                        contentDescription = "အခန်း ${scene.sceneNumber} ပုံ",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ZoomIn,
                                contentDescription = "အကြီးချဲ့ကြည့်မည်",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = SkyPrimary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "9:16 Vertical Illustration",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = scene.sceneDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isGenerating) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.78f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = SkyPrimary)
                            Text(
                                text = "ပုံထုတ်လုပ်နေသည်...",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Action Buttons (all >= 48.dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRegenerateClick,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("regenerate_image_${scene.sceneNumber}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SkyPrimary),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (imageFile == null) "ပုံထုတ်မည်" else "ပြန်ထုတ်မည်",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onUploadClick,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("upload_image_${scene.sceneNumber}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ပုံတင်မည်",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onApproveToggle,
                enabled = imageFile != null && !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("approve_image_${scene.sceneNumber}"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (scene.isImageApproved) EmeraldRealBg else Color.Transparent,
                    contentColor = if (scene.isImageApproved) EmeraldRealText else SkyPrimary
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        scene.isImageApproved -> EmeraldRealText
                        imageFile != null -> SkyPrimary
                        else -> OutlineHairline
                    }
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (scene.isImageApproved) "အတည်ပြုပြီး ✓" else "ဤပုံကို အတည်ပြုမည်",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ImageStatusPill(
    status: MediaGenerationStatus,
    isApproved: Boolean
) {
    val (bg, fg, label) = when {
        isApproved -> Triple(EmeraldRealBg, EmeraldRealText, MediaGenerationStatus.APPROVED.displayLabelMy)
        status == MediaGenerationStatus.GENERATED || status == MediaGenerationStatus.UPLOADED ->
            Triple(SkyContainer, SkyPrimary, status.displayLabelMy)
        status == MediaGenerationStatus.GENERATING ->
            Triple(AmberDemoBg, AmberDemoText, status.displayLabelMy)
        status == MediaGenerationStatus.FAILED ->
            Triple(ErrorContainerLight, ErrorRed, status.displayLabelMy)
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, status.displayLabelMy)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun FullScreenImagePreviewDialog(
    project: StoryProject,
    scene: StoryScene,
    onDismiss: () -> Unit,
    onRegenerate: () -> Unit,
    onToggleApprove: () -> Unit
) {
    val context = LocalContext.current
    val imageFile = scene.imageFilePath?.let { File(it) }?.takeIf { it.exists() }
    val promptUsed = remember(project, scene) {
        ImagePromptEnhancer.buildVerticalScenePrompt(project, scene)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "အခန်း ${scene.sceneNumber} — ${scene.sceneTitle}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_fullscreen_preview")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "ပိတ်မည်"
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SkySurfaceTint),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageFile != null) {
                        val cacheKey = "${imageFile.absolutePath}_${imageFile.lastModified()}"
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(imageFile)
                                .memoryCacheKey(cacheKey)
                                .diskCacheKey(cacheKey)
                                .build(),
                            contentDescription = "Full Preview အခန်း ${scene.sceneNumber}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Text(
                    text = "Prompt: $promptUsed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRegenerate,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SkyPrimary)
                    ) {
                        Text("ပြန်ထုတ်မည်", color = SkyPrimary)
                    }
                    SkyPrimaryButton(
                        text = if (scene.isImageApproved) "အတည်ပြုပြီး ✓" else "အတည်ပြုမည်",
                        enabled = imageFile != null,
                        onClick = onToggleApprove,
                        modifier = Modifier.weight(1f),
                        testTag = "fullscreen_approve_button"
                    )
                }
            }
        }
    }
}
