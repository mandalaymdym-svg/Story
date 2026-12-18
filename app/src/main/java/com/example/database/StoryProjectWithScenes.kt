package com.example.database

import androidx.room.Embedded
import androidx.room.Relation

data class StoryProjectWithScenes(
    @Embedded val project: StoryProjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val scenes: List<SceneEntity>
)
