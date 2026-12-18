package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_tracks",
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
        Index(value = ["trackType"])
    ]
)
data class AudioTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val trackType: String, // BGM or SFX
    val category: String = "Ambient",
    val localPath: String,
    val displayName: String,
    val sourceLicenseInfo: String = "User Local Asset",
    val durationMs: Long = 0L,
    val startPositionMs: Long = 0L,
    val endPositionMs: Long = 0L,
    val volume: Float = 0.28f,
    val fadeInMs: Long = 1000L,
    val fadeOutMs: Long = 1500L,
    val isLooping: Boolean = true,
    val isMuted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
