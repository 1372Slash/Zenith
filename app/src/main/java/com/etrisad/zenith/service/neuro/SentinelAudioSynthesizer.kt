package com.etrisad.zenith.service.neuro

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure Kotlin DSP math for the Sentinel Neuro-Wake Acoustic Engine.
 * Kept Android-free so every waveform, envelope, alignment check, and oddball schedule is 100% unit-testable.
 */
object SentinelDspMath {
    const val SAMPLE_RATE = 44_100
    const val CHANNEL_COUNT = 2
    const val BYTES_PER_SAMPLE = 2 // PCM 16-bit
    const val FRAME_SIZE_BYTES = CHANNEL_COUNT * BYTES_PER_SAMPLE // 4 bytes per stereo frame
    const val FUNDAMENTAL_520_HZ = 520.0
    const val DEVIANT_ODDBALL_HZ = 659.25 // E5 deviant to elicit Mismatch Negativity (MMN)
    const val MELODIC_BPM = 110

    // C5 major pentatonic frequencies anchored near 520 Hz (McFarlane et al. 2020, PLOS ONE)
    val MELODIC_SCALE_HZ = doubleArrayOf(
        523.25, // C5
        587.33, // D5
        659.25, // E5
        783.99, // G5
        880.00  // A5
    )

    // Uplifting rhythmic 8-note motif (110 BPM)
    private val MELODIC_PATTERN = intArrayOf(0, 2, 3, 2, 4, 3, 2, 0)

    /**
     * Computes an Android AudioTrack-safe buffer size in bytes that is ALWAYS:
     * 1. Positive and >= [minBufferBytes] * 2 (when [minBufferBytes] > 0)
     * 2. >= 16,384 bytes (~93 ms stereo @ 44.1 kHz) to avoid underruns
     * 3. Strictly aligned to [FRAME_SIZE_BYTES] (4 bytes) so AudioTrack.Builder never throws
     *    IllegalArgumentException("Invalid audio buffer size.").
     */
    fun computeAlignedBufferSizeBytes(minBufferBytes: Int): Int {
        val safeMin = if (minBufferBytes > 0) minBufferBytes * 2 else 16_384
        val raw = maxOf(safeMin, 16_384)
        return ((raw + FRAME_SIZE_BYTES - 1) / FRAME_SIZE_BYTES) * FRAME_SIZE_BYTES
    }

    /**
     * Band-limited 520 Hz square wave (odd harmonics 1, 3, 5) with soft saturation.
     * Preserves NFPA-72 / Bruck & Thomas low-frequency arousal profile without harsh speaker clipping.
     */
    fun bandLimitedSquareSample(phaseRad: Double): Double {
        val raw = sin(phaseRad) +
            (1.0 / 3.0) * sin(3.0 * phaseRad) +
            (1.0 / 5.0) * sin(5.0 * phaseRad)
        return tanh(raw * 1.15)
    }

    /**
     * Auditory Looming Envelope (Bach, Neuhoff, Seifritz et al. 2008, Cerebral Cortex):
     * Rising exponential intensity mimics an approaching stimulus, engaging amygdala alerting reflex.
     * Applies smooth 15 ms attack and 20 ms release cosine tapers to prevent acoustic clicks.
     */
    fun loomingEnvelope(
        sampleIndex: Int,
        totalSamples: Int,
        sampleRate: Int = SAMPLE_RATE
    ): Double {
        if (totalSamples <= 1) return 0.0
        val t = (sampleIndex.toDouble() / (totalSamples - 1)).coerceIn(0.0, 1.0)
        val loomingCurve = 0.14 + 0.86 * t.pow(2.2)

        val attackSamples = (sampleRate * 0.015).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.020).toInt().coerceAtLeast(1)

        val fadeIn = if (sampleIndex < attackSamples) {
            0.5 * (1.0 - cos(PI * sampleIndex.toDouble() / attackSamples))
        } else 1.0

        val remaining = totalSamples - 1 - sampleIndex
        val fadeOut = if (remaining < releaseSamples) {
            0.5 * (1.0 - cos(PI * remaining.toDouble() / releaseSamples))
        } else 1.0

        return (loomingCurve * fadeIn * fadeOut).coerceIn(0.0, 1.0)
    }

    /**
     * Stochastic aperiodic delay between pulses to prevent thalamic sensory habituation.
     */
    fun computeNextOddballDelayMs(
        random: Random = Random.Default,
        escalationLevel: Int = 0
    ): Long {
        val clampedLevel = escalationLevel.coerceIn(0, 6)
        val minMs = (420 - clampedLevel * 35).coerceAtLeast(200)
        val maxMs = (960 - clampedLevel * 65).coerceAtLeast(480)
        return random.nextLong(minMs.toLong(), maxMs.toLong() + 1L)
    }

    /**
     * Decides whether the next pulse should be an MMN Oddball Deviant.
     * Fires roughly every 4–6 pulses with stochastic variation.
     */
    fun isOddballDeviant(pulseIndex: Int, random: Random = Random.Default): Boolean {
        if (pulseIndex <= 1) return false
        return pulseIndex % 5 == 0 || random.nextFloat() < 0.18f
    }

    /**
     * Generates stereo interleaved 16-bit PCM for a single 520 Hz Looming Gatebreaker pulse.
     * Oddball deviants introduce a subtle frequency shift (E5) and stereo sweep to trigger MMN.
     */
    fun generateLoomingPulsePcm(
        durationMs: Int = 1_550,
        isDeviant: Boolean = false,
        amplitudeScale: Float = 0.85f,
        panDirection: Float = 0f,
        sampleRate: Int = SAMPLE_RATE
    ): ShortArray {
        val frames = ((durationMs / 1000.0) * sampleRate).roundToInt().coerceAtLeast(sampleRate / 10)
        val out = ShortArray(frames * 2)
        val startFreq = if (isDeviant) DEVIANT_ODDBALL_HZ else FUNDAMENTAL_520_HZ
        // Subtle rising Doppler shift (+3.5% pitch glide) enhances auditory looming perception
        val endFreq = startFreq * if (isDeviant) 1.05 else 1.035
        val gain = amplitudeScale.coerceIn(0f, 0.95f).toDouble()

        var phase = 0.0
        for (i in 0 until frames) {
            val progress = i.toDouble() / (frames - 1).coerceAtLeast(1)
            val instFreq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * instFreq / sampleRate

            val env = loomingEnvelope(i, frames, sampleRate)
            val wave = bandLimitedSquareSample(phase)
            val sample = wave * env * gain

            // Subtle stereo spatial sweep on oddball deviants
            val pan = if (isDeviant) {
                (panDirection.coerceIn(-1f, 1f) * (progress * 2.0 - 1.0) * 0.45).coerceIn(-0.6, 0.6)
            } else 0.0
            val leftGain = ((1.0 - pan) * 0.5 + 0.5).coerceIn(0.35, 1.0)
            val rightGain = ((1.0 + pan) * 0.5 + 0.5).coerceIn(0.35, 1.0)

            out[i * 2] = (sample * leftGain * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2 + 1] = (sample * rightGain * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Generates stereo interleaved 16-bit PCM for one bar (8 beats at 110 BPM) of the
     * Melodic Inertia-Clearer motif (McFarlane et al. 2020, PLOS ONE).
     */
    fun generateMelodicBarPcm(
        bpm: Int = MELODIC_BPM,
        amplitudeScale: Float = 0.72f,
        variationStep: Int = 0,
        sampleRate: Int = SAMPLE_RATE
    ): ShortArray {
        val beatDurationSec = 60.0 / bpm.coerceIn(80, 140)
        val noteFrames = (beatDurationSec * 0.5 * sampleRate).roundToInt().coerceAtLeast(1)
        val totalFrames = noteFrames * MELODIC_PATTERN.size
        val out = ShortArray(totalFrames * 2)
        val gain = amplitudeScale.coerceIn(0f, 0.90f).toDouble()

        val transposeOffset = if (variationStep % 2 == 1) 1 else 0
        for (noteIdx in MELODIC_PATTERN.indices) {
            val scaleIndex = (MELODIC_PATTERN[noteIdx] + transposeOffset) % MELODIC_SCALE_HZ.size
            val freq = MELODIC_SCALE_HZ[scaleIndex]
            val bassFreq = freq * 0.5

            val attackFrames = (sampleRate * 0.018).toInt().coerceAtLeast(1)
            val startOffset = noteIdx * noteFrames
            for (i in 0 until noteFrames) {
                val t = i.toDouble() / sampleRate
                val norm = i.toDouble() / noteFrames
                val attack = if (i < attackFrames) {
                    0.5 * (1.0 - cos(PI * i.toDouble() / attackFrames))
                } else 1.0
                val decay = (1.0 - norm).pow(1.35) * 0.85 + 0.15
                val tailFade = if (noteFrames - 1 - i < attackFrames) {
                    0.5 * (1.0 - cos(PI * (noteFrames - 1 - i).toDouble() / attackFrames))
                } else 1.0

                val melody = 0.65 * sin(2.0 * PI * freq * t) +
                    0.22 * sin(2.0 * PI * (freq * 2.0) * t) +
                    0.18 * sin(2.0 * PI * bassFreq * t)

                val valScaled = tanh(melody) * attack * decay * tailFade * gain
                val pcm = (valScaled * Short.MAX_VALUE).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

                val frameIdx = (startOffset + i) * 2
                out[frameIdx] = pcm
                out[frameIdx + 1] = pcm
            }
        }
        return out
    }

    /**
     * Generates a gentle 8-second Pre-Wake Light-Sleep Primer (Sundelin et al. 2024):
     * Soft warm harmonic swell to nudge sleeper from N3 slow-wave sleep toward lighter N1/N2.
     */
    fun generatePreWakePrimerPcm(
        durationMs: Int = 8_000,
        amplitudeScale: Float = 0.30f,
        sampleRate: Int = SAMPLE_RATE
    ): ShortArray {
        val frames = ((durationMs / 1000.0) * sampleRate).roundToInt().coerceAtLeast(sampleRate)
        val out = ShortArray(frames * 2)
        val gain = amplitudeScale.coerceIn(0f, 0.50f).toDouble()
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / (frames - 1)
            val env = sin(PI * progress).pow(2.0)
            val shimmer = 0.8 + 0.2 * sin(2.0 * PI * 0.5 * t)
            val wave = (0.65 * sin(2.0 * PI * 523.25 * t) + 0.35 * sin(2.0 * PI * 392.0 * t)) * shimmer
            val pcm = (wave * env * gain * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2] = pcm
            out[i * 2 + 1] = pcm
        }
        return out
    }

    /**
     * Linearly crossfades the tail of [from] into the head of [to] over [overlapFrames] stereo frames.
     * Prevents audio clicks/pops when transitioning from Gatebreaker to Melodic Clearer.
     */
    fun crossfadeStereoTailToHead(
        from: ShortArray,
        to: ShortArray,
        overlapFrames: Int
    ): ShortArray {
        val safeOverlap = overlapFrames
            .coerceAtMost(from.size / 2)
            .coerceAtMost(to.size / 2)
            .coerceAtLeast(0)
        if (safeOverlap == 0) return to.copyOf()

        val result = to.copyOf()
        val fromStartFrame = (from.size / 2) - safeOverlap
        for (f in 0 until safeOverlap) {
            val alpha = f.toDouble() / safeOverlap.coerceAtLeast(1)
            val inv = 1.0 - alpha
            val fromIdx = (fromStartFrame + f) * 2
            val toIdx = f * 2
            result[toIdx] = (from[fromIdx] * inv + to[toIdx] * alpha).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            result[toIdx + 1] = (from[fromIdx + 1] * inv + to[toIdx + 1] * alpha).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return result
    }

    /** Applies a short cosine fade-out on a chunk slice to make mid-pulse mode switches click-free. */
    fun fadeOutStereoChunk(pcm: ShortArray, offset: Int, count: Int): ShortArray {
        val safeCount = count.coerceAtMost(pcm.size - offset).coerceAtLeast(0)
        val out = ShortArray(safeCount)
        val frames = safeCount / 2
        for (f in 0 until frames) {
            val factor = 0.5 * (1.0 + cos(PI * f.toDouble() / frames.coerceAtLeast(1)))
            out[f * 2] = (pcm[offset + f * 2] * factor).roundToInt().toShort()
            out[f * 2 + 1] = (pcm[offset + f * 2 + 1] * factor).roundToInt().toShort()
        }
        return out
    }

    /** Peak absolute amplitude normalized to [0f, 1f], useful for unit tests. */
    fun peakNormalized(pcm: ShortArray): Float {
        var maxAbs = 0
        for (s in pcm) {
            val a = abs(s.toInt())
            if (a > maxAbs) maxAbs = a
        }
        return maxAbs.toFloat() / Short.MAX_VALUE.toFloat()
    }
}

enum class SentinelAudioMode {
    GATEBREAKER_520HZ,
    MELODIC_INERTIA_CLEARER,
    PRE_WAKE_PRIMER
}

/**
 * Real-time Android AudioTrack playback controller for Sentinel Neuro-Wake.
 */
class SentinelAudioSynthesizer(
    private val scope: CoroutineScope
) {
    private var audioTrack: AudioTrack? = null
    private var playbackJob: Job? = null

    @Volatile
    var currentMode: SentinelAudioMode = SentinelAudioMode.GATEBREAKER_520HZ
        private set

    @Volatile
    private var targetGain: Float = 0.85f

    @Volatile
    private var duckMultiplier: Float = 1.0f

    @Volatile
    private var escalationLevel: Int = 0

    @Volatile
    private var isRunning: Boolean = false

    @Volatile
    private var pendingCrossfadeFromGatebreaker: Boolean = false

    fun start(
        mode: SentinelAudioMode = SentinelAudioMode.GATEBREAKER_520HZ,
        volume: Float = 0.9f,
        gradualRampSeconds: Int = 0,
        onPulseFired: ((isDeviant: Boolean, escalation: Int) -> Unit)? = null,
        onPrimerCompleted: (() -> Unit)? = null,
        onAudioError: ((Throwable) -> Unit)? = null
    ) {
        stop()
        currentMode = mode
        targetGain = volume.coerceIn(0.15f, 0.95f)
        duckMultiplier = 1.0f
        escalationLevel = 0
        pendingCrossfadeFromGatebreaker = false
        isRunning = true

        playbackJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioTrack.getMinBufferSize(
                SentinelDspMath.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSizeBytes = SentinelDspMath.computeAlignedBufferSizeBytes(minBuf)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SentinelDspMath.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to build AudioTrack (bufferSizeBytes=$bufferSizeBytes)", e)
                isRunning = false
                onAudioError?.invoke(e)
                return@launch
            }

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                val err = IllegalStateException("AudioTrack not initialized (state=${track.state})")
                Log.e(TAG, err.message ?: "AudioTrack uninitialized")
                releaseTrack(track)
                isRunning = false
                onAudioError?.invoke(err)
                return@launch
            }

            audioTrack = track
            try {
                track.setVolume(1.0f)
                track.play()
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to start AudioTrack playback", e)
                releaseTrack(track)
                isRunning = false
                onAudioError?.invoke(e)
                return@launch
            }

            if (mode == SentinelAudioMode.PRE_WAKE_PRIMER) {
                val primerPcm = SentinelDspMath.generatePreWakePrimerPcm(
                    durationMs = 8_000,
                    amplitudeScale = (targetGain * 0.35f).coerceIn(0.15f, 0.38f)
                )
                writeChunked(track, primerPcm, expectedMode = SentinelAudioMode.PRE_WAKE_PRIMER)
                delay(350)
                stop()
                onPrimerCompleted?.invoke()
                return@launch
            }

            val startTimeMs = System.currentTimeMillis()
            val rng = Random(startTimeMs)
            var pulseIndex = 0
            var melodicVariation = 0
            var lastGatebreakerPcm: ShortArray? = null

            while (isActive && isRunning) {
                val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt()
                val rampFactor = if (gradualRampSeconds > 0 && elapsedSec < gradualRampSeconds) {
                    (0.28f + 0.72f * (elapsedSec.toFloat() / gradualRampSeconds.toFloat())).coerceIn(0.28f, 1.0f)
                } else 1.0f
                val effectiveGain = (targetGain * rampFactor * duckMultiplier).coerceIn(0.12f, 0.95f)

                when (currentMode) {
                    SentinelAudioMode.GATEBREAKER_520HZ -> {
                        pulseIndex++
                        escalationLevel = (elapsedSec / 12).coerceIn(0, 6)
                        val isDeviant = SentinelDspMath.isOddballDeviant(pulseIndex, rng)
                        val durationMs = (1_400 + rng.nextInt(550) - escalationLevel * 50).coerceIn(1_050, 2_100)
                        val panDir = if (rng.nextBoolean()) 1f else -1f
                        val pcm = SentinelDspMath.generateLoomingPulsePcm(
                            durationMs = durationMs,
                            isDeviant = isDeviant,
                            amplitudeScale = effectiveGain,
                            panDirection = panDir
                        )
                        lastGatebreakerPcm = pcm
                        onPulseFired?.invoke(isDeviant, escalationLevel)
                        writeChunked(track, pcm, expectedMode = SentinelAudioMode.GATEBREAKER_520HZ)
                        if (!isActive || !isRunning) break
                        if (currentMode == SentinelAudioMode.GATEBREAKER_520HZ) {
                            val gapMs = SentinelDspMath.computeNextOddballDelayMs(rng, escalationLevel)
                            writeSilenceMs(track, gapMs)
                        }
                    }

                    SentinelAudioMode.MELODIC_INERTIA_CLEARER -> {
                        var barPcm = SentinelDspMath.generateMelodicBarPcm(
                            bpm = SentinelDspMath.MELODIC_BPM,
                            amplitudeScale = (effectiveGain * 0.82f).coerceIn(0.14f, 0.85f),
                            variationStep = melodicVariation++
                        )
                        if (pendingCrossfadeFromGatebreaker && lastGatebreakerPcm != null) {
                            barPcm = SentinelDspMath.crossfadeStereoTailToHead(
                                from = lastGatebreakerPcm!!,
                                to = barPcm,
                                overlapFrames = SentinelDspMath.SAMPLE_RATE / 4
                            )
                            pendingCrossfadeFromGatebreaker = false
                        }
                        writeChunked(track, barPcm, expectedMode = SentinelAudioMode.MELODIC_INERTIA_CLEARER)
                    }

                    SentinelAudioMode.PRE_WAKE_PRIMER -> break
                }
            }
            releaseTrack(track)
        }
    }

    /** Transitions seamlessly from 520 Hz Gatebreaker to 110 BPM Melodic Inertia-Clearer upon pickup. */
    fun transitionToMelodicClearer() {
        if (currentMode == SentinelAudioMode.GATEBREAKER_520HZ) {
            pendingCrossfadeFromGatebreaker = true
            currentMode = SentinelAudioMode.MELODIC_INERTIA_CLEARER
        }
    }

    /** Re-escalates back to 520 Hz Looming Gatebreaker if user drops phone or exhibits severe sleep inertia. */
    fun reEscalateToGatebreaker() {
        escalationLevel = (escalationLevel + 2).coerceAtMost(6)
        currentMode = SentinelAudioMode.GATEBREAKER_520HZ
    }

    fun setDucking(ducked: Boolean, deepMicDuck: Boolean = false) {
        duckMultiplier = when {
            ducked && deepMicDuck -> 0.04f
            ducked -> 0.25f
            else -> 1.0f
        }
        try {
            audioTrack?.setVolume(
                when {
                    ducked && deepMicDuck -> 0.04f
                    ducked -> 0.30f
                    else -> 1.0f
                }
            )
        } catch (_: Exception) { }
    }

    private fun writeChunked(
        track: AudioTrack,
        pcm: ShortArray,
        expectedMode: SentinelAudioMode
    ) {
        // 4096 shorts = 2048 stereo frames ≈ 46 ms per chunk -> responsive mode switch & stop
        val chunkSize = 4096
        var offset = 0
        while (offset < pcm.size && isRunning) {
            val count = (pcm.size - offset).coerceAtMost(chunkSize)
            if (currentMode != expectedMode) {
                // Smooth 46 ms fade-out before switching modes so there's zero click
                val tail = SentinelDspMath.fadeOutStereoChunk(pcm, offset, count)
                try {
                    track.write(tail, 0, tail.size, AudioTrack.WRITE_BLOCKING)
                } catch (_: Exception) { }
                return
            }
            try {
                val written = track.write(pcm, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    Log.w(TAG, "AudioTrack.write returned error code $written")
                    break
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack.write interrupted", e)
                break
            }
            offset += count
        }
    }

    private fun writeSilenceMs(track: AudioTrack, durationMs: Long) {
        val totalShorts = ((durationMs / 1000.0) * SentinelDspMath.SAMPLE_RATE).roundToInt().coerceAtLeast(0) * 2
        val zeros = ShortArray(4096)
        var remaining = totalShorts
        while (remaining > 0 && isRunning && currentMode == SentinelAudioMode.GATEBREAKER_520HZ) {
            val count = remaining.coerceAtMost(zeros.size)
            try {
                val written = track.write(zeros, 0, count, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
            } catch (_: Exception) {
                break
            }
            remaining -= count
        }
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
                track.stop()
            }
        } catch (_: Exception) { }
        try { track.release() } catch (_: Exception) { }
        if (audioTrack === track) audioTrack = null
    }

    fun stop() {
        isRunning = false
        // Pause/flush track BEFORE cancelling job so WRITE_BLOCKING unblocks immediately
        val track = audioTrack
        audioTrack = null
        releaseTrack(track)
        playbackJob?.cancel()
        playbackJob = null
    }

    companion object {
        private const val TAG = "SentinelAudio"
    }
}
