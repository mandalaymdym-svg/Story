package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneEditorSheet(
    scene: StoryScene,
    onDismiss: () -> Unit,
    onSave: (StoryScene) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(scene) { mutableStateOf(scene.sceneTitle) }
    var description by remember(scene) { mutableStateOf(scene.sceneDescription) }
    var narration by remember(scene) { mutableStateOf(scene.narrationText) }
    var imagePrompt by remember(scene) { mutableStateOf(scene.imagePrompt) }
    var durationSeconds by remember(scene) { mutableIntStateOf(scene.estimatedDurationSeconds) }
    var characterDesc by remember(scene) { mutableStateOf(scene.characterDescription) }
    var environmentDesc by remember(scene) { mutableStateOf(scene.environmentDescription) }
    var cameraDir by remember(scene) { mutableStateOf(scene.cameraDirection) }
    var mood by remember(scene) { mutableStateOf(scene.moodAndEmotion) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "အခန်း ${scene.sceneNumber} ကို ပြင်ဆင်ရန်",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("အခန်းခေါင်းစဉ် (Scene Title)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_edit_title"),
                shape = RoundedCornerShape(14.dp)
            )

            // Estimated Duration Stepper (with 48.dp touch targets)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ခန့်မှန်းကြာချိန်",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (durationSeconds > 3) durationSeconds-- },
                            modifier = Modifier.testTag("scene_duration_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "ကြာချိန်လျှော့ရန်",
                                tint = SkyPrimary
                            )
                        }
                        Surface(
                            color = SkyContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "$durationSeconds စက္ကန့်",
                                style = MaterialTheme.typography.labelLarge,
                                color = SkyPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = { if (durationSeconds < 30) durationSeconds++ },
                            modifier = Modifier.testTag("scene_duration_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "ကြာချိန်တိုးရန်",
                                tint = SkyPrimary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = narration,
                onValueChange = { narration = it },
                label = { Text("ပုံပြင်ပြောစာသား (Narration Text)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_edit_narration"),
                minLines = 3,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("မြင်ကွင်းဖော်ပြချက် (Scene Description)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_edit_description"),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = imagePrompt,
                onValueChange = { imagePrompt = it },
                label = { Text("ပုံထုတ်လုပ်ရန် Prompt (Image Prompt)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_edit_image_prompt"),
                minLines = 3,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = characterDesc,
                onValueChange = { characterDesc = it },
                label = { Text("ဇာတ်ကောင်ဖော်ပြချက် (Character)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = environmentDesc,
                onValueChange = { environmentDesc = it },
                label = { Text("ပတ်ဝန်းကျင်ဖော်ပြချက် (Environment)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cameraDir,
                    onValueChange = { cameraDir = it },
                    label = { Text("ကင်မရာ (Camera)") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = mood,
                    onValueChange = { mood = it },
                    label = { Text("ခံစားချက် (Mood)") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("မလုပ်တော့ပါ")
                }
                SkyPrimaryButton(
                    text = "သိမ်းဆည်းမည်",
                    enabled = title.isNotBlank() && narration.isNotBlank(),
                    onClick = {
                        onSave(
                            scene.copy(
                                sceneTitle = title.trim(),
                                sceneDescription = description.trim(),
                                narrationText = narration.trim(),
                                imagePrompt = imagePrompt.trim(),
                                estimatedDurationSeconds = durationSeconds,
                                characterDescription = characterDesc.trim(),
                                environmentDescription = environmentDesc.trim(),
                                cameraDirection = cameraDir.trim(),
                                moodAndEmotion = mood.trim()
                            )
                        )
                    },
                    testTag = "save_scene_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun EditStoryDialog(
    project: StoryProject,
    onDismiss: () -> Unit,
    onSave: (newTitle: String, newStoryText: String, newMasterCharacter: String) -> Unit
) {
    var title by remember(project) { mutableStateOf(project.title) }
    var storyText by remember(project) { mutableStateOf(project.storyText) }
    var masterChar by remember(project) { mutableStateOf(project.masterCharacterDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ပုံပြင်စာသား ပြင်ဆင်ရန်",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("ပုံပြင်ခေါင်းစဉ်") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_story_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = storyText,
                    onValueChange = { storyText = it },
                    label = { Text("ပုံပြင်ဇာတ်လမ်း အပြည့်အစုံ") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_story_text_input"),
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = masterChar,
                    onValueChange = { masterChar = it },
                    label = { Text("Master Character Consistency") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, storyText, masterChar) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_edit_story_button")
            ) {
                Text("သိမ်းဆည်းမည်", color = SkyPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("မလုပ်တော့ပါ")
            }
        }
    )
}
