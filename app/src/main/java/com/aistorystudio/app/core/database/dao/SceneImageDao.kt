package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.aistorystudio.app.core.database.entity.SceneImageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneImageDao {

    @Query("SELECT * FROM scene_images WHERE projectId = :projectId ORDER BY isPrimary DESC, createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<SceneImageEntity>>

    @Query("SELECT * FROM scene_images WHERE sceneId = :sceneId ORDER BY isPrimary DESC, createdAt DESC")
    fun observeByScene(sceneId: Long): Flow<List<SceneImageEntity>>

    @Query("SELECT * FROM scene_images WHERE sceneId = :sceneId ORDER BY isPrimary DESC, createdAt DESC")
    suspend fun getByScene(sceneId: Long): List<SceneImageEntity>

    @Query("SELECT * FROM scene_images WHERE sceneId = :sceneId AND isPrimary = 1 LIMIT 1")
    suspend fun getPrimaryForScene(sceneId: Long): SceneImageEntity?

    @Query("SELECT * FROM scene_images WHERE id = :imageId LIMIT 1")
    suspend fun getById(imageId: Long): SceneImageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SceneImageEntity): Long

    @Query("UPDATE scene_images SET isPrimary = 0 WHERE sceneId = :sceneId")
    suspend fun clearPrimaryForScene(sceneId: Long)

    @Query("UPDATE scene_images SET isPrimary = 1, isApproved = 1 WHERE id = :imageId")
    suspend fun markPrimaryApproved(imageId: Long)

    @Query("UPDATE scene_images SET isPrimary = 1 WHERE id = :imageId")
    suspend fun markPrimary(imageId: Long)

    @Transaction
    suspend fun setPrimaryApprovedImage(sceneId: Long, imageId: Long) {
        clearPrimaryForScene(sceneId)
        markPrimaryApproved(imageId)
    }

    @Transaction
    suspend fun setPrimaryCandidate(sceneId: Long, imageId: Long) {
        clearPrimaryForScene(sceneId)
        markPrimary(imageId)
    }

    @Query("DELETE FROM scene_images WHERE id = :imageId")
    suspend fun deleteById(imageId: Long)
}
