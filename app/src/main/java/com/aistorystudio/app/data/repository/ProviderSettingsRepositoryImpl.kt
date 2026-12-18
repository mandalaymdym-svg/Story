package com.aistorystudio.app.data.repository

import com.aistorystudio.app.core.common.SecuritySanitizer
import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.core.database.dao.ProviderConfigDao
import com.aistorystudio.app.core.database.entity.ProviderConfigEntity
import com.aistorystudio.app.core.network.api.HuggingFaceHubService
import com.aistorystudio.app.core.security.SecureSecretStore
import com.aistorystudio.app.data.local.StudioPreferencesStore
import com.aistorystudio.app.data.local.toDomain
import com.aistorystudio.app.data.remote.GeminiStoryProvider
import com.aistorystudio.app.data.remote.GroqStoryProvider
import com.aistorystudio.app.data.remote.HttpErrorMapper
import com.aistorystudio.app.data.remote.MockStoryGenerationProvider
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ConnectionState
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.ProviderConfig
import com.aistorystudio.app.domain.model.StudioSettingsState
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class ProviderSettingsRepositoryImpl(
    private val providerConfigDao: ProviderConfigDao,
    private val secretStore: SecureSecretStore,
    private val prefsStore: StudioPreferencesStore,
    private val groqStoryProvider: GroqStoryProvider,
    private val geminiStoryProvider: GeminiStoryProvider,
    private val mockStoryProvider: MockStoryGenerationProvider,
    private val huggingFaceHubService: HuggingFaceHubService
) : ProviderSettingsRepository {

    override fun observeSettings(): Flow<StudioSettingsState> {
        return combine(
            prefsStore.preferencesFlow,
            providerConfigDao.observeAll()
        ) { prefs, entities ->
            val byName = entities.associateBy { it.providerName }
            val configs = AiProviderId.entries.associateWith { providerId ->
                val rawSecret = if (providerId.requiresSecret) secretStore.getSecret(providerId) else ""
                val hasSecret = rawSecret.isNotBlank()
                val masked = if (hasSecret) SecuritySanitizer.maskSecret(rawSecret) else ""
                val entity = byName[providerId.storageKey]
                if (entity != null) {
                    val domainCfg = entity.toDomain(providerId, masked, hasSecret)
                    val normalizedModel = SupportedModelsConfig.normalizeLegacyModelId(providerId, domainCfg.selectedModel)
                    domainCfg.copy(selectedModel = normalizedModel)
                } else {
                    ProviderConfig(
                        providerId = providerId,
                        selectedModel = SupportedModelsConfig.defaultModelFor(providerId),
                        enabled = providerId != AiProviderId.MOCK,
                        connectionStatus = when {
                            providerId == AiProviderId.MOCK -> ConnectionState.NOT_TESTED
                            hasSecret -> ConnectionState.NOT_TESTED
                            else -> ConnectionState.UNCONFIGURED
                        },
                        maskedSecret = masked,
                        hasSecretSaved = hasSecret
                    )
                }
            }
            StudioSettingsState(
                primaryStoryProvider = prefs.primaryStoryProvider,
                backupStoryProvider = prefs.backupStoryProvider,
                freeOnlyMode = prefs.freeOnlyMode,
                allowAutoFallback = prefs.allowAutoFallback,
                selectedImageProvider = prefs.selectedImageProvider,
                hfImageModelId = prefs.hfImageModelId,
                customImageEndpointUrl = prefs.customImageEndpointUrl,
                customImageModelId = prefs.customImageModelId,
                backendProxyEnabled = prefs.backendProxyEnabled,
                backendProxyBaseUrl = prefs.backendProxyBaseUrl,
                configs = configs,
                isKeystoreBacked = secretStore.isAndroidKeystoreAvailable()
            )
        }
    }

    override suspend fun getCurrentSettings(): StudioSettingsState = observeSettings().first()

    override suspend fun saveSecret(providerId: AiProviderId, secretValue: String) {
        if (!providerId.requiresSecret) return
        val cleaned = secretValue.trim()
        secretStore.saveSecret(providerId, cleaned)
        val existing = getOrCreateEntity(providerId)
        providerConfigDao.upsert(
            existing.copy(
                connectionStatus = if (cleaned.isEmpty()) ConnectionState.UNCONFIGURED.name else ConnectionState.NOT_TESTED.name,
                authCheckPassed = false,
                generationCheckPassed = false,
                lastErrorMessageMy = "",
                lastTestPreview = ""
            )
        )
    }

    override fun getSecret(providerId: AiProviderId): String {
        if (!providerId.requiresSecret) return ""
        return secretStore.getSecret(providerId)
    }

    override suspend fun selectModel(providerId: AiProviderId, modelId: String) {
        val existing = getOrCreateEntity(providerId)
        providerConfigDao.upsert(
            existing.copy(
                selectedModel = modelId.trim(),
                generationCheckPassed = false,
                lastErrorMessageMy = ""
            )
        )
    }

    override suspend fun setProviderEnabled(providerId: AiProviderId, enabled: Boolean) {
        val existing = getOrCreateEntity(providerId)
        providerConfigDao.upsert(existing.copy(enabled = enabled))
    }

    override suspend fun setPrimaryStoryProvider(providerId: AiProviderId) {
        prefsStore.setPrimaryStoryProvider(providerId)
    }

    override suspend fun setBackupStoryProvider(providerId: AiProviderId?) {
        prefsStore.setBackupStoryProvider(providerId)
    }

    override suspend fun setFreeOnlyMode(enabled: Boolean) {
        prefsStore.setFreeOnlyMode(enabled)
    }

    override suspend fun setAllowAutoFallback(enabled: Boolean) {
        prefsStore.setAllowAutoFallback(enabled)
    }

    override suspend fun setSelectedImageProvider(option: ImageProviderOption) {
        prefsStore.setSelectedImageProvider(option)
    }

    override suspend fun setHfImageModel(modelId: String) {
        prefsStore.setHfImageModel(modelId)
    }

    override suspend fun setCustomImageConfig(endpointUrl: String, modelId: String) {
        prefsStore.setCustomImageConfig(endpointUrl, modelId)
    }

    override suspend fun setBackendProxyConfig(enabled: Boolean, baseUrl: String) {
        prefsStore.setBackendProxyConfig(enabled, baseUrl)
    }

    override suspend fun testAuthenticationOnly(providerId: AiProviderId): ProviderConfig {
        val settings = getCurrentSettings()
        val cfg = settings.configFor(providerId)
        val secret = getSecret(providerId)

        if (providerId.requiresSecret && secret.isBlank()) {
            updateConnectionDiagnostics(
                providerId, ConnectionState.UNCONFIGURED, false, false,
                "API Key သို့မဟုတ် Access Token မထည့်ရသေးပါ။", ""
            )
            return getCurrentSettings().configFor(providerId)
        }

        updateConnectionDiagnostics(providerId, ConnectionState.TESTING, false, false, "", "")

        val check = when (providerId) {
            AiProviderId.GROQ -> groqStoryProvider.verifyAuthentication(secret, cfg.selectedModel)
            AiProviderId.GEMINI -> geminiStoryProvider.verifyAuthentication(secret, cfg.selectedModel)
            AiProviderId.MOCK -> mockStoryProvider.verifyAuthentication("", cfg.selectedModel)
            AiProviderId.HUGGING_FACE -> verifyHuggingFaceAuth(secret)
        }

        val state = when {
            check.error is StudioError.RateLimited -> ConnectionState.RATE_LIMITED
            !check.authPassed -> ConnectionState.FAILED
            else -> ConnectionState.AUTH_VERIFIED_ONLY
        }
        updateConnectionDiagnostics(
            providerId = providerId,
            status = state,
            authPassed = check.authPassed,
            generationPassed = false,
            errorMessageMy = check.error?.userMessageMy.orEmpty(),
            samplePreview = check.samplePreview
        )
        return getCurrentSettings().configFor(providerId)
    }

    override suspend fun testRealGeneration(providerId: AiProviderId): ProviderConfig {
        val settings = getCurrentSettings()
        val cfg = settings.configFor(providerId)
        val secret = getSecret(providerId)

        if (providerId.requiresSecret && secret.isBlank()) {
            updateConnectionDiagnostics(
                providerId, ConnectionState.UNCONFIGURED, false, false,
                "API Key သို့မဟုတ် Access Token မထည့်ရသေးပါ။", ""
            )
            return getCurrentSettings().configFor(providerId)
        }
        if (!SupportedModelsConfig.isAllowedUnderFreeOnlyMode(providerId, cfg.selectedModel, settings.freeOnlyMode)) {
            updateConnectionDiagnostics(
                providerId, ConnectionState.FAILED, cfg.authCheckPassed, false,
                StudioError.FreePolicyBlocked(providerId.displayName, cfg.selectedModel).userMessageMy, ""
            )
            return getCurrentSettings().configFor(providerId)
        }

        updateConnectionDiagnostics(providerId, ConnectionState.TESTING, cfg.authCheckPassed, false, "", "")

        val check = when (providerId) {
            AiProviderId.GROQ -> groqStoryProvider.verifyGeneration(secret, cfg.selectedModel)
            AiProviderId.GEMINI -> geminiStoryProvider.verifyGeneration(secret, cfg.selectedModel)
            AiProviderId.MOCK -> mockStoryProvider.verifyGeneration("", cfg.selectedModel)
            AiProviderId.HUGGING_FACE -> verifyHuggingFaceAuth(secret)
        }

        val state = when {
            check.error is StudioError.RateLimited -> ConnectionState.RATE_LIMITED
            providerId == AiProviderId.HUGGING_FACE && check.authPassed -> ConnectionState.AUTH_VERIFIED_ONLY
            check.generationPassed -> ConnectionState.CONNECTED
            else -> ConnectionState.FAILED
        }
        updateConnectionDiagnostics(
            providerId = providerId,
            status = state,
            authPassed = check.authPassed,
            generationPassed = check.generationPassed,
            errorMessageMy = check.error?.userMessageMy.orEmpty(),
            samplePreview = check.samplePreview
        )
        return getCurrentSettings().configFor(providerId)
    }

    override suspend fun updateConnectionDiagnostics(
        providerId: AiProviderId,
        status: ConnectionState,
        authPassed: Boolean,
        generationPassed: Boolean,
        errorMessageMy: String,
        samplePreview: String
    ) {
        val existing = getOrCreateEntity(providerId)
        providerConfigDao.upsert(
            existing.copy(
                connectionStatus = status.name,
                authCheckPassed = authPassed,
                generationCheckPassed = generationPassed,
                lastErrorMessageMy = SecuritySanitizer.sanitizeMessage(errorMessageMy),
                lastTestPreview = SecuritySanitizer.sanitizeMessage(samplePreview),
                lastTestedAt = if (status == ConnectionState.TESTING) existing.lastTestedAt else System.currentTimeMillis()
            )
        )
    }

    private suspend fun verifyHuggingFaceAuth(token: String): com.aistorystudio.app.domain.provider.ProviderHealthCheck {
        return try {
            val response = huggingFaceHubService.whoAmI("Bearer ${token.trim()}")
            if (!response.isSuccessful) {
                return com.aistorystudio.app.domain.provider.ProviderHealthCheck(
                    authPassed = false,
                    generationPassed = false,
                    error = HttpErrorMapper.mapHttpFailure("Hugging Face", "whoami-v2", response, token)
                )
            }
            val accountName = response.body()?.name.orEmpty().ifBlank { "HF User" }
            com.aistorystudio.app.domain.provider.ProviderHealthCheck(
                authPassed = true,
                generationPassed = false,
                samplePreview = "Auth OK ($accountName) • Note: Token auth confirms account only; image/TTS quota depends on HF Space & credits."
            )
        } catch (t: Throwable) {
            com.aistorystudio.app.domain.provider.ProviderHealthCheck(
                authPassed = false,
                generationPassed = false,
                error = HttpErrorMapper.mapException("Hugging Face", t, token)
            )
        }
    }

    private suspend fun getOrCreateEntity(providerId: AiProviderId): ProviderConfigEntity {
        return providerConfigDao.getByProviderName(providerId.storageKey) ?: ProviderConfigEntity(
            providerName = providerId.storageKey,
            selectedModel = SupportedModelsConfig.defaultModelFor(providerId),
            enabled = providerId != AiProviderId.MOCK,
            lastTestedAt = 0L,
            connectionStatus = if (providerId.requiresSecret) {
                ConnectionState.UNCONFIGURED.name
            } else {
                ConnectionState.NOT_TESTED.name
            }
        )
    }
}
