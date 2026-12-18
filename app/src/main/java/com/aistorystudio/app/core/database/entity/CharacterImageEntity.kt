package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "character_images",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["characterId"]),
        Index(value = ["projectId"]),
        Index(value = ["characterId", "isPrimary"])
    ]
)
data class CharacterImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val characterId: Long,
    val projectId: Long,
    val localPath: String,
    val imageUrl: String?,
    val providerName: String,
    val modelName: String,
    val width: Int = 0,
    val height: Int = 0,
    val fileSize: Long = 0L,
    val mimeType: String = "image/png",
    val sourceType: String = "GENERATED",
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
