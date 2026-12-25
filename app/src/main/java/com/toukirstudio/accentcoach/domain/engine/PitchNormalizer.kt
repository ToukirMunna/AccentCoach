package com.toukirstudio.accentcoach.domain.engine

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Speaker-independent pitch normalization:
 * Raw Hz -> Semitones relative to median voiced pitch -> Z-score normalization.
 *
 * Removes physiological register and vocal range differences so a learner can
 * match the melody shape of any speaker regardless of gender or voice depth.
 */
object PitchNormalizer {

    data class NormalizedPitch(
        val semitones: FloatArray,
        val zScore: FloatArray,
        val voicedMask: BooleanArray,
        val medianHz: Float,
        val stdSemitones: Float
    )

    private val LN_2 = ln(2.0)

    fun normalize(f0Hz: FloatArray): NormalizedPitch {
        val voiced = f0Hz.filter { it > 0f }.sorted()
        val mask = BooleanArray(f0Hz.size) { f0Hz[it] > 0f }
        if (voiced.isEmpty()) {
            return NormalizedPitch(
                semitones = FloatArray(f0Hz.size),
                zScore = FloatArray(f0Hz.size),
                voicedMask = mask,
                medianHz = 0f,
                stdSemitones = 0f
            )
        }

        val medianHz = voiced[voiced.size / 2]
        val semitones = FloatArray(f0Hz.size)
        val voicedSemi = ArrayList<Float>(voiced.size)

        for (i in f0Hz.indices) {
            if (mask[i]) {
                val st = (12.0 * ln((f0Hz[i] / medianHz).toDouble()) / LN_2).toFloat()
                    .coerceIn(-18f, 18f)
                semitones[i] = st
                voicedSemi.add(st)
            }
        }

        val mean = voicedSemi.average().toFloat()
        var varianceSum = 0.0
        for (st in voicedSemi) {
            val d = (st - mean).toDouble()
            varianceSum += d * d
        }
        val std = sqrt(varianceSum / voicedSemi.size.coerceAtLeast(1)).toFloat()
        val safeStd = std.coerceAtLeast(1.0f)

        val zScore = FloatArray(f0Hz.size)
        for (i in f0Hz.indices) {
            if (mask[i]) {
                zScore[i] = ((semitones[i] - mean) / safeStd).coerceIn(-3.5f, 3.5f)
            }
        }

        return NormalizedPitch(
            semitones = semitones,
            zScore = zScore,
            voicedMask = mask,
            medianHz = medianHz,
            stdSemitones = std
        )
    }

    /**
     * Produces a gap-interpolated curve for smooth derivative DTW alignment
     * while callers retain [voicedMask] to ignore unvoiced segments in visuals/scoring.
     */
    fun interpolateGaps(values: FloatArray, voicedMask: BooleanArray): FloatArray {
        val out = values.copyOf()
        val firstVoiced = voicedMask.indexOfFirst { it }
        if (firstVoiced < 0) return FloatArray(values.size)

        for (i in 0 until firstVoiced) out[i] = values[firstVoiced]

        var prev = firstVoiced
        for (i in (firstVoiced + 1) until values.size) {
            if (voicedMask[i]) {
                val gap = i - prev
                if (gap > 1) {
                    val v0 = values[prev]
                    val v1 = values[i]
                    for (k in 1 until gap) {
                        out[prev + k] = v0 + (v1 - v0) * (k.toFloat() / gap)
                    }
                }
                prev = i
            }
        }
        for (i in (prev + 1) until values.size) out[i] = values[prev]
        return out
    }
}
