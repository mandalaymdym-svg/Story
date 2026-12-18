package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scene_audio",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["sceneId"]),
        Index(value = ["sceneId", "isApproved"])
    ]
)
data class SceneAudioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val narrationText: String,
    val localAudioPath: String,
    val providerName: String,
    val voiceId: String,
    val actualDurationMs: Long = 0L,
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val audioFormat: String = "audio/wav",
    val fileSize: Long = 0L,
    val status: String = "READY",
    val isApproved: Boolean = false,
    val isPrimary: Boolean = false,
    val volume: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis()
)
