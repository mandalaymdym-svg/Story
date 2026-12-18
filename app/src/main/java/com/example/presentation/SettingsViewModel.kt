package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.ImageProviderType
import com.example.domain.NaraVoiceOption
import com.example.domain.StoryLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _savedFeedback = MutableStateFlow<String?>(null)
    val savedFeedback: StateFlow<String?> = _savedFeedback.asStateFlow()

    fun selectProvider(provider: AiProviderType) {
        viewModelScope.launch {
            settingsRepository.updateProvider(provider)
            _savedFeedback.value = "${provider.displayNameMy} ကို ပြောင်းလဲသိမ်းဆည်းပြီးပါပြီ။"
        }
    }

    fun selectImageProvider(provider: ImageProviderType) {
        viewModelScope.launch {
            settingsRepository.updateImageProvider(provider)
            _savedFeedback.value = "ပုံထုတ်လုပ်မှု Provider ကို ${provider.displayNameMy} သို့ ပြောင်းလဲပြီးပါပြီ။"
        }
    }

    fun selectDefaultVoice(voice: NaraVoiceOption) {
        viewModelScope.launch {
            settingsRepository.updateDefaultVoiceId(voice.voiceId)
            _savedFeedback.value = "ပုံမှန် Voiceover အသံကို ${voice.displayNameMy} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun setDefaultDuration(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.updateDefaultDuration(seconds)
            _savedFeedback.value = "ပုံမှန်ဗီဒီယိုကြာချိန်ကို $seconds စက္ကန့် သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun setDefaultLanguage(language: StoryLanguage) {
        viewModelScope.launch {
            settingsRepository.updateDefaultLanguage(language)
            _savedFeedback.value = "ပုံမှန်ဘာသာစကားကို ${language.displayLabel} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun saveGeminiApiKey(key: String) {
        viewModelScope.launch {
            settingsRepository.updateGeminiApiKey(key)
            _savedFeedback.value = if (key.isBlank()) {
                "Gemini API Key ကို ဖယ်ရှားပြီးပါပြီ။"
            } else {
                "Gemini API Key ကို လုံခြုံစွာ သိမ်းဆည်းပြီးပါပြီ။"
            }
        }
    }

    fun saveGroqApiKey(key: String) {
        viewModelScope.launch {
            settingsRepository.updateGroqApiKey(key)
            _savedFeedback.value = if (key.isBlank()) {
                "Groq API Key ကို ဖယ်ရှားပြီးပါပြီ။"
            } else {
                "Groq API Key ကို လုံခြုံစွာ သိမ်းဆည်းပြီးပါပြီ။"
            }
        }
    }

    fun clearFeedback() {
        _savedFeedback.value = null
    }

    class Factory(
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository) as T
        }
    }
}
