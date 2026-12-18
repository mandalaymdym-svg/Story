package com.aistorystudio.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aistorystudio.app.core.database.dao.AudioGenerationJobDao
import com.aistorystudio.app.core.database.dao.AudioTrackDao
import com.aistorystudio.app.core.database.dao.CharacterDao
import com.aistorystudio.app.core.database.dao.CharacterImageDao
import com.aistorystudio.app.core.database.dao.ImageGenerationJobDao
import com.aistorystudio.app.core.database.dao.MediaAssetDao
import com.aistorystudio.app.core.database.dao.ProjectDao
import com.aistorystudio.app.core.database.dao.ProviderConfigDao
import com.aistorystudio.app.core.database.dao.RenderJobDao
import com.aistorystudio.app.core.database.dao.SceneAudioDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.dao.SceneImageDao
import com.aistorystudio.app.core.database.dao.SceneSoundEffectDao
import com.aistorystudio.app.core.database.dao.SubtitleSegmentDao
import com.aistorystudio.app.core.database.dao.VideoTimelineDao
import com.aistorystudio.app.core.database.entity.AudioGenerationJobEntity
import com.aistorystudio.app.core.database.entity.AudioTrackEntity
import com.aistorystudio.app.core.database.entity.CharacterEntity
import com.aistorystudio.app.core.database.entity.CharacterImageEntity
import com.aistorystudio.app.core.database.entity.ImageGenerationJobEntity
import com.aistorystudio.app.core.database.entity.MediaAssetEntity
import com.aistorystudio.app.core.database.entity.ProjectEntity
import com.aistorystudio.app.core.database.entity.ProviderConfigEntity
import com.aistorystudio.app.core.database.entity.RenderJobEntity
import com.aistorystudio.app.core.database.entity.RenderPresetEntity
import com.aistorystudio.app.core.database.entity.SceneAudioEntity
import com.aistorystudio.app.core.database.entity.SceneEntity
import com.aistorystudio.app.core.database.entity.SceneImageEntity
import com.aistorystudio.app.core.database.entity.SceneSoundEffectEntity
import com.aistorystudio.app.core.database.entity.SubtitleSegmentEntity
import com.aistorystudio.app.core.database.entity.VideoTimelineEntity

@Database(
    entities = [
        ProjectEntity::class,
        SceneEntity::class,
        CharacterEntity::class,
        MediaAssetEntity::class,
        ProviderConfigEntity::class,
        CharacterImageEntity::class,
        SceneImageEntity::class,
        ImageGenerationJobEntity::class,
        SceneAudioEntity::class,
        AudioTrackEntity::class,
        SceneSoundEffectEntity::class,
        AudioGenerationJobEntity::class,
        VideoTimelineEntity::class,
        SubtitleSegmentEntity::class,
        RenderJobEntity::class,
        RenderPresetEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class StudioDatabase : RoomDatabase() {

    abstract fun projectDao(): ProjectDao
    abstract fun sceneDao(): SceneDao
    abstract fun characterDao(): CharacterDao
    abstract fun mediaAssetDao(): MediaAssetDao
    abstract fun providerConfigDao(): ProviderConfigDao
    abstract fun characterImageDao(): CharacterImageDao
    abstract fun sceneImageDao(): SceneImageDao
    abstract fun imageGenerationJobDao(): ImageGenerationJobDao
    abstract fun sceneAudioDao(): SceneAudioDao
    abstract fun audioTrackDao(): AudioTrackDao
    abstract fun sceneSoundEffectDao(): SceneSoundEffectDao
    abstract fun audioGenerationJobDao(): AudioGenerationJobDao
    abstract fun videoTimelineDao(): VideoTimelineDao
    abstract fun subtitleSegmentDao(): SubtitleSegmentDao
    abstract fun renderJobDao(): RenderJobDao

    companion object {
        const val DATABASE_NAME = "ai_story_studio.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN customStyleLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN storyTone TEXT NOT NULL DEFAULT 'CINEMATIC'")
                db.execSQL("ALTER TABLE projects ADD COLUMN targetAudience TEXT NOT NULL DEFAULT 'General Audience'")
                db.execSQL("ALTER TABLE projects ADD COLUMN additionalInstructions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN fullStory TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN storySummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN isStoryApproved INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE projects ADD COLUMN isMockGenerated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE projects ADD COLUMN lastGenerationProvider TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN lastGenerationModel TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE scenes ADD COLUMN sceneSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN dialogueText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN characterIdsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE scenes ADD COLUMN characterActions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN location TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN timeOfDay TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN lighting TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN cameraAngle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN cameraMovement TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN visualDescription TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN negativeImagePrompt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scenes ADD COLUMN transitionSuggestion TEXT NOT NULL DEFAULT 'Smooth Crossfade'")
                db.execSQL("ALTER TABLE scenes ADD COLUMN actualAudioDurationMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE characters ADD COLUMN characterKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN role TEXT NOT NULL DEFAULT 'Main Character'")
                db.execSQL("ALTER TABLE characters ADD COLUMN genderDescription TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN faceShape TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN eyeDescription TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN heightDescription TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN clothingColors TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN personality TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN emotionalCharacteristics TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN relationshipsSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_characters_projectId_characterKey ON characters(projectId, characterKey)")

                db.execSQL("ALTER TABLE provider_configs ADD COLUMN authCheckPassed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN generationCheckPassed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN lastErrorMessageMy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN lastTestPreview TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN visualStyle TEXT NOT NULL DEFAULT 'CINEMATIC_REALISM'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS character_images (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        characterId INTEGER NOT NULL,
                        projectId INTEGER NOT NULL,
                        localPath TEXT NOT NULL,
                        imageUrl TEXT,
                        providerName TEXT NOT NULL,
                        modelName TEXT NOT NULL,
                        width INTEGER NOT NULL DEFAULT 0,
                        height INTEGER NOT NULL DEFAULT 0,
                        fileSize INTEGER NOT NULL DEFAULT 0,
                        mimeType TEXT NOT NULL DEFAULT 'image/png',
                        sourceType TEXT NOT NULL DEFAULT 'GENERATED',
                        isApproved INTEGER NOT NULL DEFAULT 0,
                        isPrimary INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_character_images_characterId ON character_images(characterId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_character_images_projectId ON character_images(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_character_images_characterId_isPrimary ON character_images(characterId, isPrimary)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scene_images (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sceneId INTEGER NOT NULL,
                        projectId INTEGER NOT NULL,
                        localPath TEXT NOT NULL,
                        imageUrl TEXT,
                        providerName TEXT NOT NULL,
                        modelName TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        negativePrompt TEXT NOT NULL,
                        artStyle TEXT NOT NULL DEFAULT 'CINEMATIC_REALISM',
                        width INTEGER NOT NULL DEFAULT 0,
                        height INTEGER NOT NULL DEFAULT 0,
                        fileSize INTEGER NOT NULL DEFAULT 0,
                        mimeType TEXT NOT NULL DEFAULT 'image/png',
                        sourceType TEXT NOT NULL DEFAULT 'GENERATED',
                        status TEXT NOT NULL DEFAULT 'READY',
                        isApproved INTEGER NOT NULL DEFAULT 0,
                        isPrimary INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(sceneId) REFERENCES scenes(id) ON DELETE CASCADE,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_images_sceneId ON scene_images(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_images_projectId ON scene_images(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_images_sceneId_isPrimary ON scene_images(sceneId, isPrimary)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS image_generation_jobs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER,
                        characterId INTEGER,
                        jobType TEXT NOT NULL,
                        providerName TEXT NOT NULL,
                        modelName TEXT NOT NULL DEFAULT '',
                        promptUsed TEXT NOT NULL DEFAULT '',
                        negativePromptUsed TEXT NOT NULL DEFAULT '',
                        artStyle TEXT NOT NULL DEFAULT 'CINEMATIC_REALISM',
                        workRequestId TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        completedAt INTEGER,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_generation_jobs_projectId ON image_generation_jobs(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_generation_jobs_sceneId ON image_generation_jobs(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_generation_jobs_characterId ON image_generation_jobs(characterId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_generation_jobs_status ON image_generation_jobs(status)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scene_audio (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER NOT NULL,
                        narrationText TEXT NOT NULL,
                        localAudioPath TEXT NOT NULL,
                        providerName TEXT NOT NULL,
                        voiceId TEXT NOT NULL,
                        actualDurationMs INTEGER NOT NULL DEFAULT 0,
                        sampleRate INTEGER NOT NULL DEFAULT 0,
                        channelCount INTEGER NOT NULL DEFAULT 0,
                        audioFormat TEXT NOT NULL DEFAULT 'audio/wav',
                        fileSize INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'READY',
                        isApproved INTEGER NOT NULL DEFAULT 0,
                        isPrimary INTEGER NOT NULL DEFAULT 0,
                        volume REAL NOT NULL DEFAULT 1.0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE,
                        FOREIGN KEY(sceneId) REFERENCES scenes(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_audio_projectId ON scene_audio(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_audio_sceneId ON scene_audio(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_audio_sceneId_isApproved ON scene_audio(sceneId, isApproved)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audio_tracks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        trackType TEXT NOT NULL,
                        category TEXT NOT NULL DEFAULT 'Ambient',
                        localPath TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        sourceLicenseInfo TEXT NOT NULL DEFAULT 'User Local Asset',
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        startPositionMs INTEGER NOT NULL DEFAULT 0,
                        endPositionMs INTEGER NOT NULL DEFAULT 0,
                        volume REAL NOT NULL DEFAULT 0.28,
                        fadeInMs INTEGER NOT NULL DEFAULT 1000,
                        fadeOutMs INTEGER NOT NULL DEFAULT 1500,
                        isLooping INTEGER NOT NULL DEFAULT 1,
                        isMuted INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_tracks_projectId ON audio_tracks(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_tracks_trackType ON audio_tracks(trackType)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scene_sound_effects (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER NOT NULL,
                        audioTrackId INTEGER NOT NULL,
                        timelinePositionMs INTEGER NOT NULL DEFAULT 0,
                        volume REAL NOT NULL DEFAULT 0.65,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE,
                        FOREIGN KEY(sceneId) REFERENCES scenes(id) ON DELETE CASCADE,
                        FOREIGN KEY(audioTrackId) REFERENCES audio_tracks(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_sound_effects_projectId ON scene_sound_effects(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_sound_effects_sceneId ON scene_sound_effects(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_scene_sound_effects_audioTrackId ON scene_sound_effects(audioTrackId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audio_generation_jobs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER NOT NULL,
                        voiceId TEXT NOT NULL,
                        speakingRate REAL NOT NULL DEFAULT 1.0,
                        providerName TEXT NOT NULL,
                        workRequestId TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        completedAt INTEGER,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_generation_jobs_projectId ON audio_generation_jobs(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_generation_jobs_sceneId ON audio_generation_jobs(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_generation_jobs_status ON audio_generation_jobs(status)")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_timeline (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER NOT NULL,
                        sceneOrder INTEGER NOT NULL DEFAULT 1,
                        startMs INTEGER NOT NULL DEFAULT 0,
                        endMs INTEGER NOT NULL DEFAULT 5000,
                        motionType TEXT NOT NULL DEFAULT 'SLOW_ZOOM_IN',
                        motionSettingsJson TEXT NOT NULL DEFAULT '{"zoomFactor":1.08,"panX":0.0,"panY":0.0}',
                        transitionIn TEXT NOT NULL DEFAULT 'CROSSFADE',
                        transitionOut TEXT NOT NULL DEFAULT 'CROSSFADE',
                        transitionDurationMs INTEGER NOT NULL DEFAULT 400,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE,
                        FOREIGN KEY(sceneId) REFERENCES scenes(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_timeline_projectId ON video_timeline(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_timeline_sceneId ON video_timeline(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_timeline_projectId_startMs ON video_timeline(projectId, startMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subtitle_segments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        sceneId INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        startMs INTEGER NOT NULL,
                        endMs INTEGER NOT NULL,
                        styleJson TEXT NOT NULL DEFAULT '{}',
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE,
                        FOREIGN KEY(sceneId) REFERENCES scenes(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subtitle_segments_projectId ON subtitle_segments(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subtitle_segments_sceneId ON subtitle_segments(sceneId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subtitle_segments_projectId_startMs ON subtitle_segments(projectId, startMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS render_jobs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        workRequestId TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'WAITING',
                        outputPath TEXT,
                        resolution TEXT NOT NULL DEFAULT '720x1280',
                        frameRate INTEGER NOT NULL DEFAULT 30,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        fileSize INTEGER NOT NULL DEFAULT 0,
                        progress REAL,
                        errorMessage TEXT,
                        renderLogs TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        completedAt INTEGER,
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_render_jobs_projectId ON render_jobs(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_render_jobs_status ON render_jobs(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS render_presets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        presetName TEXT NOT NULL DEFAULT 'CINEMATIC_WARM',
                        presetSettingsJson TEXT NOT NULL DEFAULT '{}',
                        FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_render_presets_projectId ON render_presets(projectId)")
            }
        }

        fun build(context: Context): StudioDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StudioDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }
    }
}
