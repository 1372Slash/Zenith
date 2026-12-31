package com.etrisad.zenith.service

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import com.etrisad.zenith.admin.ZenithDeviceAdminReceiver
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

object FaceDownSessionCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var monitor: FaceDownMonitor? = null
    private var tickJob: Job? = null
    private var screenOffJob: Job? = null
    private var appContextRef: Context? = null
    private var prefsRepoRef: UserPreferencesRepository? = null
    private var fallbackOverlayManager: InterceptOverlayManager? = null

    @Volatile
    private var latestPrefs: UserPreferences? = null

    @Volatile
    private var faceDownAppliedScreenOff: Boolean = false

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
            appContextRef = context.applicationContext
            prefsRepoRef = prefsRepo
            latestPrefs = prefs
            if (SharedMonitoringState.currentPreferences == null) {
                SharedMonitoringState.currentPreferences = prefs
            }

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
                monitor = FaceDownMonitor(
                    context = context.applicationContext,
                    onFaceDownChanged = { faceDown ->
                        _uiState.update { it.copy(isFaceDown = faceDown) }
                        handleFaceDownTransition(faceDown)
                    },
                    onFaceUpDetectedWhenArmed = {
                        handleFaceUpWake()
                    }
                )
            }
            val wasRunning = monitor?.isRunning == true
            if (!wasRunning) {
                val m = monitor
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    m?.start()
                } else {
                    mainHandler.post { m?.start() }
                }
            }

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
                val pomoKey = "${prefs.pomodoroTimerMode}_${prefs.pomodoroCurrentSessionNumber}"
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
                        val nextDelayMs = tick()
                        delay(nextDelayMs)
                    }
                }
            }
        }
    }

    private fun stopLocked() {
        tickJob?.cancel()
        tickJob = null
        screenOffJob?.cancel()
        screenOffJob = null
        faceDownAppliedScreenOff = false
        InterceptOverlayManager.dismissFaceDownWarningIfShowing()
        val m = monitor
        if (Looper.myLooper() == Looper.getMainLooper()) {
            m?.stop()
        } else {
            mainHandler.post { m?.stop() }
        }
        lastBedtimeTickMs = 0L
        activePomodoroSessionKey = ""
        SharedMonitoringState.isPomodoroPausedByFaceDown = false
        _uiState.update {
            it.copy(
                isFaceDown = false,
                isBedtimeRestCounting = false,
                isPomodoroWaitingForFaceDown = false,
                isPomodoroInGracePeriod = false
            )
        }
    }

    private suspend fun tick(): Long {
        val prefs = latestPrefs ?: SharedMonitoringState.currentPreferences ?: return 2_000L
        val repo = prefsRepoRef ?: return 2_000L
        val now = System.currentTimeMillis()
        val faceDown = monitor?.isFaceDown == true
        SharedMonitoringState.isDeviceFaceDown = faceDown

        val needBedtime = SharedMonitoringState.isBedtimeActive && prefs.bedtimeFaceDownOnly
        val needPomodoro = SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            prefs.pomodoroFaceDownOnly

        if (!needBedtime && !needPomodoro) {
            synchronized(lock) { stopLocked() }
            return 2_000L
        }

        val isScreenOn = AppStateHolder.isScreenOn.value
        if (isScreenOn && monitor?.wakeOnFaceUpArmed == true) {
            faceDownAppliedScreenOff = false
            mainHandler.post { monitor?.disarmFaceUpWake(resumeAccel = true) }
        }

        var bedtimeCounting = false
        if (needBedtime) {
            val shouldCount = bedtimeTracker.update(faceDown, now)
            bedtimeCounting = shouldCount
            if (shouldCount && lastBedtimeTickMs > 0L) {
                val delta = (now - lastBedtimeTickMs).coerceIn(0L, 15_000L)
                SharedMonitoringState.bedtimeFaceDownRestMillis += delta
            }
            lastBedtimeTickMs = now
            SharedMonitoringState.bedtimeFaceDownLastTickMs = now
        } else {
            lastBedtimeTickMs = 0L
        }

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

        return if (!isScreenOn && !needPomodoro) 10_000L else 1_000L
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
            val baseEnd = SharedMonitoringState.pomodoroSessionEndTimestamp
                .takeIf { it > 0L }
                ?: prefs.pomodoroSessionEndTimestamp
            val newEndTs = (baseEnd + pauseDuration).coerceAtLeast(now + 1000L)
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.isPomodoroPausedByFaceDown = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroSessionEndTimestamp = newEndTs
            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
            repo.setPomodoroSessionEndTimestamp(newEndTs)
        }
    }

    private fun resolveOverlayManager(ctx: Context): InterceptOverlayManager? {
        InterceptOverlayManager.getActiveManager()?.let { return it }
        val repo = prefsRepoRef ?: return null
        if (!Settings.canDrawOverlays(ctx)) return null
        return fallbackOverlayManager ?: InterceptOverlayManager(ctx.applicationContext, repo).also {
            fallbackOverlayManager = it
        }
    }

    private fun handleFaceDownTransition(faceDown: Boolean) {
        if (!faceDown) {
            screenOffJob?.cancel()
            screenOffJob = null
            InterceptOverlayManager.dismissFaceDownWarningIfShowing()
            return
        }

        val ctx = appContextRef ?: return
        val prefs = latestPrefs ?: SharedMonitoringState.currentPreferences ?: return
        if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return

        val bedtimeActive = SharedMonitoringState.isBedtimeActive && prefs.bedtimeFaceDownOnly
        val pomodoroActive = SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            prefs.pomodoroFaceDownOnly

        if (!bedtimeActive && !pomodoroActive) return

        if (pomodoroActive && SharedMonitoringState.isPomodoroPaused && SharedMonitoringState.isPomodoroPausedByFaceDown) {
            val repo = prefsRepoRef
            if (repo != null) {
                val now = System.currentTimeMillis()
                pomodoroTracker.update(true, now)
                SharedMonitoringState.isPomodoroPaused = false
                SharedMonitoringState.isPomodoroPausedByFaceDown = false
                scope.launch {
                    resumePomodoroFromFaceDown(repo, prefs, now)
                }
            }
        }

        val powerManager = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isScreenOn = powerManager?.isInteractive == true
        if (!isScreenOn) {
            faceDownAppliedScreenOff = true
            monitor?.armFaceUpWake()
            return
        }

        val overlayMgr = resolveOverlayManager(ctx)
        val useFullScreenBedtime = bedtimeActive && SharedMonitoringState.isBedtimeStrictLockMode
        val useFullScreenPomodoro = pomodoroActive && SharedMonitoringState.isPomodoroStrictLockMode && !prefs.pomodoroRelaxedMode

        if (useFullScreenBedtime && overlayMgr != null && !InterceptOverlayManager.isBedtimeStrictLockOverlayShowing) {
            overlayMgr.showBedtimeStrictLockOverlay(
                packageName = ctx.packageName,
                allowedPackages = SharedMonitoringState.bedtimeWhitelistedPackages,
                onLaunchAllowedApp = {},
                onBedtimeFinished = {}
            )
        } else if (useFullScreenPomodoro && overlayMgr != null && !InterceptOverlayManager.isStrictLockOverlayShowing) {
            overlayMgr.showStrictPhoneLockOverlay(
                packageName = ctx.packageName,
                sessionEndTimestamp = SharedMonitoringState.pomodoroSessionEndTimestamp,
                allowedPackages = SharedMonitoringState.pomodoroAllowedPackages,
                isCountUp = SharedMonitoringState.isPomodoroCountUp,
                sessionStartTimestamp = SharedMonitoringState.pomodoroSessionStartTimestamp,
                onLaunchAllowedApp = {},
                onTimerFinished = {}
            )
        } else if (!useFullScreenBedtime && !useFullScreenPomodoro && overlayMgr != null) {
            overlayMgr.showFaceDownScreenOffOverlay(
                countdownSeconds = 3,
                onDismiss = {
                    screenOffJob?.cancel()
                    screenOffJob = null
                }
            )
        }

        screenOffJob?.cancel()
        screenOffJob = scope.launch {
            delay(3_000L)
            if (monitor?.isFaceDown != true) return@launch
            if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return@launch
            InterceptOverlayManager.dismissFaceDownWarningIfShowing()
            val locked = lockScreenForBatterySaver(ctx)
            if (locked) {
                faceDownAppliedScreenOff = true
                mainHandler.post { monitor?.armFaceUpWake() }
            }
        }
    }

    private fun handleFaceUpWake() {
        if (!faceDownAppliedScreenOff) return
        faceDownAppliedScreenOff = false
        val ctx = appContextRef ?: return
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (pm.isInteractive) return
            @Suppress("DEPRECATION")
            val wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "zenith:face_down_auto_wake"
            )
            wakeLock.acquire(1_000L)
        } catch (_: Exception) {
        }
    }

    private fun lockScreenForBatterySaver(context: Context): Boolean {
        if (ZenithService.requestLockScreen()) return true
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val admin = ComponentName(context, ZenithDeviceAdminReceiver::class.java)
            if (dpm != null && dpm.isAdminActive(admin)) {
                dpm.lockNow()
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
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
