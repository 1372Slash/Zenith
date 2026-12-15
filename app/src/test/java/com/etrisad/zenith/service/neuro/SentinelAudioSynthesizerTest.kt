package com.etrisad.zenith.service.neuro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class SentinelAudioSynthesizerTest {

    @Test
    fun gatebreaker520HzPulse_hasAccurateFundamentalAndLoomingGrowth() {
        val pcm = SentinelDspMath.generateLoomingPulsePcm(
            durationMs = 1_200,
            isDeviant = false,
            amplitudeScale = 0.85f
        )
        assertTrue(pcm.isNotEmpty())
        assertTrue("Peak must stay below clipping", SentinelDspMath.peakNormalized(pcm) <= 0.96f)

        // Extract left channel RMS in early window (10%..25%) vs late window (75%..90%)
        val frames = pcm.size / 2
        fun windowRms(startFrac: Double, endFrac: Double): Double {
            val s = (frames * startFrac).toInt()
            val e = (frames * endFrac).toInt()
            var sumSq = 0.0
            for (f in s until e) {
                val sample = pcm[f * 2].toDouble() / Short.MAX_VALUE
                sumSq += sample * sample
            }
            return kotlin.math.sqrt(sumSq / (e - s).coerceAtLeast(1))
        }
        val earlyRms = windowRms(0.10, 0.25)
        val lateRms = windowRms(0.75, 0.90)
        assertTrue("Looming pulse must rise strongly ($earlyRms -> $lateRms)", lateRms > earlyRms * 2.2)

        // Estimate frequency in the first 0.2s via positive-going zero-crossings (~520 Hz + small glide)
        val startFrame = (SentinelDspMath.SAMPLE_RATE * 0.05).toInt()
        val endFrame = (SentinelDspMath.SAMPLE_RATE * 0.25).toInt()
        var crossings = 0
        for (f in startFrame + 1 until endFrame) {
            if (pcm[(f - 1) * 2] <= 0 && pcm[f * 2] > 0) crossings++
        }
        val estFreqHz = crossings / 0.20
        assertTrue("Expected ~520-535 Hz, got $estFreqHz Hz", estFreqHz in 495.0..560.0)
    }

    @Test
    fun oddballDelay_isStochasticAndShrinksWithEscalation() {
        val rng = Random(1234)
        val level0 = List(20) { SentinelDspMath.computeNextOddballDelayMs(rng, escalationLevel = 0) }
        val level6 = List(20) { SentinelDspMath.computeNextOddballDelayMs(rng, escalationLevel = 6) }

        assertTrue("Aperiodic jitter must produce multiple distinct gaps", level0.toSet().size > 5)
        assertTrue("Escalated gaps should average shorter", level6.average() < level0.average())
    }

    @Test
    fun melodicBarAndCrossfade_produceSmoothNonClippingAudio() {
        val gate = SentinelDspMath.generateLoomingPulsePcm(durationMs = 1_000, amplitudeScale = 0.85f)
        val melodic = SentinelDspMath.generateMelodicBarPcm(bpm = 110, amplitudeScale = 0.72f)
        val faded = SentinelDspMath.crossfadeStereoTailToHead(
            from = gate,
            to = melodic,
            overlapFrames = SentinelDspMath.SAMPLE_RATE / 8
        )
        assertEquals(melodic.size, faded.size)
        assertTrue(SentinelDspMath.peakNormalized(melodic) in 0.25f..0.92f)
        assertTrue(SentinelDspMath.peakNormalized(faded) <= 0.96f)
    }

    @Test
    fun preWakePrimer_hasSmoothBellEnvelopeWithZeroEdges() {
        val primer = SentinelDspMath.generatePreWakePrimerPcm(durationMs = 4_000, amplitudeScale = 0.30f)
        assertEquals(0, primer.first().toInt())
        assertTrue(abs(primer.last().toInt()) <= 2)
        assertTrue("Primer should remain gentle", SentinelDspMath.peakNormalized(primer) in 0.15f..0.35f)
    }

    @Test
    fun sentinelVoicePlanner_rotatesVoiceProfilesAndIncludesOwnName() {
        val spec0 = SentinelVoicePlanner.voiceSpecForStep(0)
        val spec1 = SentinelVoicePlanner.voiceSpecForStep(1)
        val spec2 = SentinelVoicePlanner.voiceSpecForStep(2)
        assertNotEquals(spec0.pitch, spec1.pitch)
        assertNotEquals(spec1.voiceIndexOffset, spec2.voiceIndexOffset)

        val p0 = SentinelVoicePlanner.buildPrompt(0, "Nadia", "06:30", "Tuesday")
        val p1 = SentinelVoicePlanner.buildPrompt(1, "Nadia", "06:30", "Tuesday")
        assertTrue(p0.contains("Nadia"))
        assertTrue(p1.contains("Nadia"))
        assertNotEquals(p0, p1)

        val unnamed = SentinelVoicePlanner.buildPrompt(0, "   ", "06:30", "Tuesday")
        assertFalse(unnamed.contains("  "))
        assertTrue(unnamed.contains("06:30"))
    }

    @Test
    fun alignedBufferSize_isAlwaysPositiveAndDivisibleByStereoFrameSize() {
        val sampleMinBuffers = listOf(-2, -1, 0, 512, 3584, 7056, 8192, 11025, 15003, 22050, 32768)
        for (minBuf in sampleMinBuffers) {
            val aligned = SentinelDspMath.computeAlignedBufferSizeBytes(minBuf)
            assertTrue("Buffer must be >= 16384 for minBuf=$minBuf, got $aligned", aligned >= 16_384)
            if (minBuf > 0) {
                assertTrue("Buffer must be >= 2*minBuf ($minBuf), got $aligned", aligned >= minBuf * 2)
            }
            assertEquals(
                "Buffer $aligned for minBuf=$minBuf MUST be divisible by 4-byte stereo 16-bit frame size",
                0,
                aligned % SentinelDspMath.FRAME_SIZE_BYTES
            )
        }
    }

    @Test
    fun fadeOutStereoChunk_tapersSmoothlyToZero() {
        val pcm = SentinelDspMath.generateLoomingPulsePcm(durationMs = 1_000, amplitudeScale = 0.85f)
        val faded = SentinelDspMath.fadeOutStereoChunk(pcm, offset = pcm.size / 2, count = 4096)
        assertEquals(4096, faded.size)
        assertTrue("End of faded chunk should taper near zero", abs(faded.last().toInt()) < 40)
    }

    @Test
    fun loomingHaptics_hasMonotonicallyRisingAmplitudes() {
        val wf = LoomingHapticsPattern.buildLoomingPulse(isDeviant = false, random = Random(7))
        assertEquals(wf.timings.size, wf.amplitudes.size)
        // Skip index 0 (initial 0 delay/amplitude)
        for (i in 2 until wf.amplitudes.size) {
            assertTrue(wf.amplitudes[i] > wf.amplitudes[i - 1])
        }
        assertEquals(255, wf.amplitudes.last())
    }
}
