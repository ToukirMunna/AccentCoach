package com.toukirstudio.accentcoach.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Non-destructive migration from v1 (`app_configs` only) to v2
 * (adds `clips` and `attempts` tables with cascading FK index).
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `clips` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `source_name` TEXT NOT NULL,
                `file_path` TEXT NOT NULL,
                `duration_ms` INTEGER NOT NULL,
                `peaks_json` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `attempts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `clip_id` INTEGER NOT NULL,
                `user_file_path` TEXT NOT NULL,
                `transplanted_file_path` TEXT,
                `melody_score` INTEGER NOT NULL,
                `rhythm_score` INTEGER NOT NULL,
                `sound_score` INTEGER NOT NULL,
                `comparison_json` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                FOREIGN KEY(`clip_id`) REFERENCES `clips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_attempts_clip_id` ON `attempts` (`clip_id`)"
        )
    }
}

/**
 * Non-destructive migration from v2 to v3:
 * adds `transcript` text column to `clips` so the spoken script is shown while shadowing.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `clips` ADD COLUMN `transcript` TEXT NOT NULL DEFAULT ''"
        )
    }
}

/**
 * Non-destructive migration from v3 to v4:
 * adds nullable `ai_critique_json` column to `attempts` so structured Gemini critiques persist.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `attempts` ADD COLUMN `ai_critique_json` TEXT DEFAULT NULL"
        )
    }
}
