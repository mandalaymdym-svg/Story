package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "image_generation_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["sceneId"]),
        Index(value = ["characterId"]),
        Index(value = ["status"])
    ]
)
data class ImageGenerationJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long?,
    val characterId: Long?,
    val jobType: String,
    val providerName: String,
    val modelName: String = "",
    val promptUsed: String = "",
    val negativePromptUsed: String = "",
    val artStyle: String = "CINEMATIC_REALISM",
    val workRequestId: String = "",
    val status: String,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
