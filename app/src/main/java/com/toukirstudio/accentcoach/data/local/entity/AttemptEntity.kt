package com.toukirstudio.accentcoach.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attempts",
    foreignKeys = [
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clip_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("clip_id")]
)
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "clip_id")
    val clipId: Long,
    @ColumnInfo(name = "user_file_path")
    val userFilePath: String,
    @ColumnInfo(name = "transplanted_file_path")
    val transplantedFilePath: String?,
    @ColumnInfo(name = "melody_score")
    val melodyScore: Int,
    @ColumnInfo(name = "rhythm_score")
    val rhythmScore: Int,
    @ColumnInfo(name = "sound_score")
    val soundScore: Int,
    @ColumnInfo(name = "comparison_json")
    val comparisonJson: String,
    @ColumnInfo(name = "ai_critique_json")
    val aiCritiqueJson: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
