package com.toukirstudio.accentcoach.domain

import com.toukirstudio.accentcoach.domain.engine.AccentComparator
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringCalibrationTest {

    private val sr = AudioBuffer.DEFAULT_SAMPLE_RATE

    @Test
    fun gibberishOrOppositeContour_scoresLowAndFlagsOffTarget() {
        val ref = sweptPhrase(durationSec = 2.0f, baseHz = 130f, sweepHz = 65f, phaseOffset = 0.0, cycles = 2.0)
        // Completely opposite melody + noisy unaligned envelope (simulates wrong language/gibberish)
        val rng = Random(42)
        val noise = FloatArray(ref.samples.size) { i ->
            val mod = sin(2.0 * PI * i * 7.3 / sr).toFloat()
            ((rng.nextFloat() * 2f - 1f) * 0.45f + 0.3f * mod).coerceIn(-1f, 1f)
        }

        val result = AccentComparator.compare(ref, AudioBuffer(noise, sr))
        assertTrue("Expected off-target flag for noise/gibberish", result.isOffTarget)
        assertTrue("Melody should be low for gibberish, got ${result.melodyScore}", result.melodyScore <= 20)
        assertTrue("Sound shape should be low for gibberish, got ${result.soundScore}", result.soundScore <= 20)
        assertTrue("Rhythm should be low for gibberish, got ${result.rhythmScore}", result.rhythmScore <= 25)
    }

    @Test
    fun matchingContourAtDifferentRegisterAndSpeed_scoresHighWithoutOffTarget() {
        val ref = sweptPhrase(durationSec = 2.0f, baseHz = 125f, sweepHz = 55f, phaseOffset = 0.0, cycles = 2.0)
        val shadow = sweptPhrase(durationSec = 2.15f, baseHz = 185f, sweepHz = 80f, phaseOffset = 0.0, cycles = 2.0)

        val result = AccentComparator.compare(ref, shadow)
        assertFalse("Matching phrase should not be flagged off-target", result.isOffTarget)
        assertTrue("Expected strong melody score (>= 75), got ${result.melodyScore}", result.melodyScore >= 75)
        assertTrue("Expected strong rhythm score (>= 70), got ${result.rhythmScore}", result.rhythmScore >= 70)
    }

    @Test
    fun oppositeSweepDirection_scoresFarLowerThanMatchingSweep() {
        val ref = sweptPhrase(durationSec = 2.0f, baseHz = 135f, sweepHz = 60f, phaseOffset = 0.0, cycles = 1.5)
        val inverted = sweptPhrase(durationSec = 2.0f, baseHz = 135f, sweepHz = -60f, phaseOffset = 0.0, cycles = 1.5)
        val matching = sweptPhrase(durationSec = 2.0f, baseHz = 165f, sweepHz = 70f, phaseOffset = 0.0, cycles = 1.5)

        val invRes = AccentComparator.compare(ref, inverted)
        val matchRes = AccentComparator.compare(ref, matching)

        assertTrue("Matching melody (${matchRes.melodyScore}) must beat inverted (${invRes.melodyScore}) by wide margin",
            matchRes.melodyScore - invRes.melodyScore >= 40)
    }

    private fun sweptPhrase(
        durationSec: Float,
        baseHz: Float,
        sweepHz: Float,
        phaseOffset: Double,
        cycles: Double
    ): AudioBuffer {
        val count = (sr * durationSec).toInt()
        var phase = 0.0
        val samples = FloatArray(count) { i ->
            val progress = i.toFloat() / count
            val f0 = baseHz + sweepHz * sin(2.0 * PI * progress * cycles + phaseOffset).toFloat()
            phase += 2.0 * PI * f0 / sr
            val env = 0.25f + 0.7f * kotlin.math.abs(sin(2.0 * PI * progress * 3.0).toFloat())
            val wave = 0.5 * sin(phase) + 0.25 * sin(2.0 * phase) + 0.15 * sin(3.0 * phase)
            (wave * env).toFloat().coerceIn(-1f, 1f)
        }
        return AudioBuffer(samples, sr)
    }
}
