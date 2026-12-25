package com.toukirstudio.accentcoach.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Baseline Room entity for key-value configuration and app metadata.
 */
@Entity(tableName = "app_configs")
data class AppConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "config_key")
    val key: String,
    @ColumnInfo(name = "config_value")
    val value: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
