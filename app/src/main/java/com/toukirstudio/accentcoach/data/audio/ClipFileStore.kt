package com.toukirstudio.accentcoach.data.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.WavCodec
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import java.io.File
import java.util.UUID
import kotlinx.coroutines.withContext

/**
 * Manages app-private 16 kHz mono WAV files for reference clips, user takes,
 * and TD-PSOLA prosody-transplanted previews.
 */
class ClipFileStore(
    private val context: Context,
    private val dispatchers: DispatcherProvider
) {
    private val clipsDir: File
        get() = File(context.filesDir, "clips").apply { mkdirs() }

    private val takesDir: File
        get() = File(context.filesDir, "takes").apply { mkdirs() }

    private val transplantedDir: File
        get() = File(context.filesDir, "transplanted").apply { mkdirs() }

    suspend fun saveClip(buffer: AudioBuffer): String = writeWav(clipsDir, "clip", buffer)

    suspend fun saveUserTake(buffer: AudioBuffer): String = writeWav(takesDir, "take", buffer)

    suspend fun saveTransplanted(buffer: AudioBuffer): String =
        writeWav(transplantedDir, "melody", buffer)

    suspend fun readWav(path: String): AudioBuffer = withContext(dispatchers.io) {
        val bytes = File(path).readBytes()
        WavCodec.decodePcm16(bytes)
    }

    fun resolveDisplayName(uri: Uri, fallback: String): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: fallback
    }.getOrDefault(fallback)

    private suspend fun writeWav(dir: File, prefix: String, buffer: AudioBuffer): String =
        withContext(dispatchers.io) {
            val file = File(dir, "${prefix}_${UUID.randomUUID()}.wav")
            file.writeBytes(WavCodec.encodePcm16(buffer))
            file.absolutePath
        }
}
