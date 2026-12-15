package com.etrisad.zenith.service.neuro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class AcousticWakeAnalyzerTest {

    private fun synthSine(freqHz: Double, amplitude: Double, samples: Int = AcousticWakeDsp.FRAME_SAMPLES): ShortArray {
        val out = ShortArray(samples)
        for (i in 0 until samples) {
            val s = amplitude * sin(2.0 * PI * freqHz * i / AcousticWakeDsp.SAMPLE_RATE)
            out[i] = (s * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    @Test
    fun dspMath_accuratelyMeasuresRmsAndZeroCrossingFrequency() {
        val speechTone = synthSine(freqHz = 440.0, amplitude = 0.5)
        val rms = AcousticWakeDsp.computeRmsNormalized(speechTone)
        val zcr = AcousticWakeDsp.computeZeroCrossingRateHz(speechTone)

        // Sine RMS = amplitude / sqrt(2) ≈ 0.3535
        assertTrue("Expected RMS ~0.35, got $rms", rms in 0.32f..0.38f)
        assertTrue("Expected ZCR ~440 Hz, got $zcr", zcr in 415f..465f)
        assertTrue(AcousticWakeDsp.isVoicedSpeechFrame(rms, zcr, noiseFloor = 0.01f))

        // 50 Hz low-frequency AC hum / thump should NOT pass speech-band ZCR filter
        val lowHum = synthSine(freqHz = 50.0, amplitude = 0.4)
        val humRms = AcousticWakeDsp.computeRmsNormalized(lowHum)
        val humZcr = AcousticWakeDsp.computeZeroCrossingRateHz(lowHum)
        assertFalse(AcousticWakeDsp.isVoicedSpeechFrame(humRms, humZcr, noiseFloor = 0.01f))
    }

    @Test
    fun vocalTracker_rejectsAmbientFanNoiseAndSingleMicTaps() {
        val tracker = VocalPhonationTracker(targetDurationMs = 1_600L, targetBursts = 3)
        // Calibrate quiet room + continuous low-level fan hum
        repeat(30) {
            tracker.processFrame(rms = 0.014f, zcrHz = 900f)
        }
        // Simulate 5 isolated 1-frame percussive taps (50 ms each, separated by silence)
        repeat(5) {
            tracker.processFrame(rms = 0.35f, zcrHz = 500f)
            repeat(4) { tracker.processFrame(rms = 0.010f, zcrHz = 800f) }
        }
        assertEquals(0, tracker.state.distinctBursts)
        assertEquals(0L, tracker.state.voicedDurationMs)
        assertFalse(tracker.state.isCompleted)
    }

    @Test
    fun vocalTracker_completesOnThreeDistinctVoicedSpeechPhrases() {
        val tracker = VocalPhonationTracker(targetDurationMs = 1_200L, targetBursts = 3)
        // Calibrate noise floor (300 ms quiet)
        repeat(6) { tracker.processFrame(rms = 0.010f, zcrHz = 600f) }

        // Speak 3 distinct phrases (each 500 ms = 10 frames), separated by 200 ms pauses (4 frames)
        repeat(3) {
            repeat(10) {
                tracker.processFrame(rms = 0.18f, zcrHz = 520f)
            }
            repeat(4) {
                tracker.processFrame(rms = 0.010f, zcrHz = 500f)
            }
        }

        assertEquals(3, tracker.state.distinctBursts)
        assertTrue("Voiced duration should reach >= 1200ms", tracker.state.voicedDurationMs >= 1_200L)
        assertTrue(tracker.state.isCompleted)
        assertEquals(1.0f, tracker.state.progress, 0.001f)
    }

    @Test
    fun vocalTracker_completesOnContinuousFluentSpeechAndReportsDiagnostics() {
        val tracker = VocalPhonationTracker(targetDurationMs = 1_400L, targetBursts = 3)
        // Calibrate quiet room (200 ms)
        repeat(4) { tracker.processFrame(rms = 0.008f, zcrHz = 600f) }

        // Too-quiet speech produces TOO_QUIET diagnostic hint
        val faint = tracker.processFrame(rms = 0.013f, zcrHz = 480f)
        assertEquals(VocalListenStatus.TOO_QUIET, faint.status)

        // Non-voice low-frequency hum produces NON_VOICE_NOISE diagnostic hint
        val hum = tracker.processFrame(rms = 0.09f, zcrHz = 50f)
        assertEquals(VocalListenStatus.NON_VOICE_NOISE, hum.status)

        // Continuous fluent reading for 1.8s (36 frames @ 50ms) with ZERO pauses must still complete cleanly
        repeat(36) {
            tracker.processFrame(rms = 0.06f, zcrHz = 460f)
        }
        assertTrue("Continuous fluent speech must complete", tracker.state.isCompleted)
        assertEquals(VocalListenStatus.COMPLETED, tracker.state.status)
        assertEquals(3, tracker.state.distinctBursts)
    }

    @Test
    fun breathTracker_countsVerifiedCyclesAcrossAirflowBursts() {
        val tracker = AcousticBreathTracker()
        repeat(6) { tracker.processFrame(rms = 0.008f, zcrHz = 900f) }

        repeat(4) {
            tracker.beginNewCycle()
            // 8 frames (400 ms) of crisp nasal airflow (higher ZCR ~1600 Hz)
            repeat(8) { tracker.processFrame(rms = 0.09f, zcrHz = 1_600f) }
            // Exhale pause
            repeat(6) { tracker.processFrame(rms = 0.008f, zcrHz = 900f) }
        }
        assertEquals(4, tracker.state.verifiedCycles)
    }

    @Test
    fun vocalPromptGenerator_variesBySeedAndEmbedsNameAndDay() {
        val p0 = VocalPromptGenerator.generateMorningPrompt("06:30", "Raka", seed = 0, dayName = "Wednesday")
        val p1 = VocalPromptGenerator.generateMorningPrompt("06:30", "Raka", seed = 1, dayName = "Wednesday")
        assertTrue(p0.contains("Raka"))
        assertTrue(p0.contains("Wednesday"))
        assertTrue(p0.contains("06:30"))
        assertNotEquals(p0, p1)
    }
}
