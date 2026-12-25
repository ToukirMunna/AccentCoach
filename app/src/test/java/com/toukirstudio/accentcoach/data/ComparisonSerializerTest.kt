package com.toukirstudio.accentcoach.data

import com.toukirstudio.accentcoach.data.repository.ComparisonSerializer
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.IssueType
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import com.toukirstudio.accentcoach.domain.model.RhythmSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ComparisonSerializerTest {

    @Test
    fun peaks_roundTripCorrectly() {
        val peaks = listOf(0.1f, 0.5f, 1.0f, 0.25f)
        val encoded = ComparisonSerializer.encodePeaks(peaks)
        assertEquals(peaks, ComparisonSerializer.decodePeaks(encoded))
    }

    @Test
    fun comparisonResult_roundTripPreservesNullablePitchAndMismatches() {
        val original = ComparisonResult(
            melodyScore = 82,
            rhythmScore = 74,
            soundScore = 69,
            frameHopMs = 10f,
            refDurationMs = 3200L,
            userDurationMs = 3450L,
            refPitchCurve = listOf(null, -0.5f, 0.8f, null),
            userPitchCurveAligned = listOf(null, -0.2f, 0.1f, null),
            refEnergyCurve = listOf(0.1f, 0.8f, 0.4f, 0.05f),
            userEnergyCurveAligned = listOf(0.2f, 0.6f, 0.5f, 0.1f),
            frameSoundError = listOf(0.1f, 0.3f, 0.6f, 0.2f),
            mismatches = listOf(
                MismatchSegment(
                    index = 0,
                    refStartMs = 800L,
                    refEndMs = 1200L,
                    userStartMs = 850L,
                    userEndMs = 1320L,
                    refStartFrac = 0.25f,
                    refEndFrac = 0.375f,
                    issueType = IssueType.FLAT_PITCH,
                    severity = 0.72f
                )
            ),
            rhythm = RhythmSummary(
                refNpvi = 58.2f,
                userNpvi = 34.1f,
                refStressContrast = 0.62f,
                userStressContrast = 0.31f,
                speechRateRatio = 1.08f
            )
        )

        val decoded = ComparisonSerializer.decodeComparison(
            ComparisonSerializer.encodeComparison(original)
        )
        assertNotNull(decoded)
        assertEquals(82, decoded!!.melodyScore)
        assertEquals(74, decoded.rhythmScore)
        assertEquals(69, decoded.soundScore)
        assertNull(decoded.refPitchCurve[0])
        assertEquals(0.8f, decoded.refPitchCurve[2]!!, 0.001f)
        assertEquals(1, decoded.mismatches.size)
        assertEquals(IssueType.FLAT_PITCH, decoded.mismatches[0].issueType)
        assertEquals(58.2f, decoded.rhythm.refNpvi, 0.01f)
    }
}
