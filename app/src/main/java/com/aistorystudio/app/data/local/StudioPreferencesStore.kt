package com.aistorystudio.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.studioPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ai_story_studio_preferences"
)

data class StudioPreferencesSnapshot(
    val primaryStoryProvider: AiProviderId = AiProviderId.GROQ,
    val backupStoryProvider: AiProviderId? = AiProviderId.GEMINI,
    val freeOnlyMode: Boolean = true,
    val allowAutoFallback: Boolean = true,
    val selectedImageProvider: ImageProviderOption = ImageProviderOption.POLLINATIONS_FREE,
    val hfImageModelId: String = SupportedModelsConfig.HF_DEFAULT_IMAGE_MODEL,
    val customImageEndpointUrl: String = "",
    val customImageModelId: String = "",
    val backendProxyEnabled: Boolean = false,
    val backendProxyBaseUrl: String = ""
)

class StudioPreferencesStore(context: Context) {

    private val dataStore = context.applicationContext.studioPrefsDataStore

    val preferencesFlow: Flow<StudioPreferencesSnapshot> = dataStore.data.map { prefs ->
        val primary = AiProviderId.fromStorageKey(prefs[KEY_PRIMARY_PROVIDER])
        val backupRaw = prefs[KEY_BACKUP_PROVIDER]
        val backup = when {
            backupRaw == BACKUP_NONE -> null
            backupRaw.isNullOrBlank() -> AiProviderId.GEMINI
            else -> AiProviderId.fromStorageKey(backupRaw)
        }
        StudioPreferencesSnapshot(
            primaryStoryProvider = primary,
            backupStoryProvider = backup,
            freeOnlyMode = prefs[KEY_FREE_ONLY_MODE] ?: true,
            allowAutoFallback = prefs[KEY_ALLOW_AUTO_FALLBACK] ?: true,
            selectedImageProvider = ImageProviderOption.fromName(prefs[KEY_SELECTED_IMAGE_PROVIDER]),
            hfImageModelId = prefs[KEY_HF_IMAGE_MODEL]?.ifBlank { SupportedModelsConfig.HF_DEFAULT_IMAGE_MODEL }
                ?: SupportedModelsConfig.HF_DEFAULT_IMAGE_MODEL,
            customImageEndpointUrl = prefs[KEY_CUSTOM_IMAGE_URL].orEmpty(),
            customImageModelId = prefs[KEY_CUSTOM_IMAGE_MODEL].orEmpty(),
            backendProxyEnabled = prefs[KEY_BACKEND_PROXY_ENABLED] ?: false,
            backendProxyBaseUrl = prefs[KEY_BACKEND_PROXY_URL].orEmpty()
        )
    }

    suspend fun getSnapshot(): StudioPreferencesSnapshot = preferencesFlow.first()

    suspend fun setPrimaryStoryProvider(providerId: AiProviderId) {
        dataStore.edit { it[KEY_PRIMARY_PROVIDER] = providerId.storageKey }
    }

    suspend fun setBackupStoryProvider(providerId: AiProviderId?) {
        dataStore.edit {
            it[KEY_BACKUP_PROVIDER] = providerId?.storageKey ?: BACKUP_NONE
        }
    }

    suspend fun setFreeOnlyMode(enabled: Boolean) {
        dataStore.edit { it[KEY_FREE_ONLY_MODE] = enabled }
    }

    suspend fun setAllowAutoFallback(enabled: Boolean) {
        dataStore.edit { it[KEY_ALLOW_AUTO_FALLBACK] = enabled }
    }

    suspend fun setSelectedImageProvider(option: ImageProviderOption) {
        dataStore.edit { it[KEY_SELECTED_IMAGE_PROVIDER] = option.name }
    }

    suspend fun setHfImageModel(modelId: String) {
        dataStore.edit { it[KEY_HF_IMAGE_MODEL] = modelId.trim() }
    }

    suspend fun setCustomImageConfig(endpointUrl: String, modelId: String) {
        dataStore.edit {
            it[KEY_CUSTOM_IMAGE_URL] = endpointUrl.trim()
            it[KEY_CUSTOM_IMAGE_MODEL] = modelId.trim()
        }
    }

    suspend fun setBackendProxyConfig(enabled: Boolean, baseUrl: String) {
        dataStore.edit {
            it[KEY_BACKEND_PROXY_ENABLED] = enabled
            it[KEY_BACKEND_PROXY_URL] = baseUrl.trim()
        }
    }

    companion object {
        private const val BACKUP_NONE = "__NONE__"
        private val KEY_PRIMARY_PROVIDER = stringPreferencesKey("primary_story_provider")
        private val KEY_BACKUP_PROVIDER = stringPreferencesKey("backup_story_provider")
        private val KEY_FREE_ONLY_MODE = booleanPreferencesKey("free_only_mode")
        private val KEY_ALLOW_AUTO_FALLBACK = booleanPreferencesKey("allow_auto_fallback")
        private val KEY_SELECTED_IMAGE_PROVIDER = stringPreferencesKey("selected_image_provider")
        private val KEY_HF_IMAGE_MODEL = stringPreferencesKey("hf_image_model_id")
        private val KEY_CUSTOM_IMAGE_URL = stringPreferencesKey("custom_image_endpoint_url")
        private val KEY_CUSTOM_IMAGE_MODEL = stringPreferencesKey("custom_image_model_id")
        private val KEY_BACKEND_PROXY_ENABLED = booleanPreferencesKey("backend_proxy_enabled")
        private val KEY_BACKEND_PROXY_URL = stringPreferencesKey("backend_proxy_base_url")
    }
}
