package com.etrisad.zenith.service

import android.content.Context
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.PomodoroCountUp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class FaceDownSessionUiState(
    val isFaceDown: Boolean = false,
    val bedtimeRestMillis: Long = 0L,
    val isBedtimeRestCounting: Boolean = false,
    val isPomodoroWaitingForFaceDown: Boolean = false,
    val isPomodoroInGracePeriod: Boolean = false
)

/**
 * Single process-wide coordinator for face-down sensor monitoring in both Bedtime Mode and Pomodoro.
 * Registers hardware gravity/accelerometer sensor only while at least one face-down mode is active.
 */
object FaceDownSessionCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    private var monitor: FaceDownMonitor? = null
    private var tickJob: Job? = null
    private var prefsRepoRef: UserPreferencesRepository? = null

    private val bedtimeTracker = FaceDownGraceTracker(FaceDownMath.DEFAULT_GRACE_MILLIS)
    private val pomodoroTracker = FaceDownGraceTracker(FaceDownMath.DEFAULT_GRACE_MILLIS)

    private var activePomodoroSessionKey: String = ""
    private var lastBedtimeTickMs: Long = 0L

    private val _uiState = MutableStateFlow(FaceDownSessionUiState())
    val uiState: StateFlow<FaceDownSessionUiState> = _uiState.asStateFlow()

    fun sync(
        context: Context,
        prefsRepo: UserPreferencesRepository,
        prefs: UserPreferences
    ) {
        synchronized(lock) {
            prefsRepoRef = prefsRepo

            val needBedtime = SharedMonitoringState.isBedtimeActive && prefs.bedtimeFaceDownOnly
            val needPomodoro = SharedMonitoringState.isPomodoroActive &&
                !SharedMonitoringState.isPomodoroBreakActive &&
                prefs.pomodoroFaceDownOnly

            SharedMonitoringState.isPomodoroFaceDownOnly = needPomodoro

            if (!needBedtime && !needPomodoro) {
                stopLocked()
                return
            }

            if (monitor == null) {
                monitor = FaceDownMonitor(context.applicationContext) { faceDown ->
                    _uiState.update { it.copy(isFaceDown = faceDown) }
                }
            }
            monitor?.start()

            if (needBedtime) {
                val sessionKey = computeBedtimeSessionKey(prefs)
                if (SharedMonitoringState.bedtimeFaceDownSessionKey != sessionKey) {
                    SharedMonitoringState.bedtimeFaceDownSessionKey = sessionKey
                    SharedMonitoringState.bedtimeFaceDownRestMillis = 0L
                    lastBedtimeTickMs = System.currentTimeMillis()
                    bedtimeTracker.reset(initiallyFaceDown = monitor?.isFaceDown == true)
                }
            } else {
                lastBedtimeTickMs = 0L
            }

            if (needPomodoro) {
                val pomoKey = "${prefs.pomodoroTimerMode}_${prefs.pomodoroSessionStartTimestamp}_${prefs.pomodoroSessionEndTimestamp}_${prefs.pomodoroCurrentSessionNumber}"
                if (activePomodoroSessionKey != pomoKey) {
                    activePomodoroSessionKey = pomoKey
                    pomodoroTracker.reset(initiallyFaceDown = monitor?.isFaceDown == true)
                }
            } else {
                activePomodoroSessionKey = ""
                SharedMonitoringState.isPomodoroPausedByFaceDown = false
            }

            if (tickJob?.isActive != true) {
                tickJob = scope.launch {
                    while (true) {
                        tick()
                        delay(1_000L)
                    }
                }
            }
        }
    }

    private fun stopLocked() {
        tickJob?.cancel()
        tickJob = null
        monitor?.stop()
        lastBedtimeTickMs = 0L
        activePomodoroSessionKey = ""
        SharedMonitoringState.isPomodoroPausedByFaceDown = false
        _uiState.update {
            it.copy(
                isBedtimeRestCounting = false,
                isPomodoroWaitingForFaceDown = false,
                isPomodoroInGracePeriod = false
            )
        }
    }

    private suspend fun tick() {
        val prefs = SharedMonitoringState.currentPreferences ?: return
        val repo = prefsRepoRef ?: return
        val now = System.currentTimeMillis()
        val faceDown = monitor?.isFaceDown == true
        SharedMonitoringState.isDeviceFaceDown = faceDown

        val needBedtime = SharedMonitoringState.isBedtimeActive && prefs.bedtimeFaceDownOnly
        val needPomodoro = SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            prefs.pomodoroFaceDownOnly

        if (!needBedtime && !needPomodoro) {
            synchronized(lock) { stopLocked() }
            return
        }

        // 1. Bedtime rest timer
        var bedtimeCounting = false
        if (needBedtime) {
            val shouldCount = bedtimeTracker.update(faceDown, now)
            bedtimeCounting = shouldCount
            if (shouldCount && lastBedtimeTickMs > 0L) {
                val delta = (now - lastBedtimeTickMs).coerceIn(0L, 5_000L)
                SharedMonitoringState.bedtimeFaceDownRestMillis += delta
            }
            lastBedtimeTickMs = now
            SharedMonitoringState.bedtimeFaceDownLastTickMs = now
        } else {
            lastBedtimeTickMs = 0L
        }

        // 2. Pomodoro auto-pause / auto-resume
        var pomoWaiting = false
        var pomoInGrace = false
        if (needPomodoro) {
            val shouldCount = pomodoroTracker.update(faceDown, now)
            pomoInGrace = pomodoroTracker.isInGracePeriod(faceDown, now)

            if (!shouldCount) {
                pomoWaiting = true
                if (!SharedMonitoringState.isPomodoroPaused) {
                    pausePomodoroForFaceDown(repo, prefs, now)
                }
            } else {
                if (SharedMonitoringState.isPomodoroPaused && SharedMonitoringState.isPomodoroPausedByFaceDown) {
                    resumePomodoroFromFaceDown(repo, prefs, now)
                }
            }
        }

        _uiState.update {
            it.copy(
                isFaceDown = faceDown,
                bedtimeRestMillis = SharedMonitoringState.bedtimeFaceDownRestMillis,
                isBedtimeRestCounting = bedtimeCounting,
                isPomodoroWaitingForFaceDown = pomoWaiting,
                isPomodoroInGracePeriod = pomoInGrace
            )
        }
    }

    private suspend fun pausePomodoroForFaceDown(
        repo: UserPreferencesRepository,
        prefs: UserPreferences,
        now: Long
    ) {
        SharedMonitoringState.isPomodoroPaused = true
        SharedMonitoringState.isPomodoroPausedByFaceDown = true
        SharedMonitoringState.pomodoroPauseTimestamp = now
        SharedMonitoringState.isPomodoroBlockingActive = false

        if (prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP) {
            val elapsed = PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = prefs.pomodoroSessionStartTimestamp,
                pausedElapsedMillis = prefs.pomodoroPausedElapsedMillis,
                breakEndTimestamp = prefs.pomodoroBreakEndTimestamp,
                now = now,
                isPaused = false
            )
            SharedMonitoringState.pomodoroPausedElapsedMillis = elapsed
            repo.setPomodoroPausedElapsedMillis(elapsed)
        }
    }

    private suspend fun resumePomodoroFromFaceDown(
        repo: UserPreferencesRepository,
        prefs: UserPreferences,
        now: Long
    ) {
        val pausedAt = SharedMonitoringState.pomodoroPauseTimestamp
        val pauseDuration = if (pausedAt > 0L) (now - pausedAt).coerceAtLeast(0L) else 0L

        if (prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP) {
            val frozenElapsed = SharedMonitoringState.pomodoroPausedElapsedMillis
                .takeIf { it >= 0L }
                ?: prefs.pomodoroPausedElapsedMillis.takeIf { it >= 0L }
                ?: 0L
            val newStartTs = (now - frozenElapsed).coerceAtLeast(1L)
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.isPomodoroPausedByFaceDown = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroSessionStartTimestamp = newStartTs
            SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
            repo.setPomodoroSessionStartTimestamp(newStartTs)
            repo.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
        } else {
            val newEndTs = (prefs.pomodoroSessionEndTimestamp + pauseDuration).coerceAtLeast(now + 1000L)
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.isPomodoroPausedByFaceDown = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroSessionEndTimestamp = newEndTs
            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
            repo.setPomodoroSessionEndTimestamp(newEndTs)
        }
    }

    private fun computeBedtimeSessionKey(prefs: UserPreferences): String {
        val cal = Calendar.getInstance()
        val startH = prefs.bedtimeStartTime.split(":").getOrNull(0)?.toIntOrNull() ?: 22
        val endH = prefs.bedtimeEndTime.split(":").getOrNull(0)?.toIntOrNull() ?: 7
        if (startH > endH && cal.get(Calendar.HOUR_OF_DAY) < endH) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        return "${dateStr}_${prefs.bedtimeStartTime}_${prefs.bedtimeEndTime}"
    }
}
