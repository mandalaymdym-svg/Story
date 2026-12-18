package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scene_images",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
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
        Index(value = ["sceneId"]),
        Index(value = ["projectId"]),
        Index(value = ["sceneId", "isPrimary"])
    ]
)
data class SceneImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sceneId: Long,
    val projectId: Long,
    val localPath: String,
    val imageUrl: String?,
    val providerName: String,
    val modelName: String,
    val prompt: String,
    val negativePrompt: String,
    val artStyle: String = "CINEMATIC_REALISM",
    val width: Int = 0,
    val height: Int = 0,
    val fileSize: Long = 0L,
    val mimeType: String = "image/png",
    val sourceType: String = "GENERATED",
    val status: String = "READY",
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
