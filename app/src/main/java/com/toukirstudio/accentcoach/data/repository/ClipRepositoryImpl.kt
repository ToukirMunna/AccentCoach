package com.toukirstudio.accentcoach.data.repository

import com.toukirstudio.accentcoach.data.local.dao.AttemptDao
import com.toukirstudio.accentcoach.data.local.dao.ClipDao
import com.toukirstudio.accentcoach.data.local.entity.ClipEntity
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ClipRepositoryImpl(
    private val clipDao: ClipDao,
    private val attemptDao: AttemptDao,
    private val dispatchers: DispatcherProvider
) : ClipRepository {

    override fun observeClips(): Flow<List<Clip>> =
        combine(clipDao.observeAll(), attemptDao.observeAll()) { clips, attempts ->
            val grouped = attempts.groupBy { it.clipId }
            clips.map { entity ->
                val list = grouped[entity.id].orEmpty()
                Clip(
                    id = entity.id,
                    title = entity.title,
                    sourceName = entity.sourceName,
                    filePath = entity.filePath,
                    durationMs = entity.durationMs,
                    waveformPeaks = ComparisonSerializer.decodePeaks(entity.peaksJson),
                    transcript = entity.transcript,
                    attemptCount = list.size,
                    bestMelodyScore = list.maxOfOrNull { it.melodyScore },
                    bestRhythmScore = list.maxOfOrNull { it.rhythmScore },
                    bestSoundScore = list.maxOfOrNull { it.soundScore },
                    createdAt = entity.createdAt
                )
            }
        }.flowOn(dispatchers.io)

    override fun observeClip(clipId: Long): Flow<Clip?> =
        combine(clipDao.observeById(clipId), attemptDao.observeForClip(clipId)) { entity, attempts ->
            entity?.let {
                Clip(
                    id = it.id,
                    title = it.title,
                    sourceName = it.sourceName,
                    filePath = it.filePath,
                    durationMs = it.durationMs,
                    waveformPeaks = ComparisonSerializer.decodePeaks(it.peaksJson),
                    transcript = it.transcript,
                    attemptCount = attempts.size,
                    bestMelodyScore = attempts.maxOfOrNull { a -> a.melodyScore },
                    bestRhythmScore = attempts.maxOfOrNull { a -> a.rhythmScore },
                    bestSoundScore = attempts.maxOfOrNull { a -> a.soundScore },
                    createdAt = it.createdAt
                )
            }
        }.flowOn(dispatchers.io)

    override suspend fun getClip(clipId: Long): Clip? = withContext(dispatchers.io) {
        val entity = clipDao.getById(clipId) ?: return@withContext null
        val attempts = attemptDao.getForClip(clipId)
        Clip(
            id = entity.id,
            title = entity.title,
            sourceName = entity.sourceName,
            filePath = entity.filePath,
            durationMs = entity.durationMs,
            waveformPeaks = ComparisonSerializer.decodePeaks(entity.peaksJson),
            transcript = entity.transcript,
            attemptCount = attempts.size,
            bestMelodyScore = attempts.maxOfOrNull { it.melodyScore },
            bestRhythmScore = attempts.maxOfOrNull { it.rhythmScore },
            bestSoundScore = attempts.maxOfOrNull { it.soundScore },
            createdAt = entity.createdAt
        )
    }

    override suspend fun addClip(
        title: String,
        sourceName: String,
        filePath: String,
        durationMs: Long,
        waveformPeaks: List<Float>,
        transcript: String
    ): Long = withContext(dispatchers.io) {
        clipDao.insert(
            ClipEntity(
                title = title,
                sourceName = sourceName,
                filePath = filePath,
                durationMs = durationMs,
                peaksJson = ComparisonSerializer.encodePeaks(waveformPeaks),
                transcript = transcript.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun updateTranscript(clipId: Long, transcript: String) =
        withContext(dispatchers.io) {
            clipDao.updateTranscript(clipId, transcript.trim())
        }

    override suspend fun renameClip(clipId: Long, newTitle: String) = withContext(dispatchers.io) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            clipDao.rename(clipId, cleaned)
        }
    }

    override suspend fun deleteClip(clipId: Long) = withContext(dispatchers.io) {
        val clip = clipDao.getById(clipId)
        val attempts = attemptDao.getForClip(clipId)
        attempts.forEach { a ->
            runCatching { File(a.userFilePath).delete() }
            a.transplantedFilePath?.let { path -> runCatching { File(path).delete() } }
        }
        clip?.let { runCatching { File(it.filePath).delete() } }
        clipDao.deleteById(clipId)
    }
}
