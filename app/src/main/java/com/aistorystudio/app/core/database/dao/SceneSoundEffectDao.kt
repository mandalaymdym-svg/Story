package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.aistorystudio.app.core.database.entity.SceneSoundEffectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneSoundEffectDao {

    @Query("SELECT * FROM scene_sound_effects WHERE projectId = :projectId ORDER BY sceneId ASC, timelinePositionMs ASC")
    fun observeByProject(projectId: Long): Flow<List<SceneSoundEffectEntity>>

    @Query("SELECT * FROM scene_sound_effects WHERE sceneId = :sceneId ORDER BY timelinePositionMs ASC")
    fun observeByScene(sceneId: Long): Flow<List<SceneSoundEffectEntity>>

    @Query("SELECT * FROM scene_sound_effects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SceneSoundEffectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SceneSoundEffectEntity): Long

    @Update
    suspend fun update(entity: SceneSoundEffectEntity)

    @Query("DELETE FROM scene_sound_effects WHERE id = :id")
    suspend fun deleteById(id: Long)
}
