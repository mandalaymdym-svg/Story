package com.aistorystudio.app.domain.repository

import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.ConnectionState
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.ProviderConfig
import com.aistorystudio.app.domain.model.StudioSettingsState
import kotlinx.coroutines.flow.Flow

interface ProviderSettingsRepository {
    fun observeSettings(): Flow<StudioSettingsState>
    suspend fun getCurrentSettings(): StudioSettingsState

    suspend fun saveSecret(providerId: AiProviderId, secretValue: String)
    fun getSecret(providerId: AiProviderId): String

    suspend fun selectModel(providerId: AiProviderId, modelId: String)
    suspend fun setProviderEnabled(providerId: AiProviderId, enabled: Boolean)
    suspend fun setPrimaryStoryProvider(providerId: AiProviderId)
    suspend fun setBackupStoryProvider(providerId: AiProviderId?)
    suspend fun setFreeOnlyMode(enabled: Boolean)
    suspend fun setAllowAutoFallback(enabled: Boolean)
    suspend fun setSelectedImageProvider(option: ImageProviderOption)
    suspend fun setHfImageModel(modelId: String)
    suspend fun setCustomImageConfig(endpointUrl: String, modelId: String)
    suspend fun setBackendProxyConfig(enabled: Boolean, baseUrl: String)

    suspend fun testAuthenticationOnly(providerId: AiProviderId): ProviderConfig
    suspend fun testRealGeneration(providerId: AiProviderId): ProviderConfig
    suspend fun updateConnectionDiagnostics(
        providerId: AiProviderId,
        status: ConnectionState,
        authPassed: Boolean,
        generationPassed: Boolean,
        errorMessageMy: String,
        samplePreview: String
    )
}
