package com.aistorystudio.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.database.dao.CharacterDao
import com.aistorystudio.app.core.database.dao.CharacterImageDao
import com.aistorystudio.app.core.database.dao.ImageGenerationJobDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.dao.SceneImageDao
import com.aistorystudio.app.core.database.entity.CharacterImageEntity
import com.aistorystudio.app.core.database.entity.SceneImageEntity
import com.aistorystudio.app.data.remote.CustomCompatibleImageProvider
import com.aistorystudio.app.data.remote.HuggingFaceImageProvider
import com.aistorystudio.app.data.remote.MockImageGenerationProvider
import com.aistorystudio.app.data.remote.PollinationsImageProvider
import com.aistorystudio.app.domain.model.ImageJobStatus
import com.aistorystudio.app.domain.model.ImageJobType
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.model.ImageSourceType
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.provider.ImageBytesResult
import com.aistorystudio.app.domain.provider.ImageGenerationPayload
import com.aistorystudio.app.domain.provider.ImageGenerationProvider

class ImageGenerationWorker(
    appContext: Context,
    params: WorkerParameters,
    private val jobDao: ImageGenerationJobDao,
    private val characterDao: CharacterDao,
    private val sceneDao: SceneDao,
    private val characterImageDao: CharacterImageDao,
    private val sceneImageDao: SceneImageDao,
    private val hfImageProvider: HuggingFaceImageProvider,
    private val pollinationsProvider: PollinationsImageProvider,
    private val customProvider: CustomCompatibleImageProvider,
    private val mockProvider: MockImageGenerationProvider
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getLong(StudioWorkScheduler.KEY_JOB_ID, -1L)
        if (jobId <= 0L) return Result.failure()

        val job = jobDao.getById(jobId) ?: return Result.failure()
        if (job.status == ImageJobStatus.CANCELLED.name) return Result.success()

        jobDao.updateStatus(jobId, ImageJobStatus.RUNNING.name, null, null)

        val providerOption = ImageProviderOption.fromName(job.providerName)
        val provider: ImageGenerationProvider = when (providerOption) {
            ImageProviderOption.HUGGING_FACE_INFERENCE -> hfImageProvider
            ImageProviderOption.POLLINATIONS_FREE -> pollinationsProvider
            ImageProviderOption.CUSTOM_COMPATIBLE_API -> customProvider
            ImageProviderOption.MOCK_IMAGE -> mockProvider
            ImageProviderOption.MANUAL_UPLOAD -> {
                jobDao.updateStatus(jobId, ImageJobStatus.FAILED.name, "Manual Upload ကို Photo Picker ဖြင့်သာ အသုံးပြုနိုင်ပါသည်။", System.currentTimeMillis())
                return Result.failure()
            }
        }

        val payload = ImageGenerationPayload(
            projectId = job.projectId,
            prompt = job.promptUsed,
            negativePrompt = job.negativePromptUsed,
            artStyle = VisualStyleOption.fromName(job.artStyle),
            aspectRatio = "9:16",
            width = 720,
            height = 1280
        )

        val bytesResult = if (job.jobType == ImageJobType.CHARACTER_REFERENCE.name) {
            provider.generateCharacterReference(payload)
        } else {
            provider.generateSceneImage(payload)
        }

        return when (bytesResult) {
            is ImageBytesResult.Success -> {
                try {
                    if (job.jobType == ImageJobType.CHARACTER_REFERENCE.name && job.characterId != null) {
                        val meta = StudioImageStorage.saveCharacterImageBytes(
                            applicationContext, job.projectId, job.characterId, bytesResult.bytes, isReference = true
                        )
                        val existingPrimary = characterImageDao.getPrimaryForCharacter(job.characterId)
                        val insertedId = characterImageDao.insert(
                            CharacterImageEntity(
                                characterId = job.characterId,
                                projectId = job.projectId,
                                localPath = meta.file.absolutePath,
                                imageUrl = bytesResult.sourceUrl,
                                providerName = bytesResult.providerName,
                                modelName = bytesResult.modelName,
                                width = meta.width,
                                height = meta.height,
                                fileSize = meta.fileSizeBytes,
                                mimeType = meta.mimeType,
                                sourceType = if (bytesResult.isMock) ImageSourceType.MOCK.name else ImageSourceType.GENERATED.name,
                                isApproved = false,
                                isPrimary = existingPrimary == null
                            )
                        )
                        if (existingPrimary == null) {
                            characterDao.updateReferenceImagePath(job.characterId, meta.file.absolutePath)
                        }
                        if (insertedId <= 0L) throw IllegalStateException("Character image DB save failed")
                    } else if (job.sceneId != null) {
                        val scene = sceneDao.getById(job.sceneId)
                        val meta = StudioImageStorage.saveSceneImageBytes(
                            applicationContext, job.projectId, scene?.sceneNumber ?: 1, job.sceneId, bytesResult.bytes
                        )
                        val existingPrimary = sceneImageDao.getPrimaryForScene(job.sceneId)
                        sceneImageDao.insert(
                            SceneImageEntity(
                                sceneId = job.sceneId,
                                projectId = job.projectId,
                                localPath = meta.file.absolutePath,
                                imageUrl = bytesResult.sourceUrl,
                                providerName = bytesResult.providerName,
                                modelName = bytesResult.modelName,
                                prompt = job.promptUsed,
                                negativePrompt = job.negativePromptUsed,
                                artStyle = job.artStyle,
                                width = meta.width,
                                height = meta.height,
                                fileSize = meta.fileSizeBytes,
                                mimeType = meta.mimeType,
                                sourceType = if (bytesResult.isMock) ImageSourceType.MOCK.name else ImageSourceType.GENERATED.name,
                                status = "READY",
                                isApproved = false,
                                isPrimary = existingPrimary == null
                            )
                        )
                    }
                    jobDao.updateStatus(jobId, ImageJobStatus.COMPLETED.name, null, System.currentTimeMillis())
                    Result.success()
                } catch (e: Throwable) {
                    jobDao.updateStatus(jobId, ImageJobStatus.FAILED.name, e.message ?: "ပုံသိမ်းဆည်းမှု မအောင်မြင်ပါ။", System.currentTimeMillis())
                    Result.failure()
                }
            }
            is ImageBytesResult.Failure -> {
                jobDao.updateStatus(jobId, ImageJobStatus.FAILED.name, bytesResult.error.userMessageMy, System.currentTimeMillis())
                Result.failure()
            }
        }
    }
}
