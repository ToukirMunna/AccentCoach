package com.toukirstudio.accentcoach.domain.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Sakoe-Chiba banded Dynamic Time Warping (DTW) and Derivative DTW (DDTW).
 * Aligns variable-speed speech sequences cleanly on-device in O(N * W).
 */
object DtwAligner {

    data class AlignmentResult(
        val pathRef: IntArray,
        val pathUser: IntArray,
        val normalizedDistance: Float,
        val userIndexForRef: IntArray
    )

    /**
     * Aligns two multivariate feature sequences (e.g. MFCC+Delta vectors)
     * using cosine distance and a Sakoe-Chiba warping band.
     */
    fun alignVectors(
        ref: Array<FloatArray>,
        user: Array<FloatArray>,
        bandFraction: Float = 0.22f
    ): AlignmentResult {
        val n = ref.size
        val m = user.size
        if (n == 0 || m == 0) return emptyAlignment(n)

        val band = max(max(n, m) * bandFraction, abs(n - m).toFloat() + 4f).toInt()
        return runBandedDtw(n, m, band) { i, j -> weightedMfccDistance(ref[i], user[j]) }
    }

    /**
     * Downweights c0 (energy/mic loudness) and emphasizes Delta velocity
     * features (indices >= half) so mouth transitions outweigh mic timbre.
     */
    fun weightedMfccDistance(a: FloatArray, b: FloatArray): Float {
        val len = minOf(a.size, b.size)
        if (len == 0) return 1f
        val half = len / 2
        val staticDist = sliceCosineDistance(a, b, start = 1.coerceAtMost(half), end = half)
        val deltaDist = sliceCosineDistance(a, b, start = (half + 1).coerceAtMost(len), end = len)
        return (staticDist * 0.42f + deltaDist * 0.58f).coerceIn(0f, 2f)
    }

    private fun sliceCosineDistance(a: FloatArray, b: FloatArray, start: Int, end: Int): Float {
        if (end <= start) return cosineDistance(a, b)
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in start until end) {
            val av = a[i].toDouble()
            val bv = b[i].toDouble()
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        val denom = sqrt(normA) * sqrt(normB)
        if (denom < 1e-9) return 1f
        return (1.0 - (dot / denom).coerceIn(-1.0, 1.0)).toFloat()
    }

    /**
     * Derivative DTW (DDTW) on 1D sequences (such as interpolated pitch contours),
     * preventing flat plateaus from swallowing multiple frames.
     */
    fun alignDerivative1D(
        ref: FloatArray,
        user: FloatArray,
        bandFraction: Float = 0.25f
    ): AlignmentResult {
        val n = ref.size
        val m = user.size
        if (n == 0 || m == 0) return emptyAlignment(n)

        val dRef = keoghDerivative(ref)
        val dUser = keoghDerivative(user)
        val band = max(max(n, m) * bandFraction, abs(n - m).toFloat() + 4f).toInt()
        return runBandedDtw(n, m, band) { i, j -> abs(dRef[i] - dUser[j]) }
    }

    fun cosineDistance(a: FloatArray, b: FloatArray): Float {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        val len = minOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a[i].toDouble()
            val bv = b[i].toDouble()
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        val denom = sqrt(normA) * sqrt(normB)
        if (denom < 1e-9) return 1f
        val sim = (dot / denom).coerceIn(-1.0, 1.0)
        return (1.0 - sim).toFloat()
    }

    private fun keoghDerivative(seq: FloatArray): FloatArray {
        val n = seq.size
        if (n < 3) return FloatArray(n)
        val out = FloatArray(n)
        for (i in 1 until n - 1) {
            out[i] = ((seq[i] - seq[i - 1]) + ((seq[i + 1] - seq[i - 1]) * 0.5f)) * 0.5f
        }
        out[0] = out[1]
        out[n - 1] = out[n - 2]
        return out
    }

    private inline fun runBandedDtw(
        n: Int,
        m: Int,
        band: Int,
        costFn: (Int, Int) -> Float
    ): AlignmentResult {
        val inf = 1e18f
        val dp = Array(n) { FloatArray(m) { inf } }
        val back = Array(n) { ByteArray(m) } // 1=diag, 2=up(ref-1), 3=left(user-1)

        dp[0][0] = costFn(0, 0)
        for (i in 0 until n) {
            val expectedJ = if (n > 1) (i.toLong() * (m - 1) / (n - 1)).toInt() else 0
            val jStart = (expectedJ - band).coerceAtLeast(0)
            val jEnd = (expectedJ + band).coerceAtMost(m - 1)
            for (j in jStart..jEnd) {
                if (i == 0 && j == 0) continue
                val localCost = costFn(i, j)
                var bestPrev = inf
                var dir: Byte = 1
                if (i > 0 && j > 0 && dp[i - 1][j - 1] < bestPrev) {
                    bestPrev = dp[i - 1][j - 1]; dir = 1
                }
                if (i > 0 && dp[i - 1][j] < bestPrev) {
                    bestPrev = dp[i - 1][j]; dir = 2
                }
                if (j > 0 && dp[i][j - 1] < bestPrev) {
                    bestPrev = dp[i][j - 1]; dir = 3
                }
                if (bestPrev < inf * 0.5f) {
                    dp[i][j] = bestPrev + localCost
                    back[i][j] = dir
                }
            }
        }

        val revRef = ArrayList<Int>(n + m)
        val revUser = ArrayList<Int>(n + m)
        var i = n - 1
        var j = m - 1
        while (i >= 0 && j >= 0) {
            revRef.add(i)
            revUser.add(j)
            if (i == 0 && j == 0) break
            when (back[i][j].toInt()) {
                1 -> { i--; j-- }
                2 -> i--
                3 -> j--
                else -> if (i >= j) i-- else j--
            }
        }

        val pathLen = revRef.size
        val pathRef = IntArray(pathLen) { revRef[pathLen - 1 - it] }
        val pathUser = IntArray(pathLen) { revUser[pathLen - 1 - it] }

        val userForRef = IntArray(n)
        val refVisited = BooleanArray(n)
        for (p in 0 until pathLen) {
            val ri = pathRef[p]
            val ui = pathUser[p]
            if (!refVisited[ri]) {
                userForRef[ri] = ui
                refVisited[ri] = true
            }
        }
        val normDist = if (dp[n - 1][m - 1] < inf * 0.5f) {
            dp[n - 1][m - 1] / pathLen.coerceAtLeast(1)
        } else {
            1f
        }
        return AlignmentResult(pathRef, pathUser, normDist, userForRef)
    }

    private fun emptyAlignment(n: Int): AlignmentResult =
        AlignmentResult(IntArray(0), IntArray(0), 1f, IntArray(n))
}
