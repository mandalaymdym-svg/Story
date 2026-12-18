package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.aistorystudio.app.core.database.entity.SceneAudioEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneAudioDao {

    @Query("SELECT * FROM scene_audio WHERE projectId = :projectId ORDER BY isApproved DESC, isPrimary DESC, createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<SceneAudioEntity>>

    @Query("SELECT * FROM scene_audio WHERE sceneId = :sceneId ORDER BY isPrimary DESC, createdAt DESC")
    fun observeByScene(sceneId: Long): Flow<List<SceneAudioEntity>>

    @Query("SELECT * FROM scene_audio WHERE sceneId = :sceneId ORDER BY isPrimary DESC, createdAt DESC")
    suspend fun getByScene(sceneId: Long): List<SceneAudioEntity>

    @Query("SELECT * FROM scene_audio WHERE sceneId = :sceneId AND isPrimary = 1 LIMIT 1")
    suspend fun getPrimaryForScene(sceneId: Long): SceneAudioEntity?

    @Query("SELECT * FROM scene_audio WHERE id = :audioId LIMIT 1")
    suspend fun getById(audioId: Long): SceneAudioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SceneAudioEntity): Long

    @Query("UPDATE scene_audio SET isPrimary = 0 WHERE sceneId = :sceneId")
    suspend fun clearPrimaryForScene(sceneId: Long)

    @Query("UPDATE scene_audio SET isPrimary = 1, isApproved = 1 WHERE id = :audioId")
    suspend fun markPrimaryApproved(audioId: Long)

    @Query("UPDATE scene_audio SET volume = :volume WHERE id = :audioId")
    suspend fun updateVolume(audioId: Long, volume: Float)

    @Transaction
    suspend fun approvePrimaryAudio(sceneId: Long, audioId: Long) {
        clearPrimaryForScene(sceneId)
        markPrimaryApproved(audioId)
    }

    @Query("DELETE FROM scene_audio WHERE id = :audioId")
    suspend fun deleteById(audioId: Long)
}
