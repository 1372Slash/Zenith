package com.etrisad.zenith.service

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.receiver.AlarmBroadcastReceiver
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.ForegroundNotificationStatusMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.service.earlykick.EarlyKickHandler
import com.etrisad.zenith.service.earlykick.EarlyKickManager
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import com.etrisad.zenith.ui.components.overlay.UsageGlimpseOverlayManager
import com.etrisad.zenith.ui.components.pausepoint.PausePointTaskType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class AppUsageMonitorService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        DbLogBuffer.e("ZenithAUMS", "Uncaught coroutine error: ${throwable.message}")
    }
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob + serviceExceptionHandler)
    private lateinit var shieldRepository: ShieldRepository
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var overlayManager: InterceptOverlayManager
    private lateinit var sessionUsageOverlayManager: SessionUsageOverlayManager
    private lateinit var overlayActionHandler: OverlayActionHandler
    private val earlyKickManager get() = SharedMonitoringState.earlyKickManager
    private val earlyKickHandler = EarlyKickHandler(SharedMonitoringState.earlyKickManager)
    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }
    private val powerManager by lazy { getSystemService(POWER_SERVICE) as android.os.PowerManager }
    private val foregroundTracker = ForegroundAppTracker(
        isLauncherPackage = { pkg -> isHomeLauncherPackage(pkg) }
    )
    private var launcherRecheckJob: kotlinx.coroutines.Job? = null
    private var postCloseRecheckJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var lastForegroundApp: String? = null
    private var cachedForegroundApp: String? = null
    private var cachedForegroundAppTime = 0L
    @Volatile
    private var currentShieldCache: ShieldEntity? = null
    @Volatile
    private var currentSessionPackage: String? = null
    @Volatile
    private var lastUsageFetchTime = 0L
    @Volatile
    private var cachedTotalUsage = 0L
    @Volatile
    private var sessionStartTime = 0L
    @Volatile
    private var baseUsageAtSessionStart = 0L
    private val allowedApps get() = shieldRepository.allowedApps
    private val lastAllowedRemainingTime = ConcurrentHashMap<String, Long>()
    private val periodUsageCache = ConcurrentHashMap<String, Long>()
    private var lastLauncherRefreshTime = 0L
    private val systemZone by lazy { ZoneId.systemDefault() }
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private var lastCheckedDayDate: LocalDate? = null
    private var lastCheckedDayStart: Long = 0L

    private var lastCheckedDayTimestamp = 0L
    @Volatile
    private var isScreenOn = true

    private var previouslyActiveScheduleIds = setOf<Long>()

    @Volatile
    private var baseGlobalUsageAtSessionStart = 0L
    @Volatile
    private var cachedTotalGlobalUsage = 0L
    @Volatile
    private var lastGlobalUsageCacheTime = 0L

    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }

    @Volatile
    private var lastHUDUpdateTime = 0L
    private val HUD_UPDATE_INTERVAL = 1000L

    private var usageGlimpseManager: UsageGlimpseOverlayManager? = null
    private var usageGlimpseJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var lastGlimpseShowTime = 0L
    private val GLIMPSE_INTERVAL_MS = 5 * 60 * 1000L
    private val GLIMPSE_DISPLAY_MS = 5000L

    @Volatile
    private var eyeCareCumulativeSeconds = 0
    @Volatile
    private var eyeCareOnBreak = false
    private var eyeCareJob: kotlinx.coroutines.Job? = null

    private var lastUsageCacheTime = 0L

    private var foregroundNotificationStarted = false
    private var lastNotificationRefreshTime = 0L
    private var lastNotificationText: String? = null
    @Volatile
    private var cameraTypeActive = false

    private var cachedBypassPackage: String? = null
    private var cachedBypassResult = false
    private var cachedBypassTime = 0L
    @Volatile
    private var cachedWebsiteGlobalUsage = 0L
    @Volatile
    private var lastWebsiteGlobalFetch = 0L
    private val websiteDomainUsageCache = ConcurrentHashMap<String, Long>()
    private val websiteDomainFetchTime = ConcurrentHashMap<String, Long>()

    private var monitoringLoopActive = false
    private var lastLoopTick = 0L

    private var monitoringJob: kotlinx.coroutines.Job? = null
    private var foregroundAppJob: kotlinx.coroutines.Job? = null

    private val screenStateReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    AppStateHolder.isScreenOn.value = true
                    currentSessionPackage = null
                    cachedForegroundApp = null
                    cachedForegroundAppTime = 0L
                    foregroundTracker.reset()
                    launcherRecheckJob?.cancel()
                    cancelScreenOffGoalAlarm()
                    try {
                        tryStartForeground(createNotification(), cameraTypeActive)
                    } catch (e: Exception) {
                    }
                    overlayManager.hideOverlay(recordCooldown = false)
                    val currentApp = getForegroundApp(forceFresh = true)
                    if (currentApp != null) {
                        lastForegroundApp = currentApp
                        AppStateHolder.foregroundApp.value = currentApp
                        serviceScope.launch {
                            delay(300)
                            if (isScreenOn && !shouldBypassBlocking(currentApp)) {
                                checkBlockingInstant(currentApp, currentShieldCache)
                                if (ZenithService.isServiceRunning) {
                                    ZenithService.lastEventTime = 0L
                                }
                            }
                        }
                    }
                    if (!monitoringLoopActive) {
                        startMonitoring()
                    } else {
                    }
                    sessionUsageOverlayManager.restoreAllHUDViews()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    AppStateHolder.isScreenOn.value = false
                    currentShieldCache = null
                    currentSessionPackage = null
                    monitoringJob?.cancel()
                    foregroundAppJob?.cancel()
                    launcherRecheckJob?.cancel()
                    postCloseRecheckJob?.cancel()
                    monitoringJob = null
                    foregroundAppJob = null
                    launcherRecheckJob = null
                    postCloseRecheckJob = null
                    monitoringLoopActive = false
                    foregroundTracker.reset()
                    overlayActionHandler.cancelPendingTimers()
            sessionUsageOverlayManager.destroyAllHUDs()
                    stopEyeCareTimer()
                    usageGlimpseManager?.hide()
                    usageGlimpseJob?.cancel()
                    scheduleScreenOffGoalAlarm()
                    stopSelfIfIdle()
                }
                    android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        AppStateHolder.isPowerSaveMode.value = powerManager.isPowerSaveMode
                    }
                Intent.ACTION_POWER_CONNECTED -> {
                    SharedMonitoringState.isDeviceCharging = true
                    SharedMonitoringState.currentPreferences?.let { updateBedtimeStatus(it) }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    SharedMonitoringState.isDeviceCharging = false
                    SharedMonitoringState.currentPreferences?.let { updateBedtimeStatus(it) }
                    serviceScope.launch {
                        preferencesRepository.updateLastChargeTimestamp(System.currentTimeMillis())
                        com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                        refreshData()
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundNotificationStarted) {
            return START_NOT_STICKY
        }
        when (intent?.action) {
            "SEND_TEST_NOTIFICATION" -> sendTestNotification()
            ACTION_ENSURE_CAMERA_FGS -> ensureCameraForegroundType()
            "com.etrisad.zenith.action.MIDNIGHT_RESET_SERVICE" -> onMidnightReset()
            "com.etrisad.zenith.action.HEARTBEAT" -> {
                scheduleHeartbeatAlarm()
                refreshData()
            }
            "com.etrisad.zenith.action.REFRESH_DATA" -> {
                refreshData()
            }
            "com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK" -> {
                if (!isScreenOn) {
                    serviceScope.launch {
                        ensureGoalCacheLoaded()
                        checkGoalReminders()
                        scheduleScreenOffGoalAlarm()
                    }
                    scheduleScreenOffGoalAlarm()
                } else {
                }
            }
            "com.etrisad.zenith.action.TEST_GOAL_CALLER" -> {
                try {
                    val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
                    val alarmIntent = Intent(this, ZenithHeartbeatReceiver::class.java).apply {
                        action = "com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE"
                    }
                    val pendingIntent = PendingIntent.getBroadcast(
                        this, 9003, alarmIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 10 * 60 * 1000L,
                        pendingIntent
                    )
                    Toast.makeText(this, "Test goal caller in 10 min", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                }
            }
            "com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE" -> {
                serviceScope.launch { sendTestGoalCallerNotification() }
            }
        }
        return if (SharedMonitoringState.currentPreferences == null || hasActiveMonitoringWork()) START_STICKY else START_NOT_STICKY
    }

    private fun hasActiveMonitoringWork(): Boolean {
        val prefs = SharedMonitoringState.currentPreferences
        if (SharedMonitoringState.allShieldsCache.isNotEmpty()) return true
        if (SharedMonitoringState.activeSchedules.isNotEmpty()) return true
        if (SharedMonitoringState.goalShieldsCache.any { it.isGoalCallerEnabled }) return true
        if (SharedMonitoringState.isPomodoroActive) return true
        if (prefs != null) {
            if (prefs.bedtimeEnabled) return true
            if (prefs.eyeCareEnabled) return true
            if (prefs.usageGlimpseEnabled) return true
            if (prefs.alarmMasterEnabled) return true
            if (prefs.reelsShieldEnabled) return true
            if (prefs.isPomodoroRunning(System.currentTimeMillis())) return true
        }
        return false
    }

    private fun stopSelfIfIdle() {
        if (SharedMonitoringState.currentPreferences != null && !hasActiveMonitoringWork() && !isScreenOn) {
            try { cancelHeartbeatAlarm() } catch (_: Exception) {}
            try { stopSelf() } catch (_: Exception) {}
        }
    }

    private fun refreshData() {
        val interactive = try { powerManager.isInteractive } catch (_: Exception) { isScreenOn }
        if (interactive != isScreenOn) {
            isScreenOn = interactive
            AppStateHolder.isScreenOn.value = interactive
        }
        if (!isScreenOn) {
            return
        }
        serviceScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val prefs = kotlinx.coroutines.withTimeoutOrNull(3000) {
                        preferencesRepository.userPreferencesFlow.first()
                    }
                    if (prefs != null) {
                        val exclusionsChanged = SharedMonitoringState.excludedFromTrackingPackages != prefs.excludedFromTrackingPackages ||
                            SharedMonitoringState.privatePackages != prefs.privatePackages ||
                            SharedMonitoringState.cachedDayStartHour != prefs.dayStartHour ||
                            SharedMonitoringState.cachedDayStartMinute != prefs.dayStartMinute
                        SharedMonitoringState.currentPreferences = prefs
                        SharedMonitoringState.excludedFromTrackingPackages = prefs.excludedFromTrackingPackages
                        SharedMonitoringState.privatePackages = prefs.privatePackages
                        SharedMonitoringState.performanceLevel = prefs.performanceLevel
                        val initCfg = prefs.buildPerformanceConfig()
                        SharedMonitoringState.performanceConfig = initCfg
                        com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(initCfg.usageStatsCacheMs)
                        SharedMonitoringState.whitelistedPackages = prefs.whitelistedPackages
                        SharedMonitoringState.blacklistedPackages = prefs.blacklistedPackages
                        SharedMonitoringState.blockingMode = prefs.blockingMode
                        SharedMonitoringState.bedtimeWhitelistedPackages = prefs.bedtimeWhitelistedPackages
                        SharedMonitoringState.mindfulGatewayExcludedPackages = prefs.mindfulGatewayExcludedPackages
                        val gpStart = prefs.gracePeriodStartTime.split(":")
                        val gpEnd = prefs.gracePeriodEndTime.split(":")
                        SharedMonitoringState.cachedGracePeriodStartMinutes = (gpStart.getOrNull(0)?.toIntOrNull() ?: 12) * 60 + (gpStart.getOrNull(1)?.toIntOrNull() ?: 0)
                        SharedMonitoringState.cachedGracePeriodEndMinutes = (gpEnd.getOrNull(0)?.toIntOrNull() ?: 13) * 60 + (gpEnd.getOrNull(1)?.toIntOrNull() ?: 0)
                        SharedMonitoringState.cachedDayStartHour = prefs.dayStartHour
                        SharedMonitoringState.cachedDayStartMinute = prefs.dayStartMinute
                        if (exclusionsChanged) {
                            com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                            lastGlobalUsageCacheTime = 0L
                        }
                        updateBedtimeStatus(prefs)
                        updateGracePeriodStatus(prefs)
                        updatePomodoroStatus(prefs)
                    }

                    val shields = kotlinx.coroutines.withTimeoutOrNull(5000) {
                        shieldRepository.isShieldsLoaded.first { it }
                        shieldRepository.allShields.first()
                    }
                    if (shields != null) {
                        SharedMonitoringState.replaceAllShields(shields)
                        refreshPeriodUsageCache()
                    }

                    val schedules = kotlinx.coroutines.withTimeoutOrNull(3000) {
                        shieldRepository.allSchedules.first()
                    }
                    if (schedules != null) {
                        SharedMonitoringState.activeSchedules = schedules.filter { it.isActive }
                        SharedMonitoringState.parsedSchedulesCache = SharedMonitoringState.activeSchedules.map { s ->
                            val startParts = s.startTime.split(":")
                            val endParts = s.endTime.split(":")
                            ParsedSchedule(
                                id = s.id,
                                startMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0),
                                endMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0),
                                mode = s.mode,
                                packageNames = s.packageNames.toSet(),
                                activeDays = s.activeDays
                            )
                        }
                    }
                }

                SharedMonitoringState.updateRestrictedPackages()

                SharedMonitoringState.dailyUsageCache.clear()
                lastUsageCacheTime = 0L
                lastUsageFetchTime = 0L

                if (!monitoringLoopActive && isScreenOn) {
                    startMonitoring()
                }
            } catch (e: Exception) {
                if (!monitoringLoopActive && isScreenOn) startMonitoring()
            }
        }
    }

    private fun scheduleHeartbeatAlarm() {
        if (!hasActiveMonitoringWork()) {
            cancelHeartbeatAlarm()
            return
        }
        val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(this, ZenithHeartbeatReceiver::class.java).apply {
            action = "com.etrisad.zenith.action.HEARTBEAT"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, 9000, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + 2 * 60 * 60 * 1000L
        alarmManager.setWindow(android.app.AlarmManager.RTC, triggerAt, 15 * 60 * 1000L, pendingIntent)
    }

    private fun cancelHeartbeatAlarm() {
        try {
            val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
            val intent = Intent(this, ZenithHeartbeatReceiver::class.java).apply {
                action = "com.etrisad.zenith.action.HEARTBEAT"
            }
            val pendingIntent = PendingIntent.getBroadcast(
                this, 9000, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        } catch (_: Exception) {}
    }

    private fun scheduleScreenOffGoalAlarm() {
        val hasCallerGoals = SharedMonitoringState.goalShieldsCache.any { it.isGoalCallerEnabled }
        if (!hasCallerGoals) return
        val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(this, ZenithHeartbeatReceiver::class.java).apply {
            action = "com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, 9001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val interval = 15 * 60 * 1000L
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + interval,
            pendingIntent
        )
    }

    private fun cancelScreenOffGoalAlarm() {
        val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(this, ZenithHeartbeatReceiver::class.java).apply {
            action = "com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, 9001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun onMidnightReset() {
        serviceScope.launch {
            com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
            updateStreaks()
            shieldRepository.resetDailyRemainingTimes()
            checkWeeklyReset()
            SharedMonitoringState.notifiedGoals.clear()
            earlyKickManager.reset()
            SharedMonitoringState.dailyUsageCache.clear()
            lastAllowedRemainingTime.clear()
            SharedMonitoringState.lastKnownPackageUsage.clear()
            periodUsageCache.clear()
            refreshPeriodUsageCache()
            SharedMonitoringState.systemAppCache.clear()
            SharedMonitoringState.launcherPackages = emptySet()
            lastUsageCacheTime = 0L
            lastUsageFetchTime = 0L
            cachedTotalUsage = 0L
            cachedTotalGlobalUsage = 0L
            lastGlobalUsageCacheTime = 0L
            currentShieldCache = null

            val currentTime = System.currentTimeMillis()
            sessionStartTime = currentTime
            baseUsageAtSessionStart = 0L
            baseGlobalUsageAtSessionStart = 0L
            lastHUDUpdateTime = 0L

            lastCheckedDayDate = java.time.LocalDate.now()
            lastCheckedDayStart = com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(currentTime)
            lastCheckedDayTimestamp = currentTime
        }
    }

    private suspend fun checkWeeklyReset() {
        val prefs = SharedMonitoringState.currentPreferences
        val lastReset = prefs?.lastWeeklyResetDate ?: 0L
        val now = Calendar.getInstance()
        val isMonday = now.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        if (isMonday && todayStart != lastReset) {
            shieldRepository.resetWeeklyRemainingTimes()
            periodUsageCache.clear()
            preferencesRepository.setLastWeeklyResetDate(todayStart)
            refreshPeriodUsageCache()
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(this)) {
            DbLogBuffer.w("ZenithAUMS", "SAFE_MODE: monitor service start skipped")
            stopSelf()
            return
        }

        createMonitorNotificationChannel()
        if (!startForegroundSafely()) {
            DbLogBuffer.e("ZenithAUMS", "startForeground() failed on all attempts; stopping service")
            stopSelf()
            return
        }
        foregroundNotificationStarted = true
        serviceInstanceRunning = true
        DbLogBuffer.d("ZenithAUMS", "Foreground notification posted (camera=$cameraTypeActive)")

        val app = application as com.etrisad.zenith.ZenithApplication
        shieldRepository = app.shieldRepository
        preferencesRepository = app.userPreferencesRepository
        overlayManager = InterceptOverlayManager(this, preferencesRepository)
        sessionUsageOverlayManager = SessionUsageOverlayManager(this, preferencesRepository)
        overlayActionHandler = OverlayActionHandler(
            shieldRepository = shieldRepository,
            overlayManager = overlayManager,
            sessionUsageOverlayManager = sessionUsageOverlayManager,
            packageManager = packageManager,
            inputMethodManager = getSystemService(android.view.inputmethod.InputMethodManager::class.java),
            contextPkg = packageName,
            scope = serviceScope,
            goToHomeScreen = { goToHomeScreen() },
            quitWebsite = { goToHomeScreen() },
            getForegroundAppName = { getForegroundApp() },
            recheckShield = { pkg -> serviceScope.launch { checkIfAppIsShielded(pkg) } },
            getTotalUsageToday = { pkg -> getTotalUsageToday(pkg) },
            getTotalGlobalUsageToday = { getTotalGlobalUsageToday() },
            preferencesRepository = preferencesRepository,
            isInteractiveCheck = { AppStateHolder.refreshInteractiveState(this) },
        )

        usageGlimpseManager = UsageGlimpseOverlayManager(this)

        launchCollectors()
        createGoalNotificationChannel()
        createBedtimeNotificationChannel()

        val filter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        SharedMonitoringState.isDeviceCharging = BedtimeChargingPolicy.isDeviceCharging(this)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenStateReceiver, filter)
        }
        isScreenOn = powerManager.isInteractive
        AppStateHolder.isScreenOn.value = isScreenOn
        AppStateHolder.isPowerSaveMode.value = powerManager.isPowerSaveMode

        lastCheckedDayDate = java.time.LocalDate.now()
        lastCheckedDayStart = com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(System.currentTimeMillis(), 0, 0)
        SharedMonitoringState.cachedDayStartHour = 0
        SharedMonitoringState.cachedDayStartMinute = 0

        com.etrisad.zenith.util.ScreenUsageHelper.clearCache()

        serviceScope.launch {
            val initPrefs = preferencesRepository.userPreferencesFlow.first()
            SharedMonitoringState.currentPreferences = initPrefs
            SharedMonitoringState.cachedDayStartHour = initPrefs.dayStartHour
            SharedMonitoringState.cachedDayStartMinute = initPrefs.dayStartMinute
            lastCheckedDayStart = com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(System.currentTimeMillis(), initPrefs.dayStartHour, initPrefs.dayStartMinute)
            com.etrisad.zenith.util.AlarmTasksSchedulingHelper.scheduleMidnightResetTask(this@AppUsageMonitorService, initPrefs.dayStartHour, initPrefs.dayStartMinute)
            if (initPrefs.alarmMasterEnabled) {
                val alarms = preferencesRepository.parseAlarms(initPrefs.alarmsJson)
                val enabledAlarms = alarms.filter { it.enabled }
                AlarmBroadcastReceiver.rescheduleAllAlarms(this@AppUsageMonitorService, enabledAlarms)
            }
            startMonitoring()
            scheduleHeartbeatAlarm()
        }
    }

    private var lastGoalReminderCheckTime = 0L
    private suspend fun ensureGoalCacheLoaded() {
        if (SharedMonitoringState.goalShieldsCache.isNotEmpty()) return
        try {
            kotlinx.coroutines.withTimeoutOrNull(8000) {
                shieldRepository.isShieldsLoaded.first { it }
                val shields = shieldRepository.allShields.first()
                if (shields.isNotEmpty()) {
                    SharedMonitoringState.goalShieldsCache = shields.filter {
                        it.type == FocusType.GOAL && it.goalReminderPeriodMinutes > 0
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun checkGoalReminders() {
        val goals = SharedMonitoringState.goalShieldsCache
        if (goals.isEmpty()) return
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastGoalReminderCheckTime < 60000) return
        lastGoalReminderCheckTime = currentTime

        try {
            val triggeredGoals = mutableListOf<ShieldEntity>()

            goals.forEach { goal ->
                if (goal.packageName == lastForegroundApp) return@forEach
                if (isPaused(goal)) return@forEach

                val usageToday = SharedMonitoringState.dailyUsageCache[goal.packageName] ?: getTotalUsageToday(goal.packageName)
                val limitMillis = goal.timeLimitMinutes * 60 * 1000L
                if (usageToday >= limitMillis) return@forEach

                val periodMillis = goal.goalReminderPeriodMinutes * 60 * 1000L
                if (periodMillis > 0 && currentTime - goal.lastGoalReminderTimestamp >= periodMillis) {
                    triggeredGoals.add(goal)
                }
            }

            if (triggeredGoals.isNotEmpty()) {
                triggeredGoals.filter { it.isRemindersEnabled }.forEach { goal ->
                    sendGoalSuggestionNotification(goal)
                }

                val overlayGoals = triggeredGoals.filter { it.isGoalCallerEnabled }
                if (overlayGoals.isNotEmpty()) {
                    val now = java.time.LocalTime.now()
                    val hour = now.hour
                    val isNightTime = hour >= 22 || hour < 6

                    if (!isNightTime && !SharedMonitoringState.isBedtimeActive) {
                        sendGoalCallerNotification(overlayGoals)
                    }
                }
                triggeredGoals.forEach { goal ->
                    shieldRepository.updateShield(goal.copy(lastGoalReminderTimestamp = currentTime))
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun sendGoalSuggestionNotification(goal: ShieldEntity) {
        try {
            val channelId = "zenith_goal_channel"
            val manager = getSystemService(NotificationManager::class.java)

            val intent = packageManager.getLaunchIntentForPackage(goal.packageName)
            val pendingIntent = PendingIntent.getActivity(
                this,
                goal.packageName.hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            var isCustomBitmap: Boolean
            val iconBitmap = try {
            val drawable = packageManager.getApplicationIcon(goal.packageName)
            if (drawable is BitmapDrawable) {
                isCustomBitmap = false
                drawable.bitmap
            } else {
                val maxSize = 256
                val width = drawable.intrinsicWidth.coerceAtLeast(1)
                val height = drawable.intrinsicHeight.coerceAtLeast(1)
                val (targetW, targetH) = if (width > maxSize || height > maxSize) {
                    val scale = maxSize.toFloat() / maxOf(width, height)
                    (width * scale).toInt() to (height * scale).toInt()
                } else width to height
                isCustomBitmap = true
                val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap
            }
        } catch (e: Throwable) {
            isCustomBitmap = false
            null
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Time for ${goal.appName}?")
            .setContentText("Your goal setting suggests it's time to open ${goal.appName} and make some progress!")
            .setSmallIcon(R.drawable.ic_flag)
            .setLargeIcon(iconBitmap)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(goal.packageName.hashCode() + 1000, notification)

        if (isCustomBitmap) iconBitmap?.recycle()
        } catch (e: Exception) {
        }
    }

    private fun sendGoalCallerNotification(goals: List<ShieldEntity>) {
        try {
            val channelId = "zenith_goal_caller_channel"
            val manager = getSystemService(NotificationManager::class.java)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (manager.getNotificationChannel(channelId) == null) {
                    val channel = NotificationChannel(
                        channelId, "Goal Caller", NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Full-screen goal caller alerts"
                    }
                    manager.createNotificationChannel(channel)
                }
            }

            val firstGoal = goals.first()
            val intent = Intent(this, AppGoalOverlayActivity::class.java).apply {
                putStringArrayListExtra(
                    AppGoalOverlayActivity.EXTRA_PACKAGE_NAMES,
                    ArrayList(goals.map { it.packageName })
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            val pendingIntent = PendingIntent.getActivity(
                this, 9100, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(this, channelId)
                .setContentTitle("Time for ${firstGoal.appName}?")
                .setContentText("Your goal setting suggests it's time to open ${firstGoal.appName} and make some progress!")
                .setSmallIcon(R.drawable.ic_flag)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setFullScreenIntent(pendingIntent, true)
                .setAutoCancel(true)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setTimeoutAfter(5000L)
            }

            manager.notify(2000, builder.build())

            if (!isScreenOn) {
                val directIntent = Intent(this, AppGoalOverlayActivity::class.java).apply {
                    putStringArrayListExtra(
                        AppGoalOverlayActivity.EXTRA_PACKAGE_NAMES,
                        ArrayList(goals.map { it.packageName })
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                val wakePendingIntent = PendingIntent.getActivity(
                    this, 9101, directIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            System.currentTimeMillis() + 100,
                            wakePendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            System.currentTimeMillis() + 100,
                            wakePendingIntent
                        )
                    }
                } catch (_: Exception) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 100,
                        wakePendingIntent
                    )
                }
            }
        } catch (e: Exception) {
        }
    }

    private suspend fun sendTestGoalCallerNotification() {
        try {
            val channelId = "zenith_goal_caller_channel"
            val manager = getSystemService(NotificationManager::class.java)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (manager.getNotificationChannel(channelId) == null) {
                    val channel = NotificationChannel(
                        channelId, "Goal Caller", NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Full-screen goal caller alerts"
                    }
                    manager.createNotificationChannel(channel)
                }
            }

            val testPackageName = packageName
        val testAppName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(testPackageName, 0)).toString()
        } catch (_: Exception) { "Zenith" }

        val intent = Intent(this, AppGoalOverlayActivity::class.java).apply {
            putStringArrayListExtra(
                AppGoalOverlayActivity.EXTRA_PACKAGE_NAMES,
                arrayListOf(testPackageName)
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 9102, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Test: Time for $testAppName?")
            .setContentText("[TEST] Your goal setting suggests it's time to open $testAppName and make some progress!")
            .setSmallIcon(R.drawable.ic_flag)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(pendingIntent, true)
            .setAutoCancel(true)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            builder.setTimeoutAfter(5000L)
        }

        manager.notify(2005, builder.build())

        if (!isScreenOn) {
            val directIntent = Intent(this, AppGoalOverlayActivity::class.java).apply {
                putStringArrayListExtra(
                    AppGoalOverlayActivity.EXTRA_PACKAGE_NAMES,
                    arrayListOf(testPackageName)
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            val wakePendingIntent = PendingIntent.getActivity(
                this, 9103, directIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 100,
                        wakePendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 100,
                        wakePendingIntent
                    )
                }
            } catch (_: Exception) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 100,
                    wakePendingIntent
                )
            }
        }
        } catch (e: Exception) {
        }
    }

    private fun createGoalNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channelId = "zenith_goal_channel"
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId, "Goal Reminders", NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies you when you reach your app usage goals"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }



    private var startMonitoringCount = 0

    private fun launchCollectors() {
        serviceScope.launch {
            shieldRepository.isShieldsLoaded.first { it }
            shieldRepository.allShields.collect { shields ->
                SharedMonitoringState.replaceAllShields(shields)
                lastForegroundApp?.let { currentPkg ->
                    currentShieldCache = SharedMonitoringState.allShieldsCache[currentPkg]
                }
                if (!isScreenOn) {
                    cancelScreenOffGoalAlarm()
                    scheduleScreenOffGoalAlarm()
                }
                refreshPeriodUsageCache()
                refreshForegroundNotification(force = true)
            }
        }

        serviceScope.launch {
            shieldRepository.isShieldsLoaded.first { it }
            shieldRepository.allSchedules.collect { schedules ->
                SharedMonitoringState.activeSchedules = schedules.filter { it.isActive }
                SharedMonitoringState.parsedSchedulesCache = SharedMonitoringState.activeSchedules.map { s ->
                    val startParts = s.startTime.split(":")
                    val endParts = s.endTime.split(":")
                    ParsedSchedule(
                        id = s.id,
                        startMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0),
                        endMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0),
                        mode = s.mode,
                        packageNames = s.packageNames.toSet(),
                        activeDays = s.activeDays
                    )
                }
                SharedMonitoringState.updateRestrictedPackages()
                refreshForegroundNotification(force = true)
            }
        }

        serviceScope.launch {
            preferencesRepository.userPreferencesFlow.collect { preferences ->
                SharedMonitoringState.currentPreferences = preferences
                SharedMonitoringState.performanceLevel = preferences.performanceLevel
                val cfg = preferences.buildPerformanceConfig()
                SharedMonitoringState.performanceConfig = cfg
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(cfg.usageStatsCacheMs)
                SharedMonitoringState.whitelistedPackages = preferences.whitelistedPackages
                SharedMonitoringState.blacklistedPackages = preferences.blacklistedPackages
                SharedMonitoringState.blockingMode = preferences.blockingMode
                SharedMonitoringState.bedtimeWhitelistedPackages = preferences.bedtimeWhitelistedPackages
                SharedMonitoringState.mindfulGatewayExcludedPackages = preferences.mindfulGatewayExcludedPackages
                SharedMonitoringState.excludedFromTrackingPackages = preferences.excludedFromTrackingPackages
                val privateAppsChanged = SharedMonitoringState.privatePackages != preferences.privatePackages
                SharedMonitoringState.privatePackages = preferences.privatePackages
                SharedMonitoringState.accessibilityLimitedMode = preferences.accessibilityLimitedMode
                SharedMonitoringState.notificationInterceptionEnabled = preferences.notificationInterceptionEnabled
                SharedMonitoringState.notificationExcludedPackages = preferences.notificationExcludedPackages
                SharedMonitoringState.storeInterceptedNotificationContent = preferences.storeInterceptedNotificationContent
                SharedMonitoringState.updateRestrictedPackages()
                if (privateAppsChanged) {
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                }

                val startParts = preferences.bedtimeStartTime.split(":")
                val endParts = preferences.bedtimeEndTime.split(":")
                SharedMonitoringState.cachedBedtimeStartMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0)
                SharedMonitoringState.cachedBedtimeEndMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0)

                val gpStart = preferences.gracePeriodStartTime.split(":")
                val gpEnd = preferences.gracePeriodEndTime.split(":")
                SharedMonitoringState.cachedGracePeriodStartMinutes = (gpStart.getOrNull(0)?.toIntOrNull() ?: 12) * 60 + (gpStart.getOrNull(1)?.toIntOrNull() ?: 0)
                SharedMonitoringState.cachedGracePeriodEndMinutes = (gpEnd.getOrNull(0)?.toIntOrNull() ?: 13) * 60 + (gpEnd.getOrNull(1)?.toIntOrNull() ?: 0)
                SharedMonitoringState.cachedDayStartHour = preferences.dayStartHour
                SharedMonitoringState.cachedDayStartMinute = preferences.dayStartMinute
                SharedMonitoringState.disableTrackingAtUnusedHours = preferences.disableTrackingAtUnusedHours
                SharedMonitoringState.disableTrackingStartHour = preferences.disableTrackingStartHour
                SharedMonitoringState.disableTrackingEndHour = preferences.disableTrackingEndHour

                updateBedtimeStatus(preferences)
                updateGracePeriodStatus(preferences)
                updatePomodoroStatus(preferences)
                if (preferences.eyeCareEnabled) startEyeCareTimer() else stopEyeCareTimer()
                if (preferences.usageGlimpseEnabled) startUsageGlimpseTimer() else usageGlimpseJob?.cancel()
                refreshForegroundNotification(force = true)
            }
        }
    }

    private fun startMonitoring() {
        if (!isScreenOn) {
            return
        }
        startMonitoringCount++
        if (monitoringLoopActive && System.currentTimeMillis() - lastLoopTick < 60000) return
        monitoringLoopActive = true
        
        serviceScope.launch {
            try {
                checkDayChangeOnStartup()
            } catch (t: Throwable) {
            }
        }

        foregroundAppJob?.cancel()
        foregroundAppJob = serviceScope.launch {
            AppStateHolder.foregroundApp
                .filterNotNull()
                .distinctUntilChanged()
                .collect { currentApp ->
                    if (!isScreenOn) return@collect
                    if (isInUnusedHours()) return@collect
                    try {
                        lastLoopTick = System.currentTimeMillis()
                        handleForegroundChange(currentApp)
                    } catch (t: Throwable) {
                        logError(t)
                    }
                }
        }

        monitoringJob?.cancel()
        monitoringJob = serviceScope.launch(Dispatchers.Default) {
            var maintenanceTick = 0L
            val startTime = System.currentTimeMillis()

            checkGoalReminders()

            while (true) {
                try {
                    lastLoopTick = System.currentTimeMillis()

                    if (isScreenOn && isInUnusedHours()) {
                        delay(60_000L)
                        maintenanceTick = (lastLoopTick - startTime) / 60_000L
                        continue
                    }

                    if (isScreenOn) {
                        val a11yRunning = ZenithService.isServiceRunning

                        if (!a11yRunning) {
                            val currentApp = getForegroundApp()
                            if (currentApp != null && currentApp != AppStateHolder.foregroundApp.value) {
                                AppStateHolder.foregroundApp.value = currentApp
                            }
                        }

                        if (!InterceptOverlayManager.isShowing) {
                            if (a11yRunning) {
                                val detectedApp = getForegroundApp()
                                if (detectedApp != null && detectedApp != lastForegroundApp && detectedApp != packageName) {
                                    lastForegroundApp = detectedApp
                                }
                                lastForegroundApp?.let { app -> monitoringTick(app) }
                            } else {
                                getForegroundApp()?.let { app -> monitoringTick(app) }
                            }
                        }
                    }

                    val elapsedMinutes = (lastLoopTick - startTime) / 60_000L
                    if (elapsedMinutes > maintenanceTick) {
                        maintenanceTick = elapsedMinutes
                        if (isScreenOn) {
                            if (SharedMonitoringState.launcherPackages.isEmpty() || lastLoopTick - lastLauncherRefreshTime > 3_600_000L) {
                                refreshLauncherCache()
                            }
                            if (maintenanceTick % 3L == 0L) checkDayChangePeriodic()
                            if (maintenanceTick % 5L == 0L) SharedMonitoringState.performPeriodicCleanup()
                        }
                        if (maintenanceTick % 3L == 0L) checkGoalReminders()
                    }
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    logError(t)
                }
                val idleMinutes = (System.currentTimeMillis() - startTime) / 60_000L
                if (idleMinutes >= 30 && !hasActiveMonitoringWork()) {
                    cancelHeartbeatAlarm()
                    try { stopSelf() } catch (_: Exception) {}
                    break
                }

                delay(computeMonitoringDelay())
            }
        }
    }

    private fun startUsageGlimpseTimer() {
        usageGlimpseJob?.cancel()
        usageGlimpseJob = serviceScope.launch {
            while (true) {
                delay(GLIMPSE_INTERVAL_MS)
                if (!isScreenOn) continue
                val prefs = SharedMonitoringState.currentPreferences ?: continue
                if (!prefs.usageGlimpseEnabled) continue

                val now = System.currentTimeMillis()
                if (now - lastGlimpseShowTime < GLIMPSE_INTERVAL_MS) continue
                lastGlimpseShowTime = now

                val totalUsage = getTotalGlobalUsageToday()
                val isDark = when (prefs.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> {
                        val nightModeFlags = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                        nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
                    }
                }

                usageGlimpseManager?.show(
                    usageTodayMillis = totalUsage,
                    isDark = isDark,
                    fontOption = prefs.fontOption,
                    dynamicColor = prefs.dynamicColor,
                    expressiveColors = prefs.expressiveColors,
                    gsFlexSettings = prefs.gsFlexSettings
                )
                delay(GLIMPSE_DISPLAY_MS)
                usageGlimpseManager?.hide()
            }
        }
    }

    private fun startEyeCareTimer() {
        eyeCareJob?.cancel()
        eyeCareCumulativeSeconds = 0
        eyeCareOnBreak = false

        eyeCareJob = serviceScope.launch {
            while (true) {
                if (!isScreenOn) {
                    delay(30000)
                    continue
                }
                val prefs = SharedMonitoringState.currentPreferences ?: run { delay(5000); continue }
                if (!prefs.eyeCareEnabled) {
                    eyeCareCumulativeSeconds = 0
                    delay(30000)
                    continue
                }
                if (eyeCareOnBreak) {
                    delay(5000)
                    continue
                }
                delay(1000)

                eyeCareCumulativeSeconds++
                val workSeconds = prefs.eyeCareWorkMinutes * 60
                if (eyeCareCumulativeSeconds >= workSeconds) {
                    eyeCareOnBreak = true
                    eyeCareCumulativeSeconds = 0

                    withContext(Dispatchers.Main) {
                        overlayManager.showEyeCareRestOverlay(
                            durationSeconds = prefs.eyeCareRestSeconds,
                            onRestComplete = {
                                eyeCareOnBreak = false
                            }
                        )
                    }
                }
            }
        }
    }

    private fun stopEyeCareTimer() {
        eyeCareJob?.cancel()
        eyeCareJob = null
        eyeCareCumulativeSeconds = 0
        eyeCareOnBreak = false
    }

    private suspend fun logError(t: Throwable) {
        delay(if (t is OutOfMemoryError) 5000 else 500)
    }

    private suspend fun handleForegroundChange(currentApp: String) {
        ShieldLatencyTracker.onDetected(currentApp, if (ZenithService.isServiceRunning) "poll-a11y" else "poll")
        val currentTime = System.currentTimeMillis()

        if (SharedMonitoringState.launcherPackages.isEmpty() || currentTime - lastLauncherRefreshTime > 3600000) {
            refreshLauncherCache()
        }
        if (SharedMonitoringState.isPrivatePackage(currentApp)) {
            lastForegroundApp?.let { oldPkg ->
                if (oldPkg.isNotEmpty() && oldPkg != currentApp && cachedTotalUsage > 0L) {
                    SharedMonitoringState.lastKnownPackageUsage[oldPkg] = cachedTotalUsage
                }
            }
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.scheduleWebsiteSessionDismiss("zenith-web:$domain")
            }
            launcherRecheckJob?.cancel()
            overlayManager.hideOverlay(recordCooldown = false)
            sessionUsageOverlayManager.pauseAllSessions()
            currentShieldCache = null
            currentSessionPackage = currentApp
            cachedTotalUsage = 0L
            lastForegroundApp = currentApp
            AppStateHolder.foregroundApp.value = currentApp
            return
        }

        if (currentApp != packageName && !InterceptOverlayManager.isSystemUiPackage(currentApp) && !isKeyboardApp(currentApp)) {
            SharedMonitoringState.strictLockAllowZenith = false
        }

        val isPomodoroStrictLockActive = SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroRelaxedMode &&
            SharedMonitoringState.isPomodoroStrictLockMode &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            !SharedMonitoringState.isPomodoroPaused
        val isBedtimeStrictLockActive = SharedMonitoringState.isBedtimeActive &&
            SharedMonitoringState.isBedtimeStrictLockMode

        val isHomeLauncher = isHomeLauncherPackage(currentApp)
        val isZenithSelf = currentApp == packageName
        val isLauncher = isHomeLauncher || isZenithSelf
        val shouldBlockHomeLauncher = isPomodoroStrictLockActive || isBedtimeStrictLockActive
        val shouldBypassAsLauncherOrSelf = (isZenithSelf && !isPomodoroStrictLockActive) ||
            (isHomeLauncher && !shouldBlockHomeLauncher)
        if (shouldBypassAsLauncherOrSelf) {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.pauseWebsiteSession("zenith-web:$domain")
            }
            val nowMs = System.currentTimeMillis()
            if (nowMs - InterceptOverlayManager.lastKickTime >= 500) {
                InterceptOverlayManager.lastKickTime = 0L
                InterceptOverlayManager.lastKickedPackage = null
            }
            if (nowMs - InterceptOverlayManager.lastClosedTime >= 500) {
                InterceptOverlayManager.lastClosedTime = 0L
                InterceptOverlayManager.lastClosedPackage = null
            }
            if (!ZenithService.isServiceRunning) {
                if (currentApp == packageName) {
                    launcherRecheckJob?.cancel()
                    overlayManager.hideOverlay(recordCooldown = false)
                } else {
                    if (InterceptOverlayManager.isShowing) {
                        overlayManager.scheduleHideForLauncher(
                            delayMs = 250L,
                            shouldStillHide = {
                                if (!isScreenOn || ZenithService.isServiceRunning) return@scheduleHideForLauncher false
                                val fresh = getForegroundApp(forceFresh = true)
                                fresh == null || fresh == packageName || isHomeLauncherPackage(fresh)
                            },
                            onStillBlocked = { blockedPkg ->
                                lastForegroundApp = blockedPkg
                                AppStateHolder.foregroundApp.value = blockedPkg
                            }
                        )
                    }
                    scheduleLauncherRecheck()
                }
            }
            sessionUsageOverlayManager.pauseAllSessions()
            sessionUsageOverlayManager.updateForegroundApp(currentApp)
            lastForegroundApp?.let { prevPkg ->
                if (prevPkg != packageName && !SharedMonitoringState.launcherPackages.contains(prevPkg)) {
                    SharedMonitoringState.allShieldsCache[prevPkg]?.let { shield ->
                        if (shield.isDelayAppEnabled) {
                            serviceScope.launch {
                                val fresh = shieldRepository.getShieldByPackageName(prevPkg) ?: return@launch
                                if (fresh.isDelayAppEnabled && fresh.lastDelayStartTimestamp != 0L) {
                                    shieldRepository.updateShield(fresh.copy(lastDelayStartTimestamp = 0L))
                                }
                            }
                        }
                    }
                }
            }
            lastForegroundApp?.let { oldPkg ->
                if (oldPkg.isNotEmpty() && oldPkg != currentApp && cachedTotalUsage > 0L) {
                    SharedMonitoringState.lastKnownPackageUsage[oldPkg] = cachedTotalUsage
                }
            }
            currentShieldCache = null
            currentSessionPackage = currentApp
            cachedTotalUsage = 0L
            lastForegroundApp = currentApp
            return
        }

        launcherRecheckJob?.cancel()
        if (!ZenithService.isServiceRunning) {
            overlayManager.cancelPendingLauncherHide()
        }

        if (shouldBypassBlocking(currentApp)) {
            if (!WebsiteRepository.isKnownBrowser(currentApp)) {
                WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                    val websitePkg = "zenith-web:$domain"
                    val isLauncher = SharedMonitoringState.launcherPackages.contains(currentApp) ||
                        currentApp.contains("launcher", ignoreCase = true) ||
                        currentApp.contains("home", ignoreCase = true)
                    if (isLauncher) {
                        overlayActionHandler.pauseWebsiteSession(websitePkg)
                    } else {
                        overlayActionHandler.scheduleWebsiteSessionDismiss(websitePkg)
                    }
                }
            } else {
                val activeDomain = WebsiteStateHolder.currentWebsiteDomain.value
                if (!ZenithService.isServiceRunning && activeDomain != null) {
                    val websitePkg = "zenith-web:$activeDomain"
                    if (!InterceptOverlayManager.isShowing) {
                        if (!checkSchedules(websitePkg)) {
                            checkIfAppIsShielded(currentApp)
                        }
                    }
                    if (InterceptOverlayManager.isShowing) {
                        sessionUsageOverlayManager.updateForegroundApp(currentApp)
                        return
                    }
                }
            }
            if (!ZenithService.isServiceRunning) {
                overlayManager.checkAndHide(
                    newPackage = currentApp,
                    isTargetStillVisible = { target ->
                        MultiWindowPackageResolver.isTargetStillVisible(
                            targetPackage = target,
                            visiblePackages = foregroundTracker.activePackages(),
                            lastBrowserPackage = WebsiteStateHolder.lastBrowserPackage
                        )
                    }
                )
            }
            sessionUsageOverlayManager.updateForegroundApp(currentApp)
            return
        }

        if (!ZenithService.isServiceRunning) {
            overlayManager.checkAndHide(
                newPackage = currentApp,
                isTargetStillVisible = { target ->
                    MultiWindowPackageResolver.isTargetStillVisible(
                        targetPackage = target,
                        visiblePackages = foregroundTracker.activePackages(),
                        lastBrowserPackage = WebsiteStateHolder.lastBrowserPackage
                    )
                }
            )
        }
        if (InterceptOverlayManager.isShowing) {
            lastForegroundApp = currentApp
            return
        }

        if (WebsiteRepository.isKnownBrowser(currentApp)) {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.cancelWebsiteSessionDismiss("zenith-web:$domain")
            }
        } else {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                val websitePkg = "zenith-web:$domain"
                val isLauncher = SharedMonitoringState.launcherPackages.contains(currentApp) ||
                    currentApp.contains("launcher", ignoreCase = true) ||
                    currentApp.contains("home", ignoreCase = true)
                if (isLauncher) {
                    overlayActionHandler.pauseWebsiteSession(websitePkg)
                } else {
                    overlayActionHandler.scheduleWebsiteSessionDismiss(websitePkg)
                }
            }
        }

        sessionUsageOverlayManager.updateForegroundApp(currentApp)

        val isNewSession = currentApp != lastForegroundApp ||
                (currentShieldCache != null && currentShieldCache?.packageName != currentApp) ||
                currentSessionPackage == null

        try {
            lastForegroundApp?.let { prevPkg ->
                if (prevPkg != currentApp) {
                    SharedMonitoringState.allShieldsCache[prevPkg]?.let { prevShield ->
                        updateShieldInDatabase(prevShield, force = true)
                    }
                }
            }
        } catch (_: Exception) {}

        serviceScope.launch { checkGoalReminders() }

        if (isNewSession) {
            lastForegroundApp?.let { oldPkg ->
                if (oldPkg.isNotEmpty() && oldPkg != currentApp && cachedTotalUsage > 0L) {
                    SharedMonitoringState.lastKnownPackageUsage[oldPkg] = cachedTotalUsage
                }
            }
            currentShieldCache = SharedMonitoringState.allShieldsCache[currentApp]
            lastUsageFetchTime = 0L
            lastHUDUpdateTime = 0L
            sessionStartTime = currentTime
            currentSessionPackage = currentApp

            val shield = currentShieldCache
            if (shield != null) {
                val startOfDay = SharedMonitoringState.getStartOfDay()
                val timeSinceMidnight = (currentTime - startOfDay).coerceAtLeast(0L)

                val detailedUsage = withContext(Dispatchers.IO) {
                    com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute)
                }
                val systemUsage = detailedUsage.appUsageMap[currentApp] ?: 0L
                val systemGlobal = getFilteredGlobalUsage(detailedUsage.appUsageMap)

                val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                    currentTime,
                    SharedMonitoringState.cachedDayStartHour,
                    SharedMonitoringState.cachedDayStartMinute
                )
                val appCap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(currentApp, todayDateStr)) 86_400_000L else timeSinceMidnight
                val globalCap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAnyAppOverride(todayDateStr)) 86_400_000L else timeSinceMidnight

                if (shield.limitPeriod == LimitPeriod.WEEKLY) {
                    val weeklyTotal = withContext(Dispatchers.IO) {
                        shieldRepository.getWeeklyUsageLive(currentApp, systemUsage)
                    }
                    baseUsageAtSessionStart = weeklyTotal.coerceAtLeast(0L)
                    periodUsageCache[currentApp] = baseUsageAtSessionStart
                } else {
                    baseUsageAtSessionStart = systemUsage.coerceAtMost(appCap)
                }
                cachedTotalUsage = baseUsageAtSessionStart
                baseGlobalUsageAtSessionStart = systemGlobal.coerceAtMost(globalCap)
                cachedTotalGlobalUsage = baseGlobalUsageAtSessionStart
            } else {
                baseUsageAtSessionStart = 0L
                cachedTotalUsage = 0L
            }

            if (!shouldBypassBlocking(currentApp) && !ZenithService.isServiceRunning) {
                checkBlockingInstant(currentApp, currentShieldCache)
            }
        }

        lastForegroundApp = currentApp
    }

    private suspend fun monitoringTick(currentApp: String) {
        val currentTime = System.currentTimeMillis()
        if (SharedMonitoringState.isPrivatePackage(currentApp)) return
        val isLauncher = currentApp == packageName ||
            SharedMonitoringState.launcherPackages.contains(currentApp) ||
            currentApp.contains("launcher", ignoreCase = true) ||
            currentApp.contains("home", ignoreCase = true)

        if (isLauncher) {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.pauseWebsiteSession("zenith-web:$domain")
            }
            sessionUsageOverlayManager.pauseAllSessions()
            sessionUsageOverlayManager.updateForegroundApp(currentApp)
            currentShieldCache = null
            currentSessionPackage = currentApp
            cachedTotalUsage = 0L
            return
        }

        if (shouldBypassBlocking(currentApp)) {
            if (!WebsiteRepository.isKnownBrowser(currentApp)) {
                WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                    val websitePkg = "zenith-web:$domain"
                    overlayActionHandler.scheduleWebsiteSessionDismiss(websitePkg)
                }
            }
            return
        }

        if (WebsiteRepository.isKnownBrowser(currentApp)) {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.cancelWebsiteSessionDismiss("zenith-web:$domain")
            }
        } else {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.scheduleWebsiteSessionDismiss("zenith-web:$domain")
            }
        }

        if (ZenithService.isServiceRunning && !InterceptOverlayManager.isShowing) {
            if (currentApp == currentSessionPackage) {
                val sessionElapsed = (currentTime - sessionStartTime).coerceAtLeast(0L)
                val liveUsage = baseUsageAtSessionStart + sessionElapsed
                if (liveUsage > cachedTotalUsage) {
                    cachedTotalUsage = liveUsage
                }
                SharedMonitoringState.lastKnownPackageUsage[currentApp] = cachedTotalUsage
                val cachedShield = currentShieldCache
                if (cachedShield != null && cachedShield.limitPeriod == LimitPeriod.WEEKLY) {
                    periodUsageCache[currentApp] = cachedTotalUsage
                }
            }
            val shield = SharedMonitoringState.allShieldsCache[currentApp]
                ?: currentShieldCache?.takeIf { it.packageName == currentApp }
            val isAppPaused = shield != null && isPaused(shield)
            val allowedUntilVal = allowedApps[currentApp]
            if (shield != null && shield.type != FocusType.GOAL && !isAppPaused) {
                val limitMs = shield.timeLimitMinutes * 60 * 1000L
                val remainingMs = (limitMs - cachedTotalUsage).coerceAtLeast(0L)
                val isAllowedExpired = allowedUntilVal != null && allowedUntilVal > 0L && currentTime > allowedUntilVal
                val isTimeLimitReached = shield.hasTimeLimit && remainingMs <= 0L && (allowedUntilVal == null || currentTime > allowedUntilVal)
                if (isAllowedExpired || isTimeLimitReached) {
                    if (shield.isAutoQuitEnabled && !earlyKickManager.wasKicked(currentApp)) {
                        earlyKickManager.markKicked(currentApp)
                        lastKickTime = System.currentTimeMillis()
                        lastKickedPackage = currentApp
                        goToHomeScreen()
                        allowedApps.remove(currentApp)
                        sessionUsageOverlayManager.hideHUD(currentApp, invokeOnSessionEnd = false)
                    } else if (!InterceptOverlayManager.isShowing) {
                        if (isAllowedExpired) sessionUsageOverlayManager.hideHUD(currentApp, invokeOnSessionEnd = false)
                        if (!checkSchedules(currentApp)) {
                            checkIfAppIsShielded(currentApp)
                        }
                    }
                    lastForegroundApp = currentApp
                }
            }
            val wsDomain = WebsiteStateHolder.currentWebsiteDomain.value
            if (wsDomain != null && WebsiteRepository.isKnownBrowser(currentApp)) {
                val wsPkg = "zenith-web:$wsDomain"
                val wsShield = SharedMonitoringState.allShieldsCache[wsPkg]
                val wsGrant = allowedApps[wsPkg]
                if (wsShield != null && wsShield.type != FocusType.GOAL && !isPaused(wsShield)) {
                    val wsLimit = wsShield.timeLimitMinutes * 60 * 1000L
                    val wsUsage = getWebsiteUsageToday(wsDomain)
                    val wsRemaining = (wsLimit - wsUsage).coerceAtLeast(0L)
                    val wsAllowedExpired = wsGrant != null && wsGrant > 0L && currentTime > wsGrant
                    val wsTimeLimitReached = wsShield.hasTimeLimit && wsRemaining <= 0L && (wsGrant == null || currentTime > wsGrant)
                    if (wsAllowedExpired || wsTimeLimitReached) {
                        if (wsShield.isAutoQuitEnabled && !earlyKickManager.wasKicked(wsPkg)) {
                            earlyKickManager.markKicked(wsPkg)
                            lastKickTime = System.currentTimeMillis()
                            lastKickedPackage = wsPkg
                            goToHomeScreen()
                            allowedApps.remove(wsPkg)
                            sessionUsageOverlayManager.hideHUD(wsPkg, invokeOnSessionEnd = false)
                        } else if (!InterceptOverlayManager.isShowing) {
                            if (wsAllowedExpired) sessionUsageOverlayManager.hideHUD(wsPkg, invokeOnSessionEnd = false)
                            if (!checkSchedules(wsPkg)) {
                                checkIfAppIsShielded(currentApp)
                            }
                        }
                    }
                }
            }

            return
        }

        updateUsageTime(currentApp)

        val prefs = SharedMonitoringState.currentPreferences
        val isOverlayShowing = InterceptOverlayManager.isShowing
        val kickDecision = earlyKickHandler.evaluate(
            currentApp = currentApp,
            currentTime = currentTime,
            cachedTotalUsage = cachedTotalUsage,
            shield = currentShieldCache,
            allowedApps = allowedApps,
            lastAllowedRemainingTime = lastAllowedRemainingTime,
            prefs = prefs,
            isOverlayShowing = isOverlayShowing,
            isAppPaused = this::isPaused,
            getWebsiteUsageToday = this::getWebsiteUsageToday,
            websiteDomainProvider = { WebsiteStateHolder.currentWebsiteDomain.value },
            isKnownBrowser = WebsiteRepository::isKnownBrowser,
            allShieldsCache = SharedMonitoringState.allShieldsCache
        )
        if (kickDecision.shouldKick && kickDecision.targetPackage != null) {
            val target = kickDecision.targetPackage
            allowedApps.remove(target)
            withContext(Dispatchers.Main) {
                sessionUsageOverlayManager.hideHUD(target)
                Toast.makeText(this@AppUsageMonitorService, "Early Kick: 5 minutes remaining", Toast.LENGTH_LONG).show()
            }
            goToHomeScreen()
            lastForegroundApp = currentApp
            return
        }

        val shieldForPauseCheck = SharedMonitoringState.allShieldsCache[currentApp]
            ?: currentShieldCache?.takeIf { it.packageName == currentApp }
        val isAppPaused = shieldForPauseCheck != null && isPaused(shieldForPauseCheck)

        val allowedUntilVal = allowedApps[currentApp]
        if (!isAppPaused && allowedUntilVal != null && allowedUntilVal > currentTime && !ZenithService.isServiceRunning) {
            val prefs = SharedMonitoringState.currentPreferences
            if (prefs?.sessionUsageOverlayEnabled == true && !sessionUsageOverlayManager.hasActiveSession(currentApp)) {
                val remainingMinutes = ((allowedUntilVal - currentTime) / 60000L).toInt().coerceAtLeast(1)
                val sh = currentShieldCache
                val isGoal = sh?.type == FocusType.GOAL

                val limitMillis = (sh?.timeLimitMinutes ?: 0) * 60 * 1000L
                if (isGoal) {
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                    SharedMonitoringState.lastDailyUsageFetchTime = 0L
                }
                val currentUsage = if (isGoal) getTotalUsageToday(currentApp) else cachedTotalUsage

                val shouldShowHUD = !(isGoal && (!(sh?.isHUDEnabled ?: true) || ((currentUsage >= limitMillis || SharedMonitoringState.notifiedGoals.contains(currentApp)) && limitMillis > 0)))
                if (shouldShowHUD) {
                    val duration = if (isGoal) sh?.timeLimitMinutes ?: 0 else remainingMinutes
                    val currentUsageSeconds = (currentUsage / 1000).toInt()
                    withContext(Dispatchers.Main) {
                        sessionUsageOverlayManager.showHUD(
                            currentApp,
                            duration,
                            prefs.sessionUsageOverlaySize,
                            prefs.sessionUsageOverlayOpacity,
                            isGoal = isGoal,
                            initialSeconds = if (isGoal) currentUsageSeconds else 0,
                            onSessionEnd = {
                                allowedApps.remove(currentApp)
                                serviceScope.launch {
                                    val s = SharedMonitoringState.allShieldsCache[currentApp] ?: shieldRepository.getShieldByPackageName(currentApp)
                                    if (s != null) {
                                        if (isPaused(s)) return@launch
                                        val updated = s.copy(lastSessionEndTimestamp = System.currentTimeMillis())
                                        shieldRepository.updateShield(updated)
                                        currentShieldCache = updated
                                        if (updated.isAutoQuitEnabled) {
                                            goToHomeScreen()
                                        } else {
                                            if (!checkSchedules(currentApp)) {
                                                checkIfAppIsShielded(currentApp)
                                            }
                                        }
                                    } else {
                                        if (!checkSchedules(currentApp)) {
                                            checkIfAppIsShielded(currentApp)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && SharedMonitoringState.currentPreferences?.bedtimeWindDownEnabled == true)
        val isDailyTargetBlocking = SharedMonitoringState.currentPreferences?.let { it.blockAppsOnTargetReached && it.screenTimeTargetMinutes > 0 } == true
        val shouldCheckSchedules = (isBedtimeBlocking && currentApp !in SharedMonitoringState.bedtimeWhitelistedPackages) || SharedMonitoringState.isPomodoroActive || isDailyTargetBlocking || (allowedUntilVal == null || currentTime > allowedUntilVal)

        if (shouldCheckSchedules && (!InterceptOverlayManager.isShowing || !InterceptOverlayManager.isScheduleOverlayShowing) && !ZenithService.isServiceRunning) {
            if (checkSchedules(currentApp)) {
                lastForegroundApp = currentApp
                return
            }
        }

        if (!isAppPaused && shouldCheckSchedules && !InterceptOverlayManager.isShowing && !ZenithService.isServiceRunning) {
            if (allowedUntilVal == null || currentTime > allowedUntilVal) {
                val sh = SharedMonitoringState.allShieldsCache[currentApp]
                    ?: currentShieldCache?.takeIf { it.packageName == currentApp }
                val prefs = SharedMonitoringState.currentPreferences
                val gatewayApplies = SharedMonitoringState.appliesMindfulGateway(
                    currentApp,
                    prefs?.mindfulGatewayEnabled == true,
                    shouldBypassBlocking(currentApp)
                )
                if (sh != null || gatewayApplies) {
                    if (sh != null && sh.isAutoQuitEnabled && allowedUntilVal != null && allowedUntilVal > 0) {
                        if (!earlyKickManager.wasKicked(currentApp)) {
                            earlyKickManager.markKicked(currentApp)
                            lastKickTime = System.currentTimeMillis()
                            lastKickedPackage = currentApp
                            goToHomeScreen()
                            allowedApps.remove(currentApp)
                            sessionUsageOverlayManager.hideHUD(currentApp, invokeOnSessionEnd = false)
                            if (sh.isDelayAppEnabled) {
                                serviceScope.launch {
                                    val fresh = shieldRepository.getShieldByPackageName(currentApp) ?: return@launch
                                    if (fresh.isDelayAppEnabled && fresh.lastDelayStartTimestamp != 0L) {
                                        shieldRepository.updateShield(fresh.copy(lastDelayStartTimestamp = 0L))
                                    }
                                }
                                currentShieldCache = currentShieldCache?.copy(lastDelayStartTimestamp = 0L)
                            }
                        } else {
                            allowedApps.remove(currentApp)
                            sessionUsageOverlayManager.hideHUD(currentApp, invokeOnSessionEnd = false)
                            checkIfAppIsShielded(currentApp)
                        }
                    } else {
                        if (allowedUntilVal != null && allowedUntilVal > 0) {
                            allowedApps.remove(currentApp)
                            sessionUsageOverlayManager.hideHUD(currentApp, invokeOnSessionEnd = false)
                        }
                        checkIfAppIsShielded(currentApp)
                    }
                }
            }
        }

    }

    private fun isInUnusedHours(): Boolean {
        if (!SharedMonitoringState.disableTrackingAtUnusedHours) return false
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = SharedMonitoringState.disableTrackingStartHour
        val end = SharedMonitoringState.disableTrackingEndHour
        return if (start <= end) currentHour in start until end
        else currentHour >= start || currentHour < end
    }

    private fun computeMonitoringDelay(): Long {
        val cfg = SharedMonitoringState.performanceConfig
        val currentTime = System.currentTimeMillis()
        
        if (!isScreenOn) return cfg.screenOffDelay

        if (AppStateHolder.isPowerSaveMode.value) return cfg.monPowerSave
        if (InterceptOverlayManager.isShowing) return cfg.monOverlayShowing

        val currentApp = lastForegroundApp
        val allowedUntil = currentApp?.let { allowedApps[it] } ?: 0L
        if (allowedUntil > currentTime) {
            val remaining = allowedUntil - currentTime
            return when {
                remaining < 10000 -> 1000L
                remaining < 60000 -> 3000L
                else -> 10000L
            }
        }

        val shield = currentShieldCache
        if (shield != null) {
            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
            val remaining = (limitMillis - cachedTotalUsage).coerceAtLeast(0L)
            if (remaining < 60000 || remaining < 600000) {
                return when {
                    remaining < 60000 -> if (shield.type == FocusType.GOAL) cfg.monGoalNear else cfg.monShieldNear
                    else -> if (shield.type == FocusType.GOAL) cfg.monGoalMid else cfg.monShieldMid
                }
            }
        }

        if (ZenithService.isServiceRunning && !InterceptOverlayManager.isShowing) {
            return cfg.a11yActiveDelay
        }

        if (shield != null) {
            return if (shield.type == FocusType.GOAL) cfg.monGoalFar else cfg.monShieldFar
        }
        return cfg.monDefault
    }

    private suspend fun checkDayChangePeriodic() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastCheckedDayTimestamp <= 120000) return

        val currentDayStart = com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(
            currentTime,
            SharedMonitoringState.cachedDayStartHour,
            SharedMonitoringState.cachedDayStartMinute
        )

        if (lastCheckedDayStart > 0 && currentDayStart != lastCheckedDayStart) {
            withContext(Dispatchers.IO) {
                com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                shieldRepository.resetDailyRemainingTimes()
                checkWeeklyReset()
            }
            SharedMonitoringState.notifiedGoals.clear()
            earlyKickManager.reset()
            SharedMonitoringState.dailyUsageCache.clear()
            lastAllowedRemainingTime.clear()
            SharedMonitoringState.lastKnownPackageUsage.clear()
            periodUsageCache.clear()
            refreshPeriodUsageCache()
            SharedMonitoringState.systemAppCache.clear()
            SharedMonitoringState.launcherPackages = emptySet()
            lastUsageCacheTime = 0L
            lastUsageFetchTime = 0L
            cachedTotalUsage = 0L
            cachedTotalGlobalUsage = 0L
            lastGlobalUsageCacheTime = 0L
            currentShieldCache = null

            sessionStartTime = currentTime
            baseUsageAtSessionStart = 0L
            baseGlobalUsageAtSessionStart = 0L
            lastHUDUpdateTime = 0L
        }

        lastCheckedDayStart = currentDayStart
        lastCheckedDayTimestamp = currentTime

        SharedMonitoringState.currentPreferences?.let { updateBedtimeStatus(it) }
        checkSchedulesTransition(java.time.LocalTime.now().hour * 60 + java.time.LocalTime.now().minute)
    }

    private suspend fun checkBlockingInstant(currentApp: String, shield: ShieldEntity?) {
        if (ZenithService.isServiceRunning) return
        
        val currentTime = System.currentTimeMillis()
        val liveShield = SharedMonitoringState.allShieldsCache[currentApp] ?: shield
        val isAppPaused = liveShield != null && isPaused(liveShield)
        val allowedUntil = allowedApps[currentApp]
        val isSessionActive = allowedUntil?.let { it > currentTime } ?: false

        if (!isSessionActive && !InterceptOverlayManager.isShowing) {
            var isScheduled = checkSchedules(currentApp)
            val websiteDomain = WebsiteStateHolder.currentWebsiteDomain.value
            val isBrowserWithDomain = WebsiteRepository.isKnownBrowser(currentApp) && websiteDomain != null
            if (!isScheduled && isBrowserWithDomain && websiteDomain != null) {
                isScheduled = checkSchedules("zenith-web:$websiteDomain")
            }
            if (isScheduled) return

            if (!isAppPaused && (allowedUntil == null || currentTime > allowedUntil)) {
                val prefs = SharedMonitoringState.currentPreferences
                val gatewayApplies = SharedMonitoringState.appliesMindfulGateway(
                    currentApp,
                    prefs?.mindfulGatewayEnabled == true,
                    shouldBypassBlocking(currentApp)
                )
                if (shield != null || isBrowserWithDomain || gatewayApplies) {
                    checkIfAppIsShielded(currentApp)
                }
            }
        }
        val wd = WebsiteStateHolder.currentWebsiteDomain.value
        if (wd != null && WebsiteRepository.isKnownBrowser(currentApp) && !InterceptOverlayManager.isShowing) {
            val websitePkg = "zenith-web:$wd"
            val websiteGrant = allowedApps[websitePkg]
            val hasActiveGrant = websiteGrant != null && System.currentTimeMillis() < websiteGrant
            if (!hasActiveGrant) {
                if (!checkSchedules("zenith-web:$wd")) {
                    checkIfAppIsShielded(currentApp)
                }
            }
        }
    }

    private fun refreshPeriodUsageCache() {
        serviceScope.launch {
            try {
                val weeklyShields = SharedMonitoringState.allShieldsCache.values.filter { it.limitPeriod == LimitPeriod.WEEKLY }
                for (shield in weeklyShields) {
                    val usage = shieldRepository.getWeeklyUsageLive(shield.packageName, 0L)
                    periodUsageCache[shield.packageName] = usage.coerceAtLeast(0L)
                }
            } catch (_: Exception) {}
        }
    }

    private fun updateUsageTime(packageName: String) {
        if (packageName != currentSessionPackage) return

        val currentTime = System.currentTimeMillis()
        val sessionElapsed = (currentTime - sessionStartTime).coerceAtLeast(0L)

        cachedTotalUsage = baseUsageAtSessionStart + sessionElapsed
        val shield = currentShieldCache
        if (shield != null && shield.limitPeriod == LimitPeriod.WEEKLY) {
            periodUsageCache[packageName] = cachedTotalUsage
        }
        cachedTotalGlobalUsage = baseGlobalUsageAtSessionStart + sessionElapsed

        val currentShield = shield ?: return
        val cfg = SharedMonitoringState.performanceConfig
        val shieldType = currentShield.type

        val limitMillis = currentShield.timeLimitMinutes * 60 * 1000L
        val remaining = (limitMillis - cachedTotalUsage).coerceAtLeast(0L)
        val isNearLimit = remaining < 60000
        
        val baseInterval = cfg.usageStatsCacheMs.coerceIn(30000L, 3600000L)
        
        val needsDetailedFetch = if (shieldType == FocusType.GOAL) {
            val uiUpdateInterval = when {
                isNearLimit -> 15000L
                remaining < 300000 -> 30000L.coerceAtMost(baseInterval)
                remaining < 900000 -> 45000L.coerceAtMost(baseInterval)
                else -> baseInterval
            }
            currentTime - lastHUDUpdateTime > uiUpdateInterval || lastHUDUpdateTime == 0L
        } else {
            val fetchInterval = if (isNearLimit) 30000L else baseInterval
            currentTime - lastUsageFetchTime > fetchInterval
        }

        if (needsDetailedFetch) {
            val isGoal = shieldType == FocusType.GOAL
            if (isGoal) lastHUDUpdateTime = currentTime
            else lastUsageFetchTime = currentTime

            serviceScope.launch {
                try {
                    if (packageName != currentSessionPackage) return@launch
                    val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute)

                    val systemUsage = detailedUsage.appUsageMap[packageName] ?: 0L
                    val systemGlobal = getFilteredGlobalUsage(detailedUsage.appUsageMap)
                    val startOfDay = SharedMonitoringState.getStartOfDay()
                    val now = System.currentTimeMillis()
                    val timeSinceMidnight = (now - startOfDay).coerceAtLeast(0L)

                    val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                        now,
                        SharedMonitoringState.cachedDayStartHour,
                        SharedMonitoringState.cachedDayStartMinute
                    )
                    val hasDevOverride = com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(packageName, todayDateStr)
                    val appCap = if (hasDevOverride) 86_400_000L else timeSinceMidnight
                    val globalCap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAnyAppOverride(todayDateStr)) 86_400_000L else timeSinceMidnight

                    val s = currentShieldCache
                    if (s != null && s.limitPeriod == LimitPeriod.WEEKLY) {
                        val weeklyBase = periodUsageCache[packageName] ?: (baseUsageAtSessionStart + sessionElapsed)
                        baseUsageAtSessionStart = weeklyBase
                        cachedTotalUsage = weeklyBase
                        periodUsageCache[packageName] = weeklyBase
                    } else {
                        val systemBase = systemUsage.coerceAtMost(appCap)
                        if (hasDevOverride) {
                            baseUsageAtSessionStart = systemBase
                            cachedTotalUsage = systemBase
                        } else {
                            if (systemBase > baseUsageAtSessionStart) {
                                baseUsageAtSessionStart = systemBase
                            }
                            baseUsageAtSessionStart = cachedTotalUsage.coerceAtLeast(baseUsageAtSessionStart)
                            cachedTotalUsage = baseUsageAtSessionStart
                        }
                    }
                    val globalBase = systemGlobal.coerceAtMost(globalCap)
                    if (globalBase > baseGlobalUsageAtSessionStart) {
                        baseGlobalUsageAtSessionStart = globalBase
                    }
                    baseGlobalUsageAtSessionStart = cachedTotalGlobalUsage.coerceAtLeast(baseGlobalUsageAtSessionStart)
                    sessionStartTime = now
                    cachedTotalGlobalUsage = baseGlobalUsageAtSessionStart

                    if (isGoal) {
                        withContext(Dispatchers.Main) {
                            sessionUsageOverlayManager.updateHUDUsage(packageName, systemUsage)
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        updateShieldInDatabase(currentShield)
        refreshForegroundNotification()
    }

    private fun refreshForegroundNotification(force: Boolean = false) {
        if (!foregroundNotificationStarted) return

        val currentTime = System.currentTimeMillis()
        if (!force && currentTime - lastNotificationRefreshTime < NOTIFICATION_UPDATE_INTERVAL) return

        val newText = createNotificationStatusText()
        if (force && newText == lastNotificationText) return
        lastNotificationText = newText

        lastNotificationRefreshTime = currentTime
        notificationManager.notify(NOTIFICATION_ID, createNotification(newText))
    }

    private var lastDbUpdateTime = 0L

    private fun updateShieldInDatabase(shield: ShieldEntity, force: Boolean = false) {
        val currentTime = System.currentTimeMillis()
        val prefs = SharedMonitoringState.currentPreferences ?: return
        val rechargeDurationMillis = prefs.emergencyRechargeDurationMinutes * 60 * 1000L

        var updatedShield = shield
        if (shield.emergencyUseCount < shield.maxEmergencyUses && rechargeDurationMillis > 0) {
            val effectiveLastRecharge = if (shield.lastEmergencyRechargeTimestamp == 0L) currentTime else shield.lastEmergencyRechargeTimestamp
            val timeSinceLastRecharge = currentTime - effectiveLastRecharge
            if (timeSinceLastRecharge >= rechargeDurationMillis) {
                val chargesToAdd = (timeSinceLastRecharge / rechargeDurationMillis).toInt()
                val newCount = (shield.emergencyUseCount + chargesToAdd).coerceAtMost(shield.maxEmergencyUses)
                updatedShield = updatedShield.copy(
                    emergencyUseCount = newCount,
                    lastEmergencyRechargeTimestamp = effectiveLastRecharge + (chargesToAdd * rechargeDurationMillis)
                )
            }
        }

        val limitMillis = shield.timeLimitMinutes * 60 * 1000L
        val remainingMillis = (limitMillis - cachedTotalUsage).coerceAtLeast(0L)

        if (shield.type == FocusType.GOAL && !isPaused(shield) && shield.timeLimitMinutes > 0) {
            if (cachedTotalUsage >= limitMillis) {
                val lastUpdateDate = Instant.ofEpochMilli(shield.lastStreakUpdateTimestamp)
                    .atZone(systemZone).toLocalDate()
                val today = LocalDate.now()

                val shouldIncrement = if (shield.limitPeriod == LimitPeriod.WEEKLY) {
                    lastUpdateDate.with(java.time.DayOfWeek.MONDAY) != today.with(java.time.DayOfWeek.MONDAY)
                } else {
                    lastUpdateDate != today
                }

                if (shouldIncrement) {
                    val newStreak = shield.currentStreak + 1
                    val newBest = maxOf(shield.bestStreak, newStreak)
                    updatedShield = updatedShield.copy(
                        currentStreak = newStreak,
                        bestStreak = newBest,
                        lastStreakUpdateTimestamp = currentTime
                    )
                }
            }
        }

        val cfg = SharedMonitoringState.performanceConfig
        val timeSinceLastUsed = currentTime - shield.lastUsedTimestamp
        val isNearLimit = remainingMillis < 60000
        val shouldUpdateDB = force || timeSinceLastUsed > cfg.shieldDbWriteMs || (isNearLimit && timeSinceLastUsed > cfg.shieldDbWriteNearMs) || updatedShield != shield

        if (shouldUpdateDB) {
            val finalShield = updatedShield.copy(
                remainingTimeMillis = remainingMillis,
                lastUsedTimestamp = currentTime,
                lastGoalReminderTimestamp = if (shield.type == FocusType.GOAL) currentTime else shield.lastGoalReminderTimestamp
            )

            if (shield.packageName == currentSessionPackage) {
                currentShieldCache = finalShield
            }

            if (currentTime - lastDbUpdateTime > cfg.shieldDbWriteMs || force) {
                lastDbUpdateTime = currentTime
                serviceScope.launch {
                    try {
                        val exists = shieldRepository.getShieldByPackageName(finalShield.packageName)
                        if (exists != null) {
                            val merged = exists.copy(
                                remainingTimeMillis = finalShield.remainingTimeMillis,
                                lastUsedTimestamp = finalShield.lastUsedTimestamp,
                                lastGoalReminderTimestamp = finalShield.lastGoalReminderTimestamp,
                                emergencyUseCount = finalShield.emergencyUseCount,
                                lastEmergencyRechargeTimestamp = finalShield.lastEmergencyRechargeTimestamp,
                                currentStreak = finalShield.currentStreak,
                                bestStreak = finalShield.bestStreak,
                                lastStreakUpdateTimestamp = finalShield.lastStreakUpdateTimestamp
                            )
                            shieldRepository.updateShield(merged)
                            if (currentSessionPackage == merged.packageName) {
                                currentShieldCache = merged
                            }
                        } else {
                            if (currentSessionPackage == finalShield.packageName) {
                                currentShieldCache = null
                            }
                        }
                    } catch (t: Throwable) {
                    }
                }
            }

            if (shield.type == FocusType.GOAL && !isPaused(shield)) {
                if (cachedTotalUsage >= limitMillis && !SharedMonitoringState.notifiedGoals.contains(shield.packageName)) {
                    sendGoalReachedNotification(shield.appName, shield.packageName)
                    SharedMonitoringState.notifiedGoals.add(shield.packageName)
                }
            }
        }
    }

    private fun sendGoalReachedNotification(appName: String, packageName: String) {
        val channelId = "zenith_goal_channel"
        val manager = getSystemService(NotificationManager::class.java)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Goal Achieved!")
            .setContentText("You've reached your target usage for $appName. Keep it up!")
            .setSmallIcon(R.drawable.ic_flag)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        manager.notify(packageName.hashCode(), notification)
    }

    private fun createBedtimeNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(BEDTIME_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    BEDTIME_CHANNEL_ID, "Bedtime & Wind Down", NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications for bedtime and wind down mode"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun sendWindDownNotification() {
        val manager = getSystemService(NotificationManager::class.java)

        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, BEDTIME_CHANNEL_ID)
            .setContentTitle("Time for Wind Down")
            .setContentText("Bedtime is in 30 minutes. Prepare and get ready for bed.")
            .setSmallIcon(R.drawable.ic_fire_department_outlined)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setGroup("zenith_bedtime")
            .build()

        manager.notify(WIND_DOWN_NOTIFICATION_ID, notification)
    }

    fun sendTestNotification() {
        val channelId = "zenith_goal_channel"
        val manager = getSystemService(NotificationManager::class.java)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Test Notification âœ…")
            .setContentText("Notifications are working correctly!")
            .setSmallIcon(R.drawable.ic_check)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setGroup("zenith_goals")
            .build()

        manager.notify(999, notification)
    }


    private fun getMindfulShield(packageName: String, appName: String): ShieldEntity =
        overlayActionHandler.getMindfulShield(packageName, appName)

    private var lastKickedPackage: String? = null
    private var lastKickTime = 0L

    private val overlayCheckInProgress = java.util.concurrent.atomic.AtomicBoolean(false)

    private suspend fun checkIfAppIsShielded(targetPackageName: String) {
        if (!overlayCheckInProgress.compareAndSet(false, true)) {
            ShieldLatencyTracker.onCheckSkipped(targetPackageName, "check-in-progress")
            return
        }
        try {
            checkIfAppIsShieldedInternal(targetPackageName)
        } finally {
            overlayCheckInProgress.set(false)
        }
    }

    private suspend fun checkIfAppIsShieldedInternal(targetPackageName: String) {
        val websiteDomain = WebsiteStateHolder.currentWebsiteDomain.value
        val isWebsite = WebsiteRepository.isKnownBrowser(targetPackageName) && websiteDomain != null

        if (SharedMonitoringState.isBlockingExempt(targetPackageName)) {
            val websiteIsTargeted = isWebsite && websiteDomain != null &&
                !SharedMonitoringState.isBlockingExempt("zenith-web:$websiteDomain")
            if (!websiteIsTargeted) return
        }
        if (!isWebsite) {
            val allowedUntil = allowedApps[targetPackageName] ?: 0L
            if (System.currentTimeMillis() < allowedUntil) return
        }

        var actualTargetPackage = if (isWebsite && websiteDomain != null) {
            "zenith-web:$websiteDomain"
        } else {
            targetPackageName
        }

        if (InterceptOverlayManager.isShowing && InterceptOverlayManager.currentPackage == actualTargetPackage) return

        if (actualTargetPackage == InterceptOverlayManager.lastKickedPackage && System.currentTimeMillis() - InterceptOverlayManager.lastKickTime < 500) return
        if (actualTargetPackage == InterceptOverlayManager.lastClosedPackage && System.currentTimeMillis() - InterceptOverlayManager.lastClosedTime < 2000) return
        if (actualTargetPackage == InterceptOverlayManager.lastHiddenPackage && System.currentTimeMillis() - InterceptOverlayManager.lastHiddenTime < 2000) return

        val currentForeground = getForegroundApp() ?: lastForegroundApp
        if (!isWebsite && actualTargetPackage != currentForeground && actualTargetPackage != lastForegroundApp) return
        if (isWebsite && currentForeground != null && !WebsiteRepository.isKnownBrowser(currentForeground)) return
        val matchedWebsiteShieldKey = if (isWebsite) {
            WebsiteRepository.findMatchingWebsitePackage(actualTargetPackage, SharedMonitoringState.allShieldsCache.keys)
        } else {
            null
        }
        if (matchedWebsiteShieldKey != null) {
            actualTargetPackage = matchedWebsiteShieldKey
        }
        var shield = SharedMonitoringState.allShieldsCache[actualTargetPackage]
            ?: if (currentShieldCache?.packageName == actualTargetPackage) {
                currentShieldCache
            } else {
                null
            }

        if (shield != null && isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
            val websiteAllowedUntil = allowedApps[actualTargetPackage] ?: 0L
            if (System.currentTimeMillis() < websiteAllowedUntil) {
                sessionUsageOverlayManager.updateForegroundApp(actualTargetPackage)
                return
            }
        }
        if (shield == null && isWebsite) {
            if (SharedMonitoringState.isBlockingExempt(targetPackageName) || shouldBypassBlocking(targetPackageName)) return
            val browserAllowedUntil = allowedApps[targetPackageName] ?: 0L
            if (System.currentTimeMillis() < browserAllowedUntil) {
                return
            }
            actualTargetPackage = targetPackageName
            shield = SharedMonitoringState.allShieldsCache[targetPackageName]
        }
        if (shield != null) {
            if (isPaused(shield)) return
            val todayCal = java.util.Calendar.getInstance()
            val currentDayOfWeek = todayCal.get(java.util.Calendar.DAY_OF_WEEK)
            if (currentDayOfWeek !in shield.activeDays) return
        }
        val activeAllowedUntil = allowedApps[actualTargetPackage] ?: 0L
        if (System.currentTimeMillis() < activeAllowedUntil) return

        val prefs = SharedMonitoringState.currentPreferences ?: return
        val isMindfulGateway = shield == null && SharedMonitoringState.appliesMindfulGateway(
            actualTargetPackage,
            prefs.mindfulGatewayEnabled,
            shouldBypassBlocking(actualTargetPackage)
        )
        val appName = shield?.appName ?: overlayActionHandler.getAppName(actualTargetPackage)
        val effectiveShield = if (isMindfulGateway) overlayActionHandler.getMindfulShield(actualTargetPackage, appName) else shield

        if (effectiveShield?.type == FocusType.GOAL && SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
            return
        }
        if (effectiveShield?.type == FocusType.GOAL && !effectiveShield.isGoalOverlayEnabled) {
            return
        }

        if (effectiveShield != null && !InterceptOverlayManager.isShowing) {
            if (effectiveShield.type == FocusType.GOAL && !isWebsite) {
                if (!SharedMonitoringState.notifiedGoals.contains(targetPackageName)) {
                    updateUsageTime(targetPackageName)
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                    lastUsageCacheTime = 0L
                    SharedMonitoringState.lastDailyUsageFetchTime = 0L
                }
            }
            var totalUsageToday = if (isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
                val domain = WebsiteRepository.extractDomainFromPackageName(actualTargetPackage)
                getWebsiteUsageToday(domain)
            } else {
                getTotalUsageToday(targetPackageName)
            }
            if (ShieldLaunchPolicy.shouldBypassLaunchOverlay(effectiveShield, totalUsageToday, isMindfulGateway)) {
                if (isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
                    WebsiteStateHolder.lastBrowserPackage = targetPackageName
                    if (!WebsiteStateHolder.websiteSessionStarts.containsKey(actualTargetPackage)) {
                        WebsiteStateHolder.recordWebsiteSessionStart(actualTargetPackage)
                    }
                }
                return
            }
            val totalGlobalUsageToday = getTotalGlobalUsageToday()
            val delayDurationSeconds = if (isMindfulGateway) 0 else prefs.delayAppDurationSeconds

            if (actualTargetPackage.startsWith("zenith-web:")) {
                WebsiteStateHolder.lastBrowserPackage = targetPackageName
                sessionUsageOverlayManager.updateForegroundApp(actualTargetPackage)
                overlayActionHandler.pauseBrowserSession(targetPackageName)
            }

            if (effectiveShield.type == FocusType.GOAL) {
                val limitMillis = effectiveShield.timeLimitMinutes * 60 * 1000L
                if (SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
                    totalUsageToday = limitMillis
                } else {
                    val hudSeconds = sessionUsageOverlayManager.getHUDElapsedSeconds(actualTargetPackage)
                    if (hudSeconds != null) {
                        val hudMillis = hudSeconds * 1000L
                        if (hudMillis > totalUsageToday) {
                            totalUsageToday = hudMillis
                        }
                    }
                    if (totalUsageToday >= limitMillis) {
                        SharedMonitoringState.notifiedGoals.add(actualTargetPackage)
                    }
                }
            }

            if (!isWebsite && effectiveShield.type == FocusType.SHIELD && effectiveShield.isAutoQuitEnabled &&
                effectiveShield.timeLimitMinutes > 0 &&
                totalUsageToday >= effectiveShield.timeLimitMinutes * 60 * 1000L &&
                !earlyKickManager.wasKicked(actualTargetPackage)
            ) {
                earlyKickManager.markKicked(actualTargetPackage)
                lastKickTime = System.currentTimeMillis()
                lastKickedPackage = actualTargetPackage
                allowedApps.remove(actualTargetPackage)
                sessionUsageOverlayManager.hideHUD(actualTargetPackage, invokeOnSessionEnd = false)
                goToHomeScreen()
                return
            }

            currentShieldCache = if (isMindfulGateway) null else effectiveShield

            ShieldLatencyTracker.onShowRequested(actualTargetPackage, "shield")

            overlayActionHandler.showShieldOverlay(
                targetPackageName = actualTargetPackage,
                shield = effectiveShield,
                isMindfulGateway = isMindfulGateway,
                delayDurationSeconds = delayDurationSeconds,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                updateShieldCache = { updated -> currentShieldCache = updated },
                getTotalUsageTodayFn = {
                    if (effectiveShield.type == FocusType.GOAL && SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
                        Long.MAX_VALUE
                    } else if (isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
                        val domain = WebsiteRepository.extractDomainFromPackageName(actualTargetPackage)
                        getWebsiteUsageToday(domain)
                    } else {
                        updateUsageTime(targetPackageName)
                        com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                        lastUsageCacheTime = 0L
                        SharedMonitoringState.lastDailyUsageFetchTime = 0L
                        getTotalUsageToday(targetPackageName)
                    }
                },
            )
        }
    }

    private suspend fun checkDayChangeOnStartup() {
        val prefs = preferencesRepository.userPreferencesFlow.first()
        val lastCheckStr = prefs.lastStreakCheckDate
        val today = LocalDate.now()
        val todayStr = dateFormatter.format(today)

        if (lastCheckStr.isNotEmpty() && lastCheckStr != todayStr) {
            shieldRepository.resetDailyRemainingTimes()
            checkWeeklyReset()
            SharedMonitoringState.notifiedGoals.clear()
            SharedMonitoringState.dailyUsageCache.clear()
            SharedMonitoringState.systemAppCache.clear()
            com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
            lastAllowedRemainingTime.clear()
            periodUsageCache.clear()
        }

        if (lastCheckStr != todayStr) {
            preferencesRepository.setLastStreakCheckDate(todayStr)
        }

        lastCheckedDayDate = today
    }

    private suspend fun updateStreaks() {
        preferencesRepository.refreshGlobalStreak(shieldRepository)
        preferencesRepository.refreshAppStreaks(shieldRepository)
        preferencesRepository.refreshWebStreaks(shieldRepository)

        val prefs = preferencesRepository.userPreferencesFlow.first()
        if (prefs.bedtimeEnabled) {
            preferencesRepository.refreshBedtimeStreak()
        }

        preferencesRepository.setLastStreakCheckDate(dateFormatter.format(LocalDate.now()))
    }

    private fun getTotalGlobalUsageToday(): Long {
        val currentTime = System.currentTimeMillis()
        val cacheDuration = (SharedMonitoringState.performanceConfig.usageStatsCacheMs / 2).coerceIn(15000L, 600000L)
        if (cachedTotalGlobalUsage > 0 && currentTime - lastGlobalUsageCacheTime < cacheDuration) {
            return cachedTotalGlobalUsage
        }
        val result = getSystemGlobalUsageToday()
        cachedTotalGlobalUsage = result
        lastGlobalUsageCacheTime = currentTime
        return result
    }

    private fun getSystemGlobalUsageToday(): Long {
        val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
            usageStatsManager,
            dayStartHour = SharedMonitoringState.cachedDayStartHour,
            dayStartMinute = SharedMonitoringState.cachedDayStartMinute
        )
        return getFilteredGlobalUsage(detailedUsage.appUsageMap)
    }

    private fun getFilteredGlobalUsage(appUsageMap: Map<String, Long>): Long {
        val currentTime = System.currentTimeMillis()
        val todayStart = SharedMonitoringState.getStartOfDay()
        val timeSinceMidnight = (currentTime - todayStart).coerceAtLeast(0L)

        val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(this)
        if (snapshot.isReady) {
            SharedMonitoringState.launcherAppsCache = snapshot.launcherApps
            SharedMonitoringState.launcherPackages = snapshot.homePackages
            SharedMonitoringState.defaultLauncherPackage = snapshot.defaultLauncherPackage
            SharedMonitoringState.lastLauncherAppsRefreshTime = currentTime
            lastLauncherRefreshTime = currentTime
        }
        val excludePackages = com.etrisad.zenith.util.UsagePackageFilter.buildExcludedPackages(
            context = this,
            excludedFromTracking = SharedMonitoringState.excludedFromTrackingPackages,
            privatePackages = SharedMonitoringState.privatePackages,
            snapshot = snapshot
        )

        var totalSum = 0L
        appUsageMap.forEach { (pkg, time) ->
            if (time > 0L && com.etrisad.zenith.util.UsagePackageFilter.isTrackableUserApp(this, pkg, excludePackages, snapshot)) {
                totalSum += time
            }
        }

        return totalSum.coerceAtMost(timeSinceMidnight)
    }

    private fun refreshLauncherCache() {
        try {
            val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(this)
            if (snapshot.isReady) {
                SharedMonitoringState.launcherAppsCache = snapshot.launcherApps
                SharedMonitoringState.launcherPackages = snapshot.homePackages
                SharedMonitoringState.defaultLauncherPackage = snapshot.defaultLauncherPackage
                val currentTime = System.currentTimeMillis()
                SharedMonitoringState.lastLauncherAppsRefreshTime = currentTime
                lastLauncherRefreshTime = currentTime
            }
        } catch (_: Exception) {}
    }

    private fun getWebsiteUsageToday(domain: String): Long {
        val now = System.currentTimeMillis()
        val activeElapsed = WebsiteStateHolder.websiteSessionStarts["zenith-web:$domain"]
            ?.let { (now - it).coerceAtLeast(0L) } ?: 0L
        val cached = websiteDomainUsageCache[domain]
        if (cached != null && now - (websiteDomainFetchTime[domain] ?: 0L) < 60_000L) return cached + activeElapsed
        websiteDomainFetchTime[domain] = now
        serviceScope.launch {
            try {
                val todayDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                val usage = shieldRepository.getWebsiteUsage(todayDate, domain)
                if (usage != null) websiteDomainUsageCache[domain] = usage.usageTimeMillis
            } catch (_: Exception) { }
        }
        return (cached ?: 0L) + activeElapsed
    }

    private fun getTotalUsageToday(packageName: String): Long {
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            return getWebsiteUsageToday(domain)
        }
        if (packageName == currentSessionPackage && cachedTotalUsage > 0) {
            return cachedTotalUsage
        }
        val saved = SharedMonitoringState.lastKnownPackageUsage[packageName]
        if (saved != null && saved > 0L) return saved
        val systemNow = getSystemUsageToday(packageName)
        val shield = SharedMonitoringState.allShieldsCache[packageName]
        if (shield != null && shield.limitPeriod != LimitPeriod.DAILY) {
            val cached = periodUsageCache[packageName]
            if (cached != null && cached > 0) return cached
            serviceScope.launch {
                try {
                    val loaded = shieldRepository.getWeeklyUsageLive(packageName, systemNow)
                    if (loaded > 0) periodUsageCache[packageName] = loaded
                } catch (_: Exception) { }
            }
        }
        return systemNow
    }

    private fun getSystemUsageToday(packageName: String): Long {
        getUsageStatsList()
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun getCachedUsageToday(packageName: String): Long {
        val cached = SharedMonitoringState.dailyUsageCache[packageName]
        if (cached != null) return cached
        return getSystemUsageToday(packageName)
    }

    private fun getUsageStatsList() {
        val currentTime = System.currentTimeMillis()
        val cfg = SharedMonitoringState.performanceConfig
        val cacheDuration = cfg.usageStatsCacheMs.coerceIn(60000L, 3600000L)
        
        if ((currentTime - lastUsageCacheTime < cacheDuration && currentTime - SharedMonitoringState.lastDailyUsageFetchTime < cacheDuration) && SharedMonitoringState.dailyUsageCache.isNotEmpty()) {
            return
        }

        val startTime = SharedMonitoringState.getStartOfDay()
        val timeSinceMidnight = currentTime - startTime

        try {
            val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                currentTime,
                SharedMonitoringState.cachedDayStartHour,
                SharedMonitoringState.cachedDayStartMinute
            )
            val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute)
            SharedMonitoringState.dailyUsageCache.clear()
            detailedUsage.appUsageMap.forEach { (pkg, time) ->
                val cap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(pkg, todayDateStr)) 86_400_000L else timeSinceMidnight
                val cappedTime = if (time > cap) cap else time
                if (cappedTime > 0) SharedMonitoringState.dailyUsageCache[pkg] = cappedTime
            }
        } catch (_: Exception) { }

        lastUsageCacheTime = currentTime
        SharedMonitoringState.lastDailyUsageFetchTime = currentTime
    }



    private fun goToHomeScreen() {
        val closedTarget = InterceptOverlayManager.lastClosedPackage?.let { closed ->
            if (WebsiteRepository.isWebsitePackageName(closed)) {
                WebsiteStateHolder.lastBrowserPackage ?: lastForegroundApp
            } else {
                closed
            }
        } ?: lastForegroundApp
        lastForegroundApp = null
        cachedForegroundApp = null
        cachedForegroundAppTime = 0L
        if (SharedMonitoringState.lastKnownPackageUsage.size > 20) SharedMonitoringState.lastKnownPackageUsage.clear()
        val intent = Intent(Intent.ACTION_MAIN)
        intent.addCategory(Intent.CATEGORY_HOME)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        startActivity(intent)
        if (!ZenithService.isServiceRunning &&
            closedTarget != null &&
            !isHomeLauncherPackage(closedTarget) &&
            closedTarget != packageName
        ) {
            schedulePostCloseMultiWindowRecheck(closedTarget)
        }
    }

    private fun schedulePostCloseMultiWindowRecheck(closedPackage: String) {
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = serviceScope.launch {
            delay(2_150L)
            if (!isScreenOn || ZenithService.isServiceRunning || InterceptOverlayManager.isShowing) {
                return@launch
            }
            val activePkgs = foregroundTracker.queryActivePackages(usageStatsManager)
            if (closedPackage in activePkgs && isBlockingCandidate(closedPackage)) {
                InterceptOverlayManager.lastClosedTime = 0L
                InterceptOverlayManager.lastClosedPackage = null
                InterceptOverlayManager.lastKickTime = 0L
                InterceptOverlayManager.lastKickedPackage = null
                cachedForegroundApp = closedPackage
                cachedForegroundAppTime = System.currentTimeMillis()
                lastForegroundApp = closedPackage
                monitoringTick(closedPackage)
            }
        }
    }

    private fun updateBedtimeStatus(prefs: UserPreferences) {
        val now = Instant.now().atZone(systemZone)
        val currentDay = now.dayOfWeek.let { if (it == java.time.DayOfWeek.SUNDAY) 1 else it.value + 1 }
        val currentMinutes = now.hour * 60 + now.minute

        val yesterdayDay = now.minusDays(1).dayOfWeek.let { if (it == java.time.DayOfWeek.SUNDAY) 1 else it.value + 1 }

        val startMinutes = SharedMonitoringState.cachedBedtimeStartMinutes.takeIf { it >= 0 } ?: run {
            val p = prefs.bedtimeStartTime.split(":")
            (p.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0)
        }
        val endMinutes = SharedMonitoringState.cachedBedtimeEndMinutes.takeIf { it >= 0 } ?: run {
            val p = prefs.bedtimeEndTime.split(":")
            (p.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0)
        }

        var inScheduleWindow = false
        var windDownActive = false

        if (prefs.bedtimeEnabled) {
            if (startMinutes <= endMinutes) {
                if (currentDay in prefs.bedtimeDays) {
                    inScheduleWindow = currentMinutes in startMinutes until endMinutes
                }
            } else {
                if (currentDay in prefs.bedtimeDays && currentMinutes >= startMinutes) {
                    inScheduleWindow = true
                } else if (yesterdayDay in prefs.bedtimeDays && currentMinutes < endMinutes) {
                    inScheduleWindow = true
                }
            }

            if (!inScheduleWindow) {
                val windDownStartMinutes = (startMinutes - 30 + 1440) % 1440
                if (windDownStartMinutes < startMinutes) {
                    if (currentDay in prefs.bedtimeDays) {
                        windDownActive = currentMinutes in windDownStartMinutes until startMinutes
                    }
                } else {
                    if (currentDay in prefs.bedtimeDays && currentMinutes >= windDownStartMinutes) {
                        windDownActive = true
                    } else if (yesterdayDay in prefs.bedtimeDays && currentMinutes < startMinutes) {
                        windDownActive = true
                    }
                }
            }
        }

        val active = BedtimeChargingPolicy.shouldActivateBedtime(
            inScheduleWindow = inScheduleWindow,
            onlyWhenCharging = prefs.bedtimeOnlyWhenCharging,
            isCharging = SharedMonitoringState.isDeviceCharging
        )

        val wasWindDownActive = SharedMonitoringState.isWindDownActive
        if (windDownActive && !wasWindDownActive) {
            SharedMonitoringState.windDownUsedPackages.clear()
            if (prefs.bedtimeNotificationEnabled) {
                sendWindDownNotification()
            }
        }

        val wasBedtimeStrictLockMode = SharedMonitoringState.isBedtimeStrictLockMode
        SharedMonitoringState.isBedtimeActive = active
        SharedMonitoringState.isWindDownActive = windDownActive
        SharedMonitoringState.isBedtimeBlockingActive = active || (windDownActive && prefs.bedtimeWindDownEnabled)
        SharedMonitoringState.isBedtimeStrictLockMode = active && prefs.bedtimeStrictLockMode

        updateDndAndWindDown(
            active && prefs.bedtimeDndEnabled,
            (active || windDownActive) && prefs.bedtimeWindDownEnabled
        )

        FaceDownSessionCoordinator.sync(this, preferencesRepository, prefs)

        if (InterceptOverlayManager.isBedtimeStrictLockOverlayShowing && !SharedMonitoringState.isBedtimeStrictLockMode) {
            overlayManager.hideOverlay(animated = false, recordCooldown = false)
        } else if (!wasBedtimeStrictLockMode &&
            SharedMonitoringState.isBedtimeStrictLockMode &&
            !InterceptOverlayManager.isStrictLockOverlayShowing && !ZenithService.isServiceRunning) {
            val fg = AppStateHolder.foregroundApp.value ?: lastForegroundApp ?: return
            if (fg != packageName &&
                fg !in SharedMonitoringState.bedtimeWhitelistedPackages &&
                !shouldBypassBlocking(fg)) {
                checkSchedules(fg)
            }
        }
    }

    private fun updateDndAndWindDown(dnd: Boolean, windDown: Boolean) {
        DndStateManager.applyBedtimeDnd(this, notificationManager, dnd)
    }

    private fun updateGracePeriodStatus(prefs: UserPreferences) {
        val now = Instant.now().atZone(systemZone)
        val currentDay = now.dayOfWeek.let { if (it == java.time.DayOfWeek.SUNDAY) 1 else it.value + 1 }
        val currentMinutes = now.hour * 60 + now.minute

        val yesterdayDay = now.minusDays(1).dayOfWeek.let { if (it == java.time.DayOfWeek.SUNDAY) 1 else it.value + 1 }

        val startMinutes = SharedMonitoringState.cachedGracePeriodStartMinutes
        val endMinutes = SharedMonitoringState.cachedGracePeriodEndMinutes

        var active = false

        if (prefs.gracePeriodEnabled) {
            if (startMinutes <= endMinutes) {
                if (currentDay in prefs.gracePeriodDays) {
                    active = currentMinutes in startMinutes until endMinutes
                }
            } else {
                if (currentDay in prefs.gracePeriodDays && currentMinutes >= startMinutes) {
                    active = true
                } else if (yesterdayDay in prefs.gracePeriodDays && currentMinutes < endMinutes) {
                    active = true
                }
            }
        }

        SharedMonitoringState.isGracePeriodActive = active
    }

    private var lastCountUpNotifiedBreakEnd = 0L

    private fun updatePomodoroStatus(prefs: UserPreferences) {
        val now = System.currentTimeMillis()
        val isActive = prefs.isPomodoroRunning(now)
        val isCountUp = prefs.pomodoroTimerMode == com.etrisad.zenith.data.preferences.PomodoroTimerMode.COUNT_UP
        val isBreak = isActive && prefs.pomodoroBreakEndTimestamp > now
        if (isActive && isCountUp && prefs.pomodoroBreakEndTimestamp in 1..now) {
            val app = applicationContext as? com.etrisad.zenith.ZenithApplication
            if (app != null) {
                val pausedNow = SharedMonitoringState.isPomodoroPaused
                serviceScope.launch {
                    app.userPreferencesRepository.setPomodoroBreakEndTimestamp(0L)
                    if (!pausedNow) {
                        app.userPreferencesRepository.setPomodoroPausedElapsedMillis(com.etrisad.zenith.util.PomodoroCountUp.PAUSED_ELAPSED_NONE)
                        SharedMonitoringState.pomodoroPausedElapsedMillis = com.etrisad.zenith.util.PomodoroCountUp.PAUSED_ELAPSED_NONE
                    }
                    lastCountUpNotifiedBreakEnd = 0L
                    PomodoroNotificationHelper.updateFromPreferences(
                        applicationContext,
                        app.userPreferencesRepository.userPreferencesFlow.first()
                    )
                }
            }
        } else if (isActive && isCountUp && prefs.pomodoroBreakEndTimestamp != lastCountUpNotifiedBreakEnd) {
            lastCountUpNotifiedBreakEnd = prefs.pomodoroBreakEndTimestamp
            PomodoroNotificationHelper.updateFromPreferences(applicationContext, prefs)
        } else if (!isActive) {
            lastCountUpNotifiedBreakEnd = 0L
        }
        if (isActive && isCountUp && prefs.isPomodoroCountUpPersistedPaused() && !SharedMonitoringState.isPomodoroPaused) {
            SharedMonitoringState.isPomodoroPaused = true
            SharedMonitoringState.pomodoroPausedElapsedMillis = prefs.pomodoroPausedElapsedMillis
        }
        val isPaused = isActive && (SharedMonitoringState.isPomodoroPaused || (isCountUp && prefs.isPomodoroCountUpPersistedPaused()))

        if (isActive && isCountUp && !isPaused && !isBreak) {
            val rawElapsed = (now - prefs.pomodoroSessionStartTimestamp).coerceAtLeast(0L)
            if (com.etrisad.zenith.util.PomodoroCountUp.isAtOrOverCap(rawElapsed)) {
                val app = applicationContext as? com.etrisad.zenith.ZenithApplication
                if (app != null) {
                    serviceScope.launch {
                        PomodoroSessionCoordinator.finishAndResetSession(
                            context = applicationContext,
                            prefsRepo = app.userPreferencesRepository,
                            shieldRepository = app.shieldRepository,
                            recordCountUp = true
                        )
                    }
                }
                return
            }
        }

        SharedMonitoringState.isPomodoroActive = isActive
        SharedMonitoringState.isPomodoroBlockingActive = isActive && !isPaused && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroRelaxedMode = isActive && prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroStrictLockMode = isActive && prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroCountUp = isActive && isCountUp
        SharedMonitoringState.pomodoroSessionEndTimestamp = if (isActive && !isCountUp) prefs.pomodoroSessionEndTimestamp else 0L
        SharedMonitoringState.pomodoroSessionStartTimestamp = if (isActive && isCountUp) prefs.pomodoroSessionStartTimestamp else 0L
        SharedMonitoringState.pomodoroPausedElapsedMillis = if (isActive && isCountUp) prefs.pomodoroPausedElapsedMillis else com.etrisad.zenith.util.PomodoroCountUp.PAUSED_ELAPSED_NONE
        SharedMonitoringState.isPomodoroBreakActive = isBreak
        SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
        SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
        FaceDownSessionCoordinator.sync(this, preferencesRepository, prefs)
        if (InterceptOverlayManager.isStrictLockOverlayShowing &&
            !InterceptOverlayManager.isBedtimeStrictLockOverlayShowing &&
            (!isActive || isBreak || isPaused || !SharedMonitoringState.isPomodoroStrictLockMode)) {
            overlayManager.hideOverlay(animated = false, recordCooldown = false)
        } else if (SharedMonitoringState.isPomodoroStrictLockMode && !isBreak && !isPaused &&
            !InterceptOverlayManager.isStrictLockOverlayShowing && !ZenithService.isServiceRunning) {
            val fg = lastForegroundApp ?: packageName
            if (fg !in SharedMonitoringState.pomodoroAllowedPackages) {
                checkSchedules(fg)
            }
        }
    }

    private fun checkSchedulesTransition(currentTotalMinutes: Int) {
        val currentlyActiveIds = mutableSetOf<Long>()
        for (ps in SharedMonitoringState.parsedSchedulesCache) {
            val isInInterval = if (ps.startMinutes <= ps.endMinutes) {
                currentTotalMinutes in ps.startMinutes until ps.endMinutes
            } else {
                currentTotalMinutes >= ps.startMinutes || currentTotalMinutes < ps.endMinutes
            }
            if (isInInterval) {
                currentlyActiveIds.add(ps.id)
            }
        }

        val endedSchedules = previouslyActiveScheduleIds - currentlyActiveIds
        endedSchedules.forEach { id ->
            ZenithNotificationListener.restoreNotifications(this, id)
        }
        previouslyActiveScheduleIds = currentlyActiveIds
    }

    private fun checkSchedules(packageName: String): Boolean {
        return overlayActionHandler.checkSchedules(
            packageName = packageName,
            updateShieldCache = { updated -> currentShieldCache = updated },
            recheckSchedules = { pkg -> checkSchedules(pkg) }
        )
    }

    private fun showBedtimeOverlay(packageName: String) {
        overlayActionHandler.showBedtimeOverlay(packageName)
    }

    private fun showWindDownOverlay(packageName: String) {
        val sessionUsed = SharedMonitoringState.windDownUsedPackages[packageName] ?: false
        overlayActionHandler.showWindDownOverlay(
            packageName = packageName,
            sessionUsed = sessionUsed,
            recheckSchedules = { pkg -> checkSchedules(pkg) },
            onAllowUseExtra = { minutes ->
                val shield = SharedMonitoringState.allShieldsCache[packageName]
                if (shield != null) {
                    val limitMillis = shield.timeLimitMinutes * 60 * 1000L
                    lastAllowedRemainingTime[packageName] = (limitMillis - getTotalUsageToday(packageName)).coerceAtLeast(0L)
                }
            }
        )
    }


    private fun isPaused(shield: ShieldEntity): Boolean = overlayActionHandler.isPaused(shield)

    private fun shouldBypassBlocking(packageName: String): Boolean {
        val now = System.currentTimeMillis()
        if (!SharedMonitoringState.isPomodoroStrictLockMode &&
            !SharedMonitoringState.isBedtimeStrictLockMode &&
            packageName == cachedBypassPackage && now - cachedBypassTime < 2000) {
            return cachedBypassResult
        }

        val result = overlayActionHandler.shouldBypassBlocking(packageName)
        cachedBypassPackage = packageName; cachedBypassResult = result; cachedBypassTime = now
        return result
    }

    private fun isKeyboardApp(packageName: String): Boolean = overlayActionHandler.isKeyboardApp(packageName)

    private fun showScheduleOverlay(packageName: String, schedule: com.etrisad.zenith.data.local.entity.ScheduleEntity) {
        val totalGlobalUsageToday = getTotalGlobalUsageToday()
        overlayActionHandler.showScheduleOverlay(
            packageName = packageName,
            schedule = schedule,
            totalGlobalUsageToday = totalGlobalUsageToday,
            updateShieldCache = {},
            onAllowUseExtra = { minutes ->
                val shield = SharedMonitoringState.allShieldsCache[packageName]
                if (shield != null) {
                    val limitMillis = shield.timeLimitMinutes * 60 * 1000L
                    lastAllowedRemainingTime[packageName] = (limitMillis - getTotalUsageToday(packageName)).coerceAtLeast(0L)
                }
            }
        )
    }

    private fun isHomeLauncherPackage(pkg: String): Boolean {
        return SharedMonitoringState.launcherPackages.contains(pkg) ||
            SharedMonitoringState.defaultLauncherPackage == pkg ||
            pkg.contains("launcher", ignoreCase = true) ||
            pkg.contains("home", ignoreCase = true)
    }

    private fun scheduleLauncherRecheck() {
        launcherRecheckJob?.cancel()
        launcherRecheckJob = serviceScope.launch {
            for (delayMs in longArrayOf(400L, 650L)) {
                delay(delayMs)
                if (!isScreenOn || ZenithService.isServiceRunning || InterceptOverlayManager.isShowing) {
                    return@launch
                }
                val freshApp = getForegroundApp(forceFresh = true) ?: continue
                if (freshApp != packageName && !isHomeLauncherPackage(freshApp) && !shouldBypassBlocking(freshApp)) {
                    if (AppStateHolder.foregroundApp.value != freshApp) {
                        AppStateHolder.foregroundApp.value = freshApp
                    } else {
                        handleForegroundChange(freshApp)
                        if (!InterceptOverlayManager.isShowing) {
                            val shield = SharedMonitoringState.allShieldsCache[freshApp]
                            currentShieldCache = shield
                            checkBlockingInstant(freshApp, shield)
                        }
                    }
                    return@launch
                }
            }
        }
    }

    private fun isBlockingCandidate(pkg: String): Boolean {
        if (pkg.isEmpty() || pkg == packageName) return false
        if (shouldBypassBlocking(pkg)) return false
        val now = System.currentTimeMillis()
        val allowedUntil = allowedApps[pkg] ?: 0L
        val prefs = SharedMonitoringState.currentPreferences

        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive ||
            (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)
        if (isBedtimeBlocking && pkg !in SharedMonitoringState.bedtimeWhitelistedPackages) return true

        if (SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            !SharedMonitoringState.isPomodoroPaused
        ) {
            val allowedInPomodoro = pkg in SharedMonitoringState.pomodoroAllowedPackages &&
                !SharedMonitoringState.pomodoroBlockAllowedApps
            if (!allowedInPomodoro) return true
        }

        if (prefs != null && prefs.blockAppsOnTargetReached && prefs.screenTimeTargetMinutes > 0) {
            return true
        }

        if (now < allowedUntil) return false

        val nowZdt = Instant.ofEpochMilli(now).atZone(systemZone)
        val today = if (nowZdt.dayOfWeek == java.time.DayOfWeek.SUNDAY) 1 else nowZdt.dayOfWeek.value + 1
        val minuteOfDay = nowZdt.hour * 60 + nowZdt.minute
        if (MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = pkg,
                schedules = SharedMonitoringState.parsedSchedulesCache,
                dayOfWeek = today,
                minuteOfDay = minuteOfDay
            )
        ) {
            return true
        }

        val shield = SharedMonitoringState.allShieldsCache[pkg]
        if (shield != null && !isPaused(shield) && today in shield.activeDays) {
            if (shield.type == FocusType.GOAL) {
                if (shield.isGoalOverlayEnabled && !SharedMonitoringState.notifiedGoals.contains(pkg)) {
                    return true
                }
            } else {
                if (ShieldLaunchPolicy.isShieldBlockingNow(shield, getTotalUsageToday(pkg))) {
                    return true
                }
            }
        }

        if (prefs != null && SharedMonitoringState.appliesMindfulGateway(pkg, prefs.mindfulGatewayEnabled, false)) {
            return true
        }

        return false
    }

    private fun getForegroundApp(forceFresh: Boolean = false): String? {
        val time = System.currentTimeMillis()
        val shieldForCached = cachedForegroundApp?.let { SharedMonitoringState.allShieldsCache[it] }
        val cfgPollMs = try { SharedMonitoringState.performanceConfig.monDefault } catch (_: Exception) { 1200L }
        val baseCacheMs = if (shieldForCached != null) 1000L else 2000L
        val cacheMs = baseCacheMs.coerceAtMost(cfgPollMs.coerceAtLeast(300L))
        if (!forceFresh && time - cachedForegroundAppTime < cacheMs && cachedForegroundApp != null) {
            return cachedForegroundApp
        }

        val activePackages = foregroundTracker.queryActivePackages(usageStatsManager, time)
        val foundPackage = MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = activePackages.firstOrNull(),
            visiblePackages = activePackages,
            isBlockingCandidate = ::isBlockingCandidate
        )
        val result = foundPackage ?: lastForegroundApp
        cachedForegroundApp = result
        cachedForegroundAppTime = time
        return result
    }

    override fun onLowMemory() {
        super.onLowMemory()
        onTrimMemory(TRIM_MEMORY_COMPLETE)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            currentShieldCache = null
            lastUsageFetchTime = 0L
            lastUsageCacheTime = 0L
            websiteDomainUsageCache.clear()
            websiteDomainFetchTime.clear()
            SharedMonitoringState.systemAppCache.clear()
            serviceScope.launch {
                try {
                    ZenithDatabase.getDatabase(this@AppUsageMonitorService).openHelper.writableDatabase.execSQL("PRAGMA shrink_memory")
                } catch (_: Exception) {}
            }
        }
    }

    private fun createMonitorNotificationChannel() {
        val channelId = "zenith_monitor_channel"
        val channel = NotificationChannel(
            channelId, "Zenith Monitor Service", NotificationManager.IMPORTANCE_LOW
        ).apply { setShowBadge(false) }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(statusText: String? = null): Notification {
        val channelId = "zenith_monitor_channel"
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Zenith is active")
            .setContentText(statusText ?: createNotificationStatusText())
            .setSmallIcon(R.drawable.ic_zenith)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .build()
    }
    private fun canAddCameraType(prefs: UserPreferences): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !AppStateHolder.isAppVisible
        ) return false
        if (!prefs.pausePointEnabled) return false
        return PausePointTaskType.QR_SCAN in prefs.pausePointTaskTypes
    }

    private fun tryStartForeground(notification: Notification, withCamera: Boolean): Boolean = try {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                if (withCamera) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
                startForeground(NOTIFICATION_ID, notification, type)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && withCamera -> {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
            }
            else -> startForeground(NOTIFICATION_ID, notification)
        }
        true
    } catch (t: Throwable) {
        DbLogBuffer.e("ZenithAUMS", "startForeground failed (withCamera=$withCamera): ${t.message}")
        false
    }
    private fun startForegroundSafely(): Boolean {
        val notification = createNotification("Protecting your focus...")
        val prefs = SharedMonitoringState.currentPreferences
        val wantCamera = cameraTypeActive || (prefs != null && canAddCameraType(prefs))
        if (tryStartForeground(notification, wantCamera)) {
            cameraTypeActive = wantCamera
            return true
        }
        if (wantCamera && tryStartForeground(notification, false)) {
            cameraTypeActive = false
            return true
        }
        return false
    }
    private fun ensureCameraForegroundType() {
        if (cameraTypeActive || !foregroundNotificationStarted) return
        serviceScope.launch {
            val prefs = SharedMonitoringState.currentPreferences
                ?: kotlinx.coroutines.withTimeoutOrNull(2000) {
                    preferencesRepository.userPreferencesFlow.first()
                }
            if (prefs == null || !canAddCameraType(prefs)) return@launch
            val notification = createNotification()
            var upgraded = false
            withContext(Dispatchers.Main) {
                if (!cameraTypeActive && foregroundNotificationStarted &&
                    tryStartForeground(notification, true)
                ) {
                    cameraTypeActive = true
                    upgraded = true
                }
            }
            if (upgraded) {
                refreshForegroundNotification(force = true)
            }
        }
    }

    private fun createNotificationStatusText(): String {
        val prefs = SharedMonitoringState.currentPreferences ?: UserPreferences()
        val mode = prefs.foregroundNotificationStatusMode
        return NotificationStatusFormatter.format(
            mode = mode,
            dailyUsageMillis = if (mode == ForegroundNotificationStatusMode.DAILY_USAGE) getTotalGlobalUsageToday() else 0L,
            activeFocusSummary = if (mode == ForegroundNotificationStatusMode.ACTIVE_FOCUS) {
                getActiveFocusSummary()
            } else {
                ActiveFocusSummary(goals = 0, shields = 0, schedules = 0)
            }
        )
    }

    private fun getActiveFocusSummary(): ActiveFocusSummary {
        val activeShields = SharedMonitoringState.allShieldsCache.values.filter { !isPaused(it) }
        return ActiveFocusSummary(
            goals = activeShields.count { it.type == FocusType.GOAL },
            shields = activeShields.count { it.type == FocusType.SHIELD },
            schedules = SharedMonitoringState.activeSchedules.size
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (hasActiveMonitoringWork()) {
            try { scheduleHeartbeatAlarm() } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceInstanceRunning = false
        monitoringLoopActive = false
        try {
            launcherRecheckJob?.cancel()
            postCloseRecheckJob?.cancel()
            overlayManager.hideOverlay(recordCooldown = false)
            overlayManager.destroy()
            sessionUsageOverlayManager.destroy()
        } catch (_: Exception) {}
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {}
        stopEyeCareTimer()
        usageGlimpseJob?.cancel()
        usageGlimpseManager?.hide()
        serviceJob.cancel()
    }

    companion object {
        private const val NOTIFICATION_ID = 101
        private const val NOTIFICATION_UPDATE_INTERVAL = 60000L
        private const val BEDTIME_CHANNEL_ID = "zenith_bedtime_channel"
        private const val WIND_DOWN_NOTIFICATION_ID = 2006

        const val ACTION_ENSURE_CAMERA_FGS = "com.etrisad.zenith.action.ENSURE_CAMERA_FGS"
        @Volatile
        private var serviceInstanceRunning = false
        fun startMonitorService(
            context: Context,
            action: String? = null,
            fromForeground: Boolean = false
        ) {
            val intent = Intent(context, AppUsageMonitorService::class.java).apply {
                if (action != null) this.action = action
            }
            DbLogBuffer.d(
                "ZenithAUMS",
                "start request action=$action fromForeground=$fromForeground running=$serviceInstanceRunning"
            )
            if (fromForeground || serviceInstanceRunning) {
                try {
                    context.startService(intent)
                    return
                } catch (_: Exception) {
                }
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }
        fun requestCameraTypeUpgrade(context: Context) {
            try {
                context.startService(
                    Intent(context, AppUsageMonitorService::class.java).apply {
                        action = ACTION_ENSURE_CAMERA_FGS
                    }
                )
            } catch (_: Exception) {
            }
        }
    }
}
