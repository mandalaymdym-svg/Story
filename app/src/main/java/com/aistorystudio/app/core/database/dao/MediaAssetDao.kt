package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aistorystudio.app.core.database.entity.MediaAssetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaAssetDao {

    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE projectId = :projectId")
    suspend fun getByProject(projectId: Long): List<MediaAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(asset: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets WHERE id = :assetId")
    suspend fun deleteById(assetId: Long)

    @Query("DELETE FROM media_assets WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)
}
