package com.toukirstudio.accentcoach.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.toukirstudio.accentcoach.data.local.dao.AppConfigDao
import com.toukirstudio.accentcoach.data.local.dao.AttemptDao
import com.toukirstudio.accentcoach.data.local.dao.ClipDao
import com.toukirstudio.accentcoach.data.local.entity.AppConfigEntity
import com.toukirstudio.accentcoach.data.local.entity.AttemptEntity
import com.toukirstudio.accentcoach.data.local.entity.ClipEntity

/**
 * Main Room SQLite database for local persistence.
 */
@Database(
    entities = [AppConfigEntity::class, ClipEntity::class, AttemptEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appConfigDao(): AppConfigDao
    abstract fun clipDao(): ClipDao
    abstract fun attemptDao(): AttemptDao
}
