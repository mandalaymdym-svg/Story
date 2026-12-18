package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "render_jobs",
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
        Index(value = ["status"])
    ]
)
data class RenderJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val workRequestId: String = "",
    val status: String = "WAITING",
    val outputPath: String? = null,
    val resolution: String = "720x1280",
    val frameRate: Int = 30,
    val durationMs: Long = 0L,
    val fileSize: Long = 0L,
    val progress: Float? = null, // Null when determinate progress is unavailable (no fake %!)
    val errorMessage: String? = null,
    val renderLogs: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
