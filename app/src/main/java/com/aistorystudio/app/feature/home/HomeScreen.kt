package com.aistorystudio.app.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.R
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioEmptyState
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.domain.model.ConnectionState
import com.aistorystudio.app.domain.model.StoryProject
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    onCreateClick: () -> Unit,
    onProjectsClick: () -> Unit,
    onAiStudioClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenProject: (Long) -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val primaryCfg = state.settings.configFor(state.settings.primaryStoryProvider)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Obsidian)
            .testTag("home_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Cinema Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.studio_cinema_banner_1797561446255),
                    contentDescription = "AI Story Studio Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.20f),
                                    Color.Black.copy(alpha = 0.72f),
                                    StudioColors.Obsidian.copy(alpha = 0.96f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.settings.freeOnlyMode) {
                        StatusBadge(
                            text = "FREE MODE",
                            color = StudioColors.SuccessGreen
                        )
                    }
                    Text(
                        text = "၅၅၀ ဇာတ်တော် စတူဒီယို",
                        style = MaterialTheme.typography.headlineMedium,
                        color = StudioColors.PrimaryGold
                    )
                    Text(
                        text = "ဇာတ်နာမည်ရေးရုံဖြင့် Script • ပုံကြမ်း • မြန်မာအသံ • MP4 ဗီဒီယို",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioColors.PrimaryText
                    )
                }
            }
        }

        // Primary Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioGoldButton(
                    text = "ဇာတ်တော်အသစ် ဖန်တီးမည်",
                    onClick = onCreateClick,
                    icon = Icons.Outlined.AutoAwesome,
                    modifier = Modifier.weight(1f),
                    testTag = "home_create_button"
                )
                StudioOutlinedButton(
                    text = "ဆက်တင်",
                    onClick = onSettingsClick,
                    icon = Icons.Outlined.Settings,
                    testTag = "home_settings_button"
                )
            }
        }

        // Real DB Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "စုစုပေါင်း ဇာတ်တော်",
                    value = state.totalProjects.toString(),
                    accent = StudioColors.PrimaryGold,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "AI အခြေအနေ",
                    value = when (primaryCfg.connectionStatus) {
                        ConnectionState.CONNECTED -> "ချိတ်ဆက်ပြီး"
                        ConnectionState.AUTH_VERIFIED_ONLY -> "Auth OK"
                        ConnectionState.RATE_LIMITED -> "Quota ပြည့်"
                        else -> "မချိတ်ရသေး"
                    },
                    accent = when (primaryCfg.connectionStatus) {
                        ConnectionState.CONNECTED -> StudioColors.SuccessGreen
                        ConnectionState.AUTH_VERIFIED_ONLY -> StudioColors.WarningAmber
                        else -> StudioColors.SecondaryGold
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4-Step Jataka Pipeline
        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = StudioColors.PrimaryGold, modifier = Modifier.size(18.dp))
                    Text("ဇာတ်တော် ဗီဒီယို ထုတ်လုပ်မှု အဆင့် (၄) ဆင့်", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "၁) ဇာတ်နာမည်ထည့် → ၂) AI Script နှင့် အခန်းခွဲ → ၃) ပုံကြမ်းနှင့် မြန်မာအသံ → ၄) ဗီဒီယို MP4 ထုတ်",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.SecondaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioOutlinedButton(
                        text = "စတူဒီယို",
                        onClick = onAiStudioClick,
                        icon = Icons.Outlined.MovieCreation,
                        modifier = Modifier.weight(1f),
                        testTag = "home_open_studio_hub"
                    )
                    StudioOutlinedButton(
                        text = "ပရောဂျက်များ",
                        onClick = onProjectsClick,
                        icon = Icons.Outlined.FolderOpen,
                        modifier = Modifier.weight(1f),
                        testTag = "home_open_projects"
                    )
                }
            }
        }

        // Recent Projects
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("မကြာသေးမီ ဇာတ်တော်များ", style = MaterialTheme.typography.titleLarge)
                if (state.totalProjects > 0) {
                    Text(
                        text = "အားလုံးကြည့်မည်",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.PrimaryGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onProjectsClick)
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                }
            }
        }

        if (state.recentProjects.isEmpty()) {
            item {
                StudioEmptyState(
                    icon = Icons.Outlined.GraphicEq,
                    titleMy = "ဇာတ်တော် မရှိသေးပါ",
                    messageMy = "မဟောသဓာဇာတ်၊ သုဝဏ္ဏသာမဇာတ် စသည့် ဇာတ်တော်နာမည်တစ်ခုခုကို ရေးထည့်ပြီး ပုံပြင်ဗီဒီယို စတင်ဖန်တီးလိုက်ပါ။",
                    actionLabel = "ပထမဆုံး ဇာတ်တော် ဖန်တီးမည်",
                    onAction = onCreateClick
                )
            }
        } else {
            items(state.recentProjects, key = { it.id }) { project ->
                RecentProjectRow(project = project, onClick = { onOpenProject(project.id) })
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = StudioColors.CardSurface,
        border = BorderStroke(1.dp, StudioColors.GoldSubtleBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = StudioColors.SecondaryText)
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RecentProjectRow(
    project: StoryProject,
    onClick: () -> Unit
) {
    StudioCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("home_project_card_${project.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.scenes.size} ခန်း • ${project.characters.size} ဇာတ်ကောင် • ${project.targetDurationSeconds}s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.SecondaryText
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusBadge(
                text = if (project.isMockGenerated) "MOCK" else project.projectStatus.displayLabelMy,
                color = if (project.isMockGenerated) StudioColors.WarningAmber else StudioColors.PrimaryGold
            )
        }
    }
}
