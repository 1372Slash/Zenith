package com.etrisad.zenith

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

import com.etrisad.zenith.crash.CrashHandler
import com.etrisad.zenith.crash.SafeMode
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.widget.AppStreakWidget
import com.etrisad.zenith.ui.widget.GlobalStreakWidget
import com.etrisad.zenith.ui.widget.TotalScreenTimeWidget
import com.etrisad.zenith.ui.widget.RemainingTargetWidget
import com.etrisad.zenith.ui.widget.PhoneFreeTimeWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ZenithApplication : Application(), ImageLoaderFactory {

    private var lastUiMode: Int = 0
    private var startedActivityCount = 0
    private val appExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        DbLogBuffer.e("ZenithApp", "Uncaught coroutine error: ${throwable.message}")
    }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + appExceptionHandler)
    private val languageSwitchMutex = Mutex()
    @Volatile
    private var latestRequestedLanguageTag: String? = null

    fun selectAppLanguage(tag: String) {
        val canonical = com.etrisad.zenith.i18n.AppLocaleSync.canonicalTag(tag)
        latestRequestedLanguageTag = canonical
        applicationScope.launch(Dispatchers.Main.immediate) {
            languageSwitchMutex.withLock {
                val target = latestRequestedLanguageTag ?: canonical
                if (target != canonical) return@withLock
                withContext(kotlinx.coroutines.NonCancellable) {
                    userPreferencesRepository.setActiveLanguageTag(target)
                    com.etrisad.zenith.service.SharedMonitoringState.currentPreferences =
                        com.etrisad.zenith.service.SharedMonitoringState.currentPreferences
                            ?.copy(activeLanguageTag = target)
                    com.etrisad.zenith.i18n.AppStringsHolder.update(
                        this@ZenithApplication,
                        target,
                        translationRepository.catalogs.value
                    )
                    com.etrisad.zenith.i18n.AppLocaleSync.applyToSystem(
                        this@ZenithApplication,
                        target
                    )
                }
            }
        }
    }

    companion object {
        private var workersEnqueued = false
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val translationRepository: com.etrisad.zenith.i18n.TranslationRepository by lazy {
        com.etrisad.zenith.i18n.TranslationRepository(this)
    }

    val recapRepository: com.etrisad.zenith.data.repository.RecapRepository by lazy {
        com.etrisad.zenith.data.repository.RecapRepository(
            this,
            ZenithDatabase.getDatabase(this).recapDao(),
            userPreferencesRepository
        )
    }

    val shieldRepository: ShieldRepository by lazy {
        try {
            DbLogBuffer.d("ZenithDB", "Initializing database...")
            val database = ZenithDatabase.getDatabase(this)
            ZenithDatabase.verifyDatabase(database)
            ShieldRepository(
                database.shieldDao(),
                database.scheduleDao(),
                database.dailyUsageDao(),
                database.hourlyUsageDao(),
                database.websiteUsageDao(),
                database,
                userPreferencesRepository
            )
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "DB_INIT_FAILED: ${e.message} - attempting destructive rebuild")
            ZenithDatabase.closeDatabase()
            DbLogBuffer.d("ZenithDB", "Rebuilding database after failure...")
            val database = ZenithDatabase.getDatabase(this)
            ZenithDatabase.verifyDatabase(database)
            DbLogBuffer.w("ZenithDB", "DB_REBUILT: Previous data may be lost after destructive rebuild")
            ShieldRepository(
                database.shieldDao(),
                database.scheduleDao(),
                database.dailyUsageDao(),
                database.hourlyUsageDao(),
                database.websiteUsageDao(),
                database,
                userPreferencesRepository
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        com.etrisad.zenith.util.DevUsageOverrideStore.init(this)

        lastUiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        com.etrisad.zenith.service.AppStateHolder.refreshInteractiveState(this)
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null) {
                com.etrisad.zenith.service.AppStateHolder.isPowerSaveMode.value = pm.isPowerSaveMode
            }
        } catch (_: Exception) {}

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        val appScreenReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> com.etrisad.zenith.service.AppStateHolder.isScreenOn.value = true
                    Intent.ACTION_SCREEN_OFF -> com.etrisad.zenith.service.AppStateHolder.isScreenOn.value = false
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        val pm = (ctx ?: this@ZenithApplication).getSystemService(Context.POWER_SERVICE) as? PowerManager
                        if (pm != null) {
                            com.etrisad.zenith.service.AppStateHolder.isPowerSaveMode.value = pm.isPowerSaveMode
                        }
                    }
                }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(appScreenReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(appScreenReceiver, screenFilter)
            }
        } catch (_: Exception) {}

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val pkgName = intent?.data?.schemeSpecificPart
                com.etrisad.zenith.util.InstalledAppsCache.onPackageChanged(pkgName)
                com.etrisad.zenith.util.UsagePackageFilter.invalidateCache()
                com.etrisad.zenith.service.SharedMonitoringState.systemAppCache.clear()
                com.etrisad.zenith.data.website.WebsiteRepository.clearBrowserCache(pkgName)
                applicationScope.launch(Dispatchers.IO) {
                    com.etrisad.zenith.data.website.WebsiteRepository.refreshInstalledBrowsers(this@ZenithApplication)
                }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pkgReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(pkgReceiver, pkgFilter)
            }
        } catch (_: Exception) {}

        val externalPkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
        }
        val externalPkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                com.etrisad.zenith.util.InstalledAppsCache.onPackageChanged(null)
                com.etrisad.zenith.util.UsagePackageFilter.invalidateCache()
                com.etrisad.zenith.service.SharedMonitoringState.systemAppCache.clear()
                com.etrisad.zenith.data.website.WebsiteRepository.clearBrowserCache(null)
                applicationScope.launch(Dispatchers.IO) {
                    com.etrisad.zenith.data.website.WebsiteRepository.refreshInstalledBrowsers(this@ZenithApplication)
                }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(externalPkgReceiver, externalPkgFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(externalPkgReceiver, externalPkgFilter)
            }
        } catch (_: Exception) {}

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                com.etrisad.zenith.service.AppStateHolder.isAppVisible = true
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                com.etrisad.zenith.service.AppStateHolder.isAppVisible = startedActivityCount > 0
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
        if (SafeMode.isEnabled(this)) {
            DbLogBuffer.w(
                "ZenithApp",
                "SAFE_MODE: booting without user data; workers and monitoring stay off"
            )
            return
        }
        applicationScope.launch(Dispatchers.IO) {
            try {
                com.etrisad.zenith.data.website.WebsiteRepository.refreshInstalledBrowsers(this@ZenithApplication)
            } catch (_: Exception) {
            }
            try {
                shieldRepository
            } catch (_: Exception) {
            }
        }
        applicationScope.launch {
            try {
                kotlinx.coroutines.flow.combine(
                    userPreferencesRepository.userPreferencesFlow,
                    translationRepository.catalogs
                ) { prefs, catalogs -> prefs.activeLanguageTag to catalogs }
                    .collect { (tag, catalogs) ->
                        com.etrisad.zenith.i18n.AppStringsHolder.update(
                            this@ZenithApplication,
                            tag,
                            catalogs
                        )
                    }
            } catch (_: Exception) {
            }
        }
        applicationScope.launch {
            try {
                userPreferencesRepository.userPreferencesFlow.collect { prefs ->
                    com.etrisad.zenith.service.SharedMonitoringState.appContext = this@ZenithApplication.applicationContext
                    com.etrisad.zenith.service.SharedMonitoringState.currentPreferences = prefs
                    com.etrisad.zenith.service.SharedMonitoringState.screenTimeEngineMode = prefs.screenTimeEngineMode
                    com.etrisad.zenith.service.SharedMonitoringState.experimentalRawEventCacheEnabled = prefs.experimentalRawEventCacheEnabled
                    com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour = prefs.dayStartHour
                    com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute = prefs.dayStartMinute
                    com.etrisad.zenith.service.SharedMonitoringState.privatePackages = prefs.privatePackages
                    com.etrisad.zenith.service.SharedMonitoringState.excludedFromTrackingPackages = prefs.excludedFromTrackingPackages
                    com.etrisad.zenith.service.SharedMonitoringState.accessibilityLimitedMode = prefs.accessibilityLimitedMode
                    com.etrisad.zenith.service.SharedMonitoringState.notificationInterceptionEnabled = prefs.notificationInterceptionEnabled
                    com.etrisad.zenith.service.SharedMonitoringState.notificationExcludedPackages = prefs.notificationExcludedPackages
                    com.etrisad.zenith.service.SharedMonitoringState.storeInterceptedNotificationContent = prefs.storeInterceptedNotificationContent
                    com.etrisad.zenith.service.SharedMonitoringState.updateRestrictedPackages()
                }
            } catch (_: Exception) {
            }
        }

        if (!workersEnqueued) {
            workersEnqueued = true
            applicationScope.launch {
                try {
                    val prefs = userPreferencesRepository.userPreferencesFlow.first()
                    com.etrisad.zenith.service.UsageSyncWorker.enqueue(this@ZenithApplication)
                    com.etrisad.zenith.worker.StreakRefreshWorker.enqueue(this@ZenithApplication)
                    com.etrisad.zenith.util.AlarmTasksSchedulingHelper.scheduleMidnightResetTask(
                        this@ZenithApplication,
                        prefs.dayStartHour,
                        prefs.dayStartMinute
                    )
                    if (prefs.dailyRecapEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleDailyRecap(this@ZenithApplication)
                    }
                    if (prefs.weeklyInsightEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleWeeklyInsight(this@ZenithApplication)
                    }
                    if (prefs.recapNotificationEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleMonthlyRecap(this@ZenithApplication)
                    }
                    if (prefs.alarmMasterEnabled) {
                        com.etrisad.zenith.worker.AlarmWatchdogWorker.enqueue(this@ZenithApplication)
                    }
                } catch (_: Exception) {
                    try { com.etrisad.zenith.service.UsageSyncWorker.enqueue(this@ZenithApplication) } catch (_: Exception) {}
                }
            }
        }

        applicationScope.launch {
            try {
                userPreferencesRepository.migrateAlarmIdsIfNeeded()
            } catch (_: Exception) {}
        }

        applicationScope.launch {
            try {
                val prefs = userPreferencesRepository.userPreferencesFlow.first()
                com.etrisad.zenith.service.DndStateManager.reconcileWithPrefs(
                    this@ZenithApplication,
                    prefs.bedtimeEnabled,
                    prefs.bedtimeDndEnabled,
                    prefs.bedtimeStartTime,
                    prefs.bedtimeEndTime,
                    prefs.bedtimeDays
                )
            } catch (_: Exception) {}
        }

        applicationScope.launch {
            try {
                kotlinx.coroutines.delay(1000)
                val manager = androidx.glance.appwidget.GlanceAppWidgetManager(this@ZenithApplication)
                if (manager.getGlanceIds(AppStreakWidget::class.java).isNotEmpty()) {
                    AppStreakWidget().updateAll(this@ZenithApplication)
                }
                if (manager.getGlanceIds(GlobalStreakWidget::class.java).isNotEmpty()) {
                    GlobalStreakWidget().updateAll(this@ZenithApplication)
                }
                if (manager.getGlanceIds(TotalScreenTimeWidget::class.java).isNotEmpty()) {
                    TotalScreenTimeWidget().updateAll(this@ZenithApplication)
                }
                if (manager.getGlanceIds(RemainingTargetWidget::class.java).isNotEmpty()) {
                    RemainingTargetWidget().updateAll(this@ZenithApplication)
                }
                if (manager.getGlanceIds(PhoneFreeTimeWidget::class.java).isNotEmpty()) {
                    PhoneFreeTimeWidget().updateAll(this@ZenithApplication)
                }
            } catch (_: Exception) {}
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(com.etrisad.zenith.util.coil.AppIconMapper())
                add(com.etrisad.zenith.util.coil.AppIconFetcher.Factory(this@ZenithApplication))
                add(com.etrisad.zenith.util.coil.FaviconMapper())
                add(com.etrisad.zenith.util.coil.FaviconFetcher.Factory(this@ZenithApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.07)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN || level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL) {
            try { coil.Coil.imageLoader(this).memoryCache?.clear() } catch (_: Exception) {}
            try { com.etrisad.zenith.ui.widget.WidgetBitmapCache.clear() } catch (_: Exception) {}
            try { com.etrisad.zenith.ui.screens.recap.RecapPalettes.clearCache() } catch (_: Exception) {}
            try { com.etrisad.zenith.util.InstalledAppsCache.trimMemory() } catch (_: Exception) {}
            try { DbLogBuffer.trimTo(200) } catch (_: Exception) {}
            try { com.etrisad.zenith.data.local.database.OverlayLogBuffer.trimTo(100) } catch (_: Exception) {}
            try { com.etrisad.zenith.data.local.database.UsageGraphLogBuffer.trimTo(100) } catch (_: Exception) {}
            try { com.etrisad.zenith.service.reels.ReelScriptRuntime.clearCaches() } catch (_: Exception) {}
            try { com.etrisad.zenith.ui.icons.MaterialSymbolPathCache.clearCache() } catch (_: Exception) {}
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newUiMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newUiMode != lastUiMode) {
            lastUiMode = newUiMode
            applicationScope.launch {
                try {
                    kotlinx.coroutines.delay(300)
                    AppStreakWidget().updateAll(this@ZenithApplication)
                    GlobalStreakWidget().updateAll(this@ZenithApplication)
                    TotalScreenTimeWidget().updateAll(this@ZenithApplication)
                    RemainingTargetWidget().updateAll(this@ZenithApplication)
                    PhoneFreeTimeWidget().updateAll(this@ZenithApplication)
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        applicationScope.cancel()
    }
}
