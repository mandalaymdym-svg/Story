package com.aistorystudio.app.data.repository

import android.content.Context
import android.net.Uri
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.database.dao.CharacterDao
import com.aistorystudio.app.core.database.dao.CharacterImageDao
import com.aistorystudio.app.core.database.dao.ImageGenerationJobDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.dao.SceneImageDao
import com.aistorystudio.app.core.database.entity.CharacterImageEntity
import com.aistorystudio.app.core.database.entity.ImageGenerationJobEntity
import com.aistorystudio.app.core.database.entity.SceneImageEntity
import com.aistorystudio.app.data.local.toDomain
import com.aistorystudio.app.domain.model.CharacterImageCandidate
import com.aistorystudio.app.domain.model.ImageGenerationJobRecord
import com.aistorystudio.app.domain.model.ImageJobStatus
import com.aistorystudio.app.domain.model.ImageJobType
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.ImageSourceType
import com.aistorystudio.app.domain.model.SceneImageCandidate
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.repository.ImageStudioRepository
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.domain.usecase.SceneCharacterPromptBuilder
import com.aistorystudio.app.worker.StudioWorkScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ImageStudioRepositoryImpl(
    private val context: Context,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: ProviderSettingsRepository,
    private val characterDao: CharacterDao,
    private val sceneDao: SceneDao,
    private val characterImageDao: CharacterImageDao,
    private val sceneImageDao: SceneImageDao,
    private val jobDao: ImageGenerationJobDao,
    private val workScheduler: StudioWorkScheduler,
    private val promptBuilder: SceneCharacterPromptBuilder = SceneCharacterPromptBuilder()
) : ImageStudioRepository {

    override fun observeCharacterImages(projectId: Long): Flow<List<CharacterImageCandidate>> =
        characterImageDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeCharacterImagesForCharacter(characterId: Long): Flow<List<CharacterImageCandidate>> =
        characterImageDao.observeByCharacter(characterId).map { list -> list.map { it.toDomain() } }

    override fun observeSceneImages(projectId: Long): Flow<List<SceneImageCandidate>> =
        sceneImageDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeSceneImagesForScene(sceneId: Long): Flow<List<SceneImageCandidate>> =
        sceneImageDao.observeByScene(sceneId).map { list -> list.map { it.toDomain() } }

    override fun observeJobs(projectId: Long): Flow<List<ImageGenerationJobRecord>> =
        jobDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun enqueueCharacterReferenceGeneration(
        projectId: Long,
        characterId: Long,
        customPrompt: String?,
        providerOption: ImageProviderOption?
    ): Result<Long> {
        val existingActive = jobDao.findActiveCharacterJob(characterId)
        if (existingActive != null) {
            return Result.failure(IllegalStateException("ဤဇာတ်ကောင်အတွက် ပုံထုတ်လုပ်မှု လုပ်ဆောင်နေဆဲဖြစ်ပါသည်။"))
        }
        val project = projectRepository.getProjectDetails(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မတွေ့ရှိပါ။"))
        val character = project.characters.firstOrNull { it.id == characterId }
            ?: return Result.failure(IllegalStateException("ဇာတ်ကောင် မတွေ့ရှိပါ။"))

        val settings = settingsRepository.getCurrentSettings()
        val chosenProvider = providerOption ?: settings.selectedImageProvider
        if (chosenProvider == ImageProviderOption.MANUAL_UPLOAD) {
            return Result.failure(IllegalArgumentException("Manual Upload ရွေးထားပါသည်။ Photo Picker ဖြင့် ကိုယ်တိုင်ပုံတင်ပါ။"))
        }
        val artStyle = VisualStyleOption.fromName(project.customStyleLabel.ifBlank { null })
        val builtPrompt = customPrompt?.takeIf { it.isNotBlank() }
            ?: promptBuilder.buildCharacterReferencePrompt(character, artStyle).positivePrompt

        val modelName = when (chosenProvider) {
            ImageProviderOption.HUGGING_FACE_INFERENCE -> settings.hfImageModelId
            ImageProviderOption.POLLINATIONS_FREE -> "flux"
            ImageProviderOption.CUSTOM_COMPATIBLE_API -> settings.customImageModelId.ifBlank { "custom" }
            ImageProviderOption.MOCK_IMAGE -> "mock-placeholder-v1"
            ImageProviderOption.MANUAL_UPLOAD -> "manual"
        }

        val jobId = jobDao.insert(
            ImageGenerationJobEntity(
                projectId = projectId,
                sceneId = null,
                characterId = characterId,
                jobType = ImageJobType.CHARACTER_REFERENCE.name,
                providerName = chosenProvider.name,
                modelName = modelName,
                promptUsed = builtPrompt,
                negativePromptUsed = "text, watermark, logo, blurry, deformed anatomy",
                artStyle = artStyle.name,
                status = ImageJobStatus.PENDING.name
            )
        )
        val reqId = workScheduler.enqueueImageJob(
            jobId = jobId,
            requiresNetwork = chosenProvider != ImageProviderOption.MOCK_IMAGE
        )
        jobDao.updateWorkRequestId(jobId, reqId)
        return Result.success(jobId)
    }

    override suspend fun enqueueSceneImageGeneration(
        projectId: Long,
        sceneId: Long,
        positivePromptOverride: String?,
        negativePromptOverride: String?,
        artStyleOverride: VisualStyleOption?,
        providerOption: ImageProviderOption?,
        confirmOverwriteApproved: Boolean
    ): Result<Long> {
        val existingActive = jobDao.findActiveSceneJob(sceneId)
        if (existingActive != null) {
            return Result.failure(IllegalStateException("ဤအခန်းအတွက် ပုံထုတ်လုပ်မှု လုပ်ဆောင်နေဆဲဖြစ်ပါသည်။"))
        }
        val currentPrimary = sceneImageDao.getPrimaryForScene(sceneId)
        if (currentPrimary?.isApproved == true && !confirmOverwriteApproved) {
            return Result.failure(
                IllegalStateException("အတည်ပြုထားသော ပုံရှိနေပါသည်။ ထပ်မံထုတ်လုပ်ရန် အတည်ပြုချက်ပေးပါ။")
            )
        }
        val project = projectRepository.getProjectDetails(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မတွေ့ရှိပါ။"))
        val scene = project.scenes.firstOrNull { it.id == sceneId }
            ?: return Result.failure(IllegalStateException("ဇာတ်ဝင်ခန်း မတွေ့ရှိပါ။"))

        val settings = settingsRepository.getCurrentSettings()
        val chosenProvider = providerOption ?: settings.selectedImageProvider
        if (chosenProvider == ImageProviderOption.MANUAL_UPLOAD) {
            return Result.failure(IllegalArgumentException("Manual Upload ရွေးထားပါသည်။ Photo Picker ဖြင့် ကိုယ်တိုင်ပုံတင်ပါ။"))
        }
        val artStyle = artStyleOverride ?: VisualStyleOption.CINEMATIC_REALISM
        val charImages = characterImageDao.getByProjectSafe(projectId)
        val constructed = promptBuilder.resolveAndBuild(
            scene = scene,
            allCharacters = project.characters,
            characterImages = charImages,
            artStyle = artStyle,
            providerOption = chosenProvider,
            customPositiveOverride = positivePromptOverride,
            customNegativeOverride = negativePromptOverride
        )
        val modelName = when (chosenProvider) {
            ImageProviderOption.HUGGING_FACE_INFERENCE -> settings.hfImageModelId
            ImageProviderOption.POLLINATIONS_FREE -> "flux"
            ImageProviderOption.CUSTOM_COMPATIBLE_API -> settings.customImageModelId.ifBlank { "custom" }
            ImageProviderOption.MOCK_IMAGE -> "mock-placeholder-v1"
            ImageProviderOption.MANUAL_UPLOAD -> "manual"
        }
        val jobId = jobDao.insert(
            ImageGenerationJobEntity(
                projectId = projectId,
                sceneId = sceneId,
                characterId = null,
                jobType = ImageJobType.SCENE_IMAGE.name,
                providerName = chosenProvider.name,
                modelName = modelName,
                promptUsed = constructed.positivePrompt,
                negativePromptUsed = constructed.negativePrompt,
                artStyle = artStyle.name,
                status = ImageJobStatus.PENDING.name
            )
        )
        val reqId = workScheduler.enqueueImageJob(
            jobId = jobId,
            requiresNetwork = chosenProvider != ImageProviderOption.MOCK_IMAGE
        )
        jobDao.updateWorkRequestId(jobId, reqId)
        return Result.success(jobId)
    }

    override suspend fun enqueueAllPendingScenes(
        projectId: Long,
        providerOption: ImageProviderOption?
    ): Result<Int> {
        val project = projectRepository.getProjectDetails(projectId)
            ?: return Result.failure(IllegalStateException("ပရောဂျက် မတွေ့ရှိပါ။"))
        var enqueued = 0
        project.scenes.forEach { scene ->
            val primary = sceneImageDao.getPrimaryForScene(scene.id)
            if (primary == null || !primary.isApproved) {
                val res = enqueueSceneImageGeneration(
                    projectId = projectId,
                    sceneId = scene.id,
                    providerOption = providerOption,
                    confirmOverwriteApproved = false
                )
                if (res.isSuccess) enqueued++
            }
        }
        return Result.success(enqueued)
    }

    override suspend fun uploadCharacterReferenceFromUri(
        projectId: Long,
        characterId: Long,
        uri: Uri,
        setAsApprovedPrimary: Boolean
    ): Result<CharacterImageCandidate> = runCatching {
        val meta = StudioImageStorage.savePickedCharacterReference(context, uri, projectId, characterId)
        val entity = CharacterImageEntity(
            characterId = characterId,
            projectId = projectId,
            localPath = meta.file.absolutePath,
            imageUrl = null,
            providerName = "Manual Upload",
            modelName = "User Photo Picker",
            width = meta.width,
            height = meta.height,
            fileSize = meta.fileSizeBytes,
            mimeType = meta.mimeType,
            sourceType = ImageSourceType.MANUAL_UPLOAD.name,
            isApproved = setAsApprovedPrimary,
            isPrimary = setAsApprovedPrimary
        )
        val insertedId = characterImageDao.insert(entity)
        if (setAsApprovedPrimary) {
            characterImageDao.setPrimaryApprovedImage(characterId, insertedId)
            characterDao.updateReferenceImagePath(characterId, meta.file.absolutePath)
        }
        entity.copy(id = insertedId).toDomain()
    }

    override suspend fun uploadSceneImageFromUri(
        projectId: Long,
        sceneId: Long,
        uri: Uri,
        setAsApprovedPrimary: Boolean
    ): Result<SceneImageCandidate> = runCatching {
        val scene = sceneDao.getById(sceneId) ?: throw IllegalStateException("ဇာတ်ဝင်ခန်း မတွေ့ရှိပါ။")
        val meta = StudioImageStorage.savePickedSceneImage(context, uri, projectId, scene.sceneNumber, sceneId)
        val entity = SceneImageEntity(
            sceneId = sceneId,
            projectId = projectId,
            localPath = meta.file.absolutePath,
            imageUrl = null,
            providerName = "Manual Upload",
            modelName = "User Photo Picker",
            prompt = scene.imagePrompt,
            negativePrompt = scene.negativeImagePrompt,
            artStyle = VisualStyleOption.CINEMATIC_REALISM.name,
            width = meta.width,
            height = meta.height,
            fileSize = meta.fileSizeBytes,
            mimeType = meta.mimeType,
            sourceType = ImageSourceType.MANUAL_UPLOAD.name,
            status = "READY",
            isApproved = setAsApprovedPrimary,
            isPrimary = setAsApprovedPrimary
        )
        val insertedId = sceneImageDao.insert(entity)
        if (setAsApprovedPrimary) {
            sceneImageDao.setPrimaryApprovedImage(sceneId, insertedId)
        }
        entity.copy(id = insertedId).toDomain()
    }

    override suspend fun approveCharacterImage(characterId: Long, imageId: Long) {
        characterImageDao.setPrimaryApprovedImage(characterId, imageId)
        characterImageDao.getById(imageId)?.let { img ->
            characterDao.updateReferenceImagePath(characterId, img.localPath)
        }
    }

    override suspend fun approveSceneImage(sceneId: Long, imageId: Long) {
        sceneImageDao.setPrimaryApprovedImage(sceneId, imageId)
    }

    override suspend fun selectPrimarySceneCandidate(sceneId: Long, imageId: Long) {
        sceneImageDao.setPrimaryCandidate(sceneId, imageId)
    }

    override suspend fun deleteSceneImage(imageId: Long) {
        sceneImageDao.getById(imageId)?.let { StudioImageStorage.deleteFileSafely(it.localPath) }
        sceneImageDao.deleteById(imageId)
    }

    override suspend fun deleteCharacterImage(imageId: Long) {
        characterImageDao.getById(imageId)?.let { StudioImageStorage.deleteFileSafely(it.localPath) }
        characterImageDao.deleteById(imageId)
    }

    override suspend fun cancelJob(jobId: Long) {
        jobDao.getById(jobId)?.let { job ->
            workScheduler.cancelWorkById(job.workRequestId)
            jobDao.markCancelled(jobId, System.currentTimeMillis())
        }
    }

    override suspend fun retryJob(jobId: Long): Result<Long> {
        val job = jobDao.getById(jobId) ?: return Result.failure(IllegalStateException("Job မတွေ့ရှိပါ။"))
        val provider = ImageProviderOption.fromName(job.providerName)
        return if (job.jobType == ImageJobType.CHARACTER_REFERENCE.name && job.characterId != null) {
            enqueueCharacterReferenceGeneration(job.projectId, job.characterId, job.promptUsed, provider)
        } else if (job.sceneId != null) {
            enqueueSceneImageGeneration(
                projectId = job.projectId,
                sceneId = job.sceneId,
                positivePromptOverride = job.promptUsed,
                negativePromptOverride = job.negativePromptUsed,
                artStyleOverride = VisualStyleOption.fromName(job.artStyle),
                providerOption = provider,
                confirmOverwriteApproved = true
            )
        } else {
            Result.failure(IllegalStateException("Job ပြန်လည်စတင်၍မရပါ။"))
        }
    }

    override suspend fun recoverInterruptedJobsOnStartup() {
        jobDao.resetInterruptedRunningJobsToPending()
    }

    private suspend fun CharacterImageDao.getByProjectSafe(projectId: Long): List<CharacterImageCandidate> {
        val chars = characterDao.getByProject(projectId)
        return chars.flatMap { getByCharacter(it.id) }.map { it.toDomain() }
    }
}
