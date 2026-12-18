package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.AiProviderType
import com.example.domain.AppSettings
import com.example.domain.ImageProviderType
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.NaraVoiceOption
import com.example.domain.ProviderConnectionState
import com.example.domain.ProviderDiagnosticStatus
import com.example.domain.StoryLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ai_story_maker_settings")

class SettingsRepository(private val context: Context) {

    val secureKeyStore = SecureKeyStore(context.applicationContext)

    private object Keys {
        val SELECTED_PROVIDER = stringPreferencesKey("selected_provider")
        val BACKUP_PROVIDER = stringPreferencesKey("backup_provider")
        val SELECTED_IMAGE_PROVIDER = stringPreferencesKey("selected_image_provider")
        val DEFAULT_DURATION = intPreferencesKey("default_duration_seconds")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_VOICE_ID = stringPreferencesKey("default_voice_id")
        val FREE_ONLY_MODE = booleanPreferencesKey("free_only_mode")
        val ALLOW_BACKUP_FALLBACK = booleanPreferencesKey("allow_backup_fallback")

        // Legacy plaintext keys (migrated to Android Keystore on first read and deleted)
        val LEGACY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val LEGACY_GROQ_API_KEY = stringPreferencesKey("groq_api_key")

        fun stateKey(p: ManagedApiKeyProvider) = stringPreferencesKey("diag_${p.id}_state")
        fun connPassedKey(p: ManagedApiKeyProvider) = booleanPreferencesKey("diag_${p.id}_conn_ok")
        fun genPassedKey(p: ManagedApiKeyProvider) = booleanPreferencesKey("diag_${p.id}_gen_ok")
        fun lastTestedKey(p: ManagedApiKeyProvider) = longPreferencesKey("diag_${p.id}_tested_at")
        fun modelKey(p: ManagedApiKeyProvider) = stringPreferencesKey("diag_${p.id}_model")
        fun errorKey(p: ManagedApiKeyProvider) = stringPreferencesKey("diag_${p.id}_error")
        fun usageKey(p: ManagedApiKeyProvider) = stringPreferencesKey("diag_${p.id}_usage")
        fun retryAfterKey(p: ManagedApiKeyProvider) = intPreferencesKey("diag_${p.id}_retry_after")
        fun reqCountKey(p: ManagedApiKeyProvider) = intPreferencesKey("diag_${p.id}_req_count")
    }

    private val keyRevision = MutableStateFlow(0)

    val settingsFlow: Flow<AppSettings> = combine(
        context.dataStore.data,
        keyRevision
    ) { prefs, _ ->
        // Migrate any legacy plaintext keys into Android Keystore encrypted storage transparently
        val legacyGemini = prefs[Keys.LEGACY_GEMINI_API_KEY].orEmpty().trim()
        val legacyGroq = prefs[Keys.LEGACY_GROQ_API_KEY].orEmpty().trim()
        if (legacyGemini.isNotBlank() || legacyGroq.isNotBlank()) {
            if (legacyGemini.isNotBlank() && !secureKeyStore.hasKey(ManagedApiKeyProvider.GEMINI)) {
                secureKeyStore.saveKey(ManagedApiKeyProvider.GEMINI, legacyGemini)
            }
            if (legacyGroq.isNotBlank() && !secureKeyStore.hasKey(ManagedApiKeyProvider.GROQ)) {
                secureKeyStore.saveKey(ManagedApiKeyProvider.GROQ, legacyGroq)
            }
            context.dataStore.edit { mutable ->
                mutable.remove(Keys.LEGACY_GEMINI_API_KEY)
                mutable.remove(Keys.LEGACY_GROQ_API_KEY)
            }
        }

        val groqKey = secureKeyStore.getKey(ManagedApiKeyProvider.GROQ)
        val geminiKey = secureKeyStore.getKey(ManagedApiKeyProvider.GEMINI)
        val hfKey = secureKeyStore.getKey(ManagedApiKeyProvider.HUGGING_FACE)

        val selected = prefs[Keys.SELECTED_PROVIDER]?.let { AiProviderType.fromNameOrDefault(it) }
            ?: AiProviderType.GROQ_API
        val backup = prefs[Keys.BACKUP_PROVIDER]?.let { AiProviderType.fromNameOrDefault(it) }
            ?: AiProviderType.GEMINI_FREE

        AppSettings(
            selectedProvider = selected,
            backupProvider = backup,
            selectedImageProvider = ImageProviderType.fromNameOrDefault(prefs[Keys.SELECTED_IMAGE_PROVIDER]),
            defaultDurationSeconds = prefs[Keys.DEFAULT_DURATION] ?: 60,
            defaultLanguage = StoryLanguage.fromNameOrDefault(prefs[Keys.DEFAULT_LANGUAGE]),
            defaultVoiceId = prefs[Keys.DEFAULT_VOICE_ID] ?: NaraVoiceOption.SHOON.voiceId,
            freeOnlyMode = prefs[Keys.FREE_ONLY_MODE] ?: true,
            allowBackupFallback = prefs[Keys.ALLOW_BACKUP_FALLBACK] ?: true,
            geminiApiKey = geminiKey,
            groqApiKey = groqKey,
            hfToken = hfKey,
            groqDiagnostics = readDiagnostics(prefs, ManagedApiKeyProvider.GROQ, hasEffectiveKey(ManagedApiKeyProvider.GROQ, groqKey)),
            geminiDiagnostics = readDiagnostics(prefs, ManagedApiKeyProvider.GEMINI, hasEffectiveKey(ManagedApiKeyProvider.GEMINI, geminiKey)),
            hfDiagnostics = readDiagnostics(prefs, ManagedApiKeyProvider.HUGGING_FACE, hasEffectiveKey(ManagedApiKeyProvider.HUGGING_FACE, hfKey))
        )
    }

    private fun readDiagnostics(
        prefs: Preferences,
        provider: ManagedApiKeyProvider,
        hasKey: Boolean
    ): ProviderDiagnosticStatus {
        val defaultState = if (hasKey) {
            ProviderConnectionState.SAVED_UNTESTED
        } else {
            ProviderConnectionState.NOT_CONFIGURED
        }
        val state = ProviderConnectionState.fromNameOrDefault(
            value = prefs[Keys.stateKey(provider)],
            fallback = defaultState
        )
        return ProviderDiagnosticStatus(
            provider = provider,
            connectionState = if (!hasKey && state == ProviderConnectionState.SAVED_UNTESTED) {
                ProviderConnectionState.NOT_CONFIGURED
            } else {
                state
            },
            connectionTestPassed = prefs[Keys.connPassedKey(provider)] ?: false,
            generationTestPassed = prefs[Keys.genPassedKey(provider)] ?: false,
            lastTestedTimeMillis = prefs[Keys.lastTestedKey(provider)] ?: 0L,
            detectedModelOrEndpoint = prefs[Keys.modelKey(provider)].orEmpty(),
            errorMessageMy = prefs[Keys.errorKey(provider)].orEmpty(),
            usageStatusMy = prefs[Keys.usageKey(provider)] ?: "Free Tier Only",
            retryAfterSeconds = prefs[Keys.retryAfterKey(provider)] ?: 0,
            requestsCountSession = prefs[Keys.reqCountKey(provider)] ?: 0
        )
    }

    private fun hasEffectiveKey(provider: ManagedApiKeyProvider, storedKey: String): Boolean {
        if (storedKey.isNotBlank()) return true
        return resolveBuildConfigKey(provider).isNotBlank()
    }

    fun resolveEffectiveKey(provider: ManagedApiKeyProvider): String {
        val userKey = secureKeyStore.getKey(provider).trim()
        if (userKey.isNotBlank()) return userKey
        return resolveBuildConfigKey(provider)
    }

    private fun resolveBuildConfigKey(provider: ManagedApiKeyProvider): String {
        return when (provider) {
            ManagedApiKeyProvider.GEMINI -> BuildConfig.GEMINI_API_KEY.trim()
                .takeIf { it.isNotBlank() && it != "MY_GEMINI_API_KEY" }.orEmpty()
            ManagedApiKeyProvider.GROQ -> BuildConfig.GROQ_API_KEY.trim()
                .takeIf { it.isNotBlank() && it != "MY_GROQ_API_KEY" }.orEmpty()
            ManagedApiKeyProvider.HUGGING_FACE -> BuildConfig.HF_TOKEN.trim()
                .takeIf { it.isNotBlank() && it != "MY_HF_TOKEN" }.orEmpty()
        }
    }

    suspend fun updateProvider(provider: AiProviderType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_PROVIDER] = provider.name
        }
    }

    suspend fun updateBackupProvider(provider: AiProviderType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKUP_PROVIDER] = provider.name
        }
    }

    suspend fun updateFreeOnlyMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FREE_ONLY_MODE] = enabled
        }
    }

    suspend fun updateAllowBackupFallback(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_BACKUP_FALLBACK] = enabled
        }
    }

    suspend fun updateImageProvider(provider: ImageProviderType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_IMAGE_PROVIDER] = provider.name
        }
    }

    suspend fun updateDefaultDuration(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DURATION] = seconds
        }
    }

    suspend fun updateDefaultLanguage(language: StoryLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_LANGUAGE] = language.name
        }
    }

    suspend fun updateDefaultVoiceId(voiceId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_VOICE_ID] = voiceId
        }
    }

    suspend fun saveManagedApiKey(provider: ManagedApiKeyProvider, apiKey: String) {
        val trimmed = apiKey.trim()
        secureKeyStore.saveKey(provider, trimmed)
        keyRevision.value++

        val hasKey = hasEffectiveKey(provider, trimmed)
        context.dataStore.edit { prefs ->
            prefs[Keys.stateKey(provider)] = if (hasKey) {
                ProviderConnectionState.SAVED_UNTESTED.name
            } else {
                ProviderConnectionState.NOT_CONFIGURED.name
            }
            prefs[Keys.connPassedKey(provider)] = false
            prefs[Keys.genPassedKey(provider)] = false
            prefs[Keys.errorKey(provider)] = ""
            prefs[Keys.retryAfterKey(provider)] = 0
        }
    }

    suspend fun updateGeminiApiKey(apiKey: String) = saveManagedApiKey(ManagedApiKeyProvider.GEMINI, apiKey)

    suspend fun updateGroqApiKey(apiKey: String) = saveManagedApiKey(ManagedApiKeyProvider.GROQ, apiKey)

    suspend fun updateHfToken(token: String) = saveManagedApiKey(ManagedApiKeyProvider.HUGGING_FACE, token)

    suspend fun saveDiagnostics(status: ProviderDiagnosticStatus) {
        val p = status.provider
        context.dataStore.edit { prefs ->
            prefs[Keys.stateKey(p)] = status.connectionState.name
            prefs[Keys.connPassedKey(p)] = status.connectionTestPassed
            prefs[Keys.genPassedKey(p)] = status.generationTestPassed
            prefs[Keys.lastTestedKey(p)] = status.lastTestedTimeMillis
            prefs[Keys.modelKey(p)] = status.detectedModelOrEndpoint
            prefs[Keys.errorKey(p)] = status.errorMessageMy
            prefs[Keys.usageKey(p)] = status.usageStatusMy
            prefs[Keys.retryAfterKey(p)] = status.retryAfterSeconds
            prefs[Keys.reqCountKey(p)] = status.requestsCountSession
        }
    }

    suspend fun recordUsageOutcome(
        provider: ManagedApiKeyProvider,
        httpStatus: Int,
        retryAfterSeconds: Int = 0,
        usageNoteMy: String
    ) {
        val current = settingsFlow.first().diagnosticsFor(provider)
        val nextCount = current.requestsCountSession + 1
        context.dataStore.edit { prefs ->
            prefs[Keys.reqCountKey(provider)] = nextCount
            prefs[Keys.usageKey(provider)] = usageNoteMy
            prefs[Keys.retryAfterKey(provider)] = retryAfterSeconds
            if (httpStatus == 401 || httpStatus == 403) {
                prefs[Keys.stateKey(provider)] = ProviderConnectionState.FAILED.name
                prefs[Keys.connPassedKey(provider)] = false
            }
        }
    }
}
