package com.toukirstudio.accentcoach.data.repository

import com.toukirstudio.accentcoach.data.local.dao.AttemptDao
import com.toukirstudio.accentcoach.data.local.entity.AttemptEntity
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.repository.AttemptRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class AttemptRepositoryImpl(
    private val attemptDao: AttemptDao,
    private val dispatchers: DispatcherProvider
) : AttemptRepository {

    override fun observeAllAttempts(): Flow<List<Attempt>> =
        attemptDao.observeAll()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeAttemptsForClip(clipId: Long): Flow<List<Attempt>> =
        attemptDao.observeForClip(clipId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun saveAttempt(attempt: Attempt): Long = withContext(dispatchers.io) {
        attemptDao.insert(
            AttemptEntity(
                clipId = attempt.clipId,
                userFilePath = attempt.userFilePath,
                transplantedFilePath = attempt.transplantedFilePath,
                melodyScore = attempt.melodyScore,
                rhythmScore = attempt.rhythmScore,
                soundScore = attempt.soundScore,
                comparisonJson = attempt.comparisonJson,
                aiCritiqueJson = attempt.aiCritiqueJson,
                createdAt = attempt.createdAt
            )
        )
    }

    override suspend fun updateTransplantedPath(attemptId: Long, path: String) =
        withContext(dispatchers.io) {
            attemptDao.updateTransplantedPath(attemptId, path)
        }

    override suspend fun updateAiCritiqueJson(attemptId: Long, critiqueJson: String) =
        withContext(dispatchers.io) {
            attemptDao.updateAiCritiqueJson(attemptId, critiqueJson)
        }

    override suspend fun deleteAttempt(attemptId: Long) = withContext(dispatchers.io) {
        val existing = attemptDao.getById(attemptId)
        existing?.let {
            runCatching { File(it.userFilePath).delete() }
            it.transplantedFilePath?.let { p -> runCatching { File(p).delete() } }
        }
        attemptDao.deleteById(attemptId)
    }

    private fun AttemptEntity.toDomain(): Attempt = Attempt(
        id = id,
        clipId = clipId,
        userFilePath = userFilePath,
        transplantedFilePath = transplantedFilePath,
        melodyScore = melodyScore,
        rhythmScore = rhythmScore,
        soundScore = soundScore,
        comparisonJson = comparisonJson,
        aiCritiqueJson = aiCritiqueJson,
        createdAt = createdAt
    )
}
