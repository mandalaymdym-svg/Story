package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "characters",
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
        Index(value = ["projectId", "characterKey"])
    ]
)
data class CharacterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val name: String,
    val ageDescription: String,
    val appearance: String,
    val hairstyle: String,
    val clothing: String,
    val skinTone: String,
    val bodyShape: String,
    val distinctiveFeatures: String,
    val referenceImagePath: String?,
    // Part 2 Character Bible extensions (MIGRATION_1_2)
    val characterKey: String = "",
    val role: String = "Main Character",
    val genderDescription: String = "",
    val faceShape: String = "",
    val eyeDescription: String = "",
    val heightDescription: String = "",
    val clothingColors: String = "",
    val personality: String = "",
    val emotionalCharacteristics: String = "",
    val relationshipsSummary: String = ""
)
