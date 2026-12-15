package com.etrisad.zenith.service.neuro

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure Kotlin planner for Sentinel Unfamiliar Voice + Own-Name (SON) cues.
 * Grounded in Blume et al. (2018, NeuroImage) & Ameen, Blume & Schabus (2022, J. Neuroscience):
 * Unfamiliar voices + self-name selectively evoke K-complexes, P300, and micro-arousals in sleep.
 */
object SentinelVoicePlanner {
    data class VoiceSpec(
        val pitch: Float,
        val speechRate: Float,
        val voiceIndexOffset: Int
    )

    // Distinct acoustic voice profiles so consecutive calls never sound identical/habituated
    private val VOICE_PROFILES = listOf(
        VoiceSpec(pitch = 1.08f, speechRate = 0.96f, voiceIndexOffset = 0),
        VoiceSpec(pitch = 0.86f, speechRate = 1.05f, voiceIndexOffset = 1),
        VoiceSpec(pitch = 1.22f, speechRate = 0.92f, voiceIndexOffset = 2),
        VoiceSpec(pitch = 0.94f, speechRate = 1.12f, voiceIndexOffset = 3),
        VoiceSpec(pitch = 1.15f, speechRate = 1.02f, voiceIndexOffset = 4)
    )

    fun voiceSpecForStep(step: Int): VoiceSpec =
        VOICE_PROFILES[step.coerceAtLeast(0) % VOICE_PROFILES.size]

    /**
     * Generates a non-repeating, context-grounded phrase incorporating the sleeper's Own Name (SON).
     */
    fun buildPrompt(
        step: Int,
        userName: String,
        alarmTime: String,
        dayName: String = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    ): String {
        val cleanName = userName.trim()
        val hasName = cleanName.isNotEmpty()
        return when (step % 6) {
            0 -> if (hasName) "$cleanName. Wake up, $cleanName. It is $alarmTime on $dayName. Pick up your phone now."
                 else "Wake up now. It is $alarmTime on $dayName. Pick up your phone."
            1 -> if (hasName) "Hey $cleanName, are you awake? Sit upright and lift your phone."
                 else "Are you awake? Sit upright and lift your phone now."
            2 -> if (hasName) "$cleanName, your alarm is still waiting. Open your eyes and look at the light."
                 else "Your alarm is still active. Open your eyes and look at the screen."
            3 -> if (hasName) "Attention $cleanName. It is $dayName morning, $alarmTime. Time to stand up."
                 else "Attention. It is $dayName morning, $alarmTime. Time to stand up."
            4 -> if (hasName) "$cleanName, do not drift back to sleep. Pick up your phone to begin your wake check."
                 else "Do not drift back to sleep. Pick up your phone to begin your wake check."
            else -> if (hasName) "Good morning $cleanName. Your day has started. Sit up now."
                    else "Good morning. Your day has started. Sit up now."
        }
    }
}

/**
 * Runtime TTS controller that escalates with unfamiliar rotating voice profiles routed explicitly
 * through USAGE_ALARM / STREAM_ALARM so it remains audible even when Media volume is muted.
 */
class SentinelVoiceEscalator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDuckAudio: (Boolean) -> Unit
) {
    private var tts: TextToSpeech? = null
    private var escalationJob: Job? = null
    private var offlineVoices: List<Voice> = emptyList()

    @Volatile
    private var active = false

    fun start(
        userName: String,
        alarmTime: String,
        initialDelaySeconds: Int = 25,
        repeatIntervalSeconds: Int = 14
    ) {
        stop()
        active = true

        try {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(context.applicationContext) { status ->
                if (!active || status != TextToSpeech.SUCCESS) {
                    Log.w(TAG, "TTS init failed or cancelled (status=$status)")
                    return@TextToSpeech
                }
                val readyEngine = engine ?: return@TextToSpeech
                try {
                    // Explicitly route Sentinel Voice to ALARM audio stream so muted media never silences it
                    readyEngine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )

                    val targetLocale = Locale.getDefault().takeIf {
                        readyEngine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE
                    } ?: Locale.US
                    readyEngine.language = targetLocale

                    offlineVoices = try {
                        readyEngine.voices
                            ?.filter { !it.isNetworkConnectionRequired && it.locale.language == targetLocale.language }
                            ?.sortedBy { it.name }
                            .orEmpty()
                    } catch (_: Exception) {
                        emptyList()
                    }

                    readyEngine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onDuckAudio(true)
                        }
                        override fun onDone(utteranceId: String?) {
                            onDuckAudio(false)
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onDuckAudio(false)
                        }
                    })
                } catch (e: Exception) {
                    Log.w(TAG, "Error configuring Sentinel TTS", e)
                }

                escalationJob?.cancel()
                escalationJob = scope.launch(Dispatchers.Default) {
                    delay(initialDelaySeconds.coerceAtLeast(2) * 1000L)
                    var step = 0
                    while (isActive && active && step < MAX_ESCALATION_CALLS) {
                        val spec = SentinelVoicePlanner.voiceSpecForStep(step)
                        val prompt = SentinelVoicePlanner.buildPrompt(
                            step = step,
                            userName = userName,
                            alarmTime = alarmTime
                        )
                        try {
                            if (offlineVoices.isNotEmpty()) {
                                readyEngine.voice = offlineVoices[spec.voiceIndexOffset % offlineVoices.size]
                            }
                            readyEngine.setPitch(spec.pitch)
                            readyEngine.setSpeechRate(spec.speechRate)
                            val params = Bundle().apply {
                                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
                            }
                            onDuckAudio(true)
                            val res = readyEngine.speak(prompt, TextToSpeech.QUEUE_FLUSH, params, "sentinel_voice_$step")
                            if (res != TextToSpeech.SUCCESS) {
                                onDuckAudio(false)
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Sentinel TTS speak failed", e)
                            onDuckAudio(false)
                        }
                        step++
                        val nextWaitSec = (repeatIntervalSeconds - (step / 2)).coerceAtLeast(9)
                        delay(nextWaitSec * 1000L)
                    }
                }
            }
            tts = engine
        } catch (e: Exception) {
            Log.e(TAG, "Unable to create TextToSpeech engine", e)
            onDuckAudio(false)
        }
    }

    fun stop() {
        active = false
        escalationJob?.cancel()
        escalationJob = null
        onDuckAudio(false)
        try { tts?.stop() } catch (_: Exception) { }
        try { tts?.shutdown() } catch (_: Exception) { }
        tts = null
    }

    companion object {
        private const val TAG = "SentinelVoice"
        private const val MAX_ESCALATION_CALLS = 30
    }
}
