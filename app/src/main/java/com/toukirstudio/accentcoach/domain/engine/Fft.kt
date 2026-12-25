package com.toukirstudio.accentcoach.domain.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin iterative radix-2 Cooley-Tukey FFT and windowing utilities.
 */
object Fft {

    fun nextPowerOfTwo(n: Int): Int {
        var p = 1
        while (p < n) p = p shl 1
        return p
    }

    fun preEmphasis(samples: FloatArray, coeff: Float = 0.97f): FloatArray {
        if (samples.isEmpty()) return samples
        val out = FloatArray(samples.size)
        out[0] = samples[0]
        for (i in 1 until samples.size) {
            out[i] = samples[i] - coeff * samples[i - 1]
        }
        return out
    }

    fun hammingWindow(size: Int): FloatArray =
        FloatArray(size) { i ->
            if (size <= 1) 1f else (0.54 - 0.46 * cos(2.0 * PI * i / (size - 1))).toFloat()
        }

    fun powerSpectrum(frame: FloatArray, fftSize: Int): FloatArray {
        val re = FloatArray(fftSize)
        val im = FloatArray(fftSize)
        val copyLen = frame.size.coerceAtMost(fftSize)
        for (i in 0 until copyLen) re[i] = frame[i]
        fftInPlace(re, im)
        val half = fftSize / 2 + 1
        val power = FloatArray(half)
        for (k in 0 until half) {
            power[k] = (re[k] * re[k] + im[k] * im[k]) / fftSize
        }
        return power
    }

    fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be a power of 2" }

        var j = 0
        for (i in 1 until n) {
            var bit = n ushr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit ushr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    fun magnitude(re: Float, im: Float): Float = sqrt(re * re + im * im)
}
