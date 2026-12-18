package com.aistorystudio.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.aistorystudio.app.core.database.entity.CharacterImageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CharacterImageDao {

    @Query("SELECT * FROM character_images WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<CharacterImageEntity>>

    @Query("SELECT * FROM character_images WHERE characterId = :characterId ORDER BY isPrimary DESC, createdAt DESC")
    fun observeByCharacter(characterId: Long): Flow<List<CharacterImageEntity>>

    @Query("SELECT * FROM character_images WHERE characterId = :characterId AND isPrimary = 1 LIMIT 1")
    suspend fun getPrimaryForCharacter(characterId: Long): CharacterImageEntity?

    @Query("SELECT * FROM character_images WHERE characterId = :characterId ORDER BY createdAt DESC")
    suspend fun getByCharacter(characterId: Long): List<CharacterImageEntity>

    @Query("SELECT * FROM character_images WHERE id = :imageId LIMIT 1")
    suspend fun getById(imageId: Long): CharacterImageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CharacterImageEntity): Long

    @Query("UPDATE character_images SET isPrimary = 0 WHERE characterId = :characterId")
    suspend fun clearPrimaryForCharacter(characterId: Long)

    @Query("UPDATE character_images SET isPrimary = 1, isApproved = 1 WHERE id = :imageId")
    suspend fun markPrimaryApproved(imageId: Long)

    @Transaction
    suspend fun setPrimaryApprovedImage(characterId: Long, imageId: Long) {
        clearPrimaryForCharacter(characterId)
        markPrimaryApproved(imageId)
    }

    @Query("DELETE FROM character_images WHERE id = :imageId")
    suspend fun deleteById(imageId: Long)
}
