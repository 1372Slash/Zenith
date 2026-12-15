package com.etrisad.zenith.service.neuro

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.random.Random

/**
 * Pure Kotlin generator for Auditory-Looming-aligned aperiodic haptic waveforms.
 */
object LoomingHapticsPattern {
    data class Waveform(
        val timings: LongArray,
        val amplitudes: IntArray
    )

    /**
     * Produces a rising-amplitude looming tactile pulse (45 -> 110 -> 185 -> 255)
     * with slight stochastic duration jitter to resist somatosensory habituation.
     */
    fun buildLoomingPulse(
        isDeviant: Boolean = false,
        random: Random = Random.Default
    ): Waveform {
        val jitter = random.nextLong(-25L, 35L)
        return if (isDeviant) {
            // Double-tap tactile oddball followed by sharp crest
            Waveform(
                timings = longArrayOf(0L, 120L, 70L, 160L, 70L, (260L + jitter).coerceAtLeast(180L)),
                amplitudes = intArrayOf(0, 90, 0, 175, 0, 255)
            )
        } else {
            Waveform(
                timings = longArrayOf(
                    0L,
                    (140L + jitter).coerceAtLeast(90L),
                    170L,
                    210L,
                    (280L + jitter).coerceAtLeast(180L)
                ),
                amplitudes = intArrayOf(0, 48, 112, 188, 255)
            )
        }
    }

    /** Crisp haptic tick for Locus Coeruleus Arousal Breath inhale/exhale pacing. */
    fun buildBreathCue(isInhale: Boolean): Waveform = if (isInhale) {
        Waveform(
            timings = longArrayOf(0L, 180L, 220L, 260L),
            amplitudes = intArrayOf(0, 60, 125, 195)
        )
    } else {
        Waveform(
            timings = longArrayOf(0L, 90L),
            amplitudes = intArrayOf(0, 110)
        )
    }
}

class LoomingHapticsEngine(context: Context) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun triggerLoomingPulse(isDeviant: Boolean = false) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val wf = LoomingHapticsPattern.buildLoomingPulse(isDeviant)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(wf.timings, wf.amplitudes, -1))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(wf.timings, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(wf.timings, -1)
            }
        } catch (_: Exception) { }
    }

    fun triggerBreathCue(isInhale: Boolean) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val wf = LoomingHapticsPattern.buildBreathCue(isInhale)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(wf.timings, wf.amplitudes, -1))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(if (isInhale) 160L else 70L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) { }
    }

    fun cancel() {
        try { vibrator?.cancel() } catch (_: Exception) { }
    }
}
