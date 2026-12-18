package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.StoryLanguage
import com.example.domain.StoryProject
import com.example.presentation.GenerationUiState
import com.example.presentation.HomeUiState
import com.example.presentation.HomeViewModel
import com.example.ui.components.BurmeseErrorCard
import com.example.ui.components.GenerationLoadingCard
import com.example.ui.components.ProviderOriginBadge
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.components.SkySelectionChip
import com.example.ui.theme.OutlineFocused
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint
import com.example.utils.FormatUtils

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    settings: AppSettings,
    recentProjects: List<StoryProject>,
    onPromptChange: (String) -> Unit,
    onApplyExampleIdea: () -> Unit,
    onDurationSelect: (Int) -> Unit,
    onLanguageSelect: (StoryLanguage) -> Unit,
    onStartCreating: () -> Unit,
    onTryDemoMode: () -> Unit,
    onDismissError: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val isLoading = uiState.generationState is GenerationUiState.Loading

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(contentPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Minimal Clean Top Header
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
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = SkyPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.home_app_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = settings.selectedProvider.displayNameMy,
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("home_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "ပုံပြင်မှတ်တမ်း",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "ဆက်တင်များ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Minimal White + Soft Sky Blue Hero Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, OutlineHairline),
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_story_hero_1797530303662),
                        contentDescription = "ပုံပြင်ဖန်တီးစက် သရုပ်ဖော်ပုံ",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SkySurfaceTint)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_app_subtitle),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "စာကြောင်းတိုတစ်ကြောင်းမှ ဇာတ်လမ်းအပြည့်အစုံနှင့် ဇာတ်ဝင်ခန်း (Scene ၆–၁၀ ခန်း) အထိ အလိုအလျောက် ဖန်တီးပေးပါမည်။",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Story Input Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.story_input_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onApplyExampleIdea,
                        enabled = !isLoading,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("example_idea_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = SkyPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.use_example_idea),
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyPrimary
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.promptInput,
                    onValueChange = onPromptChange,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp)
                        .testTag("story_prompt_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.story_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 8,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = OutlineFocused,
                        unfocusedBorderColor = OutlineHairline,
                        cursorColor = SkyPrimary
                    )
                )
            }

            // Video Duration Selection (Default: 60 Seconds)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.duration_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeViewModel.DURATION_OPTIONS.forEach { seconds ->
                        val label = if (seconds == 60) "60 စက္ကန့် (ပုံမှန်)" else "$seconds စက္ကန့်"
                        SkySelectionChip(
                            label = label,
                            selected = uiState.selectedDurationSeconds == seconds,
                            onClick = { if (!isLoading) onDurationSelect(seconds) },
                            testTag = "duration_chip_$seconds"
                        )
                    }
                }
            }

            // Language Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Translate,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.language_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StoryLanguage.entries.forEach { lang ->
                        SkySelectionChip(
                            label = lang.displayLabel,
                            selected = uiState.selectedLanguage == lang,
                            onClick = { if (!isLoading) onLanguageSelect(lang) },
                            testTag = "language_chip_${lang.name.lowercase()}"
                        )
                    }
                }
            }

            // Loading / Error States
            val genState = uiState.generationState
            GenerationLoadingCard(
                visible = genState is GenerationUiState.Loading,
                message = (genState as? GenerationUiState.Loading)?.progressMessage.orEmpty(),
                isDemoRun = (genState as? GenerationUiState.Loading)?.isDemoRun == true
            )

            if (genState is GenerationUiState.Error) {
                BurmeseErrorCard(
                    message = genState.messageMy,
                    canTryDemo = genState.canTryDemo,
                    retryAfterSeconds = genState.retryAfterSeconds,
                    onTryDemo = onTryDemoMode,
                    onDismiss = onDismissError
                )
            }

            // Start Creating Button
            val disableBecauseRateLimited =
                genState is GenerationUiState.Error && genState.retryAfterSeconds > 0

            SkyPrimaryButton(
                text = if (isLoading) "ဖန်တီးနေပါသည်..." else stringResource(R.string.start_creating),
                enabled = !isLoading && !disableBecauseRateLimited,
                onClick = onStartCreating,
                testTag = "start_creating_button",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            if (settings.selectedProvider == AiProviderType.LOCAL_DEMO) {
                Text(
                    text = "မှတ်ချက် - လက်ရှိတွင် Demo Mode (စမ်းသပ်မုဒ်) ကို ရွေးချယ်ထားပါသည်။ AI အစစ်အမှန်ဖြင့် သုံးရန် Settings တွင် Groq သို့မဟုတ် Gemini Free ကို ပြောင်းနိုင်ပါသည်။",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Recent Projects Section
            if (recentProjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "မကြာသေးမီက ဖန်တီးထားသော ပုံပြင်များ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("အားလုံးကြည့်ရန်", color = SkyPrimary)
                        }
                    }

                    recentProjects.take(2).forEach { project ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenProject(project.id) }
                                .testTag("recent_project_${project.id}"),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, OutlineHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = project.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${project.scenes.size} ခန်း • ${FormatUtils.formatDurationShort(project.totalEstimatedDurationSeconds)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        ProviderOriginBadge(
                                            providerUsed = project.providerUsed,
                                            isDemoResult = project.isDemoResult
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "ဖွင့်ကြည့်ရန်",
                                    tint = SkyPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
