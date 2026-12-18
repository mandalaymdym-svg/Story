package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.ImageProviderType
import com.example.domain.MasterCharacterProfile
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint
import java.io.File

@Composable
fun CharacterProfileDialog(
    initialProfile: MasterCharacterProfile,
    referenceImagePath: String?,
    selectedProvider: ImageProviderType,
    onPickReferenceImage: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (MasterCharacterProfile) -> Unit
) {
    var characterName by remember(initialProfile) { mutableStateOf(initialProfile.characterName) }
    var age by remember(initialProfile) { mutableStateOf(initialProfile.age) }
    var gender by remember(initialProfile) { mutableStateOf(initialProfile.gender) }
    var faceDescription by remember(initialProfile) { mutableStateOf(initialProfile.faceDescription) }
    var hairStyle by remember(initialProfile) { mutableStateOf(initialProfile.hairStyle) }
    var clothing by remember(initialProfile) { mutableStateOf(initialProfile.clothing) }
    var bodyShape by remember(initialProfile) { mutableStateOf(initialProfile.bodyShape) }
    var skinTone by remember(initialProfile) { mutableStateOf(initialProfile.skinTone) }
    var distinctiveFeatures by remember(initialProfile) { mutableStateOf(initialProfile.distinctiveFeatures) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(
                            imageVector = Icons.Outlined.Face,
                            contentDescription = null,
                            tint = SkyPrimary
                        )
                        Text(
                            text = "Master Character Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_character_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "ပိတ်မည်"
                        )
                    }
                }

                Text(
                    text = "Scene ၆ မှ ၁၀ ခန်းလုံးတွင် အဓိကဇာတ်ကောင်၏ မျက်နှာ၊ ဆံပင်နှင့် အဝတ်အစား မပြောင်းလဲစေရန် ဤအချက်အလက်များကို Image Prompt တိုင်းတွင် အလိုအလျောက် ထည့်သွင်းပေးပါမည်။",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Reference Image transparency card
                Surface(
                    color = SkySurfaceTint,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = SkyPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (selectedProvider.supportsReferenceImage) {
                                    "Manual Upload မုဒ်တွင် Reference ပုံကို ကြည့်ရှုကိုးကားပြီး Scene ပုံများ ရွေးချယ်တင်နိုင်ပါသည်။"
                                } else {
                                    "လက်ရှိရွေးထားသော ${selectedProvider.displayNameMy} Model သည် Image-to-Image Reference Conditioning ကို မထောက်ပံ့သေးပါ။ ထို့ကြောင့် အောက်ပါ Character Profile စာသား Lock ဖြင့် တစ်သမတ်တည်း ထုတ်လုပ်ပေးမည်ဖြစ်ပြီး Reference ပုံကို Visual ကိုးကားရန်အတွက်သာ သိမ်းဆည်းနိုင်ပါသည်။"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!referenceImagePath.isNullOrBlank() && File(referenceImagePath).exists()) {
                                AsyncImage(
                                    model = File(referenceImagePath),
                                    contentDescription = "Character Reference Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            OutlinedButton(
                                onClick = onPickReferenceImage,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pick_reference_image_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SkyPrimary)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = SkyPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (referenceImagePath.isNullOrBlank()) {
                                        "Visual Reference ပုံရွေးမည်"
                                    } else {
                                        "Reference ပုံပြောင်းမည်"
                                    },
                                    color = SkyPrimary
                                )
                            }
                        }
                    }
                }

                ProfileField("Character Name (ဇာတ်ကောင်အမည်)", characterName) { characterName = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileField("Age (အသက်)", age, Modifier.weight(1f)) { age = it }
                    ProfileField("Gender (ကျား/မ)", gender, Modifier.weight(1f)) { gender = it }
                }
                ProfileField("Skin Tone (အသားအရောင်)", skinTone) { skinTone = it }
                ProfileField("Face Description (မျက်နှာပုံစံ)", faceDescription, minLines = 2) { faceDescription = it }
                ProfileField("Hair Style (ဆံပင်ပုံစံ)", hairStyle) { hairStyle = it }
                ProfileField("Clothing (အဝတ်အစား)", clothing, minLines = 2) { clothing = it }
                ProfileField("Body Shape (ကိုယ်ခန္ဓာပုံစံ)", bodyShape) { bodyShape = it }
                ProfileField("Distinctive Features (ထူးခြားချက်)", distinctiveFeatures, minLines = 2) {
                    distinctiveFeatures = it
                }

                Spacer(modifier = Modifier.height(4.dp))

                SkyPrimaryButton(
                    text = "Character Profile သိမ်းဆည်းမည်",
                    enabled = true,
                    onClick = {
                        onSave(
                            MasterCharacterProfile(
                                characterName = characterName.trim(),
                                age = age.trim(),
                                gender = gender.trim(),
                                faceDescription = faceDescription.trim(),
                                hairStyle = hairStyle.trim(),
                                clothing = clothing.trim(),
                                bodyShape = bodyShape.trim(),
                                skinTone = skinTone.trim(),
                                distinctiveFeatures = distinctiveFeatures.trim()
                            )
                        )
                    },
                    testTag = "save_character_profile_button"
                )
            }
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    minLines: Int = 1,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = minLines,
        maxLines = 4,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp)
    )
}
