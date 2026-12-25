package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure-Kotlin MFCC feature extractor with CMVN (Cepstral Mean & Variance
 * Normalization) and Delta velocity features to reduce mic/timbre bias.
 */
object MfccExtractor {

    const val FRAME_SIZE = AudioPrep.FRAME_SIZE // 400 (25ms @ 16kHz)
    const val HOP_SIZE = AudioPrep.HOP_SIZE // 160 (10ms @ 16kHz)
    private const val FFT_SIZE = 512
    private const val NUM_MEL_BANDS = 26
    private const val NUM_MFCC = 13

    /**
     * Returns `[frame][2 * NUM_MFCC]` vectors: CMVN-normalized MFCCs + Delta features.
     */
    fun extract(buffer: AudioBuffer): Array<FloatArray> {
        val samples = buffer.samples
        if (samples.size < FRAME_SIZE) return emptyArray()

        val emphasized = Fft.preEmphasis(samples)
        val window = Fft.hammingWindow(FRAME_SIZE)
        val melFilters = buildMelFilterBank(buffer.sampleRate)
        val dctTable = buildDctTable()

        val frameCount = ((emphasized.size - FRAME_SIZE) / HOP_SIZE) + 1
        val rawMfcc = Array(frameCount) { FloatArray(NUM_MFCC) }
        val frameBuf = FloatArray(FRAME_SIZE)

        for (f in 0 until frameCount) {
            val start = f * HOP_SIZE
            for (i in 0 until FRAME_SIZE) frameBuf[i] = emphasized[start + i] * window[i]
            val power = Fft.powerSpectrum(frameBuf, FFT_SIZE)
            val logMel = DoubleArray(NUM_MEL_BANDS)
            for (m in 0 until NUM_MEL_BANDS) {
                var energy = 0.0
                val filter = melFilters[m]
                for (k in filter.indices) energy += power[k] * filter[k]
                logMel[m] = ln(energy.coerceAtLeast(1e-10))
            }
            for (c in 0 until NUM_MFCC) {
                var sum = 0.0
                val row = dctTable[c]
                for (m in 0 until NUM_MEL_BANDS) sum += logMel[m] * row[m]
                rawMfcc[f][c] = sum.toFloat()
            }
        }

        val normalized = applyCmvn(rawMfcc)
        val deltas = computeDeltas(normalized)
        return Array(frameCount) { f ->
            FloatArray(NUM_MFCC * 2) { i ->
                if (i < NUM_MFCC) normalized[f][i] else deltas[f][i - NUM_MFCC]
            }
        }
    }

    private fun applyCmvn(mfcc: Array<FloatArray>): Array<FloatArray> {
        if (mfcc.isEmpty()) return mfcc
        val n = mfcc.size
        val dim = mfcc[0].size
        val out = Array(n) { FloatArray(dim) }
        for (c in 0 until dim) {
            var sum = 0.0
            for (f in 0 until n) sum += mfcc[f][c]
            val mean = (sum / n).toFloat()
            var varSum = 0.0
            for (f in 0 until n) {
                val d = (mfcc[f][c] - mean).toDouble()
                varSum += d * d
            }
            val std = sqrt(varSum / n).toFloat().coerceAtLeast(1e-5f)
            for (f in 0 until n) out[f][c] = (mfcc[f][c] - mean) / std
        }
        return out
    }

    private fun computeDeltas(features: Array<FloatArray>, radius: Int = 2): Array<FloatArray> {
        val n = features.size
        if (n == 0) return features
        val dim = features[0].size
        val denom = 2f * (1..radius).sumOf { it * it }
        val out = Array(n) { FloatArray(dim) }
        for (t in 0 until n) {
            for (c in 0 until dim) {
                var num = 0f
                for (k in 1..radius) {
                    val next = features[(t + k).coerceAtMost(n - 1)][c]
                    val prev = features[(t - k).coerceAtLeast(0)][c]
                    num += k * (next - prev)
                }
                out[t][c] = num / denom
            }
        }
        return out
    }

    private fun buildMelFilterBank(sampleRate: Int): Array<FloatArray> {
        val halfFft = FFT_SIZE / 2 + 1
        val lowMel = hzToMel(80.0)
        val highMel = hzToMel((sampleRate / 2.0).coerceAtMost(7600.0))
        val binPoints = IntArray(NUM_MEL_BANDS + 2) { i ->
            val mel = lowMel + (highMel - lowMel) * i / (NUM_MEL_BANDS + 1)
            val hz = melToHz(mel)
            floor((FFT_SIZE + 1) * hz / sampleRate).toInt().coerceIn(0, halfFft - 1)
        }
        return Array(NUM_MEL_BANDS) { m ->
            val filter = FloatArray(halfFft)
            val left = binPoints[m]
            val center = binPoints[m + 1]
            val right = binPoints[m + 2]
            if (center > left) {
                for (k in left until center) {
                    filter[k] = (k - left).toFloat() / (center - left)
                }
            }
            if (right > center) {
                for (k in center..right) {
                    filter[k] = (right - k).toFloat() / (right - center)
                }
            }
            filter
        }
    }

    private fun buildDctTable(): Array<DoubleArray> =
        Array(NUM_MFCC) { c ->
            DoubleArray(NUM_MEL_BANDS) { m ->
                cos(PI * c * (m + 0.5) / NUM_MEL_BANDS)
            }
        }

    private fun hzToMel(hz: Double): Double = 2595.0 * kotlin.math.log10(1.0 + hz / 700.0)

    private fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)
}
