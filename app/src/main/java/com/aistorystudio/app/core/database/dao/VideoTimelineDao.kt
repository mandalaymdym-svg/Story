package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.aistorystudio.app.core.database.entity.VideoTimelineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoTimelineDao {

    @Query("SELECT * FROM video_timeline WHERE projectId = :projectId ORDER BY sceneOrder ASC, startMs ASC")
    fun observeByProject(projectId: Long): Flow<List<VideoTimelineEntity>>

    @Query("SELECT * FROM video_timeline WHERE projectId = :projectId ORDER BY sceneOrder ASC, startMs ASC")
    suspend fun getByProject(projectId: Long): List<VideoTimelineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VideoTimelineEntity>): List<Long>

    @Update
    suspend fun update(item: VideoTimelineEntity)

    @Query("DELETE FROM video_timeline WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)

    @Transaction
    suspend fun replaceProjectTimeline(projectId: Long, items: List<VideoTimelineEntity>) {
        deleteByProject(projectId)
        insertAll(items)
    }
}
