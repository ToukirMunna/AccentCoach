package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.model.PhraseSpan
import kotlin.math.max

/**
 * Energy-based pause detector that auto-slices long podcast audio into
 * shadowing-friendly 3-15 second phrases.
 */
object PhraseSlicer {

    fun slice(
        buffer: AudioBuffer,
        minPhraseMs: Long = 2_500L,
        maxPhraseMs: Long = 15_000L,
        minSilenceMs: Long = 350L,
        marginMs: Long = 120L,
        thresholdRatio: Float = 0.08f
    ): List<PhraseSpan> {
        val samples = buffer.samples
        val sr = buffer.sampleRate
        if (samples.isEmpty() || sr <= 0) return emptyList()

        val totalMs = buffer.durationMs
        if (totalMs <= maxPhraseMs) {
            return listOf(PhraseSpan(0, samples.size, sr))
        }

        val rms = AudioPrep.computeRmsFrames(samples)
        val peak = rms.maxOrNull() ?: 0f
        if (peak < 1e-4f) return emptyList()

        val threshold = max(peak * thresholdRatio, 0.006f)
        val hopMs = (AudioPrep.HOP_SIZE * 1000f) / sr
        val minSilenceFrames = (minSilenceMs / hopMs).toInt().coerceAtLeast(1)
        val minPhraseFrames = (minPhraseMs / hopMs).toInt().coerceAtLeast(1)
        val maxPhraseFrames = (maxPhraseMs / hopMs).toInt().coerceAtLeast(minPhraseFrames)

        val regions = detectActiveRegions(rms, threshold, minSilenceFrames)
        if (regions.isEmpty()) {
            return splitFixed(samples.size, sr, maxPhraseMs)
        }

        val merged = mergeShortRegions(regions, minPhraseFrames, maxPhraseFrames)
        val marginSamples = ((marginMs * sr) / 1000L).toInt()
        val spans = ArrayList<PhraseSpan>()
        for ((startF, endF) in merged) {
            val rawStart = (startF * AudioPrep.HOP_SIZE - marginSamples).coerceAtLeast(0)
            val rawEnd = (endF * AudioPrep.HOP_SIZE + AudioPrep.FRAME_SIZE + marginSamples)
                .coerceAtMost(samples.size)
            val subSpans = splitIfTooLong(rawStart, rawEnd, rms, sr, maxPhraseMs, minPhraseMs)
            spans.addAll(subSpans)
        }
        return spans.filter { it.endSample > it.startSample }
    }

    private fun detectActiveRegions(
        rms: FloatArray,
        threshold: Float,
        minSilenceFrames: Int
    ): List<Pair<Int, Int>> {
        val regions = ArrayList<Pair<Int, Int>>()
        var inSpeech = false
        var start = 0
        var silenceRun = 0
        var lastSpeech = 0

        for (i in rms.indices) {
            if (rms[i] >= threshold) {
                if (!inSpeech) {
                    inSpeech = true
                    start = i
                }
                silenceRun = 0
                lastSpeech = i
            } else if (inSpeech) {
                silenceRun++
                if (silenceRun >= minSilenceFrames) {
                    regions.add(start to lastSpeech)
                    inSpeech = false
                    silenceRun = 0
                }
            }
        }
        if (inSpeech) regions.add(start to lastSpeech)
        return regions
    }

    private fun mergeShortRegions(
        regions: List<Pair<Int, Int>>,
        minPhraseFrames: Int,
        maxPhraseFrames: Int
    ): List<Pair<Int, Int>> {
        if (regions.size <= 1) return regions
        val merged = ArrayList<Pair<Int, Int>>()
        var curStart = regions[0].first
        var curEnd = regions[0].second
        for (i in 1 until regions.size) {
            val (nextStart, nextEnd) = regions[i]
            val curLen = curEnd - curStart
            val combinedLen = nextEnd - curStart
            if (curLen < minPhraseFrames && combinedLen <= maxPhraseFrames) {
                curEnd = nextEnd
            } else {
                merged.add(curStart to curEnd)
                curStart = nextStart
                curEnd = nextEnd
            }
        }
        merged.add(curStart to curEnd)
        return merged
    }

    private fun splitIfTooLong(
        startSample: Int,
        endSample: Int,
        rms: FloatArray,
        sampleRate: Int,
        maxPhraseMs: Long,
        minPhraseMs: Long
    ): List<PhraseSpan> {
        val maxSamples = ((maxPhraseMs * sampleRate) / 1000L).toInt()
        val minSamples = ((minPhraseMs * sampleRate) / 1000L).toInt()
        val spans = ArrayList<PhraseSpan>()
        var cursor = startSample
        while (endSample - cursor > maxSamples) {
            val searchStart = ((cursor + minSamples) / AudioPrep.HOP_SIZE).coerceIn(0, rms.lastIndex)
            val searchEnd = ((cursor + maxSamples) / AudioPrep.HOP_SIZE).coerceIn(searchStart, rms.lastIndex)
            var quietestFrame = searchEnd
            var quietestRms = Float.MAX_VALUE
            for (f in searchStart..searchEnd) {
                if (rms[f] < quietestRms) {
                    quietestRms = rms[f]
                    quietestFrame = f
                }
            }
            val splitSample = (quietestFrame * AudioPrep.HOP_SIZE).coerceIn(cursor + 1, endSample - 1)
            spans.add(PhraseSpan(cursor, splitSample, sampleRate))
            cursor = splitSample
        }
        spans.add(PhraseSpan(cursor, endSample, sampleRate))
        return spans
    }

    private fun splitFixed(totalSamples: Int, sr: Int, maxPhraseMs: Long): List<PhraseSpan> {
        val chunk = ((maxPhraseMs * sr) / 1000L).toInt().coerceAtLeast(sr)
        val out = ArrayList<PhraseSpan>()
        var start = 0
        while (start < totalSamples) {
            val end = (start + chunk).coerceAtMost(totalSamples)
            out.add(PhraseSpan(start, end, sr))
            start = end
        }
        return out
    }
}
