package com.toukirstudio.accentcoach.data.repository

import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.IssueType
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import com.toukirstudio.accentcoach.domain.model.RhythmSummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class MismatchDto(
    val index: Int,
    val refStartMs: Long,
    val refEndMs: Long,
    val userStartMs: Long,
    val userEndMs: Long,
    val refStartFrac: Float,
    val refEndFrac: Float,
    val issueType: String,
    val severity: Float
)

@Serializable
private data class RhythmDto(
    val refNpvi: Float,
    val userNpvi: Float,
    val refStressContrast: Float,
    val userStressContrast: Float,
    val speechRateRatio: Float
)

@Serializable
private data class ComparisonDto(
    val melodyScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val frameHopMs: Float,
    val refDurationMs: Long,
    val userDurationMs: Long,
    val refPitchCurve: List<Float?>,
    val userPitchCurveAligned: List<Float?>,
    val refEnergyCurve: List<Float>,
    val userEnergyCurveAligned: List<Float>,
    val frameSoundError: List<Float>,
    val mismatches: List<MismatchDto>,
    val rhythm: RhythmDto,
    val isOffTarget: Boolean = false
)

/**
 * Pure-Kotlin JSON serializer for waveform peaks and acoustic comparison payloads.
 */
object ComparisonSerializer {

    private val json = Json { ignoreUnknownKeys = true }

    fun encodePeaks(peaks: List<Float>): String = json.encodeToString(peaks)

    fun decodePeaks(raw: String): List<Float> =
        runCatching { json.decodeFromString<List<Float>>(raw) }.getOrDefault(emptyList())

    fun encodeComparison(result: ComparisonResult): String {
        val dto = ComparisonDto(
            melodyScore = result.melodyScore,
            rhythmScore = result.rhythmScore,
            soundScore = result.soundScore,
            frameHopMs = result.frameHopMs,
            refDurationMs = result.refDurationMs,
            userDurationMs = result.userDurationMs,
            refPitchCurve = result.refPitchCurve,
            userPitchCurveAligned = result.userPitchCurveAligned,
            refEnergyCurve = result.refEnergyCurve,
            userEnergyCurveAligned = result.userEnergyCurveAligned,
            frameSoundError = result.frameSoundError,
            mismatches = result.mismatches.map { seg ->
                MismatchDto(
                    index = seg.index,
                    refStartMs = seg.refStartMs,
                    refEndMs = seg.refEndMs,
                    userStartMs = seg.userStartMs,
                    userEndMs = seg.userEndMs,
                    refStartFrac = seg.refStartFrac,
                    refEndFrac = seg.refEndFrac,
                    issueType = seg.issueType.name,
                    severity = seg.severity
                )
            },
            rhythm = RhythmDto(
                refNpvi = result.rhythm.refNpvi,
                userNpvi = result.rhythm.userNpvi,
                refStressContrast = result.rhythm.refStressContrast,
                userStressContrast = result.rhythm.userStressContrast,
                speechRateRatio = result.rhythm.speechRateRatio
            ),
            isOffTarget = result.isOffTarget
        )
        return json.encodeToString(dto)
    }

    fun decodeComparison(raw: String): ComparisonResult? = runCatching {
        val dto = json.decodeFromString<ComparisonDto>(raw)
        ComparisonResult(
            melodyScore = dto.melodyScore,
            rhythmScore = dto.rhythmScore,
            soundScore = dto.soundScore,
            frameHopMs = dto.frameHopMs,
            refDurationMs = dto.refDurationMs,
            userDurationMs = dto.userDurationMs,
            refPitchCurve = dto.refPitchCurve,
            userPitchCurveAligned = dto.userPitchCurveAligned,
            refEnergyCurve = dto.refEnergyCurve,
            userEnergyCurveAligned = dto.userEnergyCurveAligned,
            frameSoundError = dto.frameSoundError,
            mismatches = dto.mismatches.map { m ->
                val issue = runCatching { IssueType.valueOf(m.issueType) }
                    .getOrDefault(IssueType.WRONG_CONTOUR)
                MismatchSegment(
                    index = m.index,
                    refStartMs = m.refStartMs,
                    refEndMs = m.refEndMs,
                    userStartMs = m.userStartMs,
                    userEndMs = m.userEndMs,
                    refStartFrac = m.refStartFrac,
                    refEndFrac = m.refEndFrac,
                    issueType = issue,
                    severity = m.severity
                )
            },
            rhythm = RhythmSummary(
                refNpvi = dto.rhythm.refNpvi,
                userNpvi = dto.rhythm.userNpvi,
                refStressContrast = dto.rhythm.refStressContrast,
                userStressContrast = dto.rhythm.userStressContrast,
                speechRateRatio = dto.rhythm.speechRateRatio
            ),
            isOffTarget = dto.isOffTarget
        )
    }.getOrNull()
}
