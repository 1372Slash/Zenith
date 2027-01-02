package com.etrisad.zenith.service

import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.etrisad.zenith.ui.components.overlay.BedtimeOverlayContent
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.ui.components.overlay.PomodoroPuzzleContent
import com.etrisad.zenith.ui.components.overlay.EyeCareOverlayContent
import com.etrisad.zenith.ui.components.overlay.InterceptOverlayContent
import com.etrisad.zenith.ui.components.overlay.ScheduleOverlayContent
import com.etrisad.zenith.ui.components.overlay.WindDownOverlayContent
import com.etrisad.zenith.ui.components.pausepoint.PausePointTaskType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.theme.GSFlexSettings
import com.etrisad.zenith.ui.theme.ZenithTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class InterceptOverlayManager(
    private val context: Context,
    private val preferencesRepository: com.etrisad.zenith.data.preferences.UserPreferencesRepository
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val managerScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var overlayUsageState: androidx.compose.runtime.MutableState<Pair<Long, Long>>? = null
    private val sharedPrefs = MutableStateFlow<com.etrisad.zenith.data.preferences.UserPreferences?>(null)
    private var recreateOverlay: (() -> Unit)? = null
    private var overlayWindowParams: WindowManager.LayoutParams? = null
    private val launchablePackageCache = HashMap<String, Boolean>()

    init {
        managerScope.launch {
            preferencesRepository.userPreferencesFlow.collectLatest { sharedPrefs.value = it }
        }
    }

    companion object {
        private const val TAG = "InterceptOverlayManager"
        @Volatile
        var isShowing = false
        private var overlayView: ComposeView? = null
        private var lifecycleOwner: MyLifecycleOwner? = null
        private var viewModelStore: ViewModelStore? = null
        @Volatile
        var currentPackage: String? = null
        @Volatile
        var isScheduleOverlayShowing: Boolean = false
        @Volatile
        var isStrictLockOverlayShowing: Boolean = false
        @Volatile
        var isBedtimeStrictLockOverlayShowing: Boolean = false
        @Volatile
        var isFaceDownWarningOverlayShowing: Boolean = false
        private val liveManagers = java.util.concurrent.CopyOnWriteArrayList<InterceptOverlayManager>()

        fun getActiveManager(): InterceptOverlayManager? =
            activeInstance ?: liveManagers.lastOrNull()

        fun dismissForAlarm() {
            val mgr = getActiveManager() ?: return
            if (isShowing || overlayView != null) {
                mgr.hideOverlay(animated = false, recordCooldown = false)
            }
        }

        fun dismissFaceDownWarningIfShowing() {
            val mgr = getActiveManager() ?: return
            if (isFaceDownWarningOverlayShowing) {
                mgr.hideOverlay(animated = false, recordCooldown = false)
            }
        }
        @Volatile
        var lastKickedPackage: String? = null
        @Volatile
        var lastKickTime: Long = 0L
        @Volatile
        var lastClosedPackage: String? = null
        @Volatile
        var lastClosedTime: Long = 0L
        @Volatile
        var lastHiddenPackage: String? = null
        @Volatile
        var lastHiddenTime: Long = 0L
        private var audioFocusRequest: AudioFocusRequest? = null
        private var focusRequestJob: kotlinx.coroutines.Job? = null
        @Volatile
        private var launcherHideJob: kotlinx.coroutines.Job? = null
        private val afChangeListener = AudioManager.OnAudioFocusChangeListener { }

        val SYSTEM_UI_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.google.android.packageinstaller",
            "com.android.settings",
            "com.samsung.android.systemui",
            "com.miui.systemui",
            "com.huawei.systemui",
            "com.oppo.systemui",
            "com.coloros.safecenter",
            "com.vivo.systemui",
            "com.oneplus.twspackage",
            "com.android.incallui"
        )
        fun isSystemUiPackage(packageName: String): Boolean = packageName in SYSTEM_UI_PACKAGES
        private var keyboardPackages = emptySet<String>()
        private var lastKeyboardRefreshTime = 0L

        @Volatile
        var activeInstance: InterceptOverlayManager? = null
            private set
        @Volatile
        var retainedPauseTask: com.etrisad.zenith.ui.components.pausepoint.PausePointTask? = null
        @Volatile
        var retainedPauseTaskForPackage: String? = null
        fun hideActiveOverlayForNfcScan(): Boolean {
            val manager = activeInstance ?: return false
            if (!isShowing) return false
            manager.hideOverlay(animated = false)
            return true
        }

        fun clearRetainedPauseTask() {
            retainedPauseTask = null
            retainedPauseTaskForPackage = null
        }
    }

    private fun updateOverlayContent(
        packageName: String,
        appName: String,
        shield: com.etrisad.zenith.data.local.entity.ShieldEntity?,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        delayDurationSeconds: Int = 0,
        forcedTaskType: PausePointTaskType? = null,
        onAllowUse: (Int, Boolean) -> Unit,
        onCloseApp: () -> Unit,
        onGoalDismiss: () -> Unit
    ) {
        overlayUsageState?.value = Pair(totalUsageToday, totalGlobalUsageToday)
    }

    fun showOverlay(
        packageName: String,
        appName: String,
        shield: com.etrisad.zenith.data.local.entity.ShieldEntity?,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        delayDurationSeconds: Int = 0,
        forcedTaskType: PausePointTaskType? = null,
        onAllowUse: (Int, Boolean) -> Unit,
        onCloseApp: () -> Unit,
        onGoalDismiss: () -> Unit
    ) {
        synchronized(this) {
            cancelPendingLauncherHide()
            if (isShowing && currentPackage == packageName) return
            if (isShowing && isScheduleOverlayShowing) return
            
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showOverlay(packageName, appName, shield, totalUsageToday, totalGlobalUsageToday, delayDurationSeconds, forcedTaskType, onAllowUse, onCloseApp, onGoalDismiss)
                }
                return
            }

            if (overlayView != null) {
                OverlayLogBuffer.d("OverlayMgr", "updateOverlayContent: $packageName")
                updateOverlayContent(packageName, appName, shield, totalUsageToday, totalGlobalUsageToday, delayDurationSeconds, forcedTaskType, onAllowUse, onCloseApp, onGoalDismiss)
                ShieldLatencyTracker.onShown(packageName, shield?.type?.name)
                isShowing = true
                isScheduleOverlayShowing = false
                currentPackage = packageName
                return
            }

            isShowing = true
            isScheduleOverlayShowing = false
            currentPackage = packageName
        }

        OverlayLogBuffer.d("OverlayMgr", "showOverlay: $packageName (shield=$shield)")

        recreateOverlay = {
            showOverlay(packageName, appName, shield, totalUsageToday, totalGlobalUsageToday, delayDurationSeconds, forcedTaskType, onAllowUse, onCloseApp, onGoalDismiss)
        }

        val usageState = androidx.compose.runtime.mutableStateOf(Pair(totalUsageToday, totalGlobalUsageToday))
        overlayUsageState = usageState

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)
            
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    val (usage, globalUsage) = usageState.value
                    Box(modifier = Modifier.fillMaxSize()) {
                        InterceptOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            shield = shield,
                            totalUsageToday = usage,
                            totalGlobalUsageToday = globalUsage,
                            delayDurationSeconds = delayDurationSeconds,
                            onAllowUse = { minutes, isEmergency ->
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onCloseApp = {
                                hideOverlay(animated = false)
                                onCloseApp()
                            },
                            onGoalDismiss = {
                                onGoalDismiss()
                                hideOverlay()
                            },
                            onKeyboardFocusChange = { setOverlayFocusable(it) },
                            forcedTaskType = forcedTaskType
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
        OverlayLogBuffer.d("OverlayMgr", "showOverlay SUCCESS: $packageName")
        ShieldLatencyTracker.onShown(packageName, shield?.type?.name)
    }

    fun showScheduleOverlay(
        packageName: String,
        appName: String,
        schedule: com.etrisad.zenith.data.local.entity.ScheduleEntity,
        totalGlobalUsageToday: Long,
        onAllowUse: (Int, Boolean) -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && isScheduleOverlayShowing && currentPackage == packageName) return
            
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showScheduleOverlay(packageName, appName, schedule, totalGlobalUsageToday, onAllowUse, onCloseApp)
                }
                return
            }
            
            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)
            
            isShowing = true
            isScheduleOverlayShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showScheduleOverlay(packageName, appName, schedule, totalGlobalUsageToday, onAllowUse, onCloseApp)
        }

        val usageState = androidx.compose.runtime.mutableStateOf(Pair(0L, totalGlobalUsageToday))
        overlayUsageState = usageState

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)

            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    val (_, globalUsage) = usageState.value
                    Box(modifier = Modifier.fillMaxSize()) {
                        ScheduleOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            schedule = schedule,
                            totalGlobalUsageToday = globalUsage,
                            onAllowUse = { minutes, isEmergency ->
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onCloseApp = {
                                hideOverlay(animated = false)
                                onCloseApp()
                            },
                            onKeyboardFocusChange = { setOverlayFocusable(it) }
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    init {
        liveManagers.add(this)
    }

    fun showFaceDownScreenOffOverlay(
        countdownSeconds: Int = 3,
        onDismiss: () -> Unit = {}
    ) {
        synchronized(this) {
            if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return
            if (isShowing && (isStrictLockOverlayShowing || isFaceDownWarningOverlayShowing)) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showFaceDownScreenOffOverlay(countdownSeconds, onDismiss)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            isFaceDownWarningOverlayShowing = true
            currentPackage = context.packageName
        }

        recreateOverlay = null

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)

            setContent {
                val userPrefs = SharedMonitoringState.currentPreferences
                    ?: com.etrisad.zenith.data.preferences.UserPreferences()
                val darkTheme = when (userPrefs.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }
                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs.fontOption,
                    dynamicColor = userPrefs.dynamicColor,
                    expressiveColors = userPrefs.expressiveColors,
                    gsFlexSettings = userPrefs.gsFlexSettings
                ) {
                    com.etrisad.zenith.ui.components.overlay.FaceDownScreenOffOverlayContent(
                        userPreferences = userPrefs,
                        countdownSeconds = countdownSeconds,
                        onDismiss = {
                            hideOverlay(animated = false, recordCooldown = false)
                            onDismiss()
                        }
                    )
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showStrictPhoneLockOverlay(
        packageName: String,
        sessionEndTimestamp: Long,
        allowedPackages: Set<String>,
        isCountUp: Boolean = false,
        sessionStartTimestamp: Long = 0L,
        onLaunchAllowedApp: (String) -> Unit,
        onTimerFinished: () -> Unit
    ) {
        synchronized(this) {
            if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return
            if (isShowing && isStrictLockOverlayShowing) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showStrictPhoneLockOverlay(packageName, sessionEndTimestamp, allowedPackages, isCountUp, sessionStartTimestamp, onLaunchAllowedApp, onTimerFinished)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            isScheduleOverlayShowing = true
            isStrictLockOverlayShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showStrictPhoneLockOverlay(packageName, sessionEndTimestamp, allowedPackages, isCountUp, sessionStartTimestamp, onLaunchAllowedApp, onTimerFinished)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)

            setContent {
                val userPrefs = SharedMonitoringState.currentPreferences
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }
                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    com.etrisad.zenith.ui.components.overlay.StrictPhoneLockOverlayContent(
                        sessionEndTimestamp = sessionEndTimestamp,
                        allowedPackages = allowedPackages,
                        isCountUp = isCountUp,
                        sessionStartTimestamp = sessionStartTimestamp,
                        onLaunchAllowedApp = { pkg ->
                            SharedMonitoringState.strictLockAllowZenith = false
                            hideOverlay(animated = false, recordCooldown = false)
                            try {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                }
                            } catch (_: Exception) {}
                            onLaunchAllowedApp(pkg)
                        },
                        onBackToZenith = {
                            SharedMonitoringState.strictLockAllowZenith = true
                            hideOverlay(animated = false, recordCooldown = false)
                            try {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                                }
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                }
                            } catch (_: Exception) {}
                        },
                        onTimerFinished = {
                            hideOverlay(animated = false, recordCooldown = false)
                            onTimerFinished()
                        }
                    )
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showBedtimeStrictLockOverlay(
        packageName: String,
        allowedPackages: Set<String>,
        onLaunchAllowedApp: (String) -> Unit,
        onBedtimeFinished: () -> Unit
    ) {
        synchronized(this) {
            if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return
            if (isShowing && isBedtimeStrictLockOverlayShowing) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showBedtimeStrictLockOverlay(packageName, allowedPackages, onLaunchAllowedApp, onBedtimeFinished)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            isScheduleOverlayShowing = true
            isStrictLockOverlayShowing = true
            isBedtimeStrictLockOverlayShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showBedtimeStrictLockOverlay(packageName, allowedPackages, onLaunchAllowedApp, onBedtimeFinished)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)

            setContent {
                val userPrefs = SharedMonitoringState.currentPreferences
                    ?: com.etrisad.zenith.data.preferences.UserPreferences()
                ZenithTheme(
                    darkTheme = true,
                    fontOption = userPrefs.fontOption,
                    dynamicColor = true,
                    expressiveColors = userPrefs.expressiveColors,
                    gsFlexSettings = userPrefs.gsFlexSettings
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.etrisad.zenith.i18n.LocalAppStrings provides com.etrisad.zenith.i18n.AppStringsHolder.current
                    ) {
                    com.etrisad.zenith.ui.components.overlay.BedtimeStrictLockOverlayContent(
                        userPreferences = userPrefs,
                        allowedPackages = allowedPackages,
                        onLaunchAllowedApp = { pkg ->
                            SharedMonitoringState.bedtimeStrictLockAllowZenith = false
                            hideOverlay(animated = false, recordCooldown = false)
                            try {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                }
                            } catch (_: Exception) {}
                            onLaunchAllowedApp(pkg)
                        },
                        onBackToZenith = {
                            SharedMonitoringState.bedtimeStrictLockAllowZenith = true
                            hideOverlay(animated = false, recordCooldown = false)
                            try {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                                }
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                }
                            } catch (_: Exception) {}
                        },
                        onBedtimeFinished = {
                            hideOverlay(animated = false, recordCooldown = false)
                            onBedtimeFinished()
                        }
                    )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showBedtimeOverlay(
        packageName: String,
        appName: String,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showBedtimeOverlay(packageName, appName, onCloseApp)
                }
                return
            }
            
            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)
            
            isShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showBedtimeOverlay(packageName, appName, onCloseApp)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    val prefs = userPrefs
                    if (prefs != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            BedtimeOverlayContent(
                                packageName = packageName,
                                appName = appName,
                                userPreferences = prefs,
                                onCloseApp = {
                                    onCloseApp()
                                    hideOverlay()
                                }
                            )
                        }
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showEyeCareRestOverlay(
        durationSeconds: Int,
        onRestComplete: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showEyeCareRestOverlay(durationSeconds, onRestComplete)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            currentPackage = context.packageName
        }

        recreateOverlay = {
            showEyeCareRestOverlay(durationSeconds, onRestComplete)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val prefs = userPrefs

                val darkTheme = when (prefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                val isLandscape = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

                if (prefs != null) {
                    com.etrisad.zenith.ui.theme.ZenithTheme(
                        darkTheme = darkTheme,
                        fontOption = prefs.fontOption,
                        dynamicColor = prefs.dynamicColor,
                        expressiveColors = prefs.expressiveColors,
                        gsFlexSettings = prefs.gsFlexSettings
                    ) {
                        EyeCareOverlayContent(
                            restSeconds = durationSeconds,
                            onRestComplete = {
                                onRestComplete()
                                hideOverlay()
                            },
                            userPrefs = prefs,
                            isLandscape = isLandscape
                        )
                    }
                }
            }
        }

        setupAndAddView(composeView, lOwner)
    }

    fun showWindDownOverlay(
        packageName: String,
        appName: String,
        sessionUsed: Boolean,
        onAllowUse: (Int) -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showWindDownOverlay(packageName, appName, sessionUsed, onAllowUse, onCloseApp)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showWindDownOverlay(packageName, appName, sessionUsed, onAllowUse, onCloseApp)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WindDownOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            sessionUsed = sessionUsed,
                            userPreferences = userPrefs ?: com.etrisad.zenith.data.preferences.UserPreferences(),
                            onAllowUse = { minutes ->
                                onAllowUse(minutes)
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            }
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    private var lastOverlayError: String? = null
    private var lastOverlayErrorTime = 0L

    private fun setupAndAddView(composeView: ComposeView, lOwner: MyLifecycleOwner) {
        val vStore = viewModelStore ?: return
        composeView.keepScreenOn = false

        @Suppress("DEPRECATION")
        composeView.systemUiVisibility = (android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)

        composeView.setViewTreeLifecycleOwner(lOwner)
        composeView.setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = vStore
        })
        composeView.setViewTreeSavedStateRegistryOwner(lOwner)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.FILL
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            requestMediaPause()
            
            synchronized(this) {
                if (!isShowing) {
                    composeView.disposeComposition()
                    return
                }
                composeView.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                    override fun onViewDetachedFromWindow(v: android.view.View) {
                        val savedRecreate: (() -> Unit)?
                        val savedPkg: String?
                        synchronized(this@InterceptOverlayManager) {
                            if (v == overlayView) {
                                savedPkg = currentPackage
                                savedRecreate = if (isShowing) recreateOverlay else null
                                isShowing = false
                                currentPackage = null
                                overlayView = null
                                lifecycleOwner = null
                                viewModelStore = null
                                overlayUsageState = null
                            } else {
                                savedPkg = null
                                savedRecreate = null
                            }
                        }
                        if (savedRecreate != null && savedPkg != null && AppStateHolder.isScreenOn.value) {
                            mainHandler.postDelayed({
                                if (!InterceptOverlayManager.isShowing && AppStateHolder.isScreenOn.value) {
                                    savedRecreate()
                                }
                            }, 300)
                        }
                    }
                    override fun onViewAttachedToWindow(v: android.view.View) {}
                })
                windowManager.addView(composeView, params)
                overlayView = composeView
                overlayWindowParams = params
                activeInstance = this@InterceptOverlayManager
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                composeView.post {
                    try {
                        composeView.windowInsetsController?.setSystemBarsAppearance(
                            0,
                            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        )
                    } catch (_: Exception) {}
                }
            }

            lOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        } catch (e: Exception) {
            val currentTime = System.currentTimeMillis()
            if (e.message != lastOverlayError || currentTime - lastOverlayErrorTime > 30000) {
                lastOverlayError = e.message
                lastOverlayErrorTime = currentTime
            }
            synchronized(this) {
                isShowing = false
                currentPackage = null
                overlayView = null
            }
        }
    }

    fun setOverlayFocusable(focusable: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setOverlayFocusable(focusable) }
            return
        }
        val view = overlayView ?: return
        val p = overlayWindowParams ?: return
        try {
            if (focusable) {
                p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            } else {
                p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED
            }
            windowManager.updateViewLayout(view, p)
            if (focusable) view.requestFocus()
        } catch (_: Exception) {}
    }

    private fun isKeyboardApp(packageName: String): Boolean {
        val currentTime = System.currentTimeMillis()
        if (keyboardPackages.isEmpty() || currentTime - lastKeyboardRefreshTime > 600000) {
            try {
                val imm = context.getSystemService(InputMethodManager::class.java)
                keyboardPackages = imm.enabledInputMethodList.map { it.packageName }.toSet()
                lastKeyboardRefreshTime = currentTime
            } catch (_: Exception) {}
        }
        return packageName in keyboardPackages
    }

    private fun isLaunchableUserApp(packageName: String): Boolean {
        launchablePackageCache[packageName]?.let { return it }
        val launchable = try {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        } catch (_: Exception) {
            true
        }
        if (launchablePackageCache.size > 200) launchablePackageCache.clear()
        launchablePackageCache[packageName] = launchable
        return launchable
    }

    fun cancelPendingLauncherHide() {
        launcherHideJob?.cancel()
        launcherHideJob = null
    }

    /**
     * Delays hiding the overlay briefly when a launcher/recents package appears so a
     * cancelled bottom-edge swipe-up-and-down gesture cannot dismiss the block screen.
     */
    fun scheduleHideForLauncher(
        delayMs: Long = 250L,
        shouldStillHide: suspend () -> Boolean,
        onStillBlocked: ((String) -> Unit)? = null
    ) {
        if (!isShowing || isStrictLockOverlayShowing) return
        val expectedPackage = currentPackage ?: return
        cancelPendingLauncherHide()
        launcherHideJob = managerScope.launch {
            kotlinx.coroutines.delay(delayMs)
            if (!isShowing || isStrictLockOverlayShowing) return@launch
            if (currentPackage != expectedPackage) return@launch
            val confirmedLauncher = kotlinx.coroutines.withContext(Dispatchers.IO) {
                try {
                    shouldStillHide()
                } catch (_: Exception) {
                    true
                }
            }
            if (!isShowing || isStrictLockOverlayShowing || currentPackage != expectedPackage) {
                return@launch
            }
            if (confirmedLauncher) {
                OverlayLogBuffer.d("OverlayMgr", "scheduleHideForLauncher confirmed: $expectedPackage")
                hideOverlay(recordCooldown = false)
            } else {
                OverlayLogBuffer.d("OverlayMgr", "scheduleHideForLauncher cancelled: still on $expectedPackage")
                onStillBlocked?.invoke(expectedPackage)
            }
        }
    }

    fun checkAndHide(
        newPackage: String,
        isTargetStillVisible: (String) -> Boolean = { false }
    ) {
        if (!isShowing) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (not showing): $newPackage")
            return
        }

        if (isStrictLockOverlayShowing) {
            if (SharedMonitoringState.isZenithAlarmRinging ||
                AlarmOverlayActivity.isShowing ||
                SharedMonitoringState.isAlarmPackage(newPackage)
            ) {
                hideOverlay(animated = false, recordCooldown = false)
                return
            }
            val isAllowed = if (isBedtimeStrictLockOverlayShowing) {
                val isLauncher = SharedMonitoringState.launcherPackages.contains(newPackage) ||
                    SharedMonitoringState.defaultLauncherPackage == newPackage ||
                    newPackage.contains("launcher", ignoreCase = true) ||
                    newPackage.contains("home", ignoreCase = true)
                val isSystem = !isLauncher && SharedMonitoringState.systemAppCache.getOrPut(newPackage) {
                    try {
                        val appInfo = context.packageManager.getApplicationInfo(newPackage, 0)
                        (appInfo.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    } catch (_: Exception) { false }
                }
                newPackage == context.packageName ||
                    newPackage in SharedMonitoringState.bedtimeWhitelistedPackages ||
                    newPackage in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES ||
                    SharedMonitoringState.isPrivatePackage(newPackage) ||
                    newPackage.contains("settings", ignoreCase = true) ||
                    newPackage.contains("dialer", ignoreCase = true) ||
                    newPackage.contains("telecom", ignoreCase = true) ||
                    newPackage.contains("incallui", ignoreCase = true) ||
                    (isSystem && newPackage !in SharedMonitoringState.BLOCKABLE_SYSTEM_APPS && newPackage !in SharedMonitoringState.restrictedPackages)
            } else {
                newPackage in SharedMonitoringState.pomodoroAllowedPackages ||
                    (newPackage == context.packageName && SharedMonitoringState.strictLockAllowZenith) ||
                    SharedMonitoringState.isPrivatePackage(newPackage) ||
                    newPackage.contains("dialer", ignoreCase = true) ||
                    newPackage.contains("telecom", ignoreCase = true) ||
                    newPackage.contains("incallui", ignoreCase = true)
            }
            if (isAllowed) {
                hideOverlay(animated = false, recordCooldown = false)
            }
            return
        }
        
        val target = currentPackage ?: return

        if (newPackage == target || newPackage == context.packageName) {
            cancelPendingLauncherHide()
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (same pkg): $newPackage")
            return
        }
        if (SYSTEM_UI_PACKAGES.contains(newPackage) || isKeyboardApp(newPackage)) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (sys/keyboard): $newPackage")
            return
        }
        if (!isLaunchableUserApp(newPackage)) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (transient window): $newPackage")
            return
        }
        if (isTargetStillVisible(target)) {
            cancelPendingLauncherHide()
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (target still visible): $target alongside $newPackage")
            return
        }

        cancelPendingLauncherHide()
        OverlayLogBuffer.d("OverlayMgr", "checkAndHide: $target -> $newPackage")
        hideOverlay(recordCooldown = false)
    }

    fun hideOverlay(animated: Boolean = true, recordCooldown: Boolean = true) {
        val viewToRemove: ComposeView?
        val lOwnerToDestroy: MyLifecycleOwner?
        val vStoreToClear: ViewModelStore?

        synchronized(this) {
            cancelPendingLauncherHide()
            if (!isShowing && overlayView == null) {
                OverlayLogBuffer.d("OverlayMgr", "hideOverlay SKIP (already hidden)")
                return
            }

            val hiddenPkg = currentPackage
            isShowing = false
            isScheduleOverlayShowing = false
            isStrictLockOverlayShowing = false
            isBedtimeStrictLockOverlayShowing = false
            isFaceDownWarningOverlayShowing = false
            if (recordCooldown) {
                lastHiddenPackage = hiddenPkg
                lastHiddenTime = System.currentTimeMillis()
            } else {
                lastHiddenPackage = null
                lastHiddenTime = 0L
            }
            currentPackage = null

            OverlayLogBuffer.d("OverlayMgr", "hideOverlay: $hiddenPkg")

            resumeMedia()

            viewToRemove = overlayView
            lOwnerToDestroy = lifecycleOwner
            vStoreToClear = viewModelStore
            overlayView = null
            lifecycleOwner = null
            viewModelStore = null
            overlayUsageState = null
            recreateOverlay = null
        }

        if (viewToRemove == null) return

        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                if (animated) animateOutAndRemove(viewToRemove, lOwnerToDestroy, vStoreToClear)
                else removeOverlayViewImmediate(viewToRemove, lOwnerToDestroy, vStoreToClear)
            }
            return
        }

        if (animated) animateOutAndRemove(viewToRemove, lOwnerToDestroy, vStoreToClear)
        else removeOverlayViewImmediate(viewToRemove, lOwnerToDestroy, vStoreToClear)
    }
    private fun animateOutAndRemove(
        view: ComposeView,
        lOwner: MyLifecycleOwner?,
        vStore: ViewModelStore?
    ) {
        try {
            view.animate()
                .alpha(0f)
                .setDuration(150)
                .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
                .withLayer()
                .withEndAction {
                    removeOverlayViewImmediate(view, lOwner, vStore)
                }
                .start()
            mainHandler.postDelayed({
                try {
                    if (view.parent != null) {
                        removeOverlayViewImmediate(view, lOwner, vStore)
                    }
                } catch (_: Exception) {}
            }, 600)
        } catch (_: Exception) {
            removeOverlayViewImmediate(view, lOwner, vStore)
        }
    }

    private fun removeOverlayViewImmediate(
        view: ComposeView,
        lOwner: MyLifecycleOwner?,
        vStore: ViewModelStore?
    ) {
        try {
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            view.disposeComposition()
            windowManager.removeViewImmediate(view)
            vStore?.clear()
        } catch (e: Exception) {
            val currentTime = System.currentTimeMillis()
            if (e.message != lastOverlayError || currentTime - lastOverlayErrorTime > 30000) {
                lastOverlayError = e.message
                lastOverlayErrorTime = currentTime
            }
        }
    }

    private fun requestMediaPause() {
        val pkg = currentPackage ?: return
        if (!shouldRequestMediaFocus(pkg)) return

        focusRequestJob?.cancel()
        focusRequestJob = managerScope.launch {
            val enabled = sharedPrefs.value?.interceptAudioFocusEnabled ?: false
            if (!enabled) return@launch

            if (!isShowing || currentPackage != pkg) return@launch

            val focusType = if (isVideoApp(pkg)) {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            } else {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val playbackAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val focusRequest = AudioFocusRequest.Builder(focusType)
                    .setAudioAttributes(playbackAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(afChangeListener)
                    .build()
                audioFocusRequest = focusRequest
                audioManager.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    afChangeListener,
                    AudioManager.STREAM_MUSIC,
                    focusType
                )
            }
        }
    }

    private fun isVideoApp(packageName: String): Boolean {
        val strictVideoApps = setOf(
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.disney.disneyplus",
            "tv.twitch.android.app",
            "com.ss.android.ugc.aweme",
            "com.zhiliaoapp.musically",
            "com.instagram.android",
            "com.facebook.katana"
        )
        if (strictVideoApps.contains(packageName)) return true

        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_VIDEO
            } else false
        } catch (_: Exception) {
            false
        }
    }

    private fun shouldRequestMediaFocus(packageName: String): Boolean {
        val mediaApps = setOf(
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.aweme",
            "com.instagram.android",
            "com.facebook.katana",
            "com.netflix.mediaclient",
            "com.disney.disneyplus",
            "tv.twitch.android.app",
            "com.twitter.android",
            "com.snapchat.android",
            "com.google.android.apps.youtube.music",
            "com.spotify.music"
        )
        if (mediaApps.contains(packageName)) return true

        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_VIDEO ||
                appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_GAME ||
                appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_SOCIAL ||
                appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO
            } else false
        } catch (_: Exception) {
            false
        }
    }

    private fun resumeMedia() {
        focusRequestJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let {
                audioManager.abandonAudioFocusRequest(it)
                audioFocusRequest = null
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(afChangeListener)
        }
    }

    fun resetState() {
        val viewToRemove: ComposeView?
        val lOwnerToDestroy: MyLifecycleOwner?
        val vStoreToClear: ViewModelStore?

        synchronized(this) {
            cancelPendingLauncherHide()
            if (!isShowing && overlayView == null) return

            viewToRemove = overlayView
            lOwnerToDestroy = lifecycleOwner
            vStoreToClear = viewModelStore
            isShowing = false
            currentPackage = null
            overlayView = null
            lifecycleOwner = null
            viewModelStore = null
            overlayUsageState = null
            recreateOverlay = null
        }

        if (viewToRemove != null) {
            try {
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                viewToRemove.disposeComposition()
                windowManager.removeViewImmediate(viewToRemove)
                vStoreToClear?.clear()
            } catch (_: Exception) {
            }
        }
    }

    fun showPomodoroPuzzleOverlay(
        packageName: String,
        appName: String,
        afterContentType: PomodoroAfterType = PomodoroAfterType.BREAK_STARTED,
        skipPuzzle: Boolean = false,
        shield: ShieldEntity? = null,
        totalUsageToday: Long = 0,
        totalGlobalUsageToday: Long = 0,
        onAllowUse: (Int, Boolean) -> Unit = { _, _ -> },
        onGoalDismiss: () -> Unit = {},
        onComplete: () -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showPomodoroPuzzleOverlay(packageName, appName, afterContentType, skipPuzzle, shield, totalUsageToday, totalGlobalUsageToday, onAllowUse, onGoalDismiss, onComplete, onCloseApp)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            currentPackage = packageName
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    fontOption = userPrefs?.fontOption ?: com.etrisad.zenith.data.preferences.FontOption.SYSTEM,
                    dynamicColor = userPrefs?.dynamicColor ?: true,
                    expressiveColors = userPrefs?.expressiveColors ?: false,
                    gsFlexSettings = userPrefs?.gsFlexSettings ?: GSFlexSettings()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        PomodoroPuzzleContent(
                            userPreferences = userPrefs,
                            afterContentType = afterContentType,
                            skipPuzzle = skipPuzzle,
                            packageName = packageName,
                            appName = appName,
                            shield = shield,
                            totalUsageToday = totalUsageToday,
                            totalGlobalUsageToday = totalGlobalUsageToday,
                            onAllowUse = { minutes, isEmergency ->
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onGoalDismiss = {
                                onGoalDismiss()
                                hideOverlay()
                            },
                            onComplete = {
                                onComplete()
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            }
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun destroy() {
        liveManagers.remove(this)
        hideOverlay(animated = false)
        managerScope.cancel()
        synchronized(this) {
            if (activeInstance === this) activeInstance = null
        }
    }

    private class MyLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }

        fun performRestore(savedState: Bundle?) {
            savedStateRegistryController.performRestore(savedState)
        }
    }
}
