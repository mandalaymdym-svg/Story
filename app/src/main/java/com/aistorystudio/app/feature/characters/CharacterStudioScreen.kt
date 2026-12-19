package com.aistorystudio.app.feature.characters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Upload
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
import com.aistorystudio.app.domain.model.ImageProviderOption
import org.koin.androidx.compose.koinViewModel
import java.io.File

@Composable
fun CharacterStudioScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenImageStudio: () -> Unit,
    viewModel: CharacterStudioViewModel = koinViewModel()
) {
    LaunchedEffect(projectId) { viewModel.loadProject(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingUploadCharId by remember { mutableStateOf<Long?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val cid = pendingUploadCharId
        if (uri != null && cid != null) {
            viewModel.uploadReferencePhoto(cid, uri)
        }
        pendingUploadCharId = null
    }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "Character Studio",
                subtitle = "ဇာတ်ကောင်ပုံပန်းသဏ္ဌာန်နှင့် ဝတ်စားဆင်ယင်မှု ညီညွတ်ရေး",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("character_studio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.messageMy?.let { item { StudioBannerMessage(it, onDismiss = viewModel::dismissMessages) } }
            state.errorMy?.let { item { StudioBannerMessage(it, isError = true, onDismiss = viewModel::dismissMessages) } }

            if (!state.selectedProvider.supportsReferenceConditioning) {
                item {
                    StudioBannerMessage(
                        messageMy = "သတိပြုရန် — လက်ရှိ Provider (${state.selectedProvider.displayNameMy}) သည် Reference Image ကို API သို့ တိုက်ရိုက်မပို့နိုင်ပါ။ Character Consistency ကို 100% အာမမခံပါ — Manual Upload ကို အမြဲအသုံးပြုနိုင်ပါသည်။",
                        isWarning = true
                    )
                }
            }

            if (state.characters.isEmpty()) {
                item {
                    StudioEmptyState(
                        icon = Icons.Outlined.PersonOutline,
                        titleMy = "Character Profile မရှိသေးပါ",
                        messageMy = "Story Editor တွင် AI Story Generation လုပ်ဆောင်ပြီး Character Bible ကို ထုတ်ယူပါ။"
                    )
                }
            } else {
                items(state.characters, key = { it.id }) { character ->
                    val images = state.characterImages.filter { it.characterId == character.id }
                    val primary = images.firstOrNull { it.isPrimary } ?: images.firstOrNull()
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(character.name, style = MaterialTheme.typography.titleLarge)
                                Text("${character.characterKey} • ${character.role}", style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryGold)
                            }
                            StatusBadge(
                                text = if (primary?.isApproved == true) "Approved Ref" else "No Approved Ref",
                                color = if (primary?.isApproved == true) StudioColors.SuccessGreen else StudioColors.SecondaryText
                            )
                        }

                        primary?.let { img ->
                            if (File(img.localPath).exists()) {
                                AsyncImage(
                                    model = File(img.localPath),
                                    contentDescription = character.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                        }

                        Text(character.toVisualBibleSnippet().ifBlank { character.appearance }, style = MaterialTheme.typography.bodyMedium)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioOutlinedButton(
                                text = "Manual Upload",
                                onClick = {
                                    pendingUploadCharId = character.id
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                icon = Icons.Outlined.Upload,
                                modifier = Modifier.weight(1f)
                            )
                            StudioGoldButton(
                                text = "AI Reference",
                                onClick = {
                                    val opt = if (state.selectedProvider == ImageProviderOption.MANUAL_UPLOAD) {
                                        ImageProviderOption.POLLINATIONS_FREE
                                    } else state.selectedProvider
                                    viewModel.generateReference(character.id, opt)
                                },
                                icon = Icons.Outlined.AutoAwesome,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                StudioGoldButton(
                    text = "Scene Image Studio သို့ ဆက်သွားမည် →",
                    onClick = onOpenImageStudio,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
