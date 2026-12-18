package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["projectStatus"])
    ]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val storyIdea: String,
    val language: String,
    val targetDuration: Int,
    val aspectRatio: String,
    val storyStyle: String,
    val projectStatus: String,
    val createdAt: Long,
    val updatedAt: Long,
    // Part 2 extensions (added via MIGRATION_1_2)
    val customStyleLabel: String = "",
    val storyTone: String = "CINEMATIC",
    val targetAudience: String = "General Audience",
    val additionalInstructions: String = "",
    val fullStory: String = "",
    val storySummary: String = "",
    val isStoryApproved: Boolean = false,
    val isMockGenerated: Boolean = false,
    val lastGenerationProvider: String = "",
    val lastGenerationModel: String = "",
    // Part 3 extension (added via MIGRATION_2_3)
    val visualStyle: String = "CINEMATIC_REALISM"
)
