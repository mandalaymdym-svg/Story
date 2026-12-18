package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "video_timeline",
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
        Index(value = ["projectId", "startMs"])
    ]
)
data class VideoTimelineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val sceneId: Long,
    val sceneOrder: Int = 1,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    val motionType: String = "SLOW_ZOOM_IN",
    val motionSettingsJson: String = "{\"zoomFactor\":1.08,\"panX\":0.0,\"panY\":0.0}",
    val transitionIn: String = "CROSSFADE",
    val transitionOut: String = "CROSSFADE",
    val transitionDurationMs: Long = 400L,
    val createdAt: Long = System.currentTimeMillis()
)
