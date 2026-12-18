package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiConnectionTester
import com.example.data.SettingsRepository
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.ManagedApiKeyProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AiProviderSettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val connectionTester: AiConnectionTester
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val isAndroidKeystoreActive: Boolean =
        settingsRepository.secureKeyStore.isHardwareOrAndroidKeystoreActive()

    private val _testingProviders = MutableStateFlow<Set<ManagedApiKeyProvider>>(emptySet())
    val testingProviders: StateFlow<Set<ManagedApiKeyProvider>> = _testingProviders.asStateFlow()

    private val _generationPreviews = MutableStateFlow<Map<ManagedApiKeyProvider, String>>(emptyMap())
    val generationPreviews: StateFlow<Map<ManagedApiKeyProvider, String>> = _generationPreviews.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun saveApiKey(provider: ManagedApiKeyProvider, rawKey: String) {
        viewModelScope.launch {
            settingsRepository.saveManagedApiKey(provider, rawKey)
            _generationPreviews.update { it - provider }
            _feedbackMessage.value = if (rawKey.isBlank()) {
                "${provider.envVarName} ကို လုံခြုံစွာ ဖယ်ရှားပြီးပါပြီ။"
            } else {
                "${provider.envVarName} ကို Keystore ဖြင့် Encrypt လုပ်ပြီး သိမ်းဆည်းပြီးပါပြီ။"
            }
        }
    }

    fun testProvider(provider: ManagedApiKeyProvider, currentInputKey: String) {
        if (_testingProviders.value.contains(provider)) return
        viewModelScope.launch {
            _testingProviders.update { it + provider }
            try {
                val trimmedInput = currentInputKey.trim()
                if (trimmedInput.isNotBlank()) {
                    val savedExisting = settingsRepository.secureKeyStore.getKey(provider)
                    if (trimmedInput != savedExisting) {
                        settingsRepository.saveManagedApiKey(provider, trimmedInput)
                    }
                }
                val result = connectionTester.testProvider(
                    provider = provider,
                    candidateKeyOverride = trimmedInput.ifBlank { null }
                )
                if (result.generationPreviewMy.isNotBlank()) {
                    _generationPreviews.update { it + (provider to result.generationPreviewMy) }
                } else {
                    _generationPreviews.update { it - provider }
                }
                _feedbackMessage.value = if (result.diagnostics.connectionTestPassed &&
                    result.diagnostics.generationTestPassed
                ) {
                    "${provider.displayNameMy} Connection နှင့် AI Generation စမ်းသပ်မှု အောင်မြင်ပါသည်။"
                } else {
                    result.diagnostics.errorMessageMy.ifBlank {
                        "${provider.displayNameMy} စမ်းသပ်မှု မအောင်မြင်ပါ။"
                    }
                }
            } finally {
                _testingProviders.update { it - provider }
            }
        }
    }

    fun selectPrimaryProvider(provider: AiProviderType) {
        viewModelScope.launch {
            settingsRepository.updateProvider(provider)
            _feedbackMessage.value = "Primary Story AI ကို ${provider.displayNameMy} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun selectBackupProvider(provider: AiProviderType) {
        viewModelScope.launch {
            settingsRepository.updateBackupProvider(provider)
            _feedbackMessage.value = "Backup Story AI ကို ${provider.displayNameMy} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun setFreeOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateFreeOnlyMode(enabled)
            _feedbackMessage.value = if (enabled) {
                "Free Tier Only Mode ဖွင့်ထားပါသည်။ Paid API မည်သည့်အခါမျှ မခေါ်ပါ။"
            } else {
                "Free Tier Only Mode ကို အသုံးပြုသူအတည်ပြုချက်ဖြင့် ပိတ်ထားပါသည်။"
            }
        }
    }

    fun setAllowBackupFallback(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateAllowBackupFallback(enabled)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val connectionTester: AiConnectionTester
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiProviderSettingsViewModel(settingsRepository, connectionTester) as T
        }
    }
}
