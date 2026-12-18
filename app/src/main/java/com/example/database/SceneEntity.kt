package com.example.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "story_scenes",
    foreignKeys = [
        ForeignKey(
            entity = StoryProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class SceneEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val projectId: Long,
    val sceneNumber: Int,
    val sceneTitle: String,
    val sceneDescription: String,
    val narrationText: String,
    val imagePrompt: String,
    val estimatedDurationSeconds: Int,
    val characterDescription: String,
    val environmentDescription: String,
    val cameraDirection: String,
    val moodAndEmotion: String,
    // Part 2 fields (migrated from v1 -> v2)
    val imageFilePath: String? = null,
    val imageStatus: String = "PENDING",
    val isImageApproved: Boolean = false,
    val audioFilePath: String? = null,
    val audioDurationMs: Long = 0L,
    val voiceStatus: String = "PENDING",
    val voiceId: String = "shoon",
    val speakingSpeed: Float = 1.0f
)
