package com.aistorystudio.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.StudioSettingsState
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: StudioSettingsState = StudioSettingsState(),
    val statusMessageMy: String? = null,
    val errorMessageMy: String? = null
)

class SettingsViewModel(
    private val settingsRepository: ProviderSettingsRepository
) : ViewModel() {

    private val statusMsg = MutableStateFlow<String?>(null)
    private val errorMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.observeSettings(),
        statusMsg,
        errorMsg
    ) { settings, msg, err ->
        SettingsUiState(settings = settings, statusMessageMy = msg, errorMessageMy = err)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun saveSecret(providerId: AiProviderId, value: String) {
        viewModelScope.launch {
            settingsRepository.saveSecret(providerId, value)
            statusMsg.value = if (value.isBlank()) {
                "${providerId.displayName} Key ကို ဖျက်ပြီးပါပြီ။"
            } else {
                "${providerId.displayName} Key ကို Encrypted Keystore ထဲသို့ သိမ်းဆည်းပြီးပါပြီ။"
            }
            errorMsg.value = null
        }
    }

    fun selectModel(providerId: AiProviderId, modelId: String) {
        viewModelScope.launch { settingsRepository.selectModel(providerId, modelId) }
    }

    fun setPrimaryProvider(providerId: AiProviderId) {
        viewModelScope.launch { settingsRepository.setPrimaryStoryProvider(providerId) }
    }

    fun setBackupProvider(providerId: AiProviderId?) {
        viewModelScope.launch { settingsRepository.setBackupStoryProvider(providerId) }
    }

    fun setFreeOnlyMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setFreeOnlyMode(enabled) }
    }

    fun setAllowAutoFallback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAllowAutoFallback(enabled) }
    }

    fun setSelectedImageProvider(option: ImageProviderOption) {
        viewModelScope.launch { settingsRepository.setSelectedImageProvider(option) }
    }

    fun setHfImageModel(modelId: String) {
        viewModelScope.launch { settingsRepository.setHfImageModel(modelId) }
    }

    fun setCustomImageConfig(endpoint: String, modelId: String) {
        viewModelScope.launch {
            settingsRepository.setCustomImageConfig(endpoint, modelId)
            statusMsg.value = "Custom Image API သိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun setBackendProxy(enabled: Boolean, baseUrl: String) {
        viewModelScope.launch {
            settingsRepository.setBackendProxyConfig(enabled, baseUrl)
            statusMsg.value = "Backend Proxy ဆက်တင် သိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun testAuthOnly(providerId: AiProviderId) {
        viewModelScope.launch {
            statusMsg.value = null
            errorMsg.value = null
            val res = settingsRepository.testAuthenticationOnly(providerId)
            if (res.lastErrorMessageMy.isNotBlank()) errorMsg.value = res.lastErrorMessageMy
            else statusMsg.value = res.lastTestPreview.ifBlank { "Auth စစ်ဆေးမှု ပြီးစီးပါပြီ။" }
        }
    }

    fun testRealGeneration(providerId: AiProviderId) {
        viewModelScope.launch {
            statusMsg.value = null
            errorMsg.value = null
            val res = settingsRepository.testRealGeneration(providerId)
            if (res.lastErrorMessageMy.isNotBlank()) errorMsg.value = res.lastErrorMessageMy
            else statusMsg.value = res.lastTestPreview.ifBlank { "Generation စမ်းသပ်မှု အောင်မြင်ပါသည်။" }
        }
    }

    fun dismissMessages() {
        statusMsg.value = null
        errorMsg.value = null
    }
}
