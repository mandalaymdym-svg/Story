package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryProjectDao {

    @Transaction
    @Query("SELECT * FROM story_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<StoryProjectWithScenes>>

    @Transaction
    @Query("SELECT * FROM story_projects WHERE id = :projectId")
    fun observeProjectById(projectId: Long): Flow<StoryProjectWithScenes?>

    @Transaction
    @Query("SELECT * FROM story_projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): StoryProjectWithScenes?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: StoryProjectEntity): Long

    @Update
    suspend fun updateProject(project: StoryProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScenes(scenes: List<SceneEntity>)

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Query("SELECT * FROM story_scenes WHERE id = :sceneId LIMIT 1")
    suspend fun getSceneById(sceneId: Long): SceneEntity?

    @Query("DELETE FROM story_scenes WHERE projectId = :projectId")
    suspend fun deleteScenesForProject(projectId: Long)

    @Query("DELETE FROM story_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("UPDATE story_projects SET projectStatus = :status, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateProjectStatus(projectId: Long, status: String, updatedAt: Long)

    @Query("UPDATE story_projects SET referenceImagePath = :path, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateReferenceImagePath(projectId: Long, path: String?, updatedAt: Long)

    @Query("UPDATE story_projects SET characterProfileJson = :profileJson, masterCharacterDescription = :masterDesc, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateCharacterProfile(projectId: Long, profileJson: String, masterDesc: String, updatedAt: Long)

    @Query("UPDATE story_scenes SET imageFilePath = :imagePath, imageStatus = :status, isImageApproved = :approved WHERE id = :sceneId")
    suspend fun updateSceneImageState(sceneId: Long, imagePath: String?, status: String, approved: Boolean)

    @Query("UPDATE story_scenes SET isImageApproved = :approved, imageStatus = :status WHERE id = :sceneId")
    suspend fun updateSceneApproval(sceneId: Long, approved: Boolean, status: String)

    @Query("UPDATE story_scenes SET audioFilePath = :audioPath, audioDurationMs = :durationMs, voiceStatus = :voiceStatus, voiceId = :voiceId, speakingSpeed = :speed WHERE id = :sceneId")
    suspend fun updateSceneVoiceState(
        sceneId: Long,
        audioPath: String?,
        durationMs: Long,
        voiceStatus: String,
        voiceId: String,
        speed: Float
    )

    @Query("UPDATE story_scenes SET narrationText = :narration WHERE id = :sceneId")
    suspend fun updateSceneNarration(sceneId: Long, narration: String)

    @Transaction
    suspend fun saveProjectWithScenes(
        project: StoryProjectEntity,
        scenes: List<SceneEntity>
    ): Long {
        val savedId = if (project.id == 0L) {
            insertProject(project)
        } else {
            updateProject(project)
            deleteScenesForProject(project.id)
            project.id
        }
        val boundScenes = scenes.map { it.copy(projectId = savedId) }
        insertScenes(boundScenes)
        return savedId
    }
}
