package com.aistorystudio.app.feature.settings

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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistorystudio.app.core.common.TimeFormatters
import com.aistorystudio.app.core.designsystem.StatusBadge
import com.aistorystudio.app.core.designsystem.StudioBannerMessage
import com.aistorystudio.app.core.designsystem.StudioCard
import com.aistorystudio.app.core.designsystem.StudioColors
import com.aistorystudio.app.core.designsystem.StudioGoldButton
import com.aistorystudio.app.core.designsystem.StudioOutlinedButton
import com.aistorystudio.app.core.designsystem.StudioTopBar
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ConnectionState
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.ProviderConfig
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings

    Scaffold(
        containerColor = StudioColors.Obsidian,
        topBar = {
            StudioTopBar(
                title = "AI Provider နှင့် လုံခြုံရေး ဆက်တင်",
                subtitle = if (settings.isKeystoreBacked) "AndroidKeyStore AES-256 Encrypted" else "Encrypted Local Fallback"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StudioColors.Obsidian)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.statusMessageMy?.let { msg ->
                item { StudioBannerMessage(msg, onDismiss = viewModel::dismissMessages) }
            }
            state.errorMessageMy?.let { err ->
                item { StudioBannerMessage(err, isError = true, onDismiss = viewModel::dismissMessages) }
            }

            // Free Only Policy & Security Notice
            item {
                StudioCard(borderColor = StudioColors.SuccessGreen.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Free-Only Policy (No Auto-Charge)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Paid API သို့ အလိုအလျောက်မပြောင်းပါ။ Free Quota ပြည့်ပါက ရပ်တန့်ပြီး ရှင်းလင်းစွာ အသိပေးပါမည်။",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = settings.freeOnlyMode,
                            onCheckedChange = viewModel::setFreeOnlyMode,
                            modifier = Modifier.testTag("settings_free_only_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Backup Story Fallback", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Primary Provider မရရှိပါက သတ်မှတ်ထားသော Free Secondary သို့ ပြောင်းစမ်းမည်။",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = settings.allowAutoFallback,
                            onCheckedChange = viewModel::setAllowAutoFallback
                        )
                    }
                    Text(
                        "လုံခြုံရေး အသိပေးချက် — API Key များကို Android Keystore ဖြင့် Encrypt သိမ်းဆည်းထားသော်လည်း App Data Clear လုပ်ပါက ပျောက်ဆုံးနိုင်ပါသည်။ Public Release အတွက် Backend Proxy သုံးခြင်းက အလုံခြုံဆုံးဖြစ်သည်။",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryGold
                    )
                }
            }

            // Primary / Secondary Story Provider Selector
            item {
                StudioCard {
                    Text("Primary Story Provider", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(AiProviderId.GROQ, AiProviderId.GEMINI, AiProviderId.MOCK).forEach { id ->
                            FilterChip(
                                selected = settings.primaryStoryProvider == id,
                                onClick = { viewModel.setPrimaryProvider(id) },
                                label = { Text(id.displayName) }
                            )
                        }
                    }
                    Text("Secondary (Backup) Provider", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.backupStoryProvider == AiProviderId.GEMINI,
                            onClick = { viewModel.setBackupProvider(AiProviderId.GEMINI) },
                            label = { Text("Gemini") }
                        )
                        FilterChip(
                            selected = settings.backupStoryProvider == AiProviderId.GROQ,
                            onClick = { viewModel.setBackupProvider(AiProviderId.GROQ) },
                            label = { Text("Groq") }
                        )
                        FilterChip(
                            selected = settings.backupStoryProvider == null,
                            onClick = { viewModel.setBackupProvider(null) },
                            label = { Text("ပိတ်ထားမည်") }
                        )
                    }
                }
            }

            // Individual AI Provider Key Cards
            listOf(AiProviderId.GROQ, AiProviderId.GEMINI, AiProviderId.HUGGING_FACE).forEach { providerId ->
                item(key = providerId.storageKey) {
                    ProviderCredentialCard(
                        config = settings.configFor(providerId),
                        onSaveSecret = { viewModel.saveSecret(providerId, it) },
                        onSelectModel = { viewModel.selectModel(providerId, it) },
                        onTestAuth = { viewModel.testAuthOnly(providerId) },
                        onTestGeneration = { viewModel.testRealGeneration(providerId) }
                    )
                }
            }

            // Image Provider Configuration
            item {
                var customUrl by remember(settings.customImageEndpointUrl) { mutableStateOf(settings.customImageEndpointUrl) }
                var customModel by remember(settings.customImageModelId) { mutableStateOf(settings.customImageModelId) }
                StudioCard {
                    Text("Image Generation Provider", style = MaterialTheme.typography.titleMedium)
                    ImageProviderOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.selectedImageProvider == option,
                            onClick = { viewModel.setSelectedImageProvider(option) },
                            label = { Text(option.displayNameMy) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        settings.selectedImageProvider.availabilityMy,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.SecondaryGold
                    )
                    if (settings.selectedImageProvider == ImageProviderOption.CUSTOM_COMPATIBLE_API) {
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            label = { Text("Custom HTTPS Image Endpoint URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customModel,
                            onValueChange = { customModel = it },
                            label = { Text("Custom Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        StudioOutlinedButton(
                            text = "Custom Image Config သိမ်းမည်",
                            onClick = { viewModel.setCustomImageConfig(customUrl, customModel) }
                        )
                    }
                }
            }

            // Backend Proxy Placeholder Config
            item {
                var proxyUrl by remember(settings.backendProxyBaseUrl) { mutableStateOf(settings.backendProxyBaseUrl) }
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Backend Proxy (Production)", style = MaterialTheme.typography.titleMedium)
                            Text("Public APK ဖြန့်ဝေရာတွင် Server-side Proxy ဖြင့် Key များကို ကာကွယ်နိုင်ရန်", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = settings.backendProxyEnabled,
                            onCheckedChange = { viewModel.setBackendProxy(it, proxyUrl) }
                        )
                    }
                    if (settings.backendProxyEnabled) {
                        OutlinedTextField(
                            value = proxyUrl,
                            onValueChange = { proxyUrl = it },
                            label = { Text("Proxy HTTPS Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        StudioOutlinedButton(
                            text = "Proxy URL သိမ်းမည်",
                            onClick = { viewModel.setBackendProxy(true, proxyUrl) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderCredentialCard(
    config: ProviderConfig,
    onSaveSecret: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onTestAuth: () -> Unit,
    onTestGeneration: () -> Unit
) {
    var inputKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    val models = SupportedModelsConfig.modelsFor(config.providerId)

    val badgeColor = when (config.connectionStatus) {
        ConnectionState.CONNECTED -> StudioColors.SuccessGreen
        ConnectionState.AUTH_VERIFIED_ONLY -> StudioColors.WarningAmber
        ConnectionState.RATE_LIMITED -> StudioColors.WarningAmber
        ConnectionState.FAILED -> StudioColors.DangerRed
        else -> StudioColors.SecondaryText
    }

    StudioCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = config.providerId.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.PrimaryText
            )
            Text(
                text = config.providerId.subtitleMy,
                style = MaterialTheme.typography.bodyMedium,
                color = StudioColors.SecondaryText
            )
            StatusBadge(text = config.connectionStatus.displayLabelMy, color = badgeColor)
        }

        if (config.hasSecretSaved) {
            Text(
                "သိမ်းထားသော Key: ${config.maskedSecret}",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.SuccessGreen
            )
        }

        OutlinedTextField(
            value = inputKey,
            onValueChange = { inputKey = it },
            label = { Text("${config.providerId.displayName} Key / Token အသစ်") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showKey) "ဖျောက်မည်" else "ပြမည်",
                        tint = StudioColors.PrimaryGold
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("secret_input_${config.providerId.storageKey}")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioGoldButton(
                text = "သိမ်းဆည်းမည်",
                onClick = {
                    if (inputKey.isNotBlank()) {
                        onSaveSecret(inputKey)
                        inputKey = ""
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "save_key_${config.providerId.storageKey}"
            )
            StudioOutlinedButton(
                text = "Key ဖျက်မည်",
                onClick = {
                    onSaveSecret("")
                    inputKey = ""
                },
                enabled = config.hasSecretSaved,
                borderColor = StudioColors.DangerRed
            )
        }

        Text("Model ရွေးချယ်မှု", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            models.forEach { m ->
                FilterChip(
                    selected = config.selectedModel == m.id,
                    onClick = { onSelectModel(m.id) },
                    label = { Text(m.displayName) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioOutlinedButton(
                text = "Auth စစ်မည်",
                onClick = onTestAuth,
                modifier = Modifier.weight(1f),
                testTag = "test_auth_${config.providerId.storageKey}"
            )
            if (config.providerId != AiProviderId.HUGGING_FACE) {
                StudioOutlinedButton(
                    text = "Real Test",
                    onClick = onTestGeneration,
                    modifier = Modifier.weight(1f),
                    testTag = "test_gen_${config.providerId.storageKey}"
                )
            }
        }

        if (config.lastTestedAt > 0L) {
            Text(
                "နောက်ဆုံး စစ်ဆေးချိန်: ${TimeFormatters.formatTimestamp(config.lastTestedAt)}",
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (config.lastTestPreview.isNotBlank()) {
            Text(config.lastTestPreview, style = MaterialTheme.typography.bodyMedium, color = StudioColors.SuccessGreen)
        }
        if (config.lastErrorMessageMy.isNotBlank()) {
            Text(config.lastErrorMessageMy, style = MaterialTheme.typography.bodyMedium, color = StudioColors.DangerRed)
        }
    }
}
