package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.StoryProject
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.theme.EmeraldRealBg
import com.example.ui.theme.EmeraldRealText
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextStageRoadmapScreen(
    project: StoryProject?,
    onBackToPreview: () -> Unit,
    onBackToHome: () -> Unit
) {
    BackHandler(onBack = onBackToPreview)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "ပုံနှင့် ဗီဒီယိုထုတ်လုပ်ရန် အသင့်ဖြစ်ပါပြီ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackToPreview) {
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
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Surface(
                    color = SkySurfaceTint,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = EmeraldRealBg,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldRealText,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "Part 1 & Part 2: ဇာတ်ညွှန်း၊ ပုံများနှင့် မြန်မာ Voiceover ပြီးစီးပါပြီ",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (project != null) {
                            Text(
                                text = "“${project.title}” အတွက် 9:16 ဇာတ်ဝင်ခန်းပုံ ${project.approvedImagesCount}/${project.scenes.size} ပုံ နှင့် မြန်မာ Voiceover ${project.generatedAudioCount}/${project.scenes.size} ဖိုင် (စုစုပေါင်း ${com.example.utils.ProjectMediaStorage.formatDurationMs(project.totalAudioDurationMs)}) တို့ကို သိမ်းဆည်းပြီးဖြစ်ပါသည်။",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                PipelineStageItem(
                    icon = Icons.Outlined.Image,
                    title = "Part 2A — 9:16 Scene Images (ပြီးစီး)",
                    description = "Master Character Profile နှင့်အတူ ဇာတ်ဝင်ခန်းပုံအားလုံးကို ဖုန်းအတွင်းသို့ သိမ်းဆည်းအတည်ပြုပြီးဖြစ်ပါသည်။"
                )

                PipelineStageItem(
                    icon = Icons.Outlined.RecordVoiceOver,
                    title = "Part 2B — Nara Mini V1 မြန်မာ Voiceover (ပြီးစီး)",
                    description = "အခန်းတိုင်းအတွက် မြန်မာအသံဖိုင်များနှင့် တိကျသော အသံကြာချိန် (MediaMetadataRetriever) များကို တိုင်းတာသိမ်းဆည်းပြီးဖြစ်ပါသည်။"
                )

                PipelineStageItem(
                    icon = Icons.Outlined.Movie,
                    title = "Part 3 — Final Video Rendering (နောက်တစ်ဆင့်)",
                    description = "အတည်ပြုပြီးသော 9:16 ပုံများနှင့် Voiceover အသံဖိုင်များကို FFmpeg / MediaMuxer ဖြင့် MP4 ဗီဒီယိုအဖြစ် ပေါင်းစပ်ထုတ်လုပ်ရန် အသင့်ဖြစ်နေပါပြီ။"
                )

                Spacer(modifier = Modifier.height(6.dp))

                SkyPrimaryButton(
                    text = "ပင်မစာမျက်နှာသို့ ပြန်သွားမည်",
                    enabled = true,
                    onClick = onBackToHome,
                    testTag = "roadmap_home_button"
                )
            }
        }
    }
}

@Composable
private fun PipelineStageItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, OutlineHairline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = SkyContainer,
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
