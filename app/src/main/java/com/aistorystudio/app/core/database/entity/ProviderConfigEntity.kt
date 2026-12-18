package com.aistorystudio.app.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "provider_configs",
    indices = [Index(value = ["providerName"], unique = true)]
)
data class ProviderConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val providerName: String,
    val selectedModel: String,
    val enabled: Boolean,
    val lastTestedAt: Long,
    val connectionStatus: String,
    // Non-secret diagnostics (MIGRATION_1_2)
    val authCheckPassed: Boolean = false,
    val generationCheckPassed: Boolean = false,
    val lastErrorMessageMy: String = "",
    val lastTestPreview: String = ""
)
