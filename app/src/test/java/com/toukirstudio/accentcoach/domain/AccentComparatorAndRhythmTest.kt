package com.toukirstudio.accentcoach.domain

import com.toukirstudio.accentcoach.domain.engine.AccentComparator
import com.toukirstudio.accentcoach.domain.engine.MfccExtractor
import com.toukirstudio.accentcoach.domain.engine.PhraseSlicer
import com.toukirstudio.accentcoach.domain.engine.RhythmAnalyzer
import com.toukirstudio.accentcoach.domain.engine.TdPsolaEngine
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentComparatorAndRhythmTest {

    private val sr = AudioBuffer.DEFAULT_SAMPLE_RATE

    @Test
    fun phraseSlicer_splitsLongAudioAtSilenceGaps() {
        val total = sr * 18 // 18 seconds
        val samples = FloatArray(total)
        // Three active speech bursts separated by 1s silences
        fillBurst(samples, 0.5f, 4.5f, 150f)
        fillBurst(samples, 5.5f, 10.5f, 175f)
        fillBurst(samples, 11.5f, 17.2f, 140f)

        val spans = PhraseSlicer.slice(AudioBuffer(samples, sr), minPhraseMs = 2_000L, maxPhraseMs = 15_000L)
        assertTrue("Expected at least 3 sliced phrases, got ${spans.size}", spans.size >= 3)
        assertTrue(spans.all { it.durationMs <= 15_500L })
    }

    @Test
    fun rhythmAnalyzer_distinguishesStressTimedFromUniformEnergy() {
        // Stressed vs weak alternating syllables (high contrast)
        val stressed = FloatArray(120) { i ->
            val phase = i % 20
            if (phase < 12) 0.9f else 0.15f
        }
        val flat = FloatArray(120) { 0.65f }

        val (highScore, highSummary) = RhythmAnalyzer.analyze(stressed, stressed, 1200L, 1200L)
        val (lowScore, lowSummary) = RhythmAnalyzer.analyze(stressed, flat, 1200L, 1200L)

        assertTrue("Identical rhythm should score high ($highScore)", highScore >= 90)
        assertTrue("Stress-timed vs flat should score lower ($lowScore vs $highScore)", lowScore < highScore)
        assertTrue(highSummary.refStressContrast > lowSummary.userStressContrast)
    }

    @Test
    fun mfccExtractor_producesCmvnPlusDeltaVectors() {
        val buf = generateSweptSpeech(durationSec = 1.0f, baseHz = 140f, sweepHz = 60f)
        val mfcc = MfccExtractor.extract(buf)
        assertTrue("Expected MFCC frames", mfcc.size > 50)
        assertEquals(26, mfcc[0].size) // 13 MFCC + 13 Delta
    }

    @Test
    fun accentComparator_scoresMatchingContourHigherThanMonotone() {
        val reference = generateSweptSpeech(durationSec = 1.6f, baseHz = 130f, sweepHz = 70f)
        // Slightly higher pitch + 10% slower speed, same melody shape
        val goodShadow = generateSweptSpeech(durationSec = 1.75f, baseHz = 185f, sweepHz = 95f)
        val monotone = generateSweptSpeech(durationSec = 1.6f, baseHz = 140f, sweepHz = 0f)

        val goodResult = AccentComparator.compare(reference, goodShadow)
        val flatResult = AccentComparator.compare(reference, monotone)

        assertTrue("Good shadow melody (${goodResult.melodyScore}) should beat monotone (${flatResult.melodyScore})",
            goodResult.melodyScore > flatResult.melodyScore)
        assertTrue(goodResult.refPitchCurve.isNotEmpty())
        assertTrue(goodResult.userPitchCurveAligned.isNotEmpty())
    }

    @Test
    fun tdPsolaEngine_transplantsMelodyWithoutCollapsingAudio() {
        val ref = generateSweptSpeech(durationSec = 1.0f, baseHz = 130f, sweepHz = 65f)
        val user = generateSweptSpeech(durationSec = 1.0f, baseHz = 160f, sweepHz = 5f)
        val out = TdPsolaEngine.transplantMelody(ref, user)

        assertEquals(user.sampleRate, out.sampleRate)
        assertEquals(user.samples.size, out.samples.size)
        val hasEnergy = out.samples.any { kotlin.math.abs(it) > 0.2f }
        assertTrue("Transplanted audio should contain audible signal", hasEnergy)
    }

    private fun generateSweptSpeech(durationSec: Float, baseHz: Float, sweepHz: Float): AudioBuffer {
        val count = (sr * durationSec).toInt()
        var phase = 0.0
        val samples = FloatArray(count) { i ->
            val progress = i.toFloat() / count
            val f0 = baseHz + sweepHz * sin(2.0 * PI * progress).toFloat()
            phase += 2.0 * PI * f0 / sr
            val env = 0.5f + 0.45f * sin(2.0 * PI * progress * 3.0).toFloat()
            val harmonic = 0.5 * sin(phase) + 0.25 * sin(2.0 * phase) + 0.15 * sin(3.0 * phase)
            (harmonic * env).toFloat().coerceIn(-1f, 1f)
        }
        return AudioBuffer(samples, sr)
    }

    private fun fillBurst(target: FloatArray, startSec: Float, endSec: Float, hz: Float) {
        val s = (startSec * sr).toInt().coerceIn(0, target.size)
        val e = (endSec * sr).toInt().coerceIn(s, target.size)
        for (i in s until e) {
            target[i] = 0.6f * sin(2.0 * PI * hz * i / sr).toFloat()
        }
    }
}
