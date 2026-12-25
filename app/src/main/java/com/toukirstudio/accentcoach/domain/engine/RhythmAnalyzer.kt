package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.RhythmSummary
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Text-free speech rhythm analyzer targeting syllable-timed vs. stress-timed
 * contrast (key marker for South Asian / Bengali English vs. General American).
 *
 * Uses energy peaks (approximate syllable nuclei) to estimate nPVI-like duration
 * variability and stressed-vs-unstressed loudness contrast without any transcript.
 */
object RhythmAnalyzer {

    fun analyze(
        refEnergyNorm: FloatArray,
        userEnergyNorm: FloatArray,
        refDurationMs: Long,
        userDurationMs: Long,
        hopMs: Float = 10f,
        alignedUserEnergy: FloatArray? = null
    ): Pair<Int, RhythmSummary> {
        val refSmooth = AudioPrep.smoothArray(refEnergyNorm, windowRadius = 2)
        val userSmooth = AudioPrep.smoothArray(userEnergyNorm, windowRadius = 2)

        val refPeaks = detectSyllablePeaks(refSmooth, hopMs)
        val userPeaks = detectSyllablePeaks(userSmooth, hopMs)

        val refNpvi = computeNpvi(refPeaks, hopMs)
        val userNpvi = computeNpvi(userPeaks, hopMs)

        val refContrast = computeStressContrast(refSmooth)
        val userContrast = computeStressContrast(userSmooth)

        val rateRatio = if (refDurationMs > 0L) {
            (userDurationMs.toFloat() / refDurationMs.toFloat()).coerceIn(0.25f, 4.0f)
        } else {
            1.0f
        }

        val npviDiff = if (refNpvi > 5f) abs(refNpvi - userNpvi) / max(refNpvi, 30f) else 0.15f
        val contrastDiff = if (refContrast > 0.05f) {
            abs(refContrast - userContrast) / max(refContrast, 0.25f)
        } else {
            0.15f
        }
        val ratePenalty = abs(1f - rateRatio).coerceAtMost(0.8f)

        val npviScore = ScoringMath.linearScore(1f - npviDiff, zeroAt = 0.25f, hundredAt = 0.92f).toFloat()
        val contrastScore = ScoringMath.linearScore(1f - contrastDiff, zeroAt = 0.25f, hundredAt = 0.92f).toFloat()
        val rateScore = ScoringMath.linearScore(1f - ratePenalty, zeroAt = 0.35f, hundredAt = 0.92f).toFloat()

        val combined = if (alignedUserEnergy != null && alignedUserEnergy.size >= 8) {
            val uniformUser = resampleToLength(userEnergyNorm, refEnergyNorm.size)
            val envCorr = max(
                ScoringMath.pearson(refEnergyNorm, alignedUserEnergy),
                ScoringMath.pearson(refEnergyNorm, uniformUser)
            )
            val envScore = ScoringMath.linearScore(envCorr, zeroAt = 0.12f, hundredAt = 0.80f).toFloat()
            ((envScore * 0.50f) + (npviScore * 0.22f) + (contrastScore * 0.18f) + (rateScore * 0.10f))
                .toInt().coerceIn(0, 100)
        } else {
            ((npviScore * 0.45f) + (contrastScore * 0.35f) + (rateScore * 0.20f))
                .toInt().coerceIn(0, 100)
        }

        return combined to RhythmSummary(
            refNpvi = refNpvi,
            userNpvi = userNpvi,
            refStressContrast = refContrast,
            userStressContrast = userContrast,
            speechRateRatio = rateRatio
        )
    }

    private fun resampleToLength(src: FloatArray, targetLen: Int): FloatArray {
        if (src.isEmpty() || targetLen <= 0) return FloatArray(targetLen.coerceAtLeast(0))
        if (src.size == targetLen) return src
        return FloatArray(targetLen) { i ->
            val pos = (i.toDouble() * (src.size - 1)) / (targetLen - 1).coerceAtLeast(1)
            val i0 = pos.toInt().coerceIn(0, src.lastIndex)
            val i1 = (i0 + 1).coerceAtMost(src.lastIndex)
            val frac = (pos - i0).toFloat()
            src[i0] + (src[i1] - src[i0]) * frac
        }
    }

    private fun detectSyllablePeaks(energy: FloatArray, hopMs: Float): List<Int> {
        if (energy.size < 5) return emptyList()
        val minSpacingFrames = (95f / hopMs).toInt().coerceAtLeast(3)
        val threshold = 0.22f
        val peaks = ArrayList<Int>()
        for (i in 2 until energy.size - 2) {
            val v = energy[i]
            if (v >= threshold && v >= energy[i - 1] && v >= energy[i + 1] &&
                v >= energy[i - 2] && v >= energy[i + 2] &&
                (v > energy[i - 2] || v > energy[i + 2])
            ) {
                if (peaks.isEmpty() || i - peaks.last() >= minSpacingFrames) {
                    peaks.add(i)
                } else if (v > energy[peaks.last()]) {
                    peaks[peaks.lastIndex] = i
                }
            }
        }
        return peaks
    }

    private fun computeNpvi(peaks: List<Int>, hopMs: Float): Float {
        if (peaks.size < 3) return 0f
        val intervals = FloatArray(peaks.size - 1) { (peaks[it + 1] - peaks[it]) * hopMs }
        var sum = 0f
        for (k in 0 until intervals.lastIndex) {
            val a = intervals[k]
            val b = intervals[k + 1]
            val avg = (a + b) * 0.5f
            if (avg > 1f) sum += abs(a - b) / avg
        }
        return (100f * sum / (intervals.size - 1)).coerceIn(0f, 200f)
    }

    /**
     * Difference between 85th and 25th percentile energy among active frames.
     * Higher contrast = clearer stressed-vs-reduced (stress-timed) dynamic range.
     */
    private fun computeStressContrast(energy: FloatArray): Float {
        val active = energy.filter { it >= 0.08f }.sorted()
        if (active.size < 4) return 0f
        val lowIdx = (active.size * 0.25f).toInt().coerceIn(0, active.lastIndex)
        val highIdx = (active.size * 0.85f).toInt().coerceIn(0, active.lastIndex)
        return max(0f, min(1f, active[highIdx] - active[lowIdx]))
    }
}
