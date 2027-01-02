package com.etrisad.zenith.service

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.model.NeuroWakeConfig
import com.etrisad.zenith.data.model.NeuroWakeHistoryEntry
import com.etrisad.zenith.data.model.NeuroWakeSessionResult
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.receiver.AlarmBroadcastReceiver
import com.etrisad.zenith.service.neuro.WakeSensorMonitor
import com.etrisad.zenith.service.neuro.WakeSensorUiState
import com.etrisad.zenith.util.AlarmChainHelper
import com.etrisad.zenith.util.AlarmSchedulePolicy
import com.etrisad.zenith.ui.components.AlarmOverlayContent
import com.etrisad.zenith.ui.components.pausepoint.AlarmDismissTasks
import com.etrisad.zenith.ui.components.pausepoint.PausePointEngine
import com.etrisad.zenith.ui.components.pausepoint.PausePointTaskType
import com.etrisad.zenith.ui.theme.ZenithTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

class AlarmOverlayActivity : ComponentActivity() {

    private var playbackService: AlarmPlaybackService? = null
    private var bound = false
    private var pendingPickupSignal = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val svc = (service as AlarmPlaybackService.LocalBinder).getService()
            playbackService = svc
            bound = true
            if (pendingPickupSignal) {
                pendingPickupSignal = false
                svc.onUserPickedUpPhone()
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            playbackService = null
            bound = false
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeLockRenewalJob: kotlinx.coroutines.Job? = null
    private var autoDismissJob: kotlinx.coroutines.Job? = null

    @Volatile
    private var isAlarmActive = false

    private var alarmTime: String = "07:00"
    private var alarmId: Long = 0L
    private var snoozeCount by mutableIntStateOf(0)
    private var cachedSnoozeDurationMinutes: Int = 5
    private var cachedSnoozeMaxCount: Int = 3
    private var testMathChallenge: Boolean = false
    private var testAlarmJson: String? = null
    private var testGradualVolume: Boolean = false
    private var restartKey by mutableIntStateOf(0)
    private data class WakeUpSlot(
        var offsetMs: Long = 0L,
        var windowStartMs: Long = 0L,
        var packages: List<String> = emptyList(),
        var complete: Boolean = false
    )
    private val wakeUpSlots = mutableMapOf<String, WakeUpSlot>()
    private var wakeUpRollJob: kotlinx.coroutines.Job? = null

    private var wakeUpTrackingActive by mutableStateOf(false)
    private var wakeUpStartTime by mutableLongStateOf(0L)
    private var wakeUpAccumulatedSeconds by mutableIntStateOf(0)
    private var wakeUpComplete by mutableStateOf(false)
    private var wakeUpNeedsPermission by mutableStateOf(false)
    private var wakeUpJob: kotlinx.coroutines.Job? = null
    private var wakeSensorMonitor: WakeSensorMonitor? = null
    private var lastNeuroRelapseScheduled = false
    private var alarmFiredAtMs: Long = 0L
    private var lastNeuroResult: NeuroWakeSessionResult? = null
    private val wakeHistoryRecorded = AtomicBoolean(false)
    private var wakeHistoryJob: kotlinx.coroutines.Job? = null
    private val actionInProgress = AtomicBoolean(false)
    @Volatile
    private var isInForeground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SharedMonitoringState.isZenithAlarmRinging = true
        InterceptOverlayManager.dismissForAlarm()
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        isShowing = true
        isAlarmActive = true
        alarmFiredAtMs = System.currentTimeMillis()
        lastNeuroResult = null
        wakeHistoryRecorded.set(false)
        wakeHistoryJob = null
        actionInProgress.set(false)

        alarmTime = intent?.getStringExtra(EXTRA_ALARM_TIME) ?: "07:00"
        alarmId = intent?.getLongExtra(AlarmBroadcastReceiver.EXTRA_ALARM_ID, 0L) ?: 0L
        showingAlarmKey = AlarmChainHelper.alarmKey(alarmId, alarmTime)
        testMathChallenge = intent?.getBooleanExtra(EXTRA_TEST_MATH_CHALLENGE, false) ?: false
        testAlarmJson = intent?.getStringExtra(EXTRA_TEST_ALARM_JSON)
        testGradualVolume = intent?.getBooleanExtra(EXTRA_TEST_GRADUAL_VOLUME, false) ?: false
        val incomingSnoozeCount = (intent?.getIntExtra(EXTRA_SNOOZE_COUNT, 0) ?: 0).coerceAtLeast(0)
        snoozeCount = if (testAlarmJson != null) {
            incomingSnoozeCount
        } else {
            maxOf(incomingSnoozeCount, AlarmBroadcastReceiver.activeSnoozeCount(this, alarmTime, alarmId))
        }

        val testJson = testAlarmJson
        if (testJson != null) AlarmPlaybackService.startTest(this, alarmTime, testJson)
        else if (!AlarmPlaybackService.isPlaying.value) AlarmPlaybackService.start(this, alarmTime, alarmId, snoozeCount)
        bindService(Intent(this, AlarmPlaybackService::class.java), connection, Context.BIND_AUTO_CREATE)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        scheduleAutoDismiss()

        setContent {
            key(restartKey) {
                val userPreferencesRepository = (application as ZenithApplication).userPreferencesRepository
                val userPreferences by userPreferencesRepository.userPreferencesFlow.collectAsState(
                    initial = UserPreferences()
                )

                val testAlarm = remember(testAlarmJson) {
                    testAlarmJson?.let { json ->
                        runCatching { userPreferencesRepository.parseAlarms(json).firstOrNull() }.getOrNull()
                    }
                }

                val currentAlarm = remember(userPreferences.alarmsJson, testAlarm, alarmId, alarmTime) {
                    testAlarm ?: AlarmChainHelper.findAlarm(
                        userPreferencesRepository.parseAlarms(userPreferences.alarmsJson),
                        alarmId, alarmTime
                    )
                }
                androidx.compose.runtime.SideEffect {
                    if (currentAlarm != null) {
                        cachedSnoozeDurationMinutes = currentAlarm.snoozeDurationMinutes
                        cachedSnoozeMaxCount = currentAlarm.snoozeMaxCount
                    }
                }
                val wakeUpAppPackageNames by produceState(
                    initialValue = emptyList<String>(),
                    key1 = currentAlarm
                ) {
                    val raw = currentAlarm?.wakeUpAppPackageNames ?: emptyList()
                    value = withContext(Dispatchers.IO) { filterLaunchablePackages(raw) }
                }

                val wakeUpAppNames by produceState(
                    initialValue = emptyMap<String, String>(),
                    key1 = wakeUpAppPackageNames
                ) {
                    val pkgs = wakeUpAppPackageNames
                    value = withContext(Dispatchers.IO) {
                        pkgs.associateWith { pkg ->
                            try {
                                packageManager.getApplicationLabel(
                                    packageManager.getApplicationInfo(pkg, 0)
                                ).toString()
                            } catch (_: Exception) { pkg }
                        }
                    }
                }

                val wakeUpAppDurationSeconds = remember(currentAlarm, wakeUpAppPackageNames) {
                    if (wakeUpAppPackageNames.isEmpty()) 0
                    else (currentAlarm?.wakeUpAppDurationSeconds ?: 120).coerceIn(5, 600)
                }
                val dismissTaskTypes = remember(currentAlarm, testMathChallenge) {
                    if (testMathChallenge) setOf(PausePointTaskType.MATH)
                    else AlarmDismissTasks.effectiveTypes(
                        currentAlarm?.dismissTaskTypeNames ?: emptySet(),
                        currentAlarm?.mathChallengeEnabled ?: false
                    )
                }
                val pausePointQrCodes = userPreferences.pausePointQrCodes
                val pausePointNfcTagIds = userPreferences.pausePointNfcTagIds
                val dismissTask = remember(
                    dismissTaskTypes, alarmId, alarmTime,
                    userPreferences.pausePointConfig, pausePointQrCodes, pausePointNfcTagIds
                ) {
                    if (dismissTaskTypes.isEmpty()) null
                    else PausePointEngine.generateTask(
                        enabledTypes = dismissTaskTypes,
                        config = userPreferences.pausePointConfig,
                        qrCodes = pausePointQrCodes,
                        nfcTagIds = pausePointNfcTagIds
                    )
                }

                val darkTheme = when (userPreferences.themeConfig) {
                    ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
                    ThemeConfig.LIGHT -> false
                    ThemeConfig.DARK -> true
                }
                androidx.compose.runtime.LaunchedEffect(wakeUpAppPackageNames, alarmTime, alarmId) {
                    wakeUpNeedsPermission = wakeUpAppPackageNames.isNotEmpty() && !hasUsageAccess()
                    if (wakeUpAppPackageNames.isNotEmpty() && !wakeUpTrackingActive && !wakeUpComplete) {
                        resumeWakeUpTracking(wakeUpAppPackageNames, wakeUpAppDurationSeconds)
                    }
                }

                val neuroWakeConfig = remember(currentAlarm) {
                    currentAlarm?.neuroWakeConfig ?: NeuroWakeConfig()
                }

                val activeSensorMonitor = remember(neuroWakeConfig.enabled, restartKey) {
                    if (neuroWakeConfig.enabled) {
                        WakeSensorMonitor(
                            context = this@AlarmOverlayActivity,
                            onPhonePickedUp = {
                                val svc = playbackService
                                if (svc != null) svc.onUserPickedUpPhone()
                                else pendingPickupSignal = true
                            },
                            onFlatRelapseDetected = {
                                if (neuroWakeConfig.posturalUprightLockEnabled) {
                                    playbackService?.onNeuroInertiaOrPostureRelapse()
                                }
                            }
                        )
                    } else null
                }

                androidx.compose.runtime.DisposableEffect(activeSensorMonitor) {
                    wakeSensorMonitor = activeSensorMonitor
                    activeSensorMonitor?.start()
                    onDispose {
                        activeSensorMonitor?.stop()
                        if (wakeSensorMonitor === activeSensorMonitor) wakeSensorMonitor = null
                    }
                }

                val wakeSensorState by if (activeSensorMonitor != null) {
                    activeSensorMonitor.state.collectAsState()
                } else {
                    remember { mutableStateOf(WakeSensorUiState()) }
                }

                val sentinelPhase by AlarmPlaybackService.sentinelPhase.collectAsState()

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPreferences.dynamicColor,
                    fontOption = userPreferences.fontOption,
                    expressiveColors = userPreferences.expressiveColors,
                    gsFlexSettings = userPreferences.gsFlexSettings
                ) {
                    AlarmOverlayContent(
                        alarmTime = alarmTime,
                        alarmName = currentAlarm?.name ?: "Alarm",
                        snoozeDurationMinutes = currentAlarm?.snoozeDurationMinutes ?: 5,
                        onDismiss = {
                            dismissWithAutoRepeat()
                        },
                        onStopAlarm = {
                            dismissWithAutoRepeat()
                        },
                        onSnooze = {
                            snooze()
                        },
                        snoozeCount = snoozeCount,
                        snoozeMaxCount = currentAlarm?.snoozeMaxCount ?: 3,
                        dismissTask = dismissTask,
                        wakeUpAppPackageNames = wakeUpAppPackageNames,
                        wakeUpAppNames = wakeUpAppNames,
                        wakeUpAppDurationSeconds = wakeUpAppDurationSeconds,
                        wakeUpAccumulatedSeconds = wakeUpAccumulatedSeconds,
                        wakeUpComplete = wakeUpComplete,
                        onWakeUpAppOpened = { pkg ->
                            handleWakeUpAppOpened(pkg, wakeUpAppPackageNames, wakeUpAppDurationSeconds)
                        },
                        onWakeUpDismiss = {
                            dismissAfterWakeUpVerified()
                        },
                        wakeUpNeedsPermission = wakeUpNeedsPermission,
                        onOpenUsageSettings = {
                            openUsageAccessSettings()
                        },
                        neuroWakeConfig = neuroWakeConfig,
                        wakeSensorState = wakeSensorState,
                        sentinelPhase = sentinelPhase,
                        onNeuroGateOpened = {
                            val svc = playbackService
                            if (svc != null) svc.onUserPickedUpPhone()
                            else pendingPickupSignal = true
                        },
                        onRequestScreenBrightness = { brightness ->
                            applyScreenBrightness(brightness)
                        },
                        onNeuroInertiaSpike = {
                            playbackService?.onNeuroInertiaOrPostureRelapse()
                        },
                        onNeuroRecovered = {
                            playbackService?.onNeuroRecovered()
                        },
                        onDuckAudioForMic = { ducked ->
                            playbackService?.setExternalDucking(ducked)
                        },
                        onNeuroBreathHaptic = { isInhale ->
                            playbackService?.triggerBreathHaptic(isInhale)
                        },
                        onNeuroWakeCompleted = { result ->
                            lastNeuroRelapseScheduled = neuroWakeConfig.relapseGuardEnabled
                            lastNeuroResult = result
                            recordWakeHistoryEntry(
                                alarmName = currentAlarm?.name ?: "Alarm",
                                alarmTime = alarmTime,
                                usedSentinel = true,
                                profileName = neuroWakeConfig.profile.name,
                                neuroResult = result
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isInForeground = true
        if (wakeUpNeedsPermission && hasUsageAccess()) {
            wakeUpNeedsPermission = false
        }
    }

    override fun onPause() {
        isInForeground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newAlarmTime = intent.getStringExtra(EXTRA_ALARM_TIME) ?: return
        val newAlarmId = intent.getLongExtra(AlarmBroadcastReceiver.EXTRA_ALARM_ID, 0L)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val currentKey = AlarmChainHelper.alarmKey(alarmId, alarmTime)
        val newKey = AlarmChainHelper.alarmKey(newAlarmId, newAlarmTime)
        val fromNotification = intent.getBooleanExtra(EXTRA_FROM_NOTIFICATION, false)
        val isRetrigger = intent.getBooleanExtra(AlarmBroadcastReceiver.EXTRA_IS_RETRIGGER, false)
        val incomingSnoozeCount = intent.getIntExtra(EXTRA_SNOOZE_COUNT, 0).coerceAtLeast(0)

        if (newKey == currentKey && isAlarmActive && (fromNotification || (isRetrigger && isInForeground))) {
            snoozeCount = maxOf(snoozeCount, incomingSnoozeCount)
            return
        }

        if (newKey != currentKey) {
            suspendWakeUpForSwitch()
        }
        alarmTime = newAlarmTime
        alarmId = newAlarmId
        showingAlarmKey = newKey
        isShowing = true
        testMathChallenge = intent.getBooleanExtra(EXTRA_TEST_MATH_CHALLENGE, false)
        testAlarmJson = intent.getStringExtra(EXTRA_TEST_ALARM_JSON)
        testGradualVolume = intent.getBooleanExtra(EXTRA_TEST_GRADUAL_VOLUME, false)
        snoozeCount = if (testAlarmJson != null) {
            incomingSnoozeCount
        } else {
            maxOf(incomingSnoozeCount, AlarmBroadcastReceiver.activeSnoozeCount(this, alarmTime, alarmId))
        }
        val slot = wakeUpSlots[newKey]
        wakeUpAccumulatedSeconds = ((slot?.offsetMs ?: 0L) / 1000).toInt()
        wakeUpComplete = slot?.complete ?: false
        wakeUpTrackingActive = false
        pendingPickupSignal = false
        lastNeuroRelapseScheduled = false
        alarmFiredAtMs = System.currentTimeMillis()
        lastNeuroResult = null
        wakeHistoryRecorded.set(false)
        wakeHistoryJob = null
        actionInProgress.set(false)
        applyScreenBrightness(-1f)
        restartKey++

        isAlarmActive = true
        SharedMonitoringState.isZenithAlarmRinging = true
        scheduleAutoDismiss()
        val retestJson = testAlarmJson
        if (retestJson != null) AlarmPlaybackService.startTest(this, alarmTime, retestJson)
        else AlarmPlaybackService.start(this, alarmTime, alarmId, snoozeCount)
    }

    private fun recordWakeHistoryEntry(
        alarmName: String,
        alarmTime: String,
        usedSentinel: Boolean,
        profileName: String,
        neuroResult: NeuroWakeSessionResult?
    ): kotlinx.coroutines.Job? {
        if (!wakeHistoryRecorded.compareAndSet(false, true)) return wakeHistoryJob
        val dismissedAt = System.currentTimeMillis()
        val firedAt = if (alarmFiredAtMs > 0L) alarmFiredAtMs else dismissedAt
        val capturedSnooze = snoozeCount.coerceAtLeast(0)
        val repo = (application as ZenithApplication).userPreferencesRepository
        val job = persistenceScope.launch {
            try {
                repo.recordNeuroWakeSession(
                    NeuroWakeHistoryEntry(
                        timestampMs = dismissedAt,
                        alarmTime = alarmTime,
                        readinessScore = neuroResult?.readinessScore ?: 0,
                        medianReactionMs = neuroResult?.medianReactionMs ?: 0,
                        lapseCount = neuroResult?.lapseCount ?: 0,
                        noGoErrors = neuroResult?.noGoErrors ?: 0,
                        roomLightBonusApplied = neuroResult?.roomLightBonusApplied ?: false,
                        vocalVerified = neuroResult?.vocalVerified ?: false,
                        breathVerifiedByMic = neuroResult?.breathVerifiedByMic ?: false,
                        profileName = profileName,
                        alarmName = alarmName,
                        alarmFiredAtMs = firedAt,
                        dismissedAtMs = dismissedAt,
                        snoozeCount = capturedSnooze,
                        usedSentinel = usedSentinel
                    )
                )
            } catch (_: Exception) { }
        }
        wakeHistoryJob = job
        return job
    }

    private fun dismissWithAutoRepeat() {
        if (!actionInProgress.compareAndSet(false, true)) return
        autoDismissJob?.cancel()
        autoDismissJob = null
        if (testAlarmJson != null) {
            val capturedTestJson = testAlarmJson!!
            val capturedTime = alarmTime
            val capturedResult = lastNeuroResult
            lifecycleScope.launch(Dispatchers.IO) {
                withContext(NonCancellable) {
                    val testParsed = runCatching {
                        (application as ZenithApplication).userPreferencesRepository
                            .parseAlarms(capturedTestJson).firstOrNull()
                    }.getOrNull()
                    val job = recordWakeHistoryEntry(
                        alarmName = testParsed?.name ?: "Alarm",
                        alarmTime = capturedTime,
                        usedSentinel = testParsed?.neuroWakeConfig?.enabled == true,
                        profileName = testParsed?.neuroWakeConfig?.profile?.name ?: "STANDARD",
                        neuroResult = capturedResult
                    )
                    withTimeoutOrNull(3_000L) { job?.join() }
                }
                withContext(Dispatchers.Main) {
                    stopAlarmAndFinish()
                }
            }
            return
        }
        val appContext = applicationContext
        val dismissAt = System.currentTimeMillis()
        val wantId = alarmId
        val wantTime = alarmTime
        val capturedResult = lastNeuroResult
        lifecycleScope.launch(Dispatchers.IO) {
            withContext(NonCancellable) {
                val userPreferencesRepository = (application as ZenithApplication).userPreferencesRepository
                val prefs = try {
                    userPreferencesRepository.userPreferencesFlow.first()
                } catch (_: Exception) {
                    UserPreferences()
                }

                val alarms = userPreferencesRepository.parseAlarms(prefs.alarmsJson)
                val currentAlarm = AlarmChainHelper.findAlarm(alarms, wantId, wantTime)
                val historyJob = recordWakeHistoryEntry(
                    alarmName = currentAlarm?.name ?: "Alarm",
                    alarmTime = wantTime,
                    usedSentinel = currentAlarm?.neuroWakeConfig?.enabled == true,
                    profileName = currentAlarm?.neuroWakeConfig?.profile?.name ?: "STANDARD",
                    neuroResult = capturedResult
                )
                val resolvedId = currentAlarm?.id ?: wantId

                val autoRepeat = currentAlarm?.autoRepeatEnabled ?: prefs.alarmAutoRepeatEnabled
                val neuro = currentAlarm?.neuroWakeConfig
                val useRelapseGuard = neuro != null && neuro.enabled && neuro.relapseGuardEnabled
                val isOnce = currentAlarm?.days?.isEmpty() ?: true
                val isRecurring = !isOnce

                AlarmBroadcastReceiver.clearSnoozeState(appContext, wantTime, resolvedId)
                AlarmBroadcastReceiver.recordAlarmDismiss(appContext, wantTime, resolvedId)
                AlarmBroadcastReceiver.cancelFiringNotification(appContext)
                AlarmBroadcastReceiver.cancelReTrigger(appContext, wantTime, resolvedId)
                if (isRecurring && currentAlarm != null) {
                    AlarmBroadcastReceiver.scheduleNextRecurringAlarm(appContext, currentAlarm)
                }

                if (useRelapseGuard) {
                    AlarmBroadcastReceiver.cancelUsageCheck(appContext, wantTime, resolvedId)
                    AlarmBroadcastReceiver.cancelSmartWakeReminder(appContext)
                    AlarmBroadcastReceiver.scheduleRelapseGuardCheck(
                        appContext, wantTime, isOnce, resolvedId, delayMinutes = 8
                    )
                } else if (autoRepeat) {
                    AlarmBroadcastReceiver.scheduleUsageCheck(
                        appContext, wantTime, isOnce, 0, resolvedId, dismissAt
                    )
                    AlarmBroadcastReceiver.showAutoRepeatReminderNotification(
                        appContext, wantTime, resolvedId
                    )
                } else {
                    AlarmBroadcastReceiver.cancelUsageCheck(appContext, wantTime, resolvedId)
                    AlarmBroadcastReceiver.cancelSmartWakeReminder(appContext)
                    if (isOnce && currentAlarm != null) {
                        try {
                            userPreferencesRepository.updateAlarm(currentAlarm.copy(enabled = false))
                        } catch (_: Exception) { }
                        AlarmBroadcastReceiver.cancelAlarm(appContext, wantTime, resolvedId)
                    }
                }

                withTimeoutOrNull(3_000L) { historyJob?.join() }
            }

            withContext(Dispatchers.Main) {
                stopAlarmAndFinish()
            }
        }
    }

    private fun dismissAfterWakeUpVerified() {
        if (!actionInProgress.compareAndSet(false, true)) return
        autoDismissJob?.cancel()
        autoDismissJob = null
        if (testAlarmJson != null) {
            stopAlarmAndFinish()
            return
        }
        val appContext = applicationContext
        val wantId = alarmId
        val wantTime = alarmTime
        val capturedResult = lastNeuroResult
        lifecycleScope.launch(Dispatchers.IO) {
            withContext(NonCancellable) {
                val userPreferencesRepository = (application as ZenithApplication).userPreferencesRepository
                val alarms = try {
                    userPreferencesRepository.parseAlarms(
                        userPreferencesRepository.userPreferencesFlow.first().alarmsJson
                    )
                } catch (_: Exception) {
                    emptyList()
                }
                val currentAlarm = AlarmChainHelper.findAlarm(alarms, wantId, wantTime)
                val historyJob = recordWakeHistoryEntry(
                    alarmName = currentAlarm?.name ?: "Alarm",
                    alarmTime = wantTime,
                    usedSentinel = currentAlarm?.neuroWakeConfig?.enabled == true,
                    profileName = currentAlarm?.neuroWakeConfig?.profile?.name ?: "STANDARD",
                    neuroResult = capturedResult
                )
                val resolvedId = currentAlarm?.id ?: wantId
                val isOnce = currentAlarm?.days?.isEmpty() ?: true

                AlarmBroadcastReceiver.clearSnoozeState(appContext, wantTime, resolvedId)
                AlarmBroadcastReceiver.recordAlarmDismiss(appContext, wantTime, resolvedId)
                AlarmBroadcastReceiver.cancelSmartChain(appContext, wantTime, resolvedId)

                if (!isOnce && currentAlarm != null) {
                    AlarmBroadcastReceiver.scheduleNextRecurringAlarm(appContext, currentAlarm)
                } else if (isOnce && currentAlarm != null) {
                    try {
                        userPreferencesRepository.updateAlarm(currentAlarm.copy(enabled = false))
                    } catch (_: Exception) { }
                    AlarmBroadcastReceiver.cancelAlarm(appContext, wantTime, resolvedId)
                }

                withTimeoutOrNull(3_000L) { historyJob?.join() }
            }

            withContext(Dispatchers.Main) {
                stopAlarmAndFinish()
            }
        }
    }

    private fun snooze() {
        if (testAlarmJson != null) {
            stopAlarmAndFinish()
            return
        }
        if (!actionInProgress.compareAndSet(false, true)) return
        autoDismissJob?.cancel()
        autoDismissJob = null

        val appContext = applicationContext
        val wantId = alarmId
        val wantTime = alarmTime
        val wantSnoozeCount = snoozeCount
        val fallbackDuration = cachedSnoozeDurationMinutes
        val fallbackMax = cachedSnoozeMaxCount
        lifecycleScope.launch(Dispatchers.IO) {
            var scheduled = false
            withContext(NonCancellable) {
                val alarm = try {
                    val userPreferencesRepository = (application as ZenithApplication).userPreferencesRepository
                    val prefs = userPreferencesRepository.userPreferencesFlow.first()
                    val alarms = userPreferencesRepository.parseAlarms(prefs.alarmsJson)
                    AlarmChainHelper.findAlarm(alarms, wantId, wantTime)
                } catch (_: Exception) {
                    null
                }
                val resolvedId = alarm?.id ?: wantId
                val snoozeDuration = alarm?.snoozeDurationMinutes ?: fallbackDuration
                val snoozeMax = alarm?.snoozeMaxCount ?: fallbackMax

                val plan = AlarmSchedulePolicy.resolveSnoozePlan(
                    currentSnoozeCount = wantSnoozeCount,
                    snoozeDurationMinutes = snoozeDuration,
                    snoozeMaxCount = snoozeMax
                )
                if (plan != null) {
                    AlarmBroadcastReceiver.scheduleSnoozeAlarm(
                        appContext,
                        wantTime,
                        plan.effectiveDurationMinutes,
                        plan.nextSnoozeCount,
                        resolvedId
                    )
                    scheduled = true
                }
            }

            withContext(Dispatchers.Main) {
                if (scheduled) {
                    stopAlarmAndFinish()
                } else {
                    actionInProgress.set(false)
                    scheduleAutoDismiss()
                }
            }
        }
    }

    private fun scheduleAutoDismiss() {
        autoDismissJob?.cancel()
        autoDismissJob = lifecycleScope.launch {
            delay(ALARM_AUTO_DISMISS_MS)
            if (isAlarmActive) {
                stopAlarmAndFinish()
            }
        }
    }

    private fun applyScreenBrightness(brightness: Float) {
        try {
            val lp = window.attributes
            lp.screenBrightness = if (brightness < 0f) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                brightness.coerceIn(0.05f, 1.0f)
            }
            window.attributes = lp
        } catch (_: Exception) { }
    }

    private fun stopAlarmAndFinish() {
        isAlarmActive = false
        SharedMonitoringState.isZenithAlarmRinging = false
        isShowing = false
        showingAlarmKey = null
        applyScreenBrightness(-1f)
        wakeSensorMonitor?.stop()
        wakeSensorMonitor = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        autoDismissJob?.cancel()
        autoDismissJob = null
        wakeLockRenewalJob?.cancel()
        wakeLockRenewalJob = null
        wakeUpJob?.cancel()
        wakeUpJob = null
        try {
            AlarmBroadcastReceiver.cancelFiringNotification(this)
        } catch (_: Exception) { }
        if (bound) {
            playbackService?.stopPlayback()
            try { unbindService(connection) } catch (_: Exception) {}
            bound = false
        } else {
            playbackService?.stopPlayback()
        }
        try { stopService(Intent(this, AlarmPlaybackService::class.java)) } catch (_: Exception) { }
        if (wakeLock?.isHeld == true) {
            try { wakeLock?.release() } catch (_: Exception) { }
        }
        wakeLock = null
        ensureMonitoringServicesAlive()
        finish()
    }

    private fun ensureMonitoringServicesAlive() {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return
        try {
            AppUsageMonitorService.startMonitorService(
                applicationContext,
                action = "com.etrisad.zenith.action.REFRESH_DATA",
                fromForeground = true
            )
        } catch (_: Exception) { }
        if (ZenithService.isServiceRunning) {
            try {
                startService(Intent(applicationContext, ZenithService::class.java).apply {
                    action = "com.etrisad.zenith.action.REFRESH_DATA"
                })
            } catch (_: Exception) { }
        }
    }

    override fun onDestroy() {
        isAlarmActive = false
        SharedMonitoringState.isZenithAlarmRinging = false
        applyScreenBrightness(-1f)
        wakeSensorMonitor?.stop()
        wakeSensorMonitor = null
        isShowing = false
        showingAlarmKey = null
        clearAllWakeUpState()

        if (bound) {
            try { unbindService(connection) } catch (_: Exception) {}
            bound = false
        }
        super.onDestroy()

        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        wakeLock = null
    }
    private fun requestUnlockForExternalLaunch() {
        try {
            val keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            if (keyguardManager.isKeyguardLocked) {
                keyguardManager.requestDismissKeyguard(this, null)
            }
        } catch (_: Exception) { }
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            val appOps = getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = appOps.unsafeCheckOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName
            )
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            true
        }
    }

    private fun openUsageAccessSettings() {
        requestUnlockForExternalLaunch()
        try {
            startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) { }
        }
    }

    private fun filterLaunchablePackages(packages: List<String>): List<String> {
        if (packages.isEmpty()) return emptyList()
        return packages.filter { pkg ->
            try {
                packageManager.getApplicationInfo(pkg, 0)
                packageManager.getLaunchIntentForPackage(pkg) != null
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun handleWakeUpAppOpened(packageName: String, appPackages: List<String>, durationSeconds: Int) {
        val intent = try {
            packageManager.getLaunchIntentForPackage(packageName)
        } catch (_: Exception) { null }
        if (intent != null) {
            if (!wakeUpTrackingActive) {
                resumeWakeUpTracking(appPackages, durationSeconds)
            }
            requestUnlockForExternalLaunch()
            try {
                startActivity(intent)
            } catch (_: Exception) {
                android.widget.Toast.makeText(this, "Couldn't open app", android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            android.widget.Toast.makeText(this, "App couldn't be opened", android.widget.Toast.LENGTH_SHORT).show()
            requestUnlockForExternalLaunch()
            try {
                startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.parse("package:$packageName")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) { }
        }
    }
    private fun resumeWakeUpTracking(appPackages: List<String>, durationSeconds: Int) {
        val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
        val slot = wakeUpSlots.getOrPut(key) { WakeUpSlot() }
        synchronized(slot) {
            if (slot.complete) {
                wakeUpAccumulatedSeconds = (slot.offsetMs / 1000).toInt()
                wakeUpComplete = true
                wakeUpTrackingActive = false
                return
            }
        }
        rollWakeUpWindowIntoOffset()
        val now = System.currentTimeMillis()
        synchronized(slot) {
            slot.packages = appPackages
            slot.windowStartMs = now
            wakeUpAccumulatedSeconds = (slot.offsetMs / 1000).toInt()
        }
        wakeUpStartTime = now
        wakeUpComplete = false
        wakeUpTrackingActive = true
        startWakeUpTracking(appPackages, durationSeconds)
    }
    private fun suspendWakeUpForSwitch() {
        wakeUpJob?.cancel()
        wakeUpJob = null
        wakeUpTrackingActive = false
        rollWakeUpWindowIntoOffset()
    }

    private fun rollWakeUpWindowIntoOffset() {
        val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
        val slot = wakeUpSlots[key] ?: return
        val start: Long
        val pkgs: Set<String>
        synchronized(slot) {
            start = slot.windowStartMs
            pkgs = slot.packages.toSet()
            if (start <= 0L || pkgs.isEmpty()) return
            slot.windowStartMs = 0L
        }
        val slotRef = slot
        val end = System.currentTimeMillis()
        wakeUpRollJob = lifecycleScope.launch(Dispatchers.IO) {
            val windowMs = getAccumulatedForegroundMs(pkgs, start, end)
            if (windowMs > 0L) {
                synchronized(slotRef) {
                    slotRef.offsetMs = AlarmChainHelper.mergeWakeUpOffset(slotRef.offsetMs, windowMs)
                }
            }
        }
    }

    private fun clearAllWakeUpState() {
        wakeUpJob?.cancel()
        wakeUpJob = null
        wakeUpRollJob?.cancel()
        wakeUpRollJob = null
        synchronized(wakeUpSlots) {
            wakeUpSlots.clear()
        }
        wakeUpTrackingActive = false
        wakeUpAccumulatedSeconds = 0
        wakeUpComplete = false
        wakeUpStartTime = 0L
    }

    private fun startWakeUpTracking(appPackages: List<String> = emptyList(), durationSeconds: Int = 120) {
        val wantId = alarmId
        val wantTime = alarmTime
        val key = AlarmChainHelper.alarmKey(wantId, wantTime)
        val slot = wakeUpSlots.getOrPut(key) { WakeUpSlot() }
        synchronized(slot) {
            if (slot.complete) {
                if (AlarmChainHelper.alarmKey(alarmId, alarmTime) == key) {
                    wakeUpComplete = true
                    wakeUpTrackingActive = false
                }
                return
            }
        }
        wakeUpJob?.cancel()
        wakeUpJob = lifecycleScope.launch(Dispatchers.IO) {
            val repo = (application as ZenithApplication).userPreferencesRepository
            val snapshot = try {
                repo.getAlarmsSnapshot()
            } catch (_: Exception) { emptyList() }
            val configured = AlarmChainHelper.findAlarm(snapshot, wantId, wantTime)
            val packages = appPackages.ifEmpty { configured?.wakeUpAppPackageNames ?: emptyList() }
            val duration = if (durationSeconds != 120 || appPackages.isNotEmpty()) durationSeconds
            else configured?.wakeUpAppDurationSeconds ?: 120
            if (packages.isEmpty() || duration <= 0) {
                withContextForMainSync {
                    if (AlarmChainHelper.alarmKey(alarmId, alarmTime) == key) {
                        wakeUpComplete = true
                        wakeUpTrackingActive = false
                    }
                }
                return@launch
            }
            synchronized(slot) {
                slot.packages = packages
                if (slot.windowStartMs <= 0L) {
                    slot.windowStartMs = System.currentTimeMillis()
                }
            }
            while (true) {
                delay(3000)
                if (!hasUsageAccess()) {
                    withContext(Dispatchers.Main) { wakeUpNeedsPermission = true }
                    continue
                }
                val windowStart: Long
                val savedOffset: Long
                synchronized(slot) {
                    windowStart = slot.windowStartMs
                    savedOffset = slot.offsetMs
                }
                val windowMs = getAccumulatedForegroundMs(
                    packages.toSet(),
                    windowStart
                )
                val totalMs = AlarmChainHelper.mergeWakeUpOffset(savedOffset, windowMs)
                withContext(Dispatchers.Main) {
                    if (AlarmChainHelper.alarmKey(alarmId, alarmTime) != key) return@withContext
                    wakeUpAccumulatedSeconds = (totalMs / 1000).toInt()
                    if (AlarmChainHelper.isWakeUpComplete(totalMs, duration)) {
                        synchronized(slot) {
                            slot.complete = true
                            slot.offsetMs = totalMs
                        }
                        wakeUpComplete = true
                        wakeUpTrackingActive = false
                        wakeUpNeedsPermission = false
                        wakeUpJob?.cancel()
                        return@withContext
                    }
                }
            }
        }
    }

    private fun withContextForMainSync(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            lifecycleScope.launch(Dispatchers.Main) { block() }
        }
    }

    private fun getAccumulatedForegroundMs(
        packageNames: Set<String>,
        sinceMs: Long,
        endMs: Long = System.currentTimeMillis()
    ): Long {
        return try {
            if (sinceMs >= endMs) return 0L
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val events = usm.queryEvents(sinceMs, endMs)
            val activeStart = mutableMapOf<String, Long>()
            var total = 0L
            while (events.hasNextEvent()) {
                val event = UsageEvents.Event()
                events.getNextEvent(event)
                if (!packageNames.contains(event.packageName)) continue
                when (event.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND,
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (!activeStart.containsKey(event.packageName)) {
                            activeStart[event.packageName] = event.timeStamp
                        }
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND,
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStart.remove(event.packageName) ?: continue
                        total += (event.timeStamp - start).coerceAtLeast(0L)
                    }
                }
            }
            val now = endMs
            for (start in activeStart.values) {
                total += now - start
            }
            total
        } catch (_: Exception) {
            0L
        }
    }

    companion object {
        private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        const val EXTRA_ALARM_TIME = "extra_alarm_time"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_FROM_NOTIFICATION = "extra_from_notification"
        const val EXTRA_TEST_MATH_CHALLENGE = "extra_test_math_challenge"
        const val EXTRA_TEST_ALARM_JSON = "extra_test_alarm_json"
        const val EXTRA_TEST_GRADUAL_VOLUME = "extra_test_gradual_volume"
        const val ALARM_AUTO_DISMISS_MS = 10 * 60 * 1000L

        @Volatile
        var isShowing = false
        @Volatile
        var showingAlarmKey: String? = null
            private set

        fun start(context: Context, alarmTime: String, alarmId: Long = 0L) {
            val intent = Intent(context, AlarmOverlayActivity::class.java).apply {
                putExtra(EXTRA_ALARM_TIME, alarmTime)
                if (alarmId > 0L) putExtra(AlarmBroadcastReceiver.EXTRA_ALARM_ID, alarmId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            context.startActivity(intent)
        }
        fun startTest(context: Context, alarmTime: String, alarmJson: String) {
            val intent = Intent(context, AlarmOverlayActivity::class.java).apply {
                putExtra(EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_TEST_ALARM_JSON, alarmJson)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            context.startActivity(intent)
        }
    }
}
