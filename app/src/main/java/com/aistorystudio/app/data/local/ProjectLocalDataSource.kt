package com.aistorystudio.app.data.local

import android.content.Context
import com.aistorystudio.app.core.common.StudioImageStorage
import com.aistorystudio.app.core.database.dao.CharacterDao
import com.aistorystudio.app.core.database.dao.MediaAssetDao
import com.aistorystudio.app.core.database.dao.ProjectDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.entity.ProjectEntity
import com.aistorystudio.app.core.database.entity.SceneEntity
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.ProjectStatus
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.repository.ProjectSortOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class ProjectLocalDataSource(
    private val context: Context,
    private val projectDao: ProjectDao,
    private val sceneDao: SceneDao,
    private val characterDao: CharacterDao,
    private val mediaAssetDao: MediaAssetDao
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeProjects(sortOrder: ProjectSortOrder): Flow<List<StoryProject>> {
        val baseFlow = when (sortOrder) {
            ProjectSortOrder.NEWEST -> projectDao.observeAllNewest()
            ProjectSortOrder.OLDEST -> projectDao.observeAllOldest()
        }
        return baseFlow.flatMapLatest { entities ->
            if (entities.isEmpty()) {
                flowOf(emptyList())
            } else {
                val perProjectFlows = entities.map { entity ->
                    combine(
                        sceneDao.observeByProject(entity.id),
                        characterDao.observeByProject(entity.id),
                        mediaAssetDao.observeByProject(entity.id)
                    ) { scenes, chars, assets ->
                        entity.toDomain(
                            scenes = scenes.map { it.toDomain() },
                            characters = chars.map { it.toDomain() },
                            mediaAssets = assets.map { it.toDomain() }
                        )
                    }
                }
                combine(perProjectFlows) { array -> array.toList() }
            }
        }
    }

    fun observeProjectCount(): Flow<Int> = projectDao.observeProjectCount()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeProjectDetails(projectId: Long): Flow<StoryProject?> {
        return projectDao.observeById(projectId).flatMapLatest { entity ->
            if (entity == null) {
                flowOf(null)
            } else {
                combine(
                    sceneDao.observeByProject(projectId),
                    characterDao.observeByProject(projectId),
                    mediaAssetDao.observeByProject(projectId)
                ) { scenes, chars, assets ->
                    entity.toDomain(
                        scenes = scenes.map { it.toDomain() },
                        characters = chars.map { it.toDomain() },
                        mediaAssets = assets.map { it.toDomain() }
                    )
                }
            }
        }
    }

    suspend fun getProjectDetails(projectId: Long): StoryProject? {
        val entity = projectDao.getById(projectId) ?: return null
        val scenes = sceneDao.getByProject(projectId).map { it.toDomain() }
        val chars = characterDao.getByProject(projectId).map { it.toDomain() }
        val assets = mediaAssetDao.getByProject(projectId).map { it.toDomain() }
        return entity.toDomain(scenes = scenes, characters = chars, mediaAssets = assets)
    }

    suspend fun createProject(
        title: String,
        storyIdea: String,
        language: StoryLanguage,
        targetDurationSeconds: Int,
        aspectRatio: String,
        storyStyle: StoryStyle,
        customStyleLabel: String,
        storyTone: StoryTone,
        targetAudience: String,
        additionalInstructions: String
    ): Long {
        val now = System.currentTimeMillis()
        return projectDao.insert(
            ProjectEntity(
                title = title,
                storyIdea = storyIdea,
                language = language.name,
                targetDuration = targetDurationSeconds,
                aspectRatio = aspectRatio,
                storyStyle = storyStyle.name,
                projectStatus = ProjectStatus.DRAFT.name,
                createdAt = now,
                updatedAt = now,
                customStyleLabel = customStyleLabel,
                storyTone = storyTone.name,
                targetAudience = targetAudience,
                additionalInstructions = additionalInstructions
            )
        )
    }

    suspend fun renameProject(projectId: Long, newTitle: String) {
        projectDao.renameProject(projectId, newTitle, System.currentTimeMillis())
    }

    suspend fun duplicateProject(projectId: Long): Long? {
        val source = getProjectDetails(projectId) ?: return null
        val now = System.currentTimeMillis()
        val newId = projectDao.insert(
            ProjectEntity(
                title = "${source.title} (Copy)",
                storyIdea = source.storyIdea,
                language = source.language.name,
                targetDuration = source.targetDurationSeconds,
                aspectRatio = source.aspectRatio,
                storyStyle = source.storyStyle.name,
                projectStatus = if (source.scenes.isNotEmpty()) ProjectStatus.STORY_READY.name else ProjectStatus.DRAFT.name,
                createdAt = now,
                updatedAt = now,
                customStyleLabel = source.customStyleLabel,
                storyTone = source.storyTone.name,
                targetAudience = source.targetAudience,
                additionalInstructions = source.additionalInstructions,
                fullStory = source.fullStory,
                storySummary = source.storySummary,
                isStoryApproved = false,
                isMockGenerated = source.isMockGenerated,
                lastGenerationProvider = source.lastGenerationProvider,
                lastGenerationModel = source.lastGenerationModel
            )
        )
        if (source.characters.isNotEmpty()) {
            characterDao.insertAll(
                source.characters.map { char ->
                    char.copy(id = 0L, projectId = newId, referenceImagePath = null).toEntity(newId)
                }
            )
        }
        if (source.scenes.isNotEmpty()) {
            sceneDao.insertAll(
                source.scenes.map { scene ->
                    scene.copy(
                        id = 0L,
                        projectId = newId,
                        sceneStatus = SceneStatus.DRAFT,
                        actualAudioDurationMs = 0L
                    ).toEntity(newId)
                }
            )
        }
        return newId
    }

    suspend fun deleteProject(projectId: Long) {
        projectDao.deleteById(projectId)
        StudioImageStorage.deleteProjectStorage(context, projectId)
    }

    suspend fun saveGeneratedStoryTransaction(
        projectId: Long,
        bundle: GeneratedStoryBundle,
        preserveApprovedScenes: Boolean
    ) {
        val existingProject = projectDao.getById(projectId) ?: return
        val updatedEntity = existingProject.copy(
            title = bundle.title.ifBlank { existingProject.title },
            fullStory = bundle.fullStory,
            storySummary = bundle.storySummary,
            isStoryApproved = false,
            isMockGenerated = bundle.isMockOutput,
            lastGenerationProvider = bundle.providerUsed.displayName,
            lastGenerationModel = bundle.modelUsed,
            projectStatus = ProjectStatus.STORY_READY.name,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.saveGeneratedStoryPackage(updatedEntity) { pid ->
            val existingChars = characterDao.getByProject(pid)
            val existingRefByKey = existingChars.associateBy { it.characterKey }
            characterDao.deleteByProject(pid)
            val charEntities = bundle.characters.map { c ->
                val oldRef = existingRefByKey[c.characterKey]?.referenceImagePath
                c.copy(id = 0L, projectId = pid, referenceImagePath = oldRef).toEntity(pid)
            }
            if (charEntities.isNotEmpty()) {
                characterDao.insertAll(charEntities)
            }

            if (preserveApprovedScenes) {
                val existingApproved = sceneDao.getByProject(pid)
                    .filter { it.sceneStatus == SceneStatus.APPROVED.name }
                val approvedNums = existingApproved.map { it.sceneNumber }.toSet()
                sceneDao.deleteUnapprovedByProject(pid)
                val newScenes = bundle.scenes
                    .filter { it.sceneNumber !in approvedNums }
                    .map { it.copy(id = 0L, projectId = pid).toEntity(pid) }
                if (newScenes.isNotEmpty()) {
                    sceneDao.insertAll(newScenes)
                }
            } else {
                sceneDao.deleteByProject(pid)
                val newScenes = bundle.scenes.map { it.copy(id = 0L, projectId = pid).toEntity(pid) }
                if (newScenes.isNotEmpty()) {
                    sceneDao.insertAll(newScenes)
                }
            }
        }
    }

    suspend fun updateFullStoryAndSummary(
        projectId: Long,
        fullStory: String,
        storySummary: String
    ) {
        val current = projectDao.getById(projectId) ?: return
        projectDao.update(
            current.copy(
                fullStory = fullStory,
                storySummary = storySummary,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateProjectStatus(projectId: Long, status: ProjectStatus) {
        projectDao.updateStatus(projectId, status.name, System.currentTimeMillis())
    }

    suspend fun updateStoryApproval(projectId: Long, approved: Boolean) {
        val status = if (approved) ProjectStatus.STORY_APPROVED else ProjectStatus.STORY_READY
        projectDao.updateStoryApproval(projectId, approved, status.name, System.currentTimeMillis())
    }

    suspend fun updateProjectVisualStyle(projectId: Long, visualStyle: VisualStyleOption) {
        projectDao.updateVisualStyle(projectId, visualStyle.name, System.currentTimeMillis())
    }

    suspend fun upsertScene(scene: StoryScene) {
        val existing = if (scene.id > 0L) sceneDao.getById(scene.id) else null
        if (existing != null) {
            sceneDao.update(scene.toEntity(scene.projectId))
        } else {
            sceneDao.insert(scene.toEntity(scene.projectId))
        }
        touchProjectUpdatedAt(scene.projectId)
    }

    suspend fun addBlankScene(projectId: Long): Long {
        val currentScenes = sceneDao.getByProject(projectId)
        val nextNum = (currentScenes.maxOfOrNull { it.sceneNumber } ?: 0) + 1
        val entity = SceneEntity(
            projectId = projectId,
            sceneNumber = nextNum,
            title = "အခန်း $nextNum",
            description = "",
            narration = "",
            imagePrompt = "Vertical 9:16 cinematic storybook realism scene",
            duration = 8,
            characterProfileJson = "{}",
            environment = "",
            mood = "Cinematic",
            cameraDirection = "Medium shot",
            sceneStatus = SceneStatus.DRAFT.name,
            negativeImagePrompt = StoryScene.DEFAULT_NEGATIVE_IMAGE_PROMPT
        )
        val id = sceneDao.insert(entity)
        touchProjectUpdatedAt(projectId)
        return id
    }

    suspend fun deleteScene(projectId: Long, sceneId: Long) {
        sceneDao.deleteById(sceneId)
        val remaining = sceneDao.getByProject(projectId).sortedBy { it.sceneNumber }
        val renumbered = remaining.mapIndexed { idx, s -> s.copy(sceneNumber = idx + 1) }
        if (renumbered.isNotEmpty()) {
            sceneDao.updateAll(renumbered)
        }
        touchProjectUpdatedAt(projectId)
    }

    suspend fun moveScene(projectId: Long, sceneId: Long, moveUp: Boolean) {
        val list = sceneDao.getByProject(projectId).sortedBy { it.sceneNumber }.toMutableList()
        val index = list.indexOfFirst { it.id == sceneId }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in list.indices) return
        val current = list[index]
        list[index] = list[targetIndex]
        list[targetIndex] = current
        val renumbered = list.mapIndexed { idx, item -> item.copy(sceneNumber = idx + 1) }
        sceneDao.updateAll(renumbered)
        touchProjectUpdatedAt(projectId)
    }

    suspend fun upsertCharacter(character: CharacterProfile): Long {
        val id = if (character.id > 0L) {
            characterDao.update(character.toEntity(character.projectId))
            character.id
        } else {
            characterDao.insert(character.toEntity(character.projectId))
        }
        touchProjectUpdatedAt(character.projectId)
        return id
    }

    suspend fun replaceCharacters(projectId: Long, characters: List<CharacterProfile>) {
        val existingRefs = characterDao.getByProject(projectId).associateBy { it.characterKey }
        characterDao.deleteByProject(projectId)
        val entities = characters.map { char ->
            val oldRef = existingRefs[char.characterKey]?.referenceImagePath
            char.copy(id = 0L, projectId = projectId, referenceImagePath = oldRef).toEntity(projectId)
        }
        if (entities.isNotEmpty()) {
            characterDao.insertAll(entities)
        }
        touchProjectUpdatedAt(projectId)
    }

    private suspend fun touchProjectUpdatedAt(projectId: Long) {
        val proj = projectDao.getById(projectId) ?: return
        projectDao.update(proj.copy(updatedAt = System.currentTimeMillis()))
    }
}
