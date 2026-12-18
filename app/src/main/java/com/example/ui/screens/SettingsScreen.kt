package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.ImageProviderType
import com.example.domain.NaraVoiceOption
import com.example.domain.StoryLanguage
import com.example.presentation.HomeViewModel
import com.example.ui.components.SkyPrimaryButton
import com.example.ui.components.SkySelectionChip
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint

@Composable
fun SettingsScreen(
    settings: AppSettings,
    savedFeedback: String?,
    onOpenAiProviderSettings: () -> Unit,
    onSelectProvider: (AiProviderType) -> Unit,
    onSelectImageProvider: (ImageProviderType) -> Unit,
    onSelectDefaultVoice: (NaraVoiceOption) -> Unit,
    onSetDefaultDuration: (Int) -> Unit,
    onSetDefaultLanguage: (StoryLanguage) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onSaveGroqKey: (String) -> Unit,
    onClearFeedback: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    var geminiKeyInput by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var groqKeyInput by remember(settings.groqApiKey) { mutableStateOf(settings.groqApiKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGroqKey by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(savedFeedback) {
        if (!savedFeedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(savedFeedback)
            onClearFeedback()
        }
    }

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
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // AI Provider Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "AI Story Writer Provider",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "အခမဲ့ Tier ဝန်ဆောင်မှုများကိုသာ အသုံးပြုထားပါသည်။ Paid API သို့ အလိုအလျောက် ပြောင်းလဲခြင်း မပြုပါ။",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AiProviderType.entries.forEach { provider ->
                    val selected = settings.selectedProvider == provider
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectProvider(provider) }
                            .testTag("provider_option_${provider.name.lowercase()}"),
                        color = if (selected) SkySurfaceTint else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SkyPrimary else OutlineHairline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectProvider(provider) },
                                colors = RadioButtonDefaults.colors(selectedColor = SkyPrimary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.displayNameMy,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = provider.subtitleMy,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Prominent entry to Dedicated AI Provider & API Keys Screen
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenAiProviderSettings)
                    .testTag("open_ai_provider_settings_button"),
                color = SkySurfaceTint,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, SkyPrimary.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = SkyPrimary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Provider နှင့် API Key ၃ ခု စီမံရန်",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Groq • Gemini • HF_TOKEN (Android Keystore Encryption + Connection Test)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "ဖွင့်မည်",
                        tint = SkyPrimary
                    )
                }
            }

            // Optional Gemini Free API Key
            if (settings.selectedProvider == AiProviderType.GEMINI_FREE) {
                ApiKeyInputCard(
                    title = "Gemini Free API Key (Optional)",
                    description = "AI Studio Secrets panel မှ GEMINI_API_KEY သို့မဟုတ် သင့်ကိုယ်ပိုင် Free API Key ထည့်သွင်းနိုင်ပါသည်။ Key ကို ဖုန်းအတွင်း၌သာ သိမ်းဆည်းပါသည်။",
                    placeholder = "AIza...",
                    value = geminiKeyInput,
                    onValueChange = { geminiKeyInput = it },
                    showKey = showGeminiKey,
                    onToggleVisibility = { showGeminiKey = !showGeminiKey },
                    onSave = { onSaveGeminiKey(geminiKeyInput) },
                    buttonText = "Gemini Key သိမ်းဆည်းမည်",
                    inputTestTag = "gemini_api_key_input",
                    buttonTestTag = "save_gemini_key_button"
                )
            }

            // Optional Groq Free API Key
            if (settings.selectedProvider == AiProviderType.GROQ_API) {
                ApiKeyInputCard(
                    title = "Groq Free API Key (Optional)",
                    description = "Key ကို သင့်ဖုန်းအတွင်း၌သာ သိမ်းဆည်းထားမည်ဖြစ်ပြီး Logcat သို့မဟုတ် Code ထဲတွင် ထည့်သွင်းမထားပါ။",
                    placeholder = "gsk_...",
                    value = groqKeyInput,
                    onValueChange = { groqKeyInput = it },
                    showKey = showGroqKey,
                    onToggleVisibility = { showGroqKey = !showGroqKey },
                    onSave = { onSaveGroqKey(groqKeyInput) },
                    buttonText = "Groq Key သိမ်းဆည်းမည်",
                    inputTestTag = "groq_api_key_input",
                    buttonTestTag = "save_groq_key_button"
                )
            }

            // Image Generation Provider
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Scene Image Provider (9:16)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ImageProviderType.entries.forEach { imageProvider ->
                    val selected = settings.selectedImageProvider == imageProvider
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectImageProvider(imageProvider) }
                            .testTag("image_provider_option_${imageProvider.name.lowercase()}"),
                        color = if (selected) SkySurfaceTint else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SkyPrimary else OutlineHairline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectImageProvider(imageProvider) },
                                colors = RadioButtonDefaults.colors(selectedColor = SkyPrimary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = imageProvider.displayNameMy,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = imageProvider.subtitleMy,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Default Voiceover Voice
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ပုံမှန် မြန်မာ Voiceover အသံ (Nara Mini V1)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NaraVoiceOption.entries.forEach { voice ->
                        SkySelectionChip(
                            label = voice.displayNameMy,
                            selected = settings.defaultVoiceId.equals(voice.voiceId, ignoreCase = true),
                            onClick = { onSelectDefaultVoice(voice) },
                            testTag = "settings_voice_${voice.voiceId}"
                        )
                    }
                }
            }

            // Default Duration
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ပုံမှန် ဗီဒီယိုကြာချိန်",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeViewModel.DURATION_OPTIONS.forEach { seconds ->
                        SkySelectionChip(
                            label = "$seconds စက္ကန့်",
                            selected = settings.defaultDurationSeconds == seconds,
                            onClick = { onSetDefaultDuration(seconds) },
                            testTag = "settings_duration_$seconds"
                        )
                    }
                }
            }

            // Default Language
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ပုံမှန် ဘာသာစကား",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StoryLanguage.entries.forEach { lang ->
                        SkySelectionChip(
                            label = lang.displayLabel,
                            selected = settings.defaultLanguage == lang,
                            onClick = { onSetDefaultLanguage(lang) },
                            testTag = "settings_language_${lang.name.lowercase()}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun ApiKeyInputCard(
    title: String,
    description: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    showKey: Boolean,
    onToggleVisibility: () -> Unit,
    onSave: () -> Unit,
    buttonText: String,
    inputTestTag: String,
    buttonTestTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, OutlineHairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(placeholder) },
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = onToggleVisibility) {
                        Icon(
                            imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Key ပြ/ဖျောက်"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag),
                shape = RoundedCornerShape(14.dp)
            )
            SkyPrimaryButton(
                text = buttonText,
                enabled = true,
                onClick = onSave,
                testTag = buttonTestTag
            )
        }
    }
}
