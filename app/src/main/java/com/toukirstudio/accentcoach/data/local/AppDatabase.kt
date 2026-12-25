package com.toukirstudio.accentcoach.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.toukirstudio.accentcoach.data.local.dao.AppConfigDao
import com.toukirstudio.accentcoach.data.local.entity.AppConfigEntity

/**
 * Main Room SQLite database for local persistence.
 */
@Database(
    entities = [AppConfigEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appConfigDao(): AppConfigDao
}
