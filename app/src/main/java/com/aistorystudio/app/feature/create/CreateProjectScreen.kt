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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import com.aistorystudio.app.domain.model.StoryStyle
import org.koin.androidx.compose.koinViewModel

private val QUICK_JATAKA_TOPICS = listOf(
    "မဟောသဓာဇာတ်",
    "သုဝဏ္ဏသာမဇာတ်",
    "ဝေဿန္တရာဇာတ်",
    "မိဂဇာတ်",
    "စန္ဒကိန္နရီဇာတ်"
)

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
                title = "ဇာတ်တော်အသစ် ဖန်တီးမည်",
                subtitle = "ဇာတ်နာမည်ရေးရုံဖြင့် Script • ပုံကြမ်း • အသံ ထုတ်ပေးမည်"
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
                StudioCard(borderColor = StudioColors.GoldSubtleBorder) {
                    Text(
                        "ဇာတ်တော်နာမည် သို့မဟုတ် အကြောင်းအရာ *",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.PrimaryGold
                    )
                    Text(
                        "ငါးရာ့ငါးဆယ် နိပါတ်တော်ထဲမှ ဇာတ်နာမည် သို့မဟုတ် အဓိကအကြောင်းအရာကို ရေးထည့်ပါ။ AI က အတိုချုပ် Script နှင့် သင်ခန်းစာပါ ဇာတ်ဝင်ခန်းများ ခွဲထုတ်ပေးပါမည်။",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioColors.SecondaryText
                    )
                    OutlinedTextField(
                        value = state.storyIdea,
                        onValueChange = viewModel::onIdeaChange,
                        label = { Text("ဇာတ်တော်နာမည် / အကြောင်းအရာ") },
                        placeholder = { Text("ဥပမာ — မဟောသဓာဇာတ်၊ သို့မဟုတ် မိဘကို လုပ်ကျွေးပြုစုသော သားလိမ္မာ...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_idea_input")
                    )
                    Text(
                        "အမြန်ရွေးချယ်ရန်",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioColors.SecondaryText
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_JATAKA_TOPICS.forEach { topic ->
                            SuggestionChip(
                                onClick = {
                                    viewModel.onTitleChange(topic)
                                    viewModel.onIdeaChange("$topic ကို လေးစားစွာ အတိုချုပ် ပုံပြင်သဖွယ် ပြောပြပြီး အဆုံးတွင် တရားသင်ခန်းစာ ထည့်သွင်းပေးပါ။")
                                },
                                label = { Text(topic) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = viewModel::onTitleChange,
                        label = { Text("ခေါင်းစဉ် (မထည့်လည်း AI က အလိုအလျောက်ပေးမည်)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_title_input")
                    )
                }
            }

            item {
                StudioCard {
                    Text("ဗီဒီယို ကြာချိန်", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 45, 60, 90, 120).forEach { sec ->
                            FilterChip(
                                selected = state.targetDurationSeconds == sec,
                                onClick = { viewModel.onDurationSelect(sec) },
                                label = { Text("${sec} စက္ကန့်") }
                            )
                        }
                    }

                    Text("ဇာတ်လမ်းပုံစံ", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryStyle.jatakaFocusedEntries.forEach { st ->
                            FilterChip(
                                selected = state.storyStyle == st,
                                onClick = { viewModel.onStyleSelect(st) },
                                label = { Text(st.displayLabelMy) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.additionalInstructions,
                        onValueChange = viewModel::onInstructionsChange,
                        label = { Text("ထပ်ဆောင်းမှတ်ချက် (မထည့်လည်းရပါ)") },
                        placeholder = { Text("ဥပမာ — ကလေးများ နားလည်လွယ်စေရန် ရိုးရှင်းသော စကားလုံးများ သုံးပေးပါ") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioGoldButton(
                        text = "ဇာတ်လမ်း Script ထုတ်မည်",
                        onClick = { viewModel.createAndGenerateStory(overrideProvider = null) },
                        loading = state.isSubmitting,
                        icon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "create_and_generate_button"
                    )
                    StudioOutlinedButton(
                        text = "Draft သိမ်းမည်",
                        onClick = viewModel::createDraftOnly,
                        enabled = !state.isSubmitting,
                        icon = Icons.Outlined.Save,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "create_draft_only_button"
                    )
                }
            }
        }
    }
}
