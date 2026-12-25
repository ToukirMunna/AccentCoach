package com.toukirstudio.accentcoach.domain.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Zero-floored statistical scoring helpers so uncorrelated speech (e.g. wrong
 * language or gibberish) maps near 0% instead of getting stuck at ~40-50%.
 */
internal object ScoringMath {

    fun linearScore(value: Float, zeroAt: Float, hundredAt: Float): Int {
        if (hundredAt == zeroAt) return 0
        val norm = (value - zeroAt) / (hundredAt - zeroAt)
        return (norm * 100f).toInt().coerceIn(0, 100)
    }

    fun pearson(a: FloatArray, b: FloatArray, mask: BooleanArray? = null): Float {
        val len = minOf(a.size, b.size)
        if (len < 3) return 0f
        var count = 0
        var sumA = 0.0
        var sumB = 0.0
        for (i in 0 until len) {
            if (mask != null && !mask[i]) continue
            sumA += a[i]
            sumB += b[i]
            count++
        }
        if (count < 4) return 0f
        val meanA = sumA / count
        val meanB = sumB / count
        var cov = 0.0
        var varA = 0.0
        var varB = 0.0
        for (i in 0 until len) {
            if (mask != null && !mask[i]) continue
            val da = a[i] - meanA
            val db = b[i] - meanB
            cov += da * db
            varA += da * da
            varB += db * db
        }
        val denom = sqrt(varA) * sqrt(varB)
        if (denom < 1e-8) return 0f
        return (cov / denom).toFloat().coerceIn(-1f, 1f)
    }

    /**
     * Measures fraction of active frame steps where both contours move in the
     * same direction (rising together / falling together).
     */
    fun slopeAgreement(
        a: FloatArray,
        b: FloatArray,
        mask: BooleanArray,
        step: Int = 3,
        minSlope: Float = 0.08f
    ): Float {
        val len = minOf(a.size, b.size, mask.size)
        if (len <= step) return 0f
        var matches = 0
        var total = 0
        for (i in step until len) {
            if (!mask[i] || !mask[i - step]) continue
            val da = a[i] - a[i - step]
            val db = b[i] - b[i - step]
            if (abs(da) < minSlope && abs(db) < minSlope) continue
            total++
            if ((da > 0f && db > 0f) || (da < 0f && db < 0f)) matches++
        }
        return if (total > 0) matches.toFloat() / total else 0f
    }
}
