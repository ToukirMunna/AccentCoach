package com.toukirstudio.accentcoach.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.toukirstudio.accentcoach.data.local.entity.AppConfigEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [AppConfigEntity].
 */
@Dao
interface AppConfigDao {

    @Query("SELECT * FROM app_configs")
    fun getAllConfigs(): Flow<List<AppConfigEntity>>

    @Query("SELECT config_value FROM app_configs WHERE config_key = :key LIMIT 1")
    fun getConfigValue(key: String): Flow<String?>

    @Query("SELECT config_value FROM app_configs WHERE config_key = :key LIMIT 1")
    suspend fun getConfigValueSync(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setConfig(config: AppConfigEntity)

    @Query("DELETE FROM app_configs WHERE config_key = :key")
    suspend fun deleteConfig(key: String)
}
