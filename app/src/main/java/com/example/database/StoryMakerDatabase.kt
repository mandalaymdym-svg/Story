package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [StoryProjectEntity::class, SceneEntity::class],
    version = 2,
    exportSchema = false
)
abstract class StoryMakerDatabase : RoomDatabase() {
    abstract fun storyProjectDao(): StoryProjectDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE story_projects ADD COLUMN characterProfileJson TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE story_projects ADD COLUMN referenceImagePath TEXT DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN imageFilePath TEXT DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN imageStatus TEXT NOT NULL DEFAULT 'PENDING'"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN isImageApproved INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN audioFilePath TEXT DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN audioDurationMs INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN voiceStatus TEXT NOT NULL DEFAULT 'PENDING'"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN voiceId TEXT NOT NULL DEFAULT 'shoon'"
                )
                db.execSQL(
                    "ALTER TABLE story_scenes ADD COLUMN speakingSpeed REAL NOT NULL DEFAULT 1.0"
                )
            }
        }

        @Volatile
        private var INSTANCE: StoryMakerDatabase? = null

        fun getInstance(context: Context): StoryMakerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StoryMakerDatabase::class.java,
                    "ai_story_maker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
