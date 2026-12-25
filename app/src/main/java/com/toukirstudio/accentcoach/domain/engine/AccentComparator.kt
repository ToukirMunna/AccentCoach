package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.IssueType
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import kotlin.math.abs
import kotlin.math.exp

/**
 * Pure-Kotlin orchestrator that compares a user's shadowing recording against
 * a reference clip with zero transcription:
 * 1) Speaker-independent Melody (F0 Semitones + Z-score via DDTW/MFCC path)
 * 2) Stress-timing Rhythm (nPVI variability + dynamic contrast + rate)
 * 3) Sound Shape (CMVN MFCC + Delta cosine distance via Sakoe-Chiba DTW)
 */
object AccentComparator {

    private const val HOP_MS = 10f
    private const val MAX_CHART_POINTS = 160
    private const val MAX_MISMATCHES = 5

    fun compare(referenceRaw: AudioBuffer, userRaw: AudioBuffer): ComparisonResult {
        val ref = AudioPrep.trimSilence(AudioBuffer(AudioPrep.normalizePeak(referenceRaw.samples), referenceRaw.sampleRate))
        val user = AudioPrep.trimSilence(AudioBuffer(AudioPrep.normalizePeak(userRaw.samples), userRaw.sampleRate))

        val refMfcc = MfccExtractor.extract(ref)
        val userMfcc = MfccExtractor.extract(user)
        val refRms = AudioPrep.normalizeEnergyCurve(AudioPrep.computeRmsFrames(ref.samples))
        val userRms = AudioPrep.normalizeEnergyCurve(AudioPrep.computeRmsFrames(user.samples))

        val refPitch = PitchNormalizer.normalize(PitchTracker.extractHz(ref))
        val userPitch = PitchNormalizer.normalize(PitchTracker.extractHz(user))

        val alignment = if (refMfcc.isNotEmpty() && userMfcc.isNotEmpty()) {
            DtwAligner.alignVectors(refMfcc, userMfcc)
        } else {
            val rInterp = PitchNormalizer.interpolateGaps(refPitch.zScore, refPitch.voicedMask)
            val uInterp = PitchNormalizer.interpolateGaps(userPitch.zScore, userPitch.voicedMask)
            DtwAligner.alignDerivative1D(rInterp, uInterp)
        }

        val frameCount = minOf(refRms.size, refMfcc.size.takeIf { it > 0 } ?: refRms.size)
            .coerceAtLeast(1)
        val userMap = alignment.userIndexForRef

        val alignedUserPitch = FloatArray(frameCount)
        val alignedUserVoiced = BooleanArray(frameCount)
        val alignedUserEnergy = FloatArray(frameCount)
        val framePitchErr = FloatArray(frameCount)
        val frameSoundErr = FloatArray(frameCount)

        var pitchErrSum = 0f
        var voicedPairs = 0
        var soundErrSum = 0f

        for (i in 0 until frameCount) {
            val uIdx = userMap.getOrElse(i) { 0 }
            val safeEnergyIdx = uIdx.coerceIn(0, (userRms.size - 1).coerceAtLeast(0))
            alignedUserEnergy[i] = if (userRms.isNotEmpty()) userRms[safeEnergyIdx] else 0f

            val safePitchRef = i.coerceIn(0, (refPitch.zScore.size - 1).coerceAtLeast(0))
            val safePitchUser = uIdx.coerceIn(0, (userPitch.zScore.size - 1).coerceAtLeast(0))
            val rVoiced = refPitch.voicedMask.getOrElse(safePitchRef) { false }
            val uVoiced = userPitch.voicedMask.getOrElse(safePitchUser) { false }
            alignedUserVoiced[i] = uVoiced
            if (uVoiced) alignedUserPitch[i] = userPitch.zScore[safePitchUser]
            if (rVoiced && uVoiced) {
                val err = abs(refPitch.zScore[safePitchRef] - userPitch.zScore[safePitchUser])
                framePitchErr[i] = (err / 2.5f).coerceIn(0f, 1f)
                pitchErrSum += err
                voicedPairs++
            }

            if (i < refMfcc.size && uIdx < userMfcc.size) {
                val dist = DtwAligner.cosineDistance(refMfcc[i], userMfcc[uIdx])
                frameSoundErr[i] = (dist / 1.1f).coerceIn(0f, 1f)
                soundErrSum += dist
            }
        }

        val meanPitchErr = if (voicedPairs > 0) pitchErrSum / voicedPairs else 1.5f
        val melodyScore = (100f * exp(-0.55f * meanPitchErr)).toInt().coerceIn(0, 100)

        val meanSoundErr = soundErrSum / frameCount
        val soundScore = (100f * exp(-1.15f * meanSoundErr)).toInt().coerceIn(0, 100)

        val (rhythmScore, rhythmSummary) = RhythmAnalyzer.analyze(
            refEnergyNorm = refRms,
            userEnergyNorm = userRms,
            refDurationMs = ref.durationMs,
            userDurationMs = user.durationMs,
            hopMs = HOP_MS
        )

        val mismatches = extractMismatches(
            frameCount = frameCount,
            userMap = userMap,
            refPitch = refPitch,
            alignedUserPitch = alignedUserPitch,
            alignedUserVoiced = alignedUserVoiced,
            framePitchErr = framePitchErr,
            frameSoundErr = frameSoundErr,
            refEnergy = refRms,
            alignedUserEnergy = alignedUserEnergy,
            refDurationMs = ref.durationMs,
            userDurationMs = user.durationMs
        )

        val refPitchOut = downsampleNullable(refPitch.zScore, refPitch.voicedMask, frameCount)
        val userPitchOut = downsampleNullable(alignedUserPitch, alignedUserVoiced, frameCount)
        val refEnergyOut = downsampleFloat(refRms, frameCount)
        val userEnergyOut = downsampleFloat(alignedUserEnergy, frameCount)
        val soundErrOut = downsampleFloat(frameSoundErr, frameCount)

        return ComparisonResult(
            melodyScore = melodyScore,
            rhythmScore = rhythmScore,
            soundScore = soundScore,
            frameHopMs = HOP_MS,
            refDurationMs = ref.durationMs,
            userDurationMs = user.durationMs,
            refPitchCurve = refPitchOut,
            userPitchCurveAligned = userPitchOut,
            refEnergyCurve = refEnergyOut,
            userEnergyCurveAligned = userEnergyOut,
            frameSoundError = soundErrOut,
            mismatches = mismatches,
            rhythm = rhythmSummary
        )
    }

    private fun extractMismatches(
        frameCount: Int,
        userMap: IntArray,
        refPitch: PitchNormalizer.NormalizedPitch,
        alignedUserPitch: FloatArray,
        alignedUserVoiced: BooleanArray,
        framePitchErr: FloatArray,
        frameSoundErr: FloatArray,
        refEnergy: FloatArray,
        alignedUserEnergy: FloatArray,
        refDurationMs: Long,
        userDurationMs: Long
    ): List<MismatchSegment> {
        val windowFrames = 40 // 400ms chunks
        val candidates = ArrayList<MismatchSegment>()
        var start = 0
        while (start < frameCount) {
            val end = (start + windowFrames).coerceAtMost(frameCount)
            if (end - start < 15) break
            var pErr = 0f
            var sErr = 0f
            var eErr = 0f
            var pRangeRef = 0f
            var pRangeUser = 0f
            var minR = Float.MAX_VALUE; var maxR = -Float.MAX_VALUE
            var minU = Float.MAX_VALUE; var maxU = -Float.MAX_VALUE
            var voicedCount = 0

            for (i in start until end) {
                pErr += framePitchErr[i]
                sErr += frameSoundErr[i]
                eErr += abs(refEnergy.getOrElse(i) { 0f } - alignedUserEnergy.getOrElse(i) { 0f })
                val rv = refPitch.voicedMask.getOrElse(i) { false }
                if (rv) {
                    val v = refPitch.zScore[i]
                    if (v < minR) minR = v; if (v > maxR) maxR = v
                }
                if (alignedUserVoiced[i]) {
                    val v = alignedUserPitch[i]
                    if (v < minU) minU = v; if (v > maxU) maxU = v
                    voicedCount++
                }
            }
            if (maxR > minR) pRangeRef = maxR - minR
            if (maxU > minU) pRangeUser = maxU - minU
            val len = (end - start).toFloat()
            val avgP = pErr / len
            val avgS = sErr / len
            val avgE = eErr / len
            val combined = avgP * 0.45f + avgS * 0.30f + avgE * 0.25f

            if (combined >= 0.36f) {
                val issue = when {
                    voicedCount >= 6 && pRangeRef > 1.0f && pRangeUser < pRangeRef * 0.5f -> IssueType.FLAT_PITCH
                    avgP >= avgS && avgP >= avgE -> IssueType.WRONG_CONTOUR
                    avgE >= avgS -> IssueType.EVEN_TIMING
                    else -> IssueType.SOUND_DRIFT
                }
                val uStartIdx = userMap.getOrElse(start) { 0 }
                val uEndIdx = userMap.getOrElse(end - 1) { uStartIdx }.coerceAtLeast(uStartIdx)
                candidates.add(
                    MismatchSegment(
                        index = candidates.size,
                        refStartMs = (start * HOP_MS).toLong().coerceAtMost(refDurationMs),
                        refEndMs = (end * HOP_MS).toLong().coerceAtMost(refDurationMs),
                        userStartMs = (uStartIdx * HOP_MS).toLong().coerceAtMost(userDurationMs),
                        userEndMs = ((uEndIdx + 1) * HOP_MS).toLong().coerceAtMost(userDurationMs),
                        refStartFrac = start.toFloat() / frameCount,
                        refEndFrac = end.toFloat() / frameCount,
                        issueType = issue,
                        severity = combined.coerceIn(0f, 1f)
                    )
                )
            }
            start += windowFrames
        }
        return candidates.sortedByDescending { it.severity }.take(MAX_MISMATCHES)
            .sortedBy { it.refStartMs }
            .mapIndexed { idx, seg -> seg.copy(index = idx) }
    }

    private fun downsampleNullable(values: FloatArray, mask: BooleanArray, maxLen: Int): List<Float?> {
        val len = minOf(values.size, mask.size, maxLen)
        if (len == 0) return emptyList()
        val points = minOf(len, MAX_CHART_POINTS)
        return List(points) { i ->
            val src = (i.toLong() * (len - 1) / (points - 1).coerceAtLeast(1)).toInt()
            if (mask[src]) values[src] else null
        }
    }

    private fun downsampleFloat(values: FloatArray, maxLen: Int): List<Float> {
        val len = minOf(values.size, maxLen)
        if (len == 0) return emptyList()
        val points = minOf(len, MAX_CHART_POINTS)
        return List(points) { i ->
            val src = (i.toLong() * (len - 1) / (points - 1).coerceAtLeast(1)).toInt()
            values[src]
        }
    }
}
