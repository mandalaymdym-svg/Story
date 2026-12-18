package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.ProviderConnectionState
import com.example.domain.ProviderDiagnosticStatus
import com.example.ui.components.SkySelectionChip
import com.example.ui.theme.AmberDemoBg
import com.example.ui.theme.AmberDemoText
import com.example.ui.theme.EmeraldRealBg
import com.example.ui.theme.EmeraldRealText
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkySurfaceTint
import com.example.utils.SecuritySanitizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiProviderSettingsScreen(
    settings: AppSettings,
    testingProviders: Set<ManagedApiKeyProvider>,
    generationPreviews: Map<ManagedApiKeyProvider, String>,
    isKeystoreActive: Boolean,
    feedbackMessage: String?,
    onBack: () -> Unit,
    onSaveApiKey: (ManagedApiKeyProvider, String) -> Unit,
    onTestProvider: (ManagedApiKeyProvider, String) -> Unit,
    onSelectPrimaryProvider: (AiProviderType) -> Unit,
    onSelectBackupProvider: (AiProviderType) -> Unit,
    onSetFreeOnlyMode: (Boolean) -> Unit,
    onSetAllowBackupFallback: (Boolean) -> Unit,
    onClearFeedback: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showPaidConfirmationDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        if (!feedbackMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Provider & API Keys",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Groq • Gemini • Hugging Face (Nara Mini V1)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_provider_settings_back")
                    ) {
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
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Security & Keystore Notice Card
                Surface(
                    color = SkySurfaceTint,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = SkyPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isKeystoreActive) {
                                    "Android Keystore AES-256 Encryption အသက်ဝင်နေပါသည်"
                                } else {
                                    "Encrypted Local Key Storage"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "API Key များကို Logcat နှင့် Error Message များတွင် မဖော်ပြပါ။ Android စက်ထဲတွင် Key သိမ်းဆည်းခြင်းသည် လုံးဝမဖောက်ထွင်းနိုင်သော လုံခြုံရေးမဟုတ်သဖြင့် Production အတွက် ကိုယ်ပိုင် Backend Proxy ကို ဦးစားပေးပါ။",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Free Plan Protection Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = SkyPrimary
                            )
                            Text(
                                text = "Free Plan Protection (အခမဲ့ကာကွယ်မှု)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Free Tier Only Mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "No Paid Fallback • No Auto Billing • No Auto Model Upgrade",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.freeOnlyMode,
                                onCheckedChange = { desired ->
                                    if (desired) {
                                        onSetFreeOnlyMode(true)
                                    } else {
                                        showPaidConfirmationDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("free_only_mode_switch"),
                                colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = SkyPrimary)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Backup Free AI သို့ အလိုအလျောက်ပြောင်းမည်",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Primary မအောင်မြင်ပါက သတ်မှတ်ထားသော Free Backup AI ကိုသာ သုံးမည် (Paid API မခေါ်ပါ)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.allowBackupFallback,
                                onCheckedChange = onSetAllowBackupFallback,
                                modifier = Modifier.testTag("backup_fallback_switch"),
                                colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = SkyPrimary)
                            )
                        }
                    }
                }

                // Provider Selection Roles
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, OutlineHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "AI Provider Selection",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Primary Story AI (ပုံပြင်နှင့် Scene ဖန်တီးရန်)",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiProviderType.entries.forEach { provider ->
                                val shortLabel = when (provider) {
                                    AiProviderType.GROQ_API -> "Groq (Primary)"
                                    AiProviderType.GEMINI_FREE -> "Gemini Free"
                                    AiProviderType.LOCAL_DEMO -> "Demo Mode"
                                }
                                SkySelectionChip(
                                    label = shortLabel,
                                    selected = settings.selectedProvider == provider,
                                    onClick = { onSelectPrimaryProvider(provider) },
                                    testTag = "primary_story_chip_${provider.name.lowercase()}"
                                )
                            }
                        }

                        Text(
                            text = "Backup Story AI (အရန် Provider)",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                AiProviderType.GEMINI_FREE to "Gemini Free (Backup)",
                                AiProviderType.GROQ_API to "Groq Free",
                                AiProviderType.LOCAL_DEMO to "Backup မသုံးပါ"
                            ).forEach { (provider, label) ->
                                SkySelectionChip(
                                    label = label,
                                    selected = settings.backupProvider == provider,
                                    onClick = { onSelectBackupProvider(provider) },
                                    testTag = "backup_story_chip_${provider.name.lowercase()}"
                                )
                            }
                        }

                        Text(
                            text = "Myanmar Voice AI: Nara Mini V1 (YeeNyunn/nara-mini-v1)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Three Provider API Key Cards
                ManagedApiKeyProvider.entries.forEach { provider ->
                    val savedKey = when (provider) {
                        ManagedApiKeyProvider.GROQ -> settings.groqApiKey
                        ManagedApiKeyProvider.GEMINI -> settings.geminiApiKey
                        ManagedApiKeyProvider.HUGGING_FACE -> settings.hfToken
                    }
                    ProviderKeyCard(
                        provider = provider,
                        savedKey = savedKey,
                        diagnostics = settings.diagnosticsFor(provider),
                        isTesting = testingProviders.contains(provider),
                        generationPreview = generationPreviews[provider].orEmpty(),
                        onSaveKey = { raw -> onSaveApiKey(provider, raw) },
                        onTestConnection = { raw -> onTestProvider(provider, raw) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPaidConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showPaidConfirmationDialog = false },
            modifier = Modifier.testTag("confirm_disable_free_mode_dialog"),
            title = {
                Text(
                    text = "အခပေးဝန်ဆောင်မှု သတိပေးချက်",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Free Tier Only Mode ကို ပိတ်လိုက်ပါက အခမဲ့ Model Allowlist စစ်ဆေးမှု လျော့ကျနိုင်ပါသည်။ Free Only Mode ကို ဆက်လက်ဖွင့်ထားရန် အကြံပြုပါသည်။ သေချာပါသလား?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetFreeOnlyMode(false)
                        showPaidConfirmationDialog = false
                    },
                    modifier = Modifier.testTag("confirm_disable_free_mode_button")
                ) {
                    Text("အတည်ပြုပိတ်မည်", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaidConfirmationDialog = false }) {
                    Text("Free Mode ဆက်ထားမည်", color = SkyPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ProviderKeyCard(
    provider: ManagedApiKeyProvider,
    savedKey: String,
    diagnostics: ProviderDiagnosticStatus,
    isTesting: Boolean,
    generationPreview: String,
    onSaveKey: (String) -> Unit,
    onTestConnection: (String) -> Unit
) {
    var keyInput by remember(savedKey) { mutableStateOf(savedKey) }
    var showKey by remember { mutableStateOf(false) }

    val effectiveState = if (isTesting) {
        ProviderConnectionState.TESTING
    } else {
        diagnostics.connectionState
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${provider.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (effectiveState == ProviderConnectionState.CONNECTED) 1.5.dp else 1.dp,
            color = if (effectiveState == ProviderConnectionState.CONNECTED) {
                EmeraldRealText.copy(alpha = 0.55f)
            } else {
                OutlineHairline
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Provider Name + Connection Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = SkyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = provider.displayNameMy,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${provider.envVarName} • ${provider.roleLabelMy}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ConnectionStatusBadge(
                    state = effectiveState,
                    testTag = "connection_status_${provider.id}"
                )
            }

            // Masked saved status + Usage status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (savedKey.isNotBlank()) {
                        "သိမ်းထားသော Key: ${SecuritySanitizer.maskApiKey(savedKey)}"
                    } else {
                        "Key မသိမ်းရသေးပါ"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = SkyContainer,
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(
                        text = diagnostics.usageStatusMy.ifBlank { "Free Tier Only" },
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // API Key Input + Show/Hide Toggle
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("${provider.envVarName} (${provider.keyPrefixHint})") },
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showKey = !showKey },
                        modifier = Modifier.testTag("toggle_key_visibility_${provider.id}")
                    ) {
                        Icon(
                            imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Key ပြ/ဖျောက်"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_input_${provider.id}"),
                shape = RoundedCornerShape(14.dp)
            )

            // Save & Test Buttons (both >= 48.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSaveKey(keyInput) },
                    enabled = !isTesting,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_key_button_${provider.id}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SkyPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                        tint = SkyPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save Key",
                        color = SkyPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { onTestConnection(keyInput) },
                    enabled = !isTesting,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("test_connection_button_${provider.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SkyPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = null,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("စစ်ဆေးနေ...", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Test Connection",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Separate Verification Results: Connection Test vs AI Generation Test
            Surface(
                color = SkySurfaceTint,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VerificationCheckPill(
                            label = "Connection Test",
                            passed = diagnostics.connectionTestPassed,
                            tested = diagnostics.lastTestedTimeMillis > 0L,
                            modifier = Modifier.weight(1f)
                        )
                        VerificationCheckPill(
                            label = "AI Generation Test",
                            passed = diagnostics.generationTestPassed,
                            tested = diagnostics.lastTestedTimeMillis > 0L,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val lastTestedFormatted = if (diagnostics.lastTestedTimeMillis > 0L) {
                        SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault())
                            .format(Date(diagnostics.lastTestedTimeMillis))
                    } else {
                        "မစစ်ဆေးရသေးပါ"
                    }

                    Text(
                        text = "Last Tested: $lastTestedFormatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("last_tested_${provider.id}")
                    )

                    if (diagnostics.detectedModelOrEndpoint.isNotBlank()) {
                        Text(
                            text = "Model / Endpoint: ${diagnostics.detectedModelOrEndpoint}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyPrimary
                        )
                    }
                }
            }

            if (generationPreview.isNotBlank()) {
                Surface(
                    color = EmeraldRealBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "AI Generation Result: $generationPreview",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldRealText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (diagnostics.errorMessageMy.isNotBlank()) {
                Surface(
                    color = ErrorContainerLight,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("error_message_${provider.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = diagnostics.errorMessageMy,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBadge(
    state: ProviderConnectionState,
    testTag: String
) {
    val (bg, fg) = when (state) {
        ProviderConnectionState.CONNECTED -> EmeraldRealBg to EmeraldRealText
        ProviderConnectionState.FAILED -> ErrorContainerLight to ErrorRed
        ProviderConnectionState.TESTING -> SkyContainer to SkyPrimary
        ProviderConnectionState.SAVED_UNTESTED -> AmberDemoBg to AmberDemoText
        ProviderConnectionState.NOT_CONFIGURED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = state.displayLabelMy,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun VerificationCheckPill(
    label: String,
    passed: Boolean,
    tested: Boolean,
    modifier: Modifier = Modifier
) {
    val (bg, fg, statusText) = when {
        !tested -> Triple(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "မစစ်ဆေးရသေး"
        )
        passed -> Triple(EmeraldRealBg, EmeraldRealText, "အောင်မြင်")
        else -> Triple(ErrorContainerLight, ErrorRed, "မအောင်မြင်")
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OutlineHairline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (tested && passed) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
            }
        }
    }
}
