package com.toukirstudio.accentcoach.domain.repository

import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.model.Clip
import kotlinx.coroutines.flow.Flow

interface ClipRepository {
    fun observeClips(): Flow<List<Clip>>
    fun observeClip(clipId: Long): Flow<Clip?>
    suspend fun getClip(clipId: Long): Clip?
    suspend fun addClip(
        title: String,
        sourceName: String,
        filePath: String,
        durationMs: Long,
        waveformPeaks: List<Float>,
        transcript: String = ""
    ): Long
    suspend fun renameClip(clipId: Long, newTitle: String)
    suspend fun updateTranscript(clipId: Long, transcript: String)
    suspend fun deleteClip(clipId: Long)
}

interface AttemptRepository {
    fun observeAllAttempts(): Flow<List<Attempt>>
    fun observeAttemptsForClip(clipId: Long): Flow<List<Attempt>>
    suspend fun saveAttempt(attempt: Attempt): Long
    suspend fun updateTransplantedPath(attemptId: Long, path: String)
    suspend fun updateAiCritiqueJson(attemptId: Long, critiqueJson: String)
    suspend fun deleteAttempt(attemptId: Long)
}
