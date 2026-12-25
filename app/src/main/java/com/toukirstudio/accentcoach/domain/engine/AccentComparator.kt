package com.toukirstudio.accentcoach.domain.engine

import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.IssueType
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import kotlin.math.abs

/**
 * Zero-floored, speaker-independent acoustic comparator (zero transcription):
 * 1) Melody: Pearson contour correlation + slope-direction agreement + Z-score closeness
 * 2) Rhythm: Aligned energy-envelope correlation + nPVI swing + stress contrast + pace
 * 3) Sound Shape: Delta-weighted CMVN MFCC cosine distance (downweights mic gain/c0)
 * 4) Off-Target Gate: Flags unrelated speech (wrong language / gibberish) instead of ~40% scores.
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
            DtwAligner.alignVectors(refMfcc, userMfcc, bandFraction = 0.22f)
        } else {
            val rInterp = PitchNormalizer.interpolateGaps(refPitch.zScore, refPitch.voicedMask)
            val uInterp = PitchNormalizer.interpolateGaps(userPitch.zScore, userPitch.voicedMask)
            DtwAligner.alignDerivative1D(rInterp, uInterp, bandFraction = 0.22f)
        }

        val frameCount = minOf(refRms.size, refMfcc.size.takeIf { it > 0 } ?: refRms.size).coerceAtLeast(1)
        val userMap = alignment.userIndexForRef

        val refPitchAligned = FloatArray(frameCount)
        val alignedUserPitch = FloatArray(frameCount)
        val bothVoiced = BooleanArray(frameCount)
        val alignedUserVoiced = BooleanArray(frameCount)
        val alignedUserEnergy = FloatArray(frameCount)
        val framePitchErr = FloatArray(frameCount)
        val frameSoundErr = FloatArray(frameCount)

        var pitchErrSum = 0f
        var voicedPairs = 0
        var soundErrSum = 0f

        for (i in 0 until frameCount) {
            val uIdx = userMap.getOrElse(i) { 0 }
            val safeE = uIdx.coerceIn(0, (userRms.size - 1).coerceAtLeast(0))
            alignedUserEnergy[i] = if (userRms.isNotEmpty()) userRms[safeE] else 0f

            val safePR = i.coerceIn(0, (refPitch.zScore.size - 1).coerceAtLeast(0))
            val safePU = uIdx.coerceIn(0, (userPitch.zScore.size - 1).coerceAtLeast(0))
            val rVoiced = refPitch.voicedMask.getOrElse(safePR) { false }
            val uVoiced = userPitch.voicedMask.getOrElse(safePU) { false }
            alignedUserVoiced[i] = uVoiced
            if (rVoiced) refPitchAligned[i] = refPitch.zScore[safePR]
            if (uVoiced) alignedUserPitch[i] = userPitch.zScore[safePU]
            if (rVoiced && uVoiced) {
                bothVoiced[i] = true
                val err = abs(refPitch.zScore[safePR] - userPitch.zScore[safePU])
                framePitchErr[i] = (err / 2.2f).coerceIn(0f, 1f)
                pitchErrSum += err
                voicedPairs++
            }
            if (i < refMfcc.size && uIdx < userMfcc.size) {
                val dist = DtwAligner.weightedMfccDistance(refMfcc[i], userMfcc[uIdx])
                frameSoundErr[i] = (dist / 1.0f).coerceIn(0f, 1f)
                soundErrSum += dist
            }
        }

        val pitchCorr = ScoringMath.pearson(refPitchAligned, alignedUserPitch, bothVoiced)
        val slopeMatch = ScoringMath.slopeAgreement(refPitchAligned, alignedUserPitch, bothVoiced)
        val meanPitchErr = if (voicedPairs > 0) pitchErrSum / voicedPairs else 1.8f
        val melodyCorrScore = ScoringMath.linearScore(pitchCorr, zeroAt = 0.08f, hundredAt = 0.85f)
        val melodySlopeScore = ScoringMath.linearScore(slopeMatch, zeroAt = 0.48f, hundredAt = 0.88f)
        val melodyHeightScore = ScoringMath.linearScore(1.4f - meanPitchErr, zeroAt = 0.1f, hundredAt = 1.1f)
        val rawMelody = (melodyCorrScore * 0.45f + melodySlopeScore * 0.35f + melodyHeightScore * 0.20f)
            .toInt().coerceIn(0, 100)

        val meanSoundErr = soundErrSum / frameCount
        val rawSound = ScoringMath.linearScore(1f - meanSoundErr, zeroAt = 0.12f, hundredAt = 0.72f)

        val (rawRhythm, rhythmSummary) = RhythmAnalyzer.analyze(
            refEnergyNorm = refRms, userEnergyNorm = userRms,
            refDurationMs = ref.durationMs, userDurationMs = user.durationMs,
            hopMs = HOP_MS, alignedUserEnergy = alignedUserEnergy
        )

        val energyCorr = ScoringMath.pearson(refRms, alignedUserEnergy)
        val durRatio = rhythmSummary.speechRateRatio
        val isOffTarget = voicedPairs < 12 ||
            durRatio < 0.45f || durRatio > 2.2f ||
            (rawSound < 18 && energyCorr < 0.28f) ||
            (rawMelody < 15 && rawSound < 25)

        val melodyScore = if (isOffTarget) (rawMelody * 0.3f).toInt().coerceAtMost(18) else rawMelody
        val rhythmScore = if (isOffTarget) (rawRhythm * 0.3f).toInt().coerceAtMost(20) else rawRhythm
        val soundScore = if (isOffTarget) (rawSound * 0.3f).toInt().coerceAtMost(15) else rawSound

        val mismatches = extractMismatches(
            frameCount, userMap, refPitch, alignedUserPitch, alignedUserVoiced,
            framePitchErr, frameSoundErr, refRms, alignedUserEnergy, ref.durationMs, user.durationMs
        )

        return ComparisonResult(
            melodyScore = melodyScore, rhythmScore = rhythmScore, soundScore = soundScore,
            frameHopMs = HOP_MS, refDurationMs = ref.durationMs, userDurationMs = user.durationMs,
            refPitchCurve = downsampleNullable(refPitch.zScore, refPitch.voicedMask, frameCount),
            userPitchCurveAligned = downsampleNullable(alignedUserPitch, alignedUserVoiced, frameCount),
            refEnergyCurve = downsampleFloat(refRms, frameCount),
            userEnergyCurveAligned = downsampleFloat(alignedUserEnergy, frameCount),
            frameSoundError = downsampleFloat(frameSoundErr, frameCount),
            mismatches = mismatches, rhythm = rhythmSummary, isOffTarget = isOffTarget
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
        val windowFrames = 40
        val candidates = ArrayList<MismatchSegment>()
        var start = 0
        while (start < frameCount) {
            val end = (start + windowFrames).coerceAtMost(frameCount)
            if (end - start < 15) break
            var pErr = 0f; var sErr = 0f; var eErr = 0f
            var minR = Float.MAX_VALUE; var maxR = -Float.MAX_VALUE
            var minU = Float.MAX_VALUE; var maxU = -Float.MAX_VALUE
            var voicedCount = 0
            for (i in start until end) {
                pErr += framePitchErr[i]
                sErr += frameSoundErr[i]
                eErr += abs(refEnergy.getOrElse(i) { 0f } - alignedUserEnergy.getOrElse(i) { 0f })
                if (refPitch.voicedMask.getOrElse(i) { false }) {
                    val v = refPitch.zScore[i]; if (v < minR) minR = v; if (v > maxR) maxR = v
                }
                if (alignedUserVoiced[i]) {
                    val v = alignedUserPitch[i]; if (v < minU) minU = v; if (v > maxU) maxU = v
                    voicedCount++
                }
            }
            val pRangeRef = if (maxR > minR) maxR - minR else 0f
            val pRangeUser = if (maxU > minU) maxU - minU else 0f
            val len = (end - start).toFloat()
            val avgP = pErr / len; val avgS = sErr / len; val avgE = eErr / len
            val combined = avgP * 0.45f + avgS * 0.30f + avgE * 0.25f
            if (combined >= 0.42f) {
                val issue = when {
                    voicedCount >= 6 && pRangeRef > 1.0f && pRangeUser < pRangeRef * 0.5f -> IssueType.FLAT_PITCH
                    avgP >= avgS && avgP >= avgE -> IssueType.WRONG_CONTOUR
                    avgE >= avgS -> IssueType.EVEN_TIMING
                    else -> IssueType.SOUND_DRIFT
                }
                val uStart = userMap.getOrElse(start) { 0 }
                val uEnd = userMap.getOrElse(end - 1) { uStart }.coerceAtLeast(uStart)
                candidates.add(
                    MismatchSegment(
                        candidates.size,
                        (start * HOP_MS).toLong().coerceAtMost(refDurationMs),
                        (end * HOP_MS).toLong().coerceAtMost(refDurationMs),
                        (uStart * HOP_MS).toLong().coerceAtMost(userDurationMs),
                        ((uEnd + 1) * HOP_MS).toLong().coerceAtMost(userDurationMs),
                        start.toFloat() / frameCount, end.toFloat() / frameCount,
                        issue, combined.coerceIn(0f, 1f)
                    )
                )
            }
            start += windowFrames
        }
        return candidates.sortedByDescending { it.severity }.take(MAX_MISMATCHES)
            .sortedBy { it.refStartMs }.mapIndexed { idx, seg -> seg.copy(index = idx) }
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
            values[(i.toLong() * (len - 1) / (points - 1).coerceAtLeast(1)).toInt()]
        }
    }
}
