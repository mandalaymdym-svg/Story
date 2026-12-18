package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scenes",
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
        Index(value = ["projectId", "sceneNumber"])
    ]
)
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val sceneNumber: Int,
    val title: String,
    val description: String,
    val narration: String,
    val imagePrompt: String,
    val duration: Int,
    val characterProfileJson: String,
    val environment: String,
    val mood: String,
    val cameraDirection: String,
    val sceneStatus: String,
    // Part 2 extensions (MIGRATION_1_2)
    val sceneSummary: String = "",
    val dialogueText: String = "",
    val characterIdsJson: String = "[]",
    val characterActions: String = "",
    val location: String = "",
    val timeOfDay: String = "",
    val lighting: String = "",
    val cameraAngle: String = "",
    val cameraMovement: String = "",
    val visualDescription: String = "",
    val negativeImagePrompt: String = "",
    val transitionSuggestion: String = "Smooth Crossfade",
    val actualAudioDurationMs: Long = 0L
)
