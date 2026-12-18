package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.aistorystudio.app.core.database.entity.SubtitleSegmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubtitleSegmentDao {

    @Query("SELECT * FROM subtitle_segments WHERE projectId = :projectId ORDER BY startMs ASC")
    fun observeByProject(projectId: Long): Flow<List<SubtitleSegmentEntity>>

    @Query("SELECT * FROM subtitle_segments WHERE projectId = :projectId ORDER BY startMs ASC")
    suspend fun getByProject(projectId: Long): List<SubtitleSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SubtitleSegmentEntity>): List<Long>

    @Update
    suspend fun update(item: SubtitleSegmentEntity)

    @Query("DELETE FROM subtitle_segments WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)

    @Query("DELETE FROM subtitle_segments WHERE id = :segmentId")
    suspend fun deleteById(segmentId: Long)

    @Transaction
    suspend fun replaceForProject(projectId: Long, items: List<SubtitleSegmentEntity>) {
        deleteByProject(projectId)
        insertAll(items)
    }
}
