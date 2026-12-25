package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure-Kotlin 16-bit mono PCM WAV encoder/decoder and linear resampler.
 */
object WavCodec {

    private const val HEADER_SIZE = 44

    fun encodePcm16(buffer: AudioBuffer): ByteArray {
        val sampleCount = buffer.samples.size
        val dataSize = sampleCount * 2
        val out = ByteArray(HEADER_SIZE + dataSize)

        writeAscii(out, 0, "RIFF")
        writeIntLE(out, 4, 36 + dataSize)
        writeAscii(out, 8, "WAVE")
        writeAscii(out, 12, "fmt ")
        writeIntLE(out, 16, 16)
        writeShortLE(out, 20, 1) // PCM
        writeShortLE(out, 22, 1) // Mono
        writeIntLE(out, 24, buffer.sampleRate)
        writeIntLE(out, 28, buffer.sampleRate * 2)
        writeShortLE(out, 32, 2)
        writeShortLE(out, 34, 16)
        writeAscii(out, 36, "data")
        writeIntLE(out, 40, dataSize)

        var offset = HEADER_SIZE
        for (i in 0 until sampleCount) {
            val clamped = buffer.samples[i].coerceIn(-1f, 1f)
            val pcm = (clamped * 32767f).roundToInt().toShort()
            out[offset++] = (pcm.toInt() and 0xFF).toByte()
            out[offset++] = ((pcm.toInt() ushr 8) and 0xFF).toByte()
        }
        return out
    }

    fun decodePcm16(bytes: ByteArray): AudioBuffer {
        require(bytes.size >= HEADER_SIZE) { "WAV data too short" }
        require(readAscii(bytes, 0, 4) == "RIFF" && readAscii(bytes, 8, 4) == "WAVE") {
            "Invalid WAV header"
        }

        var pos = 12
        var channels = 1
        var sampleRate = AudioBuffer.DEFAULT_SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataLength = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = readAscii(bytes, pos, 4)
            val chunkSize = readIntLE(bytes, pos + 4)
            val bodyPos = pos + 8
            if (chunkId == "fmt " && chunkSize >= 16 && bodyPos + 16 <= bytes.size) {
                channels = readShortLE(bytes, bodyPos + 2).coerceAtLeast(1)
                sampleRate = readIntLE(bytes, bodyPos + 4).coerceAtLeast(1)
                bitsPerSample = readShortLE(bytes, bodyPos + 14)
            } else if (chunkId == "data") {
                dataOffset = bodyPos
                dataLength = chunkSize.coerceAtMost(bytes.size - bodyPos)
                break
            }
            val padded = chunkSize + (chunkSize and 1)
            pos = bodyPos + padded
        }

        require(dataOffset >= 0 && bitsPerSample == 16) { "Unsupported WAV format (requires 16-bit PCM)" }

        val frameSize = channels * 2
        val frameCount = dataLength / frameSize
        val mono = FloatArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0f
            val frameStart = dataOffset + i * frameSize
            for (c in 0 until channels) {
                val sampleIdx = frameStart + c * 2
                val lo = bytes[sampleIdx].toInt() and 0xFF
                val hi = bytes[sampleIdx + 1].toInt()
                val raw = (hi shl 8) or lo
                sum += raw / 32768f
            }
            mono[i] = (sum / channels).coerceIn(-1f, 1f)
        }
        return AudioBuffer(mono, sampleRate)
    }

    fun resampleLinear(
        samples: FloatArray,
        fromRate: Int,
        toRate: Int = AudioBuffer.DEFAULT_SAMPLE_RATE
    ): FloatArray {
        if (samples.isEmpty() || fromRate == toRate || fromRate <= 0 || toRate <= 0) {
            return samples.copyOf()
        }
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLen = ((samples.size.toDouble() * toRate) / fromRate).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        val maxIdx = samples.lastIndex
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val i0 = floor(srcPos).toInt().coerceIn(0, maxIdx)
            val i1 = (i0 + 1).coerceAtMost(maxIdx)
            val frac = (srcPos - i0).toFloat()
            out[i] = samples[i0] + (samples[i1] - samples[i0]) * frac
        }
        return out
    }

    fun peakAmplitude(samples: FloatArray): Float {
        var peak = 0f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        return peak
    }

    private fun writeAscii(dst: ByteArray, offset: Int, text: String) {
        for (i in text.indices) dst[offset + i] = text[i].code.toByte()
    }

    private fun readAscii(src: ByteArray, offset: Int, len: Int): String =
        buildString(len) { for (i in 0 until len) append(src[offset + i].toInt().toChar()) }

    private fun writeIntLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        dst[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        dst[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun readIntLE(src: ByteArray, offset: Int): Int =
        (src[offset].toInt() and 0xFF) or
            ((src[offset + 1].toInt() and 0xFF) shl 8) or
            ((src[offset + 2].toInt() and 0xFF) shl 16) or
            ((src[offset + 3].toInt() and 0xFF) shl 24)

    private fun readShortLE(src: ByteArray, offset: Int): Int =
        (src[offset].toInt() and 0xFF) or ((src[offset + 1].toInt() and 0xFF) shl 8)
}
