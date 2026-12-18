package com.aistorystudio.app.feature.projects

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioEmptyState
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProjectsScreen(
    onCreateNew: () -> Unit,
    onOpenEditor: (Long) -> Unit,
    onOpenVideoEditor: (Long) -> Unit,
    viewModel: ProjectsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var renameTarget by remember { mutableStateOf<StoryProject?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<StoryProject?>(null) }

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "ကျွန်ုပ်၏ ပရောဂျက်များ",
                subtitle = "စုစုပေါင်း ${state.projects.size} ခု",
                actions = {
                    IconButton(onClick = viewModel::toggleSortOrder, modifier = Modifier.testTag("projects_sort_button")) {
                        Icon(
                            Icons.Outlined.Sort,
                            contentDescription = "အစဉ်လိုက်စီမည်",
                            tint = StudioColors.PrimaryGold
                        )
                    }
                    IconButton(onClick = onCreateNew, modifier = Modifier.testTag("projects_add_button")) {
                        Icon(Icons.Outlined.Add, contentDescription = "ပရောဂျက်အသစ်", tint = StudioColors.PrimaryGold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("projects_screen")
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::updateSearch,
                placeholder = { Text("ပရောဂျက် ရှာဖွေမည်...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = StudioColors.PrimaryGold) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("projects_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.sortOrder == ProjectSortOrder.NEWEST) "အသစ်ဆုံးမှ အဟောင်းဆုံး" else "အဟောင်းဆုံးမှ အသစ်ဆုံး",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.SecondaryGold
                )
            }

            state.feedbackMy?.let { msg ->
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    StudioBannerMessage(messageMy = msg, onDismiss = viewModel::dismissFeedback)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.projects.isEmpty()) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            titleMy = "ပရောဂျက် မတွေ့ရှိပါ",
                            messageMy = if (state.query.isBlank()) "ပရောဂျက်အသစ် ဖန်တီးပြီး စတင်လိုက်ပါ။"
                            else "ရှာဖွေမှု စကားလုံးနှင့် ကိုက်ညီသော ပရောဂျက်မရှိပါ။",
                            actionLabel = "ပရောဂျက်အသစ် ဖန်တီးမည်",
                            onAction = onCreateNew
                        )
                    }
                } else {
                    items(state.projects, key = { it.id }) { project ->
                        StudioCard(
                            modifier = Modifier
                                .clickable { onOpenEditor(project.id) }
                                .testTag("project_item_${project.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        project.storyIdea,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioColors.SecondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge(
                                    text = if (project.isMockGenerated) "MOCK" else project.projectStatus.displayLabelMy,
                                    color = if (project.isMockGenerated) StudioColors.WarningAmber else StudioColors.PrimaryGold
                                )
                            }
                            Text(
                                "${project.language.displayLabelMy} • ${project.scenes.size} ခန်း • ${project.characters.size} ဇာတ်ကောင် • ${project.targetDurationSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.SecondaryGold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioOutlinedButton(
                                    text = "Editor",
                                    onClick = { onOpenEditor(project.id) },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        renameTarget = project
                                        renameDraft = project.title
                                    },
                                    modifier = Modifier.testTag("project_rename_${project.id}")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "အမည်ပြောင်း", tint = StudioColors.PrimaryGold)
                                }
                                IconButton(
                                    onClick = { viewModel.duplicateProject(project.id) },
                                    modifier = Modifier.testTag("project_duplicate_${project.id}")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "မိတ္တူပွား", tint = StudioColors.SecondaryGold)
                                }
                                IconButton(
                                    onClick = { deleteTarget = project },
                                    modifier = Modifier.testTag("project_delete_${project.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "ဖျက်မည်", tint = StudioColors.DangerRed)
                                }
                            }
                            TextButton(onClick = { onOpenVideoEditor(project.id) }) {
                                Text("Video Timeline & Export ဖွင့်မည် →", color = StudioColors.PrimaryGold)
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = StudioColors.CardSurface,
            title = { Text("ပရောဂျက်အမည် ပြောင်းမည်") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("အမည်အသစ်") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameProject(target.id, renameDraft)
                    renameTarget = null
                }) { Text("သိမ်းမည်", color = StudioColors.PrimaryGold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("ပယ်ဖျက်", color = StudioColors.SecondaryText) }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = StudioColors.CardSurface,
            title = { Text("ပရောဂျက် ဖျက်မလား?") },
            text = { Text("\"${target.title}\" နှင့် ချိတ်ဆက်ထားသော ပုံ၊ အသံနှင့် ဗီဒီယိုဖိုင်အားလုံး ဖျက်သိမ်းသွားပါမည်။") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteProject(target.id)
                    deleteTarget = null
                }) { Text("ဖျက်မည်", color = StudioColors.DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("မဖျက်တော့ပါ", color = StudioColors.SecondaryText) }
            }
        )
    }
}
