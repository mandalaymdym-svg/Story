package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "story_projects")
data class StoryProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val promptInput: String,
    val storyText: String,
    val masterCharacterDescription: String,
    val language: String,
    val targetDurationSeconds: Int,
    val projectStatus: String,
    val providerUsed: String,
    val isDemoResult: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    // Part 2 fields (migrated from v1 -> v2)
    val characterProfileJson: String = "",
    val referenceImagePath: String? = null
)
