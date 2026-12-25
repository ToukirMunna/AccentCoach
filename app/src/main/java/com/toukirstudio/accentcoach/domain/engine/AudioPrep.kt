package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure-Kotlin audio preprocessing: normalization, RMS energy envelopes,
 * silence trimming, and UI waveform peak downsampling.
 */
object AudioPrep {

    const val FRAME_SIZE = 400 // 25ms @ 16kHz
    const val HOP_SIZE = 160 // 10ms @ 16kHz

    fun normalizePeak(samples: FloatArray, targetPeak: Float = 0.9f): FloatArray {
        val peak = WavCodec.peakAmplitude(samples)
        if (peak < 1e-5f) return samples.copyOf()
        val gain = targetPeak / peak
        return FloatArray(samples.size) { (samples[it] * gain).coerceIn(-1f, 1f) }
    }

    fun computeRmsFrames(
        samples: FloatArray,
        frameSize: Int = FRAME_SIZE,
        hopSize: Int = HOP_SIZE
    ): FloatArray {
        if (samples.isEmpty()) return FloatArray(0)
        if (samples.size < frameSize) {
            return floatArrayOf(rmsRange(samples, 0, samples.size))
        }
        val frameCount = ((samples.size - frameSize) / hopSize) + 1
        val out = FloatArray(frameCount)
        for (f in 0 until frameCount) {
            val start = f * hopSize
            out[f] = rmsRange(samples, start, start + frameSize)
        }
        return out
    }

    fun rmsRange(samples: FloatArray, start: Int, end: Int): Float {
        val safeStart = start.coerceIn(0, samples.size)
        val safeEnd = end.coerceIn(safeStart, samples.size)
        val count = safeEnd - safeStart
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in safeStart until safeEnd) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count).toFloat()
    }

    fun trimSilence(
        buffer: AudioBuffer,
        thresholdRatio: Float = 0.06f,
        paddingMs: Int = 80
    ): AudioBuffer {
        val samples = buffer.samples
        if (samples.isEmpty()) return buffer
        val rms = computeRmsFrames(samples)
        val maxRms = rms.maxOrNull() ?: 0f
        if (maxRms < 1e-4f) return buffer

        val threshold = max(maxRms * thresholdRatio, 0.005f)
        val firstActive = rms.indexOfFirst { it >= threshold }
        val lastActive = rms.indexOfLast { it >= threshold }
        if (firstActive < 0 || lastActive < firstActive) return buffer

        val padSamples = (buffer.sampleRate * paddingMs) / 1000
        val startIdx = (firstActive * HOP_SIZE - padSamples).coerceAtLeast(0)
        val endIdx = (lastActive * HOP_SIZE + FRAME_SIZE + padSamples).coerceAtMost(samples.size)
        return AudioBuffer(samples.copyOfRange(startIdx, endIdx), buffer.sampleRate)
    }

    fun normalizeEnergyCurve(rms: FloatArray): FloatArray {
        if (rms.isEmpty()) return rms
        val maxVal = rms.maxOrNull() ?: 0f
        if (maxVal < 1e-6f) return FloatArray(rms.size)
        return FloatArray(rms.size) { (rms[it] / maxVal).coerceIn(0f, 1f) }
    }

    fun downsamplePeaks(samples: FloatArray, buckets: Int = 48): List<Float> {
        if (samples.isEmpty() || buckets <= 0) return emptyList()
        val result = ArrayList<Float>(buckets)
        val step = samples.size.toDouble() / buckets
        var globalMax = 0f
        for (b in 0 until buckets) {
            val start = (b * step).toInt().coerceIn(0, samples.lastIndex)
            val end = ((b + 1) * step).toInt().coerceIn(start + 1, samples.size)
            var peak = 0f
            for (i in start until end) {
                val a = abs(samples[i])
                if (a > peak) peak = a
            }
            if (peak > globalMax) globalMax = peak
            result.add(peak)
        }
        return if (globalMax > 1e-5f) result.map { (it / globalMax).coerceIn(0f, 1f) } else result
    }

    fun computeVoicedMask(rms: FloatArray, thresholdRatio: Float = 0.12f): BooleanArray {
        val peak = rms.maxOrNull() ?: 0f
        val threshold = max(peak * thresholdRatio, 0.008f)
        return BooleanArray(rms.size) { rms[it] >= threshold }
    }

    fun smoothArray(values: FloatArray, windowRadius: Int = 1): FloatArray {
        if (values.isEmpty() || windowRadius <= 0) return values.copyOf()
        val out = FloatArray(values.size)
        for (i in values.indices) {
            var sum = 0f
            var count = 0
            val lo = (i - windowRadius).coerceAtLeast(0)
            val hi = (i + windowRadius).coerceAtMost(values.lastIndex)
            for (j in lo..hi) {
                sum += values[j]
                count++
            }
            out[i] = sum / count
        }
        return out
    }
}
