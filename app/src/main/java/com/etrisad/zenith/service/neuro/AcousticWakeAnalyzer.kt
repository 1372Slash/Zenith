package com.etrisad.zenith.service.neuro

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.sqrt

/**
 * Pure Kotlin offline acoustic DSP math for:
 * 1. Speak Aloud / Vocal Awakening (Beihang Univ., 2025 Ergonomics): verifies genuine voiced human speech
 *    (phonation energy + speech-band zero-crossing rate + sustained syllables) across any language.
 * 2. Locus Coeruleus Acoustic Breath Verification (Yackle et al. 2017; Balban et al. 2023):
 *    tracks live microphone airflow/breath energy to verify active energizing respiration.
 */
object AcousticWakeDsp {
    const val SAMPLE_RATE = 16_000
    const val FRAME_MS = 50
    const val FRAME_SAMPLES = (SAMPLE_RATE * FRAME_MS) / 1000 // 800 samples per 50 ms frame

    fun computeRmsNormalized(pcm: ShortArray, count: Int = pcm.size): Float {
        val n = count.coerceAtMost(pcm.size).coerceAtLeast(0)
        if (n == 0) return 0f
        var sumSq = 0.0
        for (i in 0 until n) {
            val s = pcm[i].toDouble() / Short.MAX_VALUE.toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / n).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Estimates effective zero-crossing frequency in Hz.
     * Human voiced speech typically falls in ~95..3200 Hz; breath airflow exhibits broadband ZCR >= 250 Hz.
     */
    fun computeZeroCrossingRateHz(
        pcm: ShortArray,
        count: Int = pcm.size,
        sampleRate: Int = SAMPLE_RATE
    ): Float {
        val n = count.coerceAtMost(pcm.size).coerceAtLeast(0)
        if (n < 2) return 0f
        var crossings = 0
        for (i in 1 until n) {
            val prev = pcm[i - 1].toInt()
            val curr = pcm[i].toInt()
            if ((prev >= 0 && curr < 0) || (prev < 0 && curr >= 0)) {
                crossings++
            }
        }
        val durationSec = n.toFloat() / sampleRate.toFloat()
        return (crossings / (2f * durationSec)).coerceAtLeast(0f)
    }

    fun speechEnergyThreshold(noiseFloor: Float): Float =
        maxOf(noiseFloor * 2.1f, 0.018f)

    fun isVoicedSpeechFrame(
        rms: Float,
        zcrHz: Float,
        noiseFloor: Float
    ): Boolean {
        return rms >= speechEnergyThreshold(noiseFloor) && zcrHz in 95f..3_200f
    }

    fun isBreathAirflowFrame(
        rms: Float,
        zcrHz: Float,
        noiseFloor: Float
    ): Boolean {
        val energyThreshold = maxOf(noiseFloor * 1.65f, 0.014f)
        return rms >= energyThreshold && zcrHz in 250f..5_800f
    }
}

object VocalPromptGenerator {
    /**
     * Generates a fresh morning orientation sentence so the sleeper engages language + temporal orientation.
     */
    fun generateMorningPrompt(
        alarmTime: String,
        userName: String = "",
        seed: Int = 0,
        dayName: String = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    ): String {
        val cleanName = userName.trim()
        val prefix = if (cleanName.isNotEmpty()) "I am $cleanName. " else ""
        return when (kotlin.math.abs(seed) % 4) {
            0 -> "${prefix}Today is $dayName, it is $alarmTime, and I am fully awake."
            1 -> "${prefix}Good morning, today is $dayName. My mind is clear and I am getting up now."
            2 -> "${prefix}It is $dayName morning at $alarmTime. I am upright, alert, and ready to start my day."
            else -> "${prefix}I hear my alarm on $dayName morning. Sleep inertia is gone and I am awake."
        }
    }
}

enum class VocalListenStatus(val userHint: String) {
    CALIBRATING("Listening — calibrating microphone..."),
    LISTENING_QUIET("Mic is listening — read the phrase aloud"),
    TOO_QUIET("Hearing you faintly — speak a bit louder"),
    NON_VOICE_NOISE("Background noise — speak clearly into the mic"),
    VOICE_DETECTED("Hearing your voice — keep reading"),
    COMPLETED("Voice verified!")
}

data class VocalPhonationState(
    val voicedDurationMs: Long = 0L,
    val targetDurationMs: Long = 1_400L,
    val distinctBursts: Int = 0,
    val targetBursts: Int = 3,
    val liveEnergy01: Float = 0f,
    val isVoiceActive: Boolean = false,
    val status: VocalListenStatus = VocalListenStatus.CALIBRATING,
    val isCompleted: Boolean = false
) {
    val progress: Float
        get() {
            val durFrac = (voicedDurationMs.toFloat() / targetDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val burstFrac = (distinctBursts.toFloat() / targetBursts.coerceAtLeast(1)).coerceIn(0f, 1f)
            return ((durFrac * 0.65f) + (burstFrac * 0.35f)).coerceIn(0f, 1f)
        }
}

/**
 * Pure Kotlin state machine that tracks genuine voiced speech (both fluent continuous reading
 * and paused word-by-word reading), provides real-time user-facing diagnostics, and rejects
 * steady ambient hum (fans/AC) and brief single mic taps.
 */
class VocalPhonationTracker(
    private val targetDurationMs: Long = 1_400L,
    private val targetBursts: Int = 3
) {
    var state: VocalPhonationState = VocalPhonationState(
        targetDurationMs = targetDurationMs,
        targetBursts = targetBursts
    )
        private set

    private var noiseFloor = 0.008f
    private var calibratedFrames = 0
    private var currentBurstMs = 0L
    private var burstCounted = false
    private var silentGapMs = 0L

    fun processFrame(rms: Float, zcrHz: Float, frameMs: Long = AcousticWakeDsp.FRAME_MS.toLong()): VocalPhonationState {
        if (state.isCompleted) return state

        // Quick 200 ms calibration (4 frames) capped at 0.025f so initial speaker bleed cannot poison the threshold
        if (calibratedFrames < 4) {
            val capped = rms.coerceAtMost(0.025f)
            noiseFloor = (noiseFloor * 0.6f + capped * 0.4f).coerceIn(0.004f, 0.025f)
            calibratedFrames++
        } else if (rms < noiseFloor * 1.35f) {
            noiseFloor = (noiseFloor * 0.94f + rms * 0.06f).coerceIn(0.004f, 0.025f)
        }

        val threshold = AcousticWakeDsp.speechEnergyThreshold(noiseFloor)
        val inSpeechBand = zcrHz in 95f..3_200f
        val voiced = rms >= threshold && inSpeechBand
        val faintVoice = !voiced && rms >= maxOf(noiseFloor * 1.4f, 0.011f) && inSpeechBand
        val nonVoiceNoise = !voiced && rms >= threshold && !inSpeechBand

        var voicedDuration = state.voicedDurationMs
        var bursts = state.distinctBursts

        if (voiced) {
            silentGapMs = 0L
            currentBurstMs += frameMs
            // Count voiced time after >= 100 ms (rejects single 50 ms percussive mic taps)
            if (currentBurstMs >= 100L) {
                voicedDuration += frameMs
                if (!burstCounted && currentBurstMs >= 150L) {
                    bursts++
                    burstCounted = true
                } else if (burstCounted && currentBurstMs >= 550L) {
                    // Fluent continuous reading without long dead pauses still advances phrase chunks every ~550 ms
                    bursts++
                    currentBurstMs = 150L
                }
            }
        } else {
            silentGapMs += frameMs
            // Reset burst detector after a natural 60 ms inter-word dip
            if (silentGapMs >= 60L) {
                currentBurstMs = 0L
                burstCounted = false
            }
        }

        val completed = voicedDuration >= targetDurationMs && bursts >= targetBursts
        val status = when {
            completed -> VocalListenStatus.COMPLETED
            voiced -> VocalListenStatus.VOICE_DETECTED
            faintVoice -> VocalListenStatus.TOO_QUIET
            nonVoiceNoise -> VocalListenStatus.NON_VOICE_NOISE
            calibratedFrames < 4 -> VocalListenStatus.CALIBRATING
            else -> VocalListenStatus.LISTENING_QUIET
        }

        // Responsive visual meter scaled to normal morning speech RMS (~0.01..0.12)
        val visualLevel = ((rms - noiseFloor * 0.6f) / maxOf(threshold * 2.8f, 0.08f)).coerceIn(0f, 1f)
        state = state.copy(
            voicedDurationMs = voicedDuration,
            distinctBursts = bursts.coerceAtMost(targetBursts),
            liveEnergy01 = visualLevel,
            isVoiceActive = voiced,
            status = status,
            isCompleted = completed
        )
        return state
    }
}

data class AcousticBreathState(
    val liveAirflow01: Float = 0f,
    val breathActive: Boolean = false,
    val verifiedCycles: Int = 0
)

class AcousticBreathTracker {
    var state: AcousticBreathState = AcousticBreathState()
        private set

    private var noiseFloor = 0.008f
    private var calibratedFrames = 0
    private var activeMsInCycle = 0L
    private var cycleCounted = false

    fun beginNewCycle() {
        activeMsInCycle = 0L
        cycleCounted = false
    }

    fun processFrame(rms: Float, zcrHz: Float, frameMs: Long = AcousticWakeDsp.FRAME_MS.toLong()): AcousticBreathState {
        if (calibratedFrames < 4) {
            val capped = rms.coerceAtMost(0.025f)
            noiseFloor = (noiseFloor * 0.6f + capped * 0.4f).coerceIn(0.004f, 0.025f)
            calibratedFrames++
        } else if (rms < noiseFloor * 1.3f) {
            noiseFloor = (noiseFloor * 0.94f + rms * 0.06f).coerceIn(0.004f, 0.025f)
        }

        val active = AcousticWakeDsp.isBreathAirflowFrame(rms, zcrHz, noiseFloor)
        var verified = state.verifiedCycles
        if (active) {
            activeMsInCycle += frameMs
            if (!cycleCounted && activeMsInCycle >= 200L) {
                verified++
                cycleCounted = true
            }
        }
        val level = (rms / maxOf(noiseFloor * 4f, 0.08f)).coerceIn(0f, 1f)
        state = state.copy(
            liveAirflow01 = level,
            breathActive = active,
            verifiedCycles = verified
        )
        return state
    }
}

enum class AcousticMonitorMode {
    VOCAL_PHONATION,
    BREATH_AIRFLOW
}

/**
 * Offline Android AudioRecord controller feeding live PCM frames into [VocalPhonationTracker]
 * or [AcousticBreathTracker]. Gracefully reports [micActive] = false if permission is missing
 * or audio hardware is busy so the UI can fall back smoothly without blocking the user.
 */
class AcousticWakeMonitor(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    private val _micActive = MutableStateFlow(false)
    val micActive: StateFlow<Boolean> = _micActive.asStateFlow()

    private val _vocalState = MutableStateFlow(VocalPhonationState())
    val vocalState: StateFlow<VocalPhonationState> = _vocalState.asStateFlow()

    private val _breathState = MutableStateFlow(AcousticBreathState())
    val breathState: StateFlow<AcousticBreathState> = _breathState.asStateFlow()

    private var vocalTracker = VocalPhonationTracker()
    private var breathTracker = AcousticBreathTracker()

    @Volatile
    private var running = false

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun notifyNewBreathCycle() {
        breathTracker.beginNewCycle()
    }

    @SuppressLint("MissingPermission")
    fun start(mode: AcousticMonitorMode): Boolean {
        stop()
        if (!hasRecordAudioPermission()) {
            _micActive.value = false
            return false
        }

        vocalTracker = VocalPhonationTracker()
        breathTracker = AcousticBreathTracker()
        _vocalState.value = vocalTracker.state
        _breathState.value = breathTracker.state

        val minBuf = AudioRecord.getMinBufferSize(
            AcousticWakeDsp.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = maxOf(
            if (minBuf > 0) minBuf * 2 else 4096,
            AcousticWakeDsp.FRAME_SAMPLES * 4
        )

        val record = createAudioRecord(bufferBytes) ?: run {
            _micActive.value = false
            return false
        }

        audioRecord = record
        running = true
        _micActive.value = true

        captureJob = scope.launch(Dispatchers.IO) {
            val frameBuf = ShortArray(AcousticWakeDsp.FRAME_SAMPLES)
            try {
                record.startRecording()
                while (isActive && running) {
                    val read = record.read(frameBuf, 0, frameBuf.size)
                    if (read <= 0) continue
                    val rms = AcousticWakeDsp.computeRmsNormalized(frameBuf, read)
                    val zcr = AcousticWakeDsp.computeZeroCrossingRateHz(frameBuf, read)
                    when (mode) {
                        AcousticMonitorMode.VOCAL_PHONATION -> {
                            val updated = vocalTracker.processFrame(rms, zcr)
                            _vocalState.value = updated
                            if (updated.isCompleted) break
                        }
                        AcousticMonitorMode.BREATH_AIRFLOW -> {
                            _breathState.value = breathTracker.processFrame(rms, zcr)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord capture error", e)
            } finally {
                releaseRecord(record)
                _micActive.value = false
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferBytes: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (src in sources) {
            try {
                val rec = AudioRecord(
                    src,
                    AcousticWakeDsp.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) return rec
                rec.release()
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord init failed for source=$src", e)
            }
        }
        return null
    }

    private fun releaseRecord(record: AudioRecord?) {
        if (record == null) return
        try {
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                record.stop()
            }
        } catch (_: Exception) { }
        try { record.release() } catch (_: Exception) { }
        if (audioRecord === record) audioRecord = null
    }

    fun stop() {
        running = false
        val rec = audioRecord
        audioRecord = null
        releaseRecord(rec)
        captureJob?.cancel()
        captureJob = null
        _micActive.value = false
    }

    companion object {
        private const val TAG = "AcousticWakeMonitor"
    }
}
