package com.toukirstudio.accentcoach.data.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.WavCodec
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.withContext

/**
 * Offline audio importer using Android's built-in MediaExtractor + MediaCodec.
 * Decodes WAV/MP3/M4A/AAC/OGG/FLAC into normalized 16 kHz mono [AudioBuffer].
 */
class AudioDecoder(
    private val context: Context,
    private val dispatchers: DispatcherProvider
) {
    private val maxDurationSeconds = 180 // Cap single import at 3 min to stay responsive on-device

    suspend fun decode(uri: Uri): AudioBuffer = withContext(dispatchers.io) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val trackIndex = findAudioTrack(extractor)
                ?: error("No audio track found in selected file")
            extractor.selectTrack(trackIndex)

            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Missing audio MIME type")
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                1
            }

            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read audio stream")
                val decoded = WavCodec.decodePcm16(rawBytes)
                val maxSamples = decoded.sampleRate * maxDurationSeconds
                val trimmed = if (decoded.samples.size > maxSamples) {
                    decoded.samples.copyOf(maxSamples)
                } else {
                    decoded.samples
                }
                val resampled = WavCodec.resampleLinear(trimmed, decoded.sampleRate)
                return@withContext AudioBuffer(resampled, AudioBuffer.DEFAULT_SAMPLE_RATE)
            }

            val pcmMono = decodeWithCodec(extractor, format, mime, sampleRate, channels)
            val resampled = WavCodec.resampleLinear(pcmMono, sampleRate)
            AudioBuffer(resampled, AudioBuffer.DEFAULT_SAMPLE_RATE)
        } finally {
            extractor.release()
        }
    }

    private fun decodeWithCodec(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        sampleRate: Int,
        channels: Int
    ): FloatArray {
        val codec = MediaCodec.createDecoderByType(mime)
        val outSamples = ArrayList<Float>(sampleRate * 10)
        val maxMonoSamples = sampleRate * maxDurationSeconds
        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            codec.configure(format, null, null, 0)
            codec.start()
            while (!outputDone && outSamples.size < maxMonoSamples) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val chunk = ShortArray(shortBuf.remaining())
                        shortBuf.get(chunk)
                        val frames = chunk.size / channels
                        for (f in 0 until frames) {
                            var sum = 0f
                            val base = f * channels
                            for (c in 0 until channels) sum += chunk[base + c] / 32768f
                            outSamples.add((sum / channels).coerceIn(-1f, 1f))
                            if (outSamples.size >= maxMonoSamples) break
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            codec.release()
        }
        return outSamples.toFloatArray()
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return null
    }
}
