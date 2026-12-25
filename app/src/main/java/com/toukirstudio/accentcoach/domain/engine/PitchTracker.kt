package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.max

/**
 * Pure-Kotlin YIN fundamental frequency (F0) estimator tailored for human speech
 * (70 Hz - 450 Hz) with cumulative mean normalized difference, parabolic
 * interpolation, RMS voicing gate, and 3-frame median smoothing.
 */
object PitchTracker {

    const val WINDOW_SIZE = 640 // 40ms @ 16kHz (covers >= 2.8 cycles of 70Hz)
    const val HOP_SIZE = AudioPrep.HOP_SIZE // 10ms @ 16kHz
    private const val MIN_HZ = 70f
    private const val MAX_HZ = 450f
    private const val YIN_THRESHOLD = 0.18f

    /**
     * Returns F0 in Hz for each frame, or 0f for unvoiced/silent frames.
     */
    fun extractHz(buffer: AudioBuffer): FloatArray {
        val samples = buffer.samples
        val sr = buffer.sampleRate
        if (samples.size < WINDOW_SIZE || sr <= 0) return FloatArray(0)

        val tauMin = (sr / MAX_HZ).toInt().coerceAtLeast(2)
        val tauMax = (sr / MIN_HZ).toInt().coerceAtMost(WINDOW_SIZE / 2 - 1)
        if (tauMax <= tauMin) return FloatArray(0)

        val frameCount = ((samples.size - WINDOW_SIZE) / HOP_SIZE) + 1
        val rms = FloatArray(frameCount)
        for (f in 0 until frameCount) {
            val start = f * HOP_SIZE
            rms[f] = AudioPrep.rmsRange(samples, start, start + WINDOW_SIZE)
        }
        val peakRms = rms.maxOrNull() ?: 0f
        val energyGate = max(peakRms * 0.12f, 0.008f)

        val rawF0 = FloatArray(frameCount)
        val diff = FloatArray(tauMax + 1)
        val cmnd = FloatArray(tauMax + 1)

        for (f in 0 until frameCount) {
            if (rms[f] < energyGate) {
                rawF0[f] = 0f
                continue
            }
            val start = f * HOP_SIZE
            rawF0[f] = estimateFrameYin(samples, start, sr, tauMin, tauMax, diff, cmnd)
        }
        return medianSmoothVoiced(rawF0)
    }

    private fun estimateFrameYin(
        samples: FloatArray,
        start: Int,
        sampleRate: Int,
        tauMin: Int,
        tauMax: Int,
        diff: FloatArray,
        cmnd: FloatArray
    ): Float {
        diff[0] = 0f
        val integrationLen = WINDOW_SIZE - tauMax
        for (tau in 1..tauMax) {
            var sum = 0.0
            for (j in 0 until integrationLen) {
                val delta = (samples[start + j] - samples[start + j + tau]).toDouble()
                sum += delta * delta
            }
            diff[tau] = sum.toFloat()
        }

        cmnd[0] = 1f
        var runningSum = 0f
        for (tau in 1..tauMax) {
            runningSum += diff[tau]
            cmnd[tau] = if (runningSum > 1e-9f) diff[tau] * tau / runningSum else 1f
        }

        var chosenTau = -1
        for (tau in tauMin..tauMax) {
            if (cmnd[tau] < YIN_THRESHOLD) {
                var t = tau
                while (t + 1 <= tauMax && cmnd[t + 1] < cmnd[t]) t++
                chosenTau = t
                break
            }
        }
        if (chosenTau < 0) {
            var bestTau = tauMin
            var bestVal = cmnd[tauMin]
            for (tau in (tauMin + 1)..tauMax) {
                if (cmnd[tau] < bestVal) {
                    bestVal = cmnd[tau]
                    bestTau = tau
                }
            }
            if (bestVal > 0.35f) return 0f
            chosenTau = bestTau
        }

        val refinedTau = parabolicInterpolate(cmnd, chosenTau, tauMax)
        val hz = sampleRate / refinedTau
        return if (hz in MIN_HZ..MAX_HZ) hz else 0f
    }

    private fun parabolicInterpolate(arr: FloatArray, tau: Int, maxTau: Int): Float {
        if (tau <= 1 || tau >= maxTau) return tau.toFloat()
        val s0 = arr[tau - 1]
        val s1 = arr[tau]
        val s2 = arr[tau + 1]
        val denom = 2f * (2f * s1 - s2 - s0)
        if (kotlin.math.abs(denom) < 1e-6f) return tau.toFloat()
        val shift = ((s0 - s2) / denom).coerceIn(-0.5f, 0.5f)
        return tau + shift
    }

    private fun medianSmoothVoiced(f0: FloatArray): FloatArray {
        if (f0.size < 3) return f0
        val out = f0.copyOf()
        for (i in 1 until f0.lastIndex) {
            val a = f0[i - 1]
            val b = f0[i]
            val c = f0[i + 1]
            val voicedCount = (if (a > 0f) 1 else 0) + (if (b > 0f) 1 else 0) + (if (c > 0f) 1 else 0)
            if (voicedCount <= 1) {
                out[i] = 0f
            } else if (a > 0f && b > 0f && c > 0f) {
                out[i] = medianOfThree(a, b, c)
            }
        }
        return out
    }

    private fun medianOfThree(a: Float, b: Float, c: Float): Float =
        maxOf(minOf(a, b), minOf(maxOf(a, b), c))
}
