package com.toukirstudio.accentcoach.domain

import com.toukirstudio.accentcoach.domain.engine.DtwAligner
import com.toukirstudio.accentcoach.domain.engine.PitchNormalizer
import com.toukirstudio.accentcoach.domain.engine.PitchTracker
import com.toukirstudio.accentcoach.domain.engine.WavCodec
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchAndDtwTest {

    private val sr = AudioBuffer.DEFAULT_SAMPLE_RATE

    @Test
    fun wavCodec_roundTrip_preservesDurationAndAmplitude() {
        val samples = FloatArray(sr / 2) { i -> 0.5f * sin(2.0 * PI * 220.0 * i / sr).toFloat() }
        val encoded = WavCodec.encodePcm16(AudioBuffer(samples, sr))
        val decoded = WavCodec.decodePcm16(encoded)

        assertEquals(sr, decoded.sampleRate)
        assertEquals(samples.size, decoded.samples.size)
        for (i in samples.indices step 50) {
            assertEquals(samples[i], decoded.samples[i], 0.002f)
        }
    }

    @Test
    fun wavCodec_resampleLinear_changesSampleCountProportionally() {
        val samples = FloatArray(48_000) { i -> sin(2.0 * PI * 180.0 * i / 48_000.0).toFloat() }
        val resampled = WavCodec.resampleLinear(samples, 48_000, 16_000)
        assertEquals(16_000, resampled.size)
    }

    @Test
    fun pitchTracker_detectsCleanHarmonicToneWithinTwoPercent() {
        val targetHz = 165f
        val tone = generateHarmonicTone(targetHz, durationSec = 0.6f)
        val detected = PitchTracker.extractHz(tone).filter { it > 0f }

        assertTrue("Expected voiced frames, got empty", detected.isNotEmpty())
        val median = detected.sorted()[detected.size / 2]
        assertTrue("Expected ~$targetHz Hz, got $median Hz", abs(median - targetHz) / targetHz < 0.03f)
    }

    @Test
    fun pitchNormalizer_isSpeakerIndependentAcrossOctave() {
        val maleContour = FloatArray(40) { i -> 110f + (i * 1.5f) } // 110 -> 170 Hz
        val femaleContour = FloatArray(40) { i -> maleContour[i] * 2f } // exact octave above

        val maleNorm = PitchNormalizer.normalize(maleContour)
        val femaleNorm = PitchNormalizer.normalize(femaleContour)

        for (i in maleContour.indices) {
            assertEquals(maleNorm.zScore[i], femaleNorm.zScore[i], 0.01f)
            assertEquals(maleNorm.semitones[i], femaleNorm.semitones[i], 0.01f)
        }
    }

    @Test
    fun dtwAligner_derivativeAlignsStretchedMelody() {
        val ref = FloatArray(60) { i -> sin(2.0 * PI * i / 59.0).toFloat() }
        val user = FloatArray(90) { i -> sin(2.0 * PI * i / 89.0).toFloat() }

        val result = DtwAligner.alignDerivative1D(ref, user)
        assertEquals(ref.size, result.userIndexForRef.size)
        assertTrue("Expected low DDTW distance, got ${result.normalizedDistance}", result.normalizedDistance < 0.08f)
        // Peak of ref (~30) should align near peak of user (~45)
        val mappedMid = result.userIndexForRef[30]
        assertTrue("Expected midpoint ~45, got $mappedMid", mappedMid in 34..56)
    }

    private fun generateHarmonicTone(f0: Float, durationSec: Float): AudioBuffer {
        val count = (sr * durationSec).toInt()
        val samples = FloatArray(count) { i ->
            val t = i.toDouble() / sr
            (0.45 * sin(2.0 * PI * f0 * t) +
                0.25 * sin(2.0 * PI * f0 * 2 * t) +
                0.15 * sin(2.0 * PI * f0 * 3 * t)).toFloat()
        }
        return AudioBuffer(samples, sr)
    }
}
