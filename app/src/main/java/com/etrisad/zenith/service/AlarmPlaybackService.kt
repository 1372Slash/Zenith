package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.service.neuro.LoomingHapticsEngine
import com.etrisad.zenith.service.neuro.SentinelAudioMode
import com.etrisad.zenith.service.neuro.SentinelAudioSynthesizer
import com.etrisad.zenith.service.neuro.SentinelVoiceEscalator
import com.etrisad.zenith.util.AlarmChainHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var tts: android.speech.tts.TextToSpeech? = null
    private var ttsLoopJob: Job? = null
    private var gradualVolumeJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackGeneration = 0
    private var ttsRetryCount = 0
    private var vibrator: Vibrator? = null
    private var originalAlarmVolume = -1

    private var sentinelSynthesizer: SentinelAudioSynthesizer? = null
    private var sentinelVoiceEscalator: SentinelVoiceEscalator? = null
    private var loomingHaptics: LoomingHapticsEngine? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var isPreWakePrimer = false
    private var hasCrossfadedToMelodic = false
    private var lastStartedAlarmVolume = 1.0f
    private var lastStartedVibrateEnabled = true

    @Volatile
    private var isAlarmActive = false

    private var alarmTime: String = "07:00"
    private var alarmId: Long = 0L
    private var snoozeCount: Int = 0
    private var testAlarmJson: String? = null

    private fun resolveTestAlarm(): com.etrisad.zenith.data.model.AlarmItem? {
        val json = testAlarmJson ?: return null
        return try {
            val app = applicationContext as ZenithApplication
            app.userPreferencesRepository.parseAlarms(json).firstOrNull()
        } catch (_: Exception) { null }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var autoStopJob: Job? = null

    inner class LocalBinder : Binder() {
        fun getService(): AlarmPlaybackService = this@AlarmPlaybackService
    }
    private val binder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        _isPlaying.value = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        SharedMonitoringState.isZenithAlarmRinging = true
        InterceptOverlayManager.dismissForAlarm()
        val newAlarmTime = intent.getStringExtra(EXTRA_ALARM_TIME) ?: alarmTime
        alarmTime = newAlarmTime
        alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        snoozeCount = intent.getIntExtra(EXTRA_SNOOZE_COUNT, 0).coerceAtLeast(0)
        testAlarmJson = intent.getStringExtra(EXTRA_TEST_ALARM_JSON)
        isPreWakePrimer = intent.getBooleanExtra(EXTRA_IS_PRE_WAKE_PRIMER, false)
        hasCrossfadedToMelodic = false

        startForeground(NOTIFICATION_ID, buildForegroundNotification(alarmTime, alarmId, snoozeCount))

        isAlarmActive = true
        _isPlaying.value = true
        autoStopJob?.cancel()
        if (isPreWakePrimer) {
            playPreWakePrimer()
            return START_NOT_STICKY
        }
        autoStopJob = serviceScope.launch {
            delay(PLAYBACK_AUTO_STOP_MS)
            if (isAlarmActive) {
                stopPlayback()
            }
        }
        serviceScope.launch {
            try {
                val app = applicationContext as ZenithApplication
                val prefs = app.userPreferencesRepository.userPreferencesFlow.first()
                val alarms = app.userPreferencesRepository.parseAlarms(prefs.alarmsJson)
                val testOverride = resolveTestAlarm()
                val alarm = testOverride ?: AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)
                forceAlarmVolume(
                    preventVolumeDrop = if (testOverride == null) (alarm?.preventVolumeDrop ?: false) else false,
                    isTestMode = testOverride != null
                )
            } catch (_: Exception) {
                forceAlarmVolume(
                    preventVolumeDrop = false,
                    isTestMode = resolveTestAlarm() != null
                )
            }
        }
        requestAlarmAudioFocus()
        playAlarmSound()

        return START_NOT_STICKY
    }

    private fun buildForegroundNotification(
        alarmTime: String,
        alarmId: Long = 0L,
        snoozeCount: Int = 0
    ): android.app.Notification {
        val channelId = "zenith_alarm_playback_channel"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId, "Alarm Playback", NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps alarm sound running in the background"
                    setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
        }

        val openAlarmIntent = Intent(this, AlarmOverlayActivity::class.java).apply {
            putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
            if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            if (snoozeCount > 0) putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(AlarmOverlayActivity.EXTRA_FROM_NOTIFICATION, true)
            testAlarmJson?.let { putExtra(AlarmOverlayActivity.EXTRA_TEST_ALARM_JSON, it) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this, 4001, openAlarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Alarm playing")
            .setContentText("It's $alarmTime")
            .setSmallIcon(R.drawable.ic_flag)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun playAlarmSound() {
        playbackJob?.cancel()
        gradualVolumeJob?.cancel()
        gradualVolumeJob = null
        ttsLoopJob?.cancel()
        ttsLoopJob = null
        val gen = ++playbackGeneration
        playbackJob = serviceScope.launch {
            try {
                val app = applicationContext as ZenithApplication
                val prefs = app.userPreferencesRepository.userPreferencesFlow.first()
                val alarms = app.userPreferencesRepository.parseAlarms(prefs.alarmsJson)
                val testOverride = resolveTestAlarm()
                val currentAlarm = testOverride ?: AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)
                val gradualVolume = currentAlarm?.gradualVolumeEnabled ?: false
                val gradualVolumeDuration = currentAlarm?.gradualVolumeDurationSeconds ?: 30
                val alarmVolumeLevel = currentAlarm?.alarmVolume ?: 1.0f
                val ttsTalkAfter = currentAlarm?.ttsTalkAfterSeconds ?: 0
                val ttsRepeat = currentAlarm?.ttsRepeatCount ?: 0
                val ttsInterval = currentAlarm?.ttsIntervalSeconds ?: 3
                val preventVolDrop = currentAlarm?.preventVolumeDrop ?: false
                val vibrateEnabled = currentAlarm?.vibrateEnabled ?: true


                val soundOff = if (testOverride != null) {
                    currentAlarm?.soundEnabled == false
                } else {
                    !prefs.alarmSoundEnabled || currentAlarm?.soundEnabled == false
                }
                val ttsEnabled = currentAlarm?.ttsEnabled ?: false
                val ttsPhrase = currentAlarm?.ttsCustomPhrase
                val ttsLanguage = currentAlarm?.ttsLanguage
                val neuro = currentAlarm?.neuroWakeConfig

                if (neuro != null && neuro.enabled && neuro.sentinelAudioEnabled && !soundOff) {
                    withContext(Dispatchers.Main) {
                        if (gen != playbackGeneration || !isAlarmActive) return@withContext
                        startSentinelPlayback(
                            neuro = neuro,
                            alarmVolumeLevel = alarmVolumeLevel,
                            gradualVolume = gradualVolume,
                            gradualVolumeDuration = gradualVolumeDuration,
                            vibrateEnabled = vibrateEnabled,
                            isTestMode = testOverride != null,
                            generation = gen
                        )
                    }
                    return@launch
                }

                if (soundOff) {
                    withContext(Dispatchers.Main) {
                        if (gen != playbackGeneration || !isAlarmActive) return@withContext
                        if (vibrateEnabled) startVibration()
                        if (ttsEnabled) speakAlarmTime(ttsPhrase, ttsLanguage, talkAfterSeconds = ttsTalkAfter, repeatCount = ttsRepeat, intervalSeconds = ttsInterval, musicVolume = alarmVolumeLevel, generation = gen)
                    }
                    return@launch
                }

                val effectiveSounds = currentAlarm?.effectiveSoundList.orEmpty()
                val pickResult = com.etrisad.zenith.data.model.AlarmSoundRotator.pickNext(
                    soundList = effectiveSounds,
                    playedSoundIds = currentAlarm?.playedSoundIds.orEmpty()
                )
                if (pickResult != null && testOverride == null && currentAlarm != null && effectiveSounds.size > 1) {
                    try {
                        app.userPreferencesRepository.updateAlarm(
                            currentAlarm.copy(playedSoundIds = pickResult.updatedPlayedIds)
                        )
                    } catch (_: Exception) { }
                }
                val soundUri = when {
                    pickResult != null -> pickResult.picked.uri?.toUri()
                        ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                    currentAlarm?.soundUri != null -> currentAlarm.soundUri!!.toUri()
                    prefs.alarmSoundUri != null -> prefs.alarmSoundUri!!.toUri()
                    else -> android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                }

                withContext(Dispatchers.Main) {
                    if (gen != playbackGeneration || !isAlarmActive) return@withContext
                    try {
                        try { mediaPlayer?.stop() } catch (_: Exception) { }
                        try { mediaPlayer?.release() } catch (_: Exception) { }
                        mediaPlayer = null
                    } catch (_: Exception) { }
                    var fresh: MediaPlayer? = null
                    try {
                        fresh = MediaPlayer().apply {
                            setDataSource(this@AlarmPlaybackService, soundUri)
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_ALARM)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build()
                            )
                            isLooping = true
                            if (gradualVolume) setVolume(0f, 0f) else setVolume(alarmVolumeLevel, alarmVolumeLevel)

                            setOnErrorListener { mp, what, extra ->
                                try {
                                    mp.reset()
                                    mp.setDataSource(
                                        this@AlarmPlaybackService,
                                        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                                    )
                                    mp.prepareAsync()
                                } catch (e: Exception) {
                                    try { mp.release() } catch (_: Exception) { }
                                    if (mp === mediaPlayer) mediaPlayer = null
                                }
                                true
                            }
                            setOnPreparedListener {
                                if (!isAlarmActive || gen != playbackGeneration) return@setOnPreparedListener
                                it.start()
                                if (vibrateEnabled) startVibration()
                                if (gradualVolume) rampUpVolume(
                                    if (testOverride != null) gradualVolumeDuration.coerceAtMost(5)
                                    else gradualVolumeDuration,
                                    alarmVolumeLevel
                                )
                                if (neuro != null && neuro.enabled && neuro.sentinelVoiceEnabled) {
                                    val voice = SentinelVoiceEscalator(
                                        context = this@AlarmPlaybackService,
                                        scope = serviceScope,
                                        onDuckAudio = { ducked ->
                                            val v = if (ducked) (alarmVolumeLevel * 0.25f).coerceIn(0.05f, 1f) else alarmVolumeLevel
                                            try { mediaPlayer?.setVolume(v, v) } catch (_: Exception) { }
                                            if (ducked && isAlarmActive) {
                                                _sentinelPhase.value = SentinelPhase.SENTINEL_VOICE
                                            } else if (!ducked && isAlarmActive && _sentinelPhase.value == SentinelPhase.SENTINEL_VOICE) {
                                                _sentinelPhase.value = SentinelPhase.INACTIVE
                                            }
                                        }
                                    )
                                    sentinelVoiceEscalator = voice
                                    voice.start(
                                        userName = neuro.userDisplayName,
                                        alarmTime = alarmTime,
                                        initialDelaySeconds = if (testOverride != null) 4 else neuro.voiceEscalationDelaySeconds,
                                        repeatIntervalSeconds = if (testOverride != null) 9 else 14
                                    )
                                } else if (ttsEnabled) {
                                    speakAlarmTime(ttsPhrase, ttsLanguage, talkAfterSeconds = ttsTalkAfter, repeatCount = ttsRepeat, intervalSeconds = ttsInterval, musicVolume = alarmVolumeLevel, generation = gen)
                                }
                            }
                            prepareAsync()
                        }
                        mediaPlayer = fresh
                    } catch (e: Exception) {
                        try { fresh?.release() } catch (_: Exception) { }
                    }
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun speakAlarmTime(customPhrase: String?, language: String?, isRetry: Boolean = false, talkAfterSeconds: Int = 0, repeatCount: Int = 0, intervalSeconds: Int = 3, musicVolume: Float = 1.0f, generation: Int = playbackGeneration) {
        if (!isRetry) ttsRetryCount = 0
        try {
            val hour = alarmTime.split(":").getOrNull(0)?.toIntOrNull() ?: 7
            val minute = alarmTime.split(":").getOrNull(1)?.toIntOrNull() ?: 0
            val hourFormatted = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val minuteStr = minute.toString().padStart(2, '0')
            val amPm = if (hour < 12) "AM" else "PM"
            val timeText = if (minute == 0) "$hourFormatted $amPm" else "$hourFormatted:$minuteStr $amPm"
            val text = customPhrase?.replace("{time}", timeText) ?: "Wake up, it's $timeText"

            val locale = language?.let { l ->
                val parts = l.split("_")
                if (parts.size == 2) java.util.Locale(parts[0], parts[1]) else java.util.Locale(l)
            } ?: java.util.Locale.US

            tts?.stop()
            tts?.shutdown()
            val duckedVolume = (musicVolume * 0.3f).coerceIn(0f, 1f)
            tts = android.speech.tts.TextToSpeech(this@AlarmPlaybackService) { status ->
                if (generation != playbackGeneration) return@TextToSpeech
                if (status == android.speech.tts.TextToSpeech.SUCCESS && isAlarmActive) {
                    tts?.language = locale
                    ttsLoopJob?.cancel()
                    ttsLoopJob = serviceScope.launch {
                        if (talkAfterSeconds > 0) {
                            delay(talkAfterSeconds * 1000L)
                            if (!isAlarmActive) return@launch
                        }
                        mediaPlayer?.setVolume(duckedVolume, duckedVolume)
                        tts?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "alarm_tts")

                        var speakCount = 1
                        val maxSpeaks = if (repeatCount > 0) repeatCount.coerceAtMost(MAX_TTS_SPEAKS)
                        else MAX_TTS_SPEAKS
                        val intervalMs = intervalSeconds.coerceAtLeast(1) * 1000L
                        while (isAlarmActive && speakCount < maxSpeaks) {
                            delay(intervalMs)
                            if (!isAlarmActive) break
                            withContext(Dispatchers.Main) { mediaPlayer?.setVolume(musicVolume, musicVolume) }
                            delay(intervalMs)
                            if (!isAlarmActive) break
                            withContext(Dispatchers.Main) { mediaPlayer?.setVolume(duckedVolume, duckedVolume) }
                            try {
                                val result = tts?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "alarm_tts")
                                speakCount++
                                if (result == android.speech.tts.TextToSpeech.ERROR) {
                                    ttsRetryCount++
                                    if (ttsRetryCount >= 3) {
                                        return@launch
                                    }
                                    tts?.stop(); tts?.shutdown()
                                    withContext(Dispatchers.Main) { speakAlarmTime(customPhrase, language, isRetry = true, talkAfterSeconds = talkAfterSeconds, repeatCount = repeatCount, intervalSeconds = intervalSeconds, musicVolume = musicVolume) }
                                    return@launch
                                }
                            } catch (e: Exception) {
                                ttsRetryCount++
                                if (ttsRetryCount >= 3) {
                                    return@launch
                                }
                                tts?.stop(); tts?.shutdown()
                                withContext(Dispatchers.Main) { speakAlarmTime(customPhrase, language, isRetry = true, talkAfterSeconds = talkAfterSeconds, repeatCount = repeatCount, intervalSeconds = intervalSeconds, musicVolume = musicVolume) }
                                return@launch
                            }
                        }
                        if (isAlarmActive) {
                            withContext(Dispatchers.Main) { mediaPlayer?.setVolume(musicVolume, musicVolume) }
                        }
                    }
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun rampUpVolume(durationSeconds: Int = 30, targetVolume: Float = 1.0f) {
        gradualVolumeJob?.cancel()
        gradualVolumeJob = serviceScope.launch {
            val steps = 100
            val totalMs = (durationSeconds.coerceAtLeast(1) * 1000L)
            val stepDelay = totalMs / steps
            for (i in 1..steps) {
                delay(stepDelay)
                val volume = (i.toFloat() / steps) * targetVolume
                withContext(Dispatchers.Main) { mediaPlayer?.setVolume(volume, volume) }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibrator = vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 500, 300)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                vibrator?.vibrate(pattern, 0)
            }
        } catch (e: Exception) {
        }
    }

    private fun stopVibration() {
        try {
            vibrator?.cancel()
            vibrator = null
        } catch (_: Exception) {}
    }

    private fun requestAlarmAudioFocus() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            }
        } catch (_: Exception) { }
    }

    private fun abandonAlarmAudioFocus() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            }
            audioFocusRequest = null
        } catch (_: Exception) { }
    }

    private fun forceAlarmVolume(preventVolumeDrop: Boolean = false, isTestMode: Boolean = false) {
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            if (originalAlarmVolume < 0) originalAlarmVolume = currentVol
            if (preventVolumeDrop) {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)
            } else if (isTestMode) {
                val minTestVol = (maxVol / 2).coerceAtLeast(1)
                if (currentVol < minTestVol) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM, minTestVol, 0)
                }
            } else if (currentVol < maxVol / 2) {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, (maxVol / 2).coerceAtLeast(1), 0)
            }
        } catch (e: Exception) {
            Log.w("AlarmPlaybackService", "Unable to adjust alarm stream volume", e)
        }
    }

    private fun restoreAlarmVolume() {
        val saved = originalAlarmVolume
        originalAlarmVolume = -1
        if (saved < 0) return
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, saved.coerceIn(0, maxVol), 0)
        } catch (_: Exception) { }
    }

    private fun playPreWakePrimer() {
        stopSentinelEngines()
        _sentinelPhase.value = SentinelPhase.PRE_WAKE_PRIMER
        val synth = SentinelAudioSynthesizer(serviceScope)
        sentinelSynthesizer = synth
        val haptics = LoomingHapticsEngine(this)
        loomingHaptics = haptics
        haptics.triggerBreathCue(isInhale = true)
        synth.start(
            mode = SentinelAudioMode.PRE_WAKE_PRIMER,
            volume = 0.45f,
            onPrimerCompleted = {
                serviceScope.launch(Dispatchers.Main) {
                    if (isPreWakePrimer) stopPlayback()
                }
            },
            onAudioError = {
                serviceScope.launch(Dispatchers.Main) {
                    if (isPreWakePrimer) stopPlayback()
                }
            }
        )
    }

    private fun startSentinelPlayback(
        neuro: com.etrisad.zenith.data.model.NeuroWakeConfig,
        alarmVolumeLevel: Float,
        gradualVolume: Boolean,
        gradualVolumeDuration: Int,
        vibrateEnabled: Boolean,
        isTestMode: Boolean,
        generation: Int
    ) {
        stopSentinelEngines()
        try { mediaPlayer?.stop() } catch (_: Exception) { }
        try { mediaPlayer?.release() } catch (_: Exception) { }
        mediaPlayer = null
        stopVibration()

        lastStartedAlarmVolume = alarmVolumeLevel
        lastStartedVibrateEnabled = vibrateEnabled
        _sentinelPhase.value = SentinelPhase.GATEBREAKER_520HZ

        val haptics = LoomingHapticsEngine(this)
        loomingHaptics = haptics

        val synth = SentinelAudioSynthesizer(serviceScope)
        sentinelSynthesizer = synth
        val rampSec = if (gradualVolume) {
            if (isTestMode) gradualVolumeDuration.coerceAtMost(5) else gradualVolumeDuration
        } else 0

        synth.start(
            mode = SentinelAudioMode.GATEBREAKER_520HZ,
            volume = alarmVolumeLevel.coerceIn(0.30f, 0.95f),
            gradualRampSeconds = rampSec,
            onPulseFired = { isDeviant, _ ->
                if (vibrateEnabled && isAlarmActive) {
                    haptics.triggerLoomingPulse(isDeviant)
                }
            },
            onAudioError = { err ->
                Log.e("AlarmPlaybackService", "Sentinel AudioTrack failed, falling back to MediaPlayer", err)
                serviceScope.launch(Dispatchers.Main) {
                    if (generation != playbackGeneration || !isAlarmActive) return@launch
                    _sentinelPhase.value = SentinelPhase.FALLBACK_STANDARD
                    startFallbackDefaultAlarm(alarmVolumeLevel, vibrateEnabled)
                }
            }
        )

        if (neuro.sentinelVoiceEnabled) {
            val voice = SentinelVoiceEscalator(
                context = this,
                scope = serviceScope,
                onDuckAudio = { ducked ->
                    synth.setDucking(ducked)
                    if (ducked && isAlarmActive && !hasCrossfadedToMelodic) {
                        _sentinelPhase.value = SentinelPhase.SENTINEL_VOICE
                    } else if (!ducked && isAlarmActive && !hasCrossfadedToMelodic &&
                        _sentinelPhase.value == SentinelPhase.SENTINEL_VOICE
                    ) {
                        _sentinelPhase.value = SentinelPhase.GATEBREAKER_520HZ
                    }
                }
            )
            sentinelVoiceEscalator = voice
            val delaySec = if (isTestMode) 4 else neuro.voiceEscalationDelaySeconds
            voice.start(
                userName = neuro.userDisplayName,
                alarmTime = alarmTime,
                initialDelaySeconds = delaySec,
                repeatIntervalSeconds = if (isTestMode) 9 else 14
            )
        }
    }

    private fun startFallbackDefaultAlarm(volume: Float, vibrateEnabled: Boolean) {
        try {
            val fallbackUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            val mp = MediaPlayer().apply {
                setDataSource(this@AlarmPlaybackService, fallbackUri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                setVolume(volume, volume)
                setOnPreparedListener {
                    if (isAlarmActive) {
                        it.start()
                        if (vibrateEnabled) startVibration()
                    }
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e("AlarmPlaybackService", "Fallback MediaPlayer failed", e)
            if (vibrateEnabled) startVibration()
        }
    }

    fun onUserPickedUpPhone() {
        if (!isAlarmActive || hasCrossfadedToMelodic) return
        hasCrossfadedToMelodic = true
        sentinelVoiceEscalator?.stop()
        sentinelVoiceEscalator = null
        sentinelSynthesizer?.transitionToMelodicClearer()
        if (sentinelSynthesizer != null) {
            _sentinelPhase.value = SentinelPhase.MELODIC_CLEARER
        }
    }

    fun onNeuroRecovered() {
        if (!isAlarmActive || hasCrossfadedToMelodic) return
        hasCrossfadedToMelodic = true
        sentinelSynthesizer?.transitionToMelodicClearer()
        if (sentinelSynthesizer != null) {
            _sentinelPhase.value = SentinelPhase.MELODIC_CLEARER
        }
    }

    fun onNeuroInertiaOrPostureRelapse() {
        if (!isAlarmActive) return
        hasCrossfadedToMelodic = false
        sentinelSynthesizer?.reEscalateToGatebreaker()
        if (sentinelSynthesizer != null) {
            _sentinelPhase.value = SentinelPhase.GATEBREAKER_520HZ
        }
        loomingHaptics?.triggerLoomingPulse(isDeviant = true)
    }

    fun triggerBreathHaptic(isInhale: Boolean) {
        if (loomingHaptics == null) loomingHaptics = LoomingHapticsEngine(this)
        loomingHaptics?.triggerBreathCue(isInhale)
    }

    fun setExternalDucking(ducked: Boolean) {
        sentinelSynthesizer?.setDucking(ducked = ducked, deepMicDuck = true)
        val vol = if (ducked) 0.04f else lastStartedAlarmVolume
        try { mediaPlayer?.setVolume(vol, vol) } catch (_: Exception) { }
    }

    private fun stopSentinelEngines() {
        _sentinelPhase.value = SentinelPhase.INACTIVE
        try { sentinelVoiceEscalator?.stop() } catch (_: Exception) { }
        sentinelVoiceEscalator = null
        try { sentinelSynthesizer?.stop() } catch (_: Exception) { }
        sentinelSynthesizer = null
        try { loomingHaptics?.cancel() } catch (_: Exception) { }
        loomingHaptics = null
    }

    fun stopPlayback() {
        isAlarmActive = false
        SharedMonitoringState.isZenithAlarmRinging = false
        isPreWakePrimer = false
        hasCrossfadedToMelodic = false
        _isPlaying.value = false
        autoStopJob?.cancel(); autoStopJob = null
        playbackJob?.cancel(); playbackJob = null
        ttsLoopJob?.cancel(); ttsLoopJob = null
        gradualVolumeJob?.cancel(); gradualVolumeJob = null
        stopSentinelEngines()
        try { mediaPlayer?.stop() } catch (_: Exception) { }
        try { mediaPlayer?.release() } catch (_: Exception) { }
        mediaPlayer = null
        tts?.stop(); tts?.shutdown(); tts = null
        stopVibration()
        restoreAlarmVolume()
        abandonAlarmAudioFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isAlarmActive = false
        SharedMonitoringState.isZenithAlarmRinging = false
        isPreWakePrimer = false
        _isPlaying.value = false
        autoStopJob?.cancel()
        playbackJob?.cancel()
        ttsLoopJob?.cancel()
        gradualVolumeJob?.cancel()
        stopSentinelEngines()
        try { mediaPlayer?.stop() } catch (_: Exception) { }
        try { mediaPlayer?.release() } catch (_: Exception) { }
        mediaPlayer = null
        tts?.stop(); tts?.shutdown(); tts = null
        stopVibration()
        restoreAlarmVolume()
        abandonAlarmAudioFocus()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ALARM_TIME = "extra_alarm_time"
        const val EXTRA_TEST_ALARM_JSON = "extra_test_alarm_json"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_IS_PRE_WAKE_PRIMER = "extra_is_pre_wake_primer"
        const val PLAYBACK_AUTO_STOP_MS = 10 * 60 * 1000L
        const val MAX_TTS_SPEAKS = 60
        private const val NOTIFICATION_ID = 2010

        private val _isPlaying = MutableStateFlow(false)
        val isPlaying: StateFlow<Boolean> = _isPlaying

        enum class SentinelPhase {
            INACTIVE,
            PRE_WAKE_PRIMER,
            GATEBREAKER_520HZ,
            SENTINEL_VOICE,
            MELODIC_CLEARER,
            FALLBACK_STANDARD
        }

        private val _sentinelPhase = MutableStateFlow(SentinelPhase.INACTIVE)
        val sentinelPhase: StateFlow<SentinelPhase> = _sentinelPhase

        fun start(context: Context, alarmTime: String, alarmId: Long = 0L, snoozeCount: Int = 0) {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                putExtra(EXTRA_ALARM_TIME, alarmTime)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
                if (snoozeCount > 0) putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        fun startTest(context: Context, alarmTime: String, alarmJson: String) {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                putExtra(EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_TEST_ALARM_JSON, alarmJson)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        fun startPreWakePrimer(context: Context, alarmTime: String, alarmId: Long = 0L) {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                putExtra(EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_IS_PRE_WAKE_PRIMER, true)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
