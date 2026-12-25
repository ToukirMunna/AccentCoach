package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin TD-PSOLA (Time-Domain Pitch-Synchronous Overlap-Add)
 * prosody transplantation engine.
 *
 * Takes the USER's own recorded voice and shifts its pitch contour onto the
 * REFERENCE speaker's aligned intonation melody (scaled to the user's own
 * natural median pitch register!) — 100% offline, zero AI voice cloning.
 */
object TdPsolaEngine {

    private const val HOP_SIZE = AudioPrep.HOP_SIZE
    private const val MIN_HZ = 70f
    private const val MAX_HZ = 420f

    fun transplantMelody(referenceRaw: AudioBuffer, userRaw: AudioBuffer): AudioBuffer {
        val sr = userRaw.sampleRate
        val userSamples = AudioPrep.normalizePeak(userRaw.samples, 0.85f)
        if (userSamples.size < PitchTracker.WINDOW_SIZE) return AudioBuffer(userSamples, sr)

        val refF0 = PitchTracker.extractHz(referenceRaw)
        val userF0 = PitchTracker.extractHz(userRaw)
        if (refF0.isEmpty() || userF0.isEmpty()) return AudioBuffer(userSamples, sr)

        val refNorm = PitchNormalizer.normalize(refF0)
        val userNorm = PitchNormalizer.normalize(userF0)
        if (refNorm.medianHz <= 0f || userNorm.medianHz <= 0f) {
            return AudioBuffer(userSamples, sr)
        }

        val refInterp = PitchNormalizer.interpolateGaps(refNorm.zScore, refNorm.voicedMask)
        val userInterp = PitchNormalizer.interpolateGaps(userNorm.zScore, userNorm.voicedMask)
        val alignment = DtwAligner.alignDerivative1D(userInterp, refInterp)

        // Build target pitch (Hz) per user frame using the reference melody Z-score
        // mapped into the user's own comfortable vocal range.
        val userStd = userNorm.stdSemitones.coerceIn(1.8f, 4.5f)
        val targetHzPerFrame = FloatArray(userF0.size) { uIdx ->
            if (!userNorm.voicedMask[uIdx]) {
                0f
            } else {
                val rIdx = alignment.userIndexForRef.getOrElse(uIdx) { uIdx }
                    .coerceIn(0, refNorm.zScore.lastIndex)
                val targetSemi = (refNorm.zScore[rIdx] * userStd).coerceIn(-12f, 12f)
                (userNorm.medianHz * 2.0.pow(targetSemi / 12.0)).toFloat().coerceIn(MIN_HZ, MAX_HZ)
            }
        }

        return AudioBuffer(
            samples = AudioPrep.normalizePeak(synthesizeOverlapAdd(userSamples, sr, userF0, targetHzPerFrame), 0.9f),
            sampleRate = sr
        )
    }

    private fun synthesizeOverlapAdd(
        input: FloatArray,
        sampleRate: Int,
        srcF0: FloatArray,
        dstF0: FloatArray
    ): FloatArray {
        val out = FloatArray(input.size)
        val norm = FloatArray(input.size)

        // Advance analysis cursor `srcPos` proportionally with `dstPos` while
        // stepping synthesis pitch marks at the target period `sampleRate / dHz`
        // and grabbing a 2-period Hann grain centered on the nearest local peak.
        val analysisMarks = findAnalysisMarks(input, sampleRate, srcF0)
        if (analysisMarks.isEmpty()) return input.copyOf()

        var dstPos = analysisMarks[0]
        var markCursor = 0
        while (dstPos < input.size - 1) {
            val frameIdx = (dstPos / HOP_SIZE).coerceIn(0, dstF0.lastIndex)
            val sHz = srcF0[frameIdx]
            val dHz = dstF0[frameIdx]

            while (markCursor + 1 < analysisMarks.size && analysisMarks[markCursor + 1] <= dstPos) {
                markCursor++
            }
            val srcCenter = if (markCursor + 1 < analysisMarks.size &&
                kotlin.math.abs(analysisMarks[markCursor + 1] - dstPos) <
                kotlin.math.abs(analysisMarks[markCursor] - dstPos)
            ) {
                analysisMarks[markCursor + 1]
            } else {
                analysisMarks[markCursor]
            }

            val periodSrc = if (sHz in MIN_HZ..MAX_HZ) (sampleRate / sHz).roundToInt() else (sampleRate / 120)
            val periodDst = if (dHz in MIN_HZ..MAX_HZ && sHz in MIN_HZ..MAX_HZ) {
                (sampleRate / dHz).roundToInt().coerceIn(
                    (periodSrc * 0.6f).roundToInt(),
                    (periodSrc * 1.6f).roundToInt()
                )
            } else {
                periodSrc
            }

            val halfWin = periodSrc.coerceIn(40, sampleRate / 40)
            val winLen = halfWin * 2
            for (k in 0 until winLen) {
                val rel = k - halfWin
                val sIdx = srcCenter + rel
                val dIdx = dstPos + rel
                if (sIdx !in input.indices || dIdx !in out.indices) continue
                val w = (0.5 * (1.0 - cos(2.0 * PI * k / (winLen - 1)))).toFloat()
                out[dIdx] += input[sIdx] * w
                norm[dIdx] += w
            }
            dstPos += periodDst.coerceAtLeast(32)
        }

        for (i in out.indices) {
            out[i] = if (norm[i] > 0.05f) {
                (out[i] / norm[i]).coerceIn(-1f, 1f)
            } else {
                input[i]
            }
        }
        return out
    }

    private fun findAnalysisMarks(
        input: FloatArray,
        sampleRate: Int,
        srcF0: FloatArray
    ): IntArray {
        val marks = ArrayList<Int>(input.size / 100 + 8)
        var pos = 0
        while (pos < input.size - 1) {
            val frameIdx = (pos / HOP_SIZE).coerceIn(0, srcF0.lastIndex)
            val sHz = srcF0[frameIdx]
            val period = if (sHz in MIN_HZ..MAX_HZ) (sampleRate / sHz).roundToInt() else (sampleRate / 120)
            val searchHalf = (period / 3).coerceAtLeast(4)
            val lo = (pos - searchHalf).coerceAtLeast(0)
            val hi = (pos + searchHalf).coerceAtMost(input.lastIndex)
            var peakIdx = pos
            var peakVal = -1f
            for (i in lo..hi) {
                val a = kotlin.math.abs(input[i])
                if (a > peakVal) {
                    peakVal = a
                    peakIdx = i
                }
            }
            if (marks.isEmpty() || peakIdx > marks.last() + 20) {
                marks.add(peakIdx)
            }
            pos += period.coerceAtLeast(32)
        }
        return marks.toIntArray()
    }

    /** Utility used by tests to estimate relative pitch shift in semitones. */
    fun semitoneDelta(fromHz: Float, toHz: Float): Float {
        if (fromHz <= 0f || toHz <= 0f) return 0f
        return (12.0 * ln((toHz / fromHz).toDouble()) / ln(2.0)).toFloat()
    }
}
