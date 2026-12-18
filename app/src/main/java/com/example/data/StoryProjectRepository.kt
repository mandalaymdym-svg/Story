package com.example.data

import com.example.database.SceneEntity
import com.example.database.StoryProjectDao
import com.example.database.StoryProjectEntity
import com.example.database.StoryProjectWithScenes
import com.example.domain.AiProviderType
import com.example.domain.GeneratedStoryPayload
import com.example.domain.MasterCharacterProfile
import com.example.domain.MediaGenerationStatus
import com.example.domain.NaraVoiceOption
import com.example.domain.ProjectStatus
import com.example.domain.StoryGenerationRequest
import com.example.domain.StoryLanguage
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

class StoryProjectRepository(
    private val dao: StoryProjectDao
) {
    fun observeAllProjects(): Flow<List<StoryProject>> {
        return dao.observeAllProjects().map { list -> list.map { it.toDomain() } }
    }

    fun observeProjectById(projectId: Long): Flow<StoryProject?> {
        return dao.observeProjectById(projectId).map { it?.toDomain() }
    }

    suspend fun getProjectById(projectId: Long): StoryProject? {
        return dao.getProjectById(projectId)?.toDomain()
    }

    suspend fun createOrReplaceProjectFromGeneration(
        existingProjectId: Long = 0L,
        request: StoryGenerationRequest,
        payload: GeneratedStoryPayload,
        providerUsed: AiProviderType,
        isDemoResult: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        val existing = if (existingProjectId > 0L) dao.getProjectById(existingProjectId) else null
        val initialProfile = MasterCharacterProfile.fromMasterDescription(payload.masterCharacterDescription)

        val projectEntity = StoryProjectEntity(
            id = existing?.project?.id ?: 0L,
            title = payload.title,
            promptInput = request.promptInput.trim(),
            storyText = payload.fullStory,
            masterCharacterDescription = payload.masterCharacterDescription,
            language = request.language.name,
            targetDurationSeconds = request.targetDurationSeconds,
            projectStatus = ProjectStatus.STORY_READY.name,
            providerUsed = providerUsed.name,
            isDemoResult = isDemoResult,
            createdAt = existing?.project?.createdAt ?: now,
            updatedAt = now,
            characterProfileJson = serializeCharacterProfile(initialProfile),
            referenceImagePath = null
        )

        val sceneEntities = payload.scenes.mapIndexed { index, scene ->
            SceneEntity(
                projectId = projectEntity.id,
                sceneNumber = index + 1,
                sceneTitle = scene.sceneTitle,
                sceneDescription = scene.sceneDescription,
                narrationText = scene.narrationText,
                imagePrompt = scene.imagePrompt,
                estimatedDurationSeconds = scene.estimatedDurationSeconds,
                characterDescription = scene.characterDescription,
                environmentDescription = scene.environmentDescription,
                cameraDirection = scene.cameraDirection,
                moodAndEmotion = scene.moodAndEmotion
            )
        }

        return dao.saveProjectWithScenes(projectEntity, sceneEntities)
    }

    suspend fun updateStoryText(project: StoryProject, newTitle: String, newStoryText: String) {
        val now = System.currentTimeMillis()
        dao.updateProject(
            project.toEntity().copy(
                title = newTitle.trim().ifBlank { project.title },
                storyText = newStoryText.trim(),
                projectStatus = ProjectStatus.SCENES_EDITED.name,
                updatedAt = now
            )
        )
    }

    suspend fun updateMasterCharacterDescription(project: StoryProject, newMasterCharacter: String) {
        val now = System.currentTimeMillis()
        val updatedProfile = project.characterProfile.copy(faceDescription = newMasterCharacter.trim())
        dao.updateCharacterProfile(
            projectId = project.id,
            profileJson = serializeCharacterProfile(updatedProfile),
            masterDesc = newMasterCharacter.trim(),
            updatedAt = now
        )
    }

    suspend fun updateMasterCharacterProfile(projectId: Long, profile: MasterCharacterProfile) {
        val now = System.currentTimeMillis()
        val formattedDesc = profile.toConsistentPromptBlock()
        dao.updateCharacterProfile(
            projectId = projectId,
            profileJson = serializeCharacterProfile(profile),
            masterDesc = formattedDesc,
            updatedAt = now
        )
    }

    suspend fun updateScene(project: StoryProject, updatedScene: StoryScene) {
        val now = System.currentTimeMillis()
        dao.updateScene(updatedScene.toEntity(project.id))
        dao.updateProjectStatus(project.id, ProjectStatus.SCENES_EDITED.name, now)
    }

    suspend fun updateProjectStatus(project: StoryProject, newStatus: ProjectStatus) {
        dao.updateProjectStatus(project.id, newStatus.name, System.currentTimeMillis())
    }

    suspend fun updateProjectStatusById(projectId: Long, newStatus: ProjectStatus) {
        dao.updateProjectStatus(projectId, newStatus.name, System.currentTimeMillis())
    }

    suspend fun updateSceneImageState(
        projectId: Long,
        sceneId: Long,
        imagePath: String?,
        status: MediaGenerationStatus,
        approved: Boolean
    ) {
        dao.updateSceneImageState(sceneId, imagePath, status.name, approved)
        dao.updateProjectStatus(projectId, ProjectStatus.READY_FOR_IMAGES.name, System.currentTimeMillis())
    }

    suspend fun updateSceneApproval(
        projectId: Long,
        sceneId: Long,
        approved: Boolean
    ) {
        val scene = dao.getSceneById(sceneId) ?: return
        val nextStatus = if (approved) {
            MediaGenerationStatus.APPROVED.name
        } else if (!scene.imageFilePath.isNullOrBlank()) {
            MediaGenerationStatus.GENERATED.name
        } else {
            MediaGenerationStatus.PENDING.name
        }
        dao.updateSceneApproval(sceneId, approved, nextStatus)

        val refreshed = dao.getProjectById(projectId)
        val allApproved = refreshed?.scenes?.isNotEmpty() == true &&
            refreshed.scenes.all { it.isImageApproved && !it.imageFilePath.isNullOrBlank() }
        val projectStatus = if (allApproved) ProjectStatus.IMAGES_APPROVED else ProjectStatus.READY_FOR_IMAGES
        dao.updateProjectStatus(projectId, projectStatus.name, System.currentTimeMillis())
    }

    suspend fun updateProjectReferenceImage(projectId: Long, referenceImagePath: String?) {
        dao.updateReferenceImagePath(projectId, referenceImagePath, System.currentTimeMillis())
    }

    suspend fun updateSceneVoiceState(
        projectId: Long,
        sceneId: Long,
        audioFilePath: String?,
        durationMs: Long,
        voiceStatus: MediaGenerationStatus,
        voiceId: String,
        speakingSpeed: Float
    ) {
        dao.updateSceneVoiceState(
            sceneId = sceneId,
            audioPath = audioFilePath,
            durationMs = durationMs,
            voiceStatus = voiceStatus.name,
            voiceId = voiceId,
            speed = speakingSpeed
        )
        val refreshed = dao.getProjectById(projectId)
        val allReady = refreshed?.scenes?.isNotEmpty() == true &&
            refreshed.scenes.all {
                it.isImageApproved &&
                    !it.audioFilePath.isNullOrBlank() &&
                    it.voiceStatus == MediaGenerationStatus.GENERATED.name &&
                    it.audioDurationMs > 0L
            }
        if (allReady) {
            dao.updateProjectStatus(projectId, ProjectStatus.READY_FOR_VIDEO.name, System.currentTimeMillis())
        }
    }

    suspend fun updateSceneNarration(projectId: Long, sceneId: Long, narrationText: String) {
        dao.updateSceneNarration(sceneId, narrationText.trim())
        dao.updateProjectStatus(projectId, ProjectStatus.SCENES_EDITED.name, System.currentTimeMillis())
    }

    suspend fun deleteProject(projectId: Long) {
        dao.deleteProjectById(projectId)
    }

    private fun StoryProjectWithScenes.toDomain(): StoryProject {
        val parsedProfile = deserializeCharacterProfile(
            jsonString = project.characterProfileJson,
            fallbackMasterDesc = project.masterCharacterDescription
        )
        return StoryProject(
            id = project.id,
            title = project.title,
            promptInput = project.promptInput,
            storyText = project.storyText,
            masterCharacterDescription = project.masterCharacterDescription,
            characterProfile = parsedProfile,
            referenceImagePath = project.referenceImagePath,
            language = StoryLanguage.fromNameOrDefault(project.language),
            targetDurationSeconds = project.targetDurationSeconds,
            projectStatus = ProjectStatus.fromNameOrDefault(project.projectStatus),
            providerUsed = AiProviderType.fromNameOrDefault(project.providerUsed),
            isDemoResult = project.isDemoResult,
            createdAt = project.createdAt,
            updatedAt = project.updatedAt,
            scenes = scenes.sortedBy { it.sceneNumber }.map { it.toDomain() }
        )
    }

    private fun SceneEntity.toDomain(): StoryScene {
        return StoryScene(
            id = id,
            projectId = projectId,
            sceneNumber = sceneNumber,
            sceneTitle = sceneTitle,
            sceneDescription = sceneDescription,
            narrationText = narrationText,
            imagePrompt = imagePrompt,
            estimatedDurationSeconds = estimatedDurationSeconds,
            characterDescription = characterDescription,
            environmentDescription = environmentDescription,
            cameraDirection = cameraDirection,
            moodAndEmotion = moodAndEmotion,
            imageFilePath = imageFilePath,
            imageStatus = MediaGenerationStatus.fromNameOrDefault(imageStatus),
            isImageApproved = isImageApproved,
            audioFilePath = audioFilePath,
            audioDurationMs = audioDurationMs,
            voiceStatus = MediaGenerationStatus.fromNameOrDefault(voiceStatus),
            voiceId = voiceId.ifBlank { NaraVoiceOption.SHOON.voiceId },
            speakingSpeed = speakingSpeed
        )
    }

    private fun StoryProject.toEntity(): StoryProjectEntity {
        return StoryProjectEntity(
            id = id,
            title = title,
            promptInput = promptInput,
            storyText = storyText,
            masterCharacterDescription = masterCharacterDescription,
            language = language.name,
            targetDurationSeconds = targetDurationSeconds,
            projectStatus = projectStatus.name,
            providerUsed = providerUsed.name,
            isDemoResult = isDemoResult,
            createdAt = createdAt,
            updatedAt = updatedAt,
            characterProfileJson = serializeCharacterProfile(characterProfile),
            referenceImagePath = referenceImagePath
        )
    }

    private fun StoryScene.toEntity(projectId: Long): SceneEntity {
        return SceneEntity(
            id = id,
            projectId = projectId,
            sceneNumber = sceneNumber,
            sceneTitle = sceneTitle,
            sceneDescription = sceneDescription,
            narrationText = narrationText,
            imagePrompt = imagePrompt,
            estimatedDurationSeconds = estimatedDurationSeconds,
            characterDescription = characterDescription,
            environmentDescription = environmentDescription,
            cameraDirection = cameraDirection,
            moodAndEmotion = moodAndEmotion,
            imageFilePath = imageFilePath,
            imageStatus = imageStatus.name,
            isImageApproved = isImageApproved,
            audioFilePath = audioFilePath,
            audioDurationMs = audioDurationMs,
            voiceStatus = voiceStatus.name,
            voiceId = voiceId,
            speakingSpeed = speakingSpeed
        )
    }

    companion object {
        fun serializeCharacterProfile(profile: MasterCharacterProfile): String {
            return JSONObject().apply {
                put("characterName", profile.characterName)
                put("age", profile.age)
                put("gender", profile.gender)
                put("faceDescription", profile.faceDescription)
                put("hairStyle", profile.hairStyle)
                put("clothing", profile.clothing)
                put("bodyShape", profile.bodyShape)
                put("skinTone", profile.skinTone)
                put("distinctiveFeatures", profile.distinctiveFeatures)
            }.toString()
        }

        fun deserializeCharacterProfile(
            jsonString: String,
            fallbackMasterDesc: String
        ): MasterCharacterProfile {
            if (jsonString.isBlank()) {
                return MasterCharacterProfile.fromMasterDescription(fallbackMasterDesc)
            }
            return runCatching {
                val obj = JSONObject(jsonString)
                MasterCharacterProfile(
                    characterName = obj.optString("characterName"),
                    age = obj.optString("age"),
                    gender = obj.optString("gender"),
                    faceDescription = obj.optString("faceDescription"),
                    hairStyle = obj.optString("hairStyle"),
                    clothing = obj.optString("clothing"),
                    bodyShape = obj.optString("bodyShape"),
                    skinTone = obj.optString("skinTone"),
                    distinctiveFeatures = obj.optString("distinctiveFeatures")
                )
            }.getOrElse {
                MasterCharacterProfile.fromMasterDescription(fallbackMasterDesc)
            }
        }
    }
}
