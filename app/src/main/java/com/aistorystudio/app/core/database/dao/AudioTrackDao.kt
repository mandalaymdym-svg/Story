package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.aistorystudio.app.core.database.entity.AudioTrackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioTrackDao {

    @Query("SELECT * FROM audio_tracks WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<AudioTrackEntity>>

    @Query("SELECT * FROM audio_tracks WHERE projectId = :projectId AND trackType = :trackType ORDER BY createdAt DESC")
    fun observeByType(projectId: Long, trackType: String): Flow<List<AudioTrackEntity>>

    @Query("SELECT * FROM audio_tracks WHERE id = :trackId LIMIT 1")
    suspend fun getById(trackId: Long): AudioTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AudioTrackEntity): Long

    @Update
    suspend fun update(entity: AudioTrackEntity)

    @Query("DELETE FROM audio_tracks WHERE id = :trackId")
    suspend fun deleteById(trackId: Long)
}
