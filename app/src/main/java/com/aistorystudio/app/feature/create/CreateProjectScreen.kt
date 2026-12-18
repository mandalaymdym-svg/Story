package com.aistorystudio.app.feature.create

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import org.koin.androidx.compose.koinViewModel

@Composable
fun CreateProjectScreen(
    onOpenStoryEditor: (Long) -> Unit,
    viewModel: CreateProjectViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.openEditorReady, state.createdProjectId) {
        val pid = state.createdProjectId
        if (state.openEditorReady && pid != null && pid > 0L) {
            viewModel.consumeNavigation()
            onOpenStoryEditor(pid)
        }
    }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "ပရောဂျက်အသစ် ဖန်တီးမည်",
                subtitle = "Step 1: Story Idea → Step 2: AI Story Generation"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("create_project_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.errorMy?.let { err ->
                item {
                    StudioBannerMessage(messageMy = err, isError = true, onDismiss = viewModel::clearError)
                }
            }

            state.activeStage?.let { stage ->
                item {
                    StudioCard(borderColor = StudioColors.PrimaryGold) {
                        Text(stage.titleMy, style = MaterialTheme.typography.titleMedium, color = StudioColors.PrimaryGold)
                        Text(stage.detailMy, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = StudioColors.PrimaryGold,
                            trackColor = StudioColors.GoldSubtleBorder
                        )
                    }
                }
            }

            item {
                StudioCard {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = viewModel::onTitleChange,
                        label = { Text("ပုံပြင်ခေါင်းစဉ် (မထည့်လည်းရပါ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_title_input")
                    )
                    OutlinedTextField(
                        value = state.storyIdea,
                        onValueChange = viewModel::onIdeaChange,
                        label = { Text("ပုံပြင်စိတ်ကူး (Story Idea) *") },
                        placeholder = { Text("ဥပမာ — ပုဂံမြေက မီးအိမ်ဟောင်းတစ်လုံးကို ရှာဖွေရင်း...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("create_idea_input")
                    )
                }
            }

            item {
                StudioCard {
                    Text("ဘာသာစကား", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.language == lang,
                                onClick = { viewModel.onLanguageSelect(lang) },
                                label = { Text(lang.displayLabelMy) }
                            )
                        }
                    }

                    Text("ကြာချိန် (စက္ကန့်)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 45, 60, 90, 120).forEach { sec ->
                            FilterChip(
                                selected = state.targetDurationSeconds == sec,
                                onClick = { viewModel.onDurationSelect(sec) },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Text("ပုံပြင်အမျိုးအစား (Genre)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryStyle.entries.forEach { st ->
                            FilterChip(
                                selected = state.storyStyle == st,
                                onClick = { viewModel.onStyleSelect(st) },
                                label = { Text(st.displayLabelMy) }
                            )
                        }
                    }

                    Text("အသံနေအသံထား (Tone)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryTone.entries.forEach { tone ->
                            FilterChip(
                                selected = state.storyTone == tone,
                                onClick = { viewModel.onToneSelect(tone) },
                                label = { Text(tone.displayLabelMy) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.additionalInstructions,
                        onValueChange = viewModel::onInstructionsChange,
                        label = { Text("ထပ်ဆောင်းညွှန်ကြားချက် (Optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioGoldButton(
                        text = "AI ဖြင့် ပုံပြင်ဖန်တီးမည် (Groq / Gemini)",
                        onClick = { viewModel.createAndGenerateStory(overrideProvider = null) },
                        loading = state.isSubmitting,
                        icon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "create_and_generate_button"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioOutlinedButton(
                            text = "Draft သာသိမ်းမည်",
                            onClick = viewModel::createDraftOnly,
                            enabled = !state.isSubmitting,
                            icon = Icons.Outlined.Save,
                            modifier = Modifier.weight(1f),
                            testTag = "create_draft_only_button"
                        )
                        StudioOutlinedButton(
                            text = "Mock စမ်းသပ်",
                            onClick = { viewModel.createAndGenerateStory(overrideProvider = AiProviderId.MOCK) },
                            enabled = !state.isSubmitting,
                            icon = Icons.Outlined.Science,
                            modifier = Modifier.weight(1f),
                            testTag = "create_mock_story_button"
                        )
                    }
                    Text(
                        "မှတ်ချက် — Mock စမ်းသပ်ခလုတ်သည် UI/Workflow Offline စမ်းသပ်ရန်သာဖြစ်ပြီး Real AI မဟုတ်ပါ။",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryText
                    )
                }
            }
        }
    }
}
