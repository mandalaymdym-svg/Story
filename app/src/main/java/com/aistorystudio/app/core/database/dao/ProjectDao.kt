package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.aistorystudio.app.core.database.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllNewest(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    fun observeAllOldest(): Flow<List<ProjectEntity>>

    @Query("SELECT COUNT(*) FROM projects")
    fun observeProjectCount(): Flow<Int>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    fun observeById(projectId: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ProjectEntity): Long

    @Update
    suspend fun update(entity: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: Long, title: String, updatedAt: Long)

    @Query("UPDATE projects SET projectStatus = :status, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateStatus(projectId: Long, status: String, updatedAt: Long)

    @Query("UPDATE projects SET visualStyle = :visualStyle, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateVisualStyle(projectId: Long, visualStyle: String, updatedAt: Long)

    @Query("UPDATE projects SET isStoryApproved = :approved, projectStatus = :status, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateStoryApproval(projectId: Long, approved: Boolean, status: String, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteById(projectId: Long)

    @Transaction
    suspend fun saveGeneratedStoryPackage(
        project: ProjectEntity,
        action: suspend (Long) -> Unit
    ) {
        update(project)
        action(project.id)
    }
}
