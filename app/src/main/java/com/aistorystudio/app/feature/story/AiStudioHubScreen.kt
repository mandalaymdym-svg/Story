package com.aistorystudio.app.feature.story

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioEmptyState
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.feature.projects.ProjectsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun AiStudioHubScreen(
    onCreateNew: () -> Unit,
    onOpenStoryEditor: (Long) -> Unit,
    onOpenCharacters: (Long) -> Unit,
    onOpenImages: (Long) -> Unit,
    onOpenVoice: (Long) -> Unit,
    onOpenVideoEditor: (Long) -> Unit,
    onOpenExport: (Long) -> Unit,
    viewModel: ProjectsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedProjectId by remember(state.projects) {
        mutableStateOf(state.projects.firstOrNull()?.id)
    }
    val activeProject = state.projects.firstOrNull { it.id == selectedProjectId } ?: state.projects.firstOrNull()

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "AI စတူဒီယို လုပ်ငန်းခွင်",
                subtitle = activeProject?.title ?: "ပရောဂျက် ရွေးချယ်ပါ"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("ai_studio_hub_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeProject == null) {
                item {
                    StudioEmptyState(
                        icon = Icons.Outlined.MovieCreation,
                        titleMy = "စတူဒီယိုသုံးရန် ပရောဂျက် မရှိသေးပါ",
                        messageMy = "ပရောဂျက်အသစ် တစ်ခု ဖန်တီးပြီးပါက Story, Image, Voice, Audio နှင့် Video Rendering Studio အားလုံးကို ဤနေရာမှ ဆက်လက်လုပ်ဆောင်နိုင်ပါမည်။",
                        actionLabel = "ပရောဂျက်အသစ် ဖန်တီးမည်",
                        onAction = onCreateNew
                    )
                }
            } else {
                item {
                    StudioCard(borderColor = StudioColors.PrimaryGold) {
                        Text("လက်ရှိ ရွေးချယ်ထားသော ပရောဂျက်", style = MaterialTheme.typography.labelSmall, color = StudioColors.PrimaryGold)
                        Text(activeProject.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${activeProject.scenes.size} ခန်း • ${activeProject.characters.size} ဇာတ်ကောင် • ${activeProject.targetDurationSeconds}s",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                item {
                    StudioStageCard(
                        icon = Icons.Outlined.AutoStories,
                        title = "ဇာတ်ညွှန်းနှင့် အခန်းများ",
                        subtitle = "ဇာတ်လမ်းအတိုချုပ်၊ အခန်းခွဲ၊ Narration နှင့် သင်ခန်းစာ ပြင်ဆင်/အတည်ပြုမည်",
                        badge = "${activeProject.scenes.size} ခန်း",
                        onClick = { onOpenStoryEditor(activeProject.id) }
                    )
                }
                item {
                    StudioStageCard(
                        icon = Icons.Outlined.PersonOutline,
                        title = "ဇာတ်ကောင်များ",
                        subtitle = "ဇာတ်ကောင်ပုံပန်းသဏ္ဌာန်နှင့် ဝတ်စားဆင်ယင်မှု ညီညွတ်အောင် ထိန်းသိမ်းမည်",
                        badge = "${activeProject.characters.size} ဦး",
                        onClick = { onOpenCharacters(activeProject.id) }
                    )
                }
                item {
                    StudioStageCard(
                        icon = Icons.Outlined.Image,
                        title = "ပုံကြမ်းနှင့် ရုပ်ပုံများ",
                        subtitle = "မြန်မာ့ပုံပြင် ပန်းချီ၊ ပုဂံနံရံဆေးရေး၊ ရေဆေးပုံကြမ်း 9:16 ထုတ်လုပ်မည်",
                        badge = "9:16 ပုံ",
                        onClick = { onOpenImages(activeProject.id) }
                    )
                }
                item {
                    StudioStageCard(
                        icon = Icons.Outlined.GraphicEq,
                        title = "မြန်မာအသံနှင့် နောက်ခံတေး",
                        subtitle = "Nara Mini V1 မြန်မာ Voiceover နှင့် နောက်ခံတေးသံ ချိတ်ဆက်မည်",
                        badge = "မြန်မာအသံ",
                        onClick = { onOpenVoice(activeProject.id) }
                    )
                }
                item {
                    StudioStageCard(
                        icon = Icons.Outlined.MovieCreation,
                        title = "ဗီဒီယို အချိန်ဇယားနှင့် စာတန်းထိုး",
                        subtitle = "Motion, ကူးပြောင်းမှုနှင့် မြန်မာ Unicode စာတန်းထိုး ညှိနှိုင်းမည်",
                        badge = "30 FPS",
                        onClick = { onOpenVideoEditor(activeProject.id) }
                    )
                }
                item {
                    StudioStageCard(
                        icon = Icons.Outlined.VideoFile,
                        title = "MP4 ဗီဒီယို ထုတ်လုပ်မည်",
                        subtitle = "ဗီဒီယို Render ဆွဲခြင်း၊ အစမ်းကြည့်ခြင်းနှင့် ဖုန်းထဲသိမ်းဆည်းခြင်း",
                        badge = "MP4",
                        onClick = { onOpenExport(activeProject.id) }
                    )
                }

                if (state.projects.size > 1) {
                    item {
                        Text(
                            "အခြား ပရောဂျက် ပြောင်းရွေးရန်",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(state.projects.filter { it.id != activeProject.id }, key = { it.id }) { proj ->
                        StudioCard(modifier = Modifier.clickable { selectedProjectId = proj.id }) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium)
                            Text("${proj.scenes.size} ခန်း • ${proj.targetDurationSeconds}s", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioStageCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    StudioCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = StudioColors.PrimaryGold)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = StudioColors.SecondaryText)
            }
            StatusBadge(text = badge, color = StudioColors.PrimaryGold)
        }
    }
}
