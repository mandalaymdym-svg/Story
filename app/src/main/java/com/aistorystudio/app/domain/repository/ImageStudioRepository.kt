package com.aistorystudio.app.domain.repository

import android.net.Uri
import com.aistorystudio.app.domain.model.CharacterImageCandidate
import com.aistorystudio.app.domain.model.ImageGenerationJobRecord
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.SceneImageCandidate
import com.aistorystudio.app.domain.model.VisualStyleOption
import kotlinx.coroutines.flow.Flow

interface ImageStudioRepository {
    fun observeCharacterImages(projectId: Long): Flow<List<CharacterImageCandidate>>
    fun observeCharacterImagesForCharacter(characterId: Long): Flow<List<CharacterImageCandidate>>
    fun observeSceneImages(projectId: Long): Flow<List<SceneImageCandidate>>
    fun observeSceneImagesForScene(sceneId: Long): Flow<List<SceneImageCandidate>>
    fun observeJobs(projectId: Long): Flow<List<ImageGenerationJobRecord>>

    suspend fun enqueueCharacterReferenceGeneration(
        projectId: Long,
        characterId: Long,
        customPrompt: String? = null,
        providerOption: ImageProviderOption? = null
    ): Result<Long>

    suspend fun enqueueSceneImageGeneration(
        projectId: Long,
        sceneId: Long,
        positivePromptOverride: String? = null,
        negativePromptOverride: String? = null,
        artStyleOverride: VisualStyleOption? = null,
        providerOption: ImageProviderOption? = null,
        confirmOverwriteApproved: Boolean = false
    ): Result<Long>

    suspend fun enqueueAllPendingScenes(
        projectId: Long,
        providerOption: ImageProviderOption? = null
    ): Result<Int>

    suspend fun uploadCharacterReferenceFromUri(
        projectId: Long,
        characterId: Long,
        uri: Uri,
        setAsApprovedPrimary: Boolean = true
    ): Result<CharacterImageCandidate>

    suspend fun uploadSceneImageFromUri(
        projectId: Long,
        sceneId: Long,
        uri: Uri,
        setAsApprovedPrimary: Boolean = true
    ): Result<SceneImageCandidate>

    suspend fun approveCharacterImage(characterId: Long, imageId: Long)
    suspend fun approveSceneImage(sceneId: Long, imageId: Long)
    suspend fun selectPrimarySceneCandidate(sceneId: Long, imageId: Long)
    suspend fun deleteSceneImage(imageId: Long)
    suspend fun deleteCharacterImage(imageId: Long)

    suspend fun cancelJob(jobId: Long)
    suspend fun retryJob(jobId: Long): Result<Long>
    suspend fun recoverInterruptedJobsOnStartup()
}
