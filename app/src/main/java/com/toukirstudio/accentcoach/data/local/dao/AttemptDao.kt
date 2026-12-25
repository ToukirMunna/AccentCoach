package com.toukirstudio.accentcoach.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.toukirstudio.accentcoach.data.local.entity.AttemptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttemptDao {

    @Query("SELECT * FROM attempts ORDER BY created_at DESC")
    fun observeAll(): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE clip_id = :clipId ORDER BY created_at DESC")
    fun observeForClip(clipId: Long): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE clip_id = :clipId ORDER BY created_at DESC")
    suspend fun getForClip(clipId: Long): List<AttemptEntity>

    @Query("SELECT * FROM attempts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AttemptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AttemptEntity): Long

    @Query("UPDATE attempts SET transplanted_file_path = :path WHERE id = :id")
    suspend fun updateTransplantedPath(id: Long, path: String)

    @Query("UPDATE attempts SET ai_critique_json = :critiqueJson WHERE id = :id")
    suspend fun updateAiCritiqueJson(id: Long, critiqueJson: String)

    @Query("DELETE FROM attempts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
