package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.preferences.PerformanceLevel
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.CategorySettingsBottomSheet
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.settingsCategoryContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.onboarding.GuideTokens
import com.etrisad.zenith.ui.onboarding.LocalOnboardingScroll
import com.etrisad.zenith.ui.onboarding.LocalOnboardingTargets
import com.etrisad.zenith.ui.onboarding.guideChapters
import com.etrisad.zenith.ui.screens.profile.xpForLevel
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.FocusViewModelFactory
import com.etrisad.zenith.util.BackupUtils
import com.etrisad.zenith.worker.BackupManager
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

private val guideSettingsAnchorIds: List<String> = guideChapters
    .flatMap { it.steps }
    .filter { it.route.startsWith("settings_category") }
    .mapNotNull { it.targetId }
    .distinct()

@Composable
fun SettingsCategoryScreen(
    category: String,
    preferencesRepository: UserPreferencesRepository,
    navController: NavController,
    innerPadding: PaddingValues,
    onOpenPermissions: () -> Unit,
    onTriggerOnboardingStats: () -> Unit,
    onTriggerOnboardingUpdate: () -> Unit,
    onResetOnboardingGuide: () -> Unit = {},
    onTestAchievementBanner: () -> Unit = {},
    performanceBackInterceptor: MutableState<() -> Boolean> = remember { mutableStateOf({ false }) }
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as ZenithApplication

    val backupManager = remember { BackupManager(context) }
    val updateManager = remember { GitHubUpdateManager(context) }

    var showGoalTestSheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var whatsNewRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showRestoreSheet by remember { mutableStateOf(false) }
    var showDbLogSheet by remember { mutableStateOf(false) }
    var showOverlayLogSheet by remember { mutableStateOf(false) }
    var showCategorySettingsSheet by remember { mutableStateOf(false) }
    var showRecordedWebsitesSheet by remember { mutableStateOf(false) }
    var recordedWebsites by remember { mutableStateOf<List<String>>(emptyList()) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var backupMetadata by remember { mutableStateOf<BackupUtils.BackupMetadata?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val goalCount by produceState(initialValue = 0) {
        app.shieldRepository.allShields.collect { shields ->
            value = shields.count { it.type == FocusType.GOAL }
        }
    }

    val focusViewModel: FocusViewModel = viewModel(
        factory = FocusViewModelFactory(
            context = context,
            shieldRepository = app.shieldRepository,
            preferencesRepository = preferencesRepository
        )
    )

    val focusUiState by focusViewModel.uiState.collectAsState()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        UsageSyncManager(context, app.shieldRepository, app.userPreferencesRepository).syncUsageData(force = true)
                    } catch (_: Exception) {}

                    BackupUtils.backupDatabase(context, it).onSuccess {
                        preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                        Toast.makeText(
                            context,
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupSuccessful),
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { e ->
                        Toast.makeText(
                            context,
                            String.format(
                                com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupFailed),
                                e.message ?: ""
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    )

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                coroutineScope.launch {
                    preferencesRepository.setBackupDirectoryUri(it.toString())
                    if (preferences.autoBackupEnabled) {
                        backupManager.scheduleBackup(preferences.backupIntervalHours, it.toString())
                    }
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    val metadata = BackupUtils.getBackupMetadata(context, it)
                    if (metadata != null) {
                        backupMetadata = metadata
                        pendingRestoreUri = it
                        showRestoreSheet = true
                    } else {
                        Toast.makeText(
                            context,
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.invalidBackup),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )

    val performanceApplyAction = remember { mutableStateOf<() -> Unit>({}) }
    var perfSelectedLevel by remember(preferences.performanceLevel) { mutableStateOf(preferences.performanceLevel) }
    var perfBackPressedOnce by remember { mutableStateOf(false) }

    if (category.lowercase() == "performance") {
        val hasPerfUnsavedChanges = perfSelectedLevel != preferences.performanceLevel

        LaunchedEffect(perfSelectedLevel) {
            if (hasPerfUnsavedChanges) perfBackPressedOnce = false
        }

        LaunchedEffect(hasPerfUnsavedChanges) {
            performanceBackInterceptor.value = {
                if (hasPerfUnsavedChanges) {
                    if (perfBackPressedOnce) {
                        perfBackPressedOnce = false
                        false
                    } else {
                        perfBackPressedOnce = true
                        Toast.makeText(context, "Apply settings first before leaving", Toast.LENGTH_SHORT).show()
                        true
                    }
                } else {
                    false
                }
            }
        }

        BackHandler(enabled = hasPerfUnsavedChanges) {
            if (perfBackPressedOnce) {
                perfBackPressedOnce = false
                navController.popBackStack()
            } else {
                perfBackPressedOnce = true
                Toast.makeText(context, "Apply settings first before leaving", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val categoryScrollState = rememberScrollState()
    val guideScrollHub = LocalOnboardingScroll.current
    val guideTargets = LocalOnboardingTargets.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    var viewportTopInWindow by remember { mutableFloatStateOf(0f) }
    val anchorTopInsetPx = with(density) { GuideTokens.AnchorTopInset.toPx() }
    DisposableEffect(guideScrollHub, guideTargets) {
        val handlers = HashMap<String, suspend () -> Unit>()
        guideSettingsAnchorIds.forEach { key ->
            handlers[key] = guideAnchor@{
                val bounds = guideTargets.await(key, timeoutMs = 1_000) ?: return@guideAnchor
                var frames = 0
                while (categoryScrollState.maxValue == 0 && frames < 8) {
                    withFrameNanos { }
                    frames++
                }
                val contentTopPx = with(density) {
                    viewportTopInWindow + (innerPadding.calculateTopPadding() + 16.dp).toPx()
                }
                val delta = bounds.top - (contentTopPx + anchorTopInsetPx)
                if (kotlin.math.abs(delta) > 1f) {
                    val next = (categoryScrollState.value + delta)
                        .roundToInt()
                        .coerceIn(0, categoryScrollState.maxValue)
                    if (next != categoryScrollState.value) {
                        categoryScrollState.animateScrollTo(next)
                    }
                }
            }
        }
        handlers.forEach { (key, handler) -> guideScrollHub.register(key, handler) }
        onDispose { handlers.keys.forEach(guideScrollHub::unregister) }
    }

    val animScope = LocalSharedTransitionAnimationScope.current
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit
    val categorySharedKey = remember(category) {
        settingsCategoryContainerSharedKey(category.lowercase())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isExiting) -1f else 1f)
            .appSharedBounds(
                key = categorySharedKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit
            )
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { coordinates ->
                viewportTopInWindow = coordinates.localToWindow(Offset.Zero).y
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(categoryScrollState)
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 100.dp
                )
        ) {
            when (category.lowercase()) {
                "protection", "features" -> ProtectionSettings(
                        preferences = preferences,
                        onMindfulGatewayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setMindfulGatewayEnabled(enabled) } },
                        onMindfulGatewayDefaultsSave = { maxUses, refreshMinutes, maxEmergencyUses, remindersEnabled, strictModeEnabled, pausePointEnabled, endOverlayEnabled, autoQuitEnabled ->
                            coroutineScope.launch {
                                preferencesRepository.setMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    pausePointEnabled, endOverlayEnabled, autoQuitEnabled
                                )
                                app.shieldRepository.applyMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    pausePointEnabled, endOverlayEnabled, autoQuitEnabled
                                )
                            }
                        },
                        onMindfulGatewayExcludedPackagesChange = { pkgs ->
                            val newlyExcluded = pkgs - SharedMonitoringState.mindfulGatewayExcludedPackages
                            SharedMonitoringState.mindfulGatewayExcludedPackages = pkgs
                            if (newlyExcluded.isNotEmpty()) {
                                app.shieldRepository.clearMindfulGatewayStates(newlyExcluded)
                            }
                            coroutineScope.launch {
                                preferencesRepository.setMindfulGatewayExcludedPackages(pkgs)
                            }
                        },
                        onEarlyKickEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setEarlyKickEnabled(enabled) } },
                        onIncentiveLockEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setIncentiveLockEnabled(enabled) } },
                        onIncentiveLockDisableRequest = { coroutineScope.launch { preferencesRepository.setIncentiveLockDisableRequestTimestamp(System.currentTimeMillis()) } },
                        onIncentiveLockCancelDisableRequest = { coroutineScope.launch { preferencesRepository.setIncentiveLockDisableRequestTimestamp(0L) } },
                        onWebsiteBlockerBlockAdultChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerBlockAdult(enabled) } },
                        onWebsiteBlockerKeywordsChange = { keywords -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerKeywords(keywords) } },
                        onNavigateToPausePoint = { navController.navigate(Screen.PausePoint.createRoute(AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)) },
                        onNavigateToReelsShield = { navController.navigate(Screen.ReelsShield.createRoute(AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)) },
                        onNavigateToRedirectShield = { navController.navigate(Screen.RedirectShield.createRoute(AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)) },
                        onNavigateToLockdown = { navController.navigate(Screen.Lockdown.createRoute(AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)) },
                        onNavigateToTamperProtection = { navController.navigate(Screen.TamperProtection.createRoute(AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)) },
                        goalCount = goalCount
                    )
                    "focus_tracking" -> FocusTrackingSettings(
                        preferences = preferences,
                        onNavigateToPomodoro = { navController.navigate(Screen.Pomodoro.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)) },
                        onNavigateToGracePeriod = { navController.navigate(Screen.GracePeriod.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)) },
                        onNavigateToEyeCare = { navController.navigate(Screen.EyeCare.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)) },
                        onNavigateToAppCategories = { navController.navigate(Screen.AppCategories.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)) },
                        onWebsiteAutoTrackingEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteAutoTrackingEnabled(enabled) } },
                        onBatteryStatsResetEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setBatteryStatsResetEnabled(enabled) } },
                        onRecapDurationUseDaysHoursChange = { enabled -> coroutineScope.launch { preferencesRepository.setRecapDurationUseDaysHours(enabled) } }
                    )
                    "notifications_overlays" -> NotificationsOverlaysSettings(
                        preferences = preferences,
                        onSessionUsageOverlayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayEnabled(enabled) } },
                        onNavigateToHudAppearance = { navController.navigate(Screen.HudAppearance.createRoute(AppSharedTransition.ORIGIN_SETTINGS_NOTIFICATIONS)) },
                        onUsageGlimpseEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setUsageGlimpseEnabled(enabled) } },
                        onTotalUsagePillEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setTotalUsagePillEnabled(enabled) } },
                        onShowCurrentEventEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setShowCurrentEvent(enabled) } },
                        onInterceptAudioFocusEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setInterceptAudioFocusEnabled(enabled) } },
                        onForegroundNotificationStatusModeChange = { mode -> coroutineScope.launch { preferencesRepository.setForegroundNotificationStatusMode(mode) } },
                        onDailyRecapEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setDailyRecapEnabled(enabled) } },
                        onWeeklyInsightEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setWeeklyInsightEnabled(enabled) } },
                        onTrendMilestoneEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setTrendMilestoneEnabled(enabled) } },
                        onRecapNotificationEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setRecapNotificationEnabled(enabled) } }
                    )
                    "appearance" -> AppearanceSettings(
                        preferences = preferences,
                        onThemeChange = { theme -> coroutineScope.launch { preferencesRepository.setThemeConfig(theme) } },
                        onFontChange = { font -> coroutineScope.launch { preferencesRepository.setFontOption(font) } },
                        onDynamicColorChange = { enabled -> coroutineScope.launch { preferencesRepository.setDynamicColor(enabled) } },
                        onExpressiveColorsChange = { enabled -> coroutineScope.launch { preferencesRepository.setExpressiveColors(enabled) } },
                        onHomeFocusCardStyleChange = { style -> coroutineScope.launch { preferencesRepository.setHomeFocusCardStyle(style) } },
                        onLiquidGlassEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setLiquidGlassEnabled(enabled) } },
                        onFloatingTabBarEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setFloatingTabBarEnabled(enabled) } },
                        onHeaderInfoButtonEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeaderInfoButtonEnabled(enabled) } },
                        onSharedTransitionsEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSharedTransitionsEnabled(enabled) } },
                        onAnimationDurationScaleChange = { scale -> coroutineScope.launch { preferencesRepository.setAnimationDurationScale(scale) } },
                        onHeroGradientBallsChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroGradientBallsEnabled(enabled) } },
                        onHeroBallsIdleAnimationChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroBallsIdleAnimationEnabled(enabled) } },
                        onHeroAmbientGlowScaleChange = { scale -> coroutineScope.launch { preferencesRepository.setHeroAmbientGlowScale(scale) } },
                        onNavigateToGSFlexCustomizer = { navController.navigate(Screen.GSFlexCustomizer.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) },
                        onNavigateToLiquidGlassCustomizer = { navController.navigate(Screen.LiquidGlassCustomizer.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) },
                        onNavigateToOverlayAppearance = { navController.navigate(Screen.OverlayAppearance.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) },
                        activeLanguageTag = preferences.activeLanguageTag,
                        onNavigateToLanguageSettings = { navController.navigate(Screen.LanguageSettings.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) }
                    )
                    "experimental" -> ExperimentalSettings(
                        preferences = preferences,
                        onEngineModeChange = { mode ->
                            coroutineScope.launch {
                                preferencesRepository.setScreenTimeEngineMode(mode)
                            }
                        },
                        onRawEventCacheEnabledChange = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setExperimentalRawEventCacheEnabled(enabled)
                            }
                        },
                        onOpenScreenTimeDebug = {
                            navController.navigate(Screen.ScreenTimeDebug.route)
                        }
                    )
                    "data management" -> DataManagementSettings(
                        preferences = preferences,
                        onAutoBackupEnabledChange = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setAutoBackupEnabled(enabled)
                                if (enabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(preferences.backupIntervalHours, preferences.backupDirectoryUri)
                                } else {
                                    backupManager.cancelBackup()
                                }
                            }
                        },
                        onPickBackupDirectory = { directoryPickerLauncher.launch(null) },
                        onSetBackupInterval = { hours ->
                            coroutineScope.launch {
                                preferencesRepository.setBackupIntervalHours(hours)
                                if (preferences.autoBackupEnabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(hours, preferences.backupDirectoryUri)
                                }
                            }
                        },
                        onBackupNow = {
                            if (preferences.backupDirectoryUri.isNotEmpty()) {
                                backupManager.runBackupNow(preferences.backupDirectoryUri)
                                Toast.makeText(
                            context,
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupStarted),
                            Toast.LENGTH_SHORT
                        ).show()
                            }
                        },
                        onBackup = { backupLauncher.launch("zenith_backup_${System.currentTimeMillis()}.db") },
                        onRefreshOnOpenUsageStatsChange = { enabled -> coroutineScope.launch { preferencesRepository.setRefreshOnOpenUsageStats(enabled) } },
                        onRestore = { restoreLauncher.launch(arrayOf("application/octet-stream", "*/*")) }
                    )
                    "privacy" -> PrivacySettings(
                        preferences = preferences,
                        onAppExclusionsChange = { privateApps, usageOnlyApps ->
                            applyAppExclusions(
                                privateApps = privateApps,
                                usageOnlyApps = usageOnlyApps,
                                preferencesRepository = preferencesRepository,
                                shieldRepository = app.shieldRepository,
                                scope = coroutineScope,
                                context = app
                            )
                        },
                        onAccessibilityLimitedModeChange = { enabled ->
                            SharedMonitoringState.accessibilityLimitedMode = enabled
                            coroutineScope.launch { preferencesRepository.setAccessibilityLimitedMode(enabled) }
                        },
                        onNotificationInterceptionEnabledChange = { enabled ->
                            SharedMonitoringState.notificationInterceptionEnabled = enabled
                            coroutineScope.launch { preferencesRepository.setNotificationInterceptionEnabled(enabled) }
                        },
                        onNotificationExcludedPackagesChange = { pkgs ->
                            val newlyExcluded = pkgs - SharedMonitoringState.notificationExcludedPackages
                            SharedMonitoringState.notificationExcludedPackages = pkgs
                            coroutineScope.launch {
                                preferencesRepository.setNotificationExcludedPackages(pkgs)
                                if (newlyExcluded.isNotEmpty()) {
                                    app.shieldRepository.purgeNotificationData(newlyExcluded)
                                }
                            }
                        },
                        onStoreInterceptedNotificationContentChange = { enabled ->
                            SharedMonitoringState.storeInterceptedNotificationContent = enabled
                            coroutineScope.launch {
                                preferencesRepository.setStoreInterceptedNotificationContent(enabled)
                                if (!enabled) {
                                    app.shieldRepository.scrubInterceptedNotificationContent()
                                }
                            }
                        },
                        onManageRecordedWebsites = {
                            showRecordedWebsitesSheet = true
                            coroutineScope.launch {
                                recordedWebsites = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching { app.shieldRepository.getWebsiteDomains() }
                                        .getOrDefault(emptyList())
                                }
                            }
                        },
                    )
                    "performance" -> {
                        PerformanceSettings(
                            preferences = preferences,
                            selectedLevel = perfSelectedLevel,
                            onSelectLevel = { level -> perfSelectedLevel = level },
                            preferencesRepository = preferencesRepository,
                            coroutineScope = coroutineScope,
                            onDisableTrackingAtUnusedHoursChange = { enabled -> coroutineScope.launch { preferencesRepository.setDisableTrackingAtUnusedHours(enabled) } },
                            onDisableTrackingStartHourChange = { hour -> coroutineScope.launch { preferencesRepository.setDisableTrackingStartHour(hour) } },
                            onDisableTrackingEndHourChange = { hour -> coroutineScope.launch { preferencesRepository.setDisableTrackingEndHour(hour) } },
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        PerformanceTuningPanel(
                            preferences = preferences,
                            selectedLevel = perfSelectedLevel,
                            onSelectedLevelChange = { perfSelectedLevel = it },
                            onApplyCustomSettings = { config ->
                                coroutineScope.launch {
                                    preferencesRepository.applyPerformanceSettings(config)
                                }
                            },
                            onSetPerformanceLevel = { level ->
                                coroutineScope.launch {
                                    preferencesRepository.setPerformanceLevel(level)
                                }
                            },
                            onRegisterApplyAction = { action -> performanceApplyAction.value = action },
                            onResetPerfMonDelays = { coroutineScope.launch { preferencesRepository.resetPerfMonDelays() } },
                            onAccessibilityRequiredChange = { required -> coroutineScope.launch { preferencesRepository.setAccessibilityRequired(required) } },
                            preferencesRepository = preferencesRepository,
                        )
                    }
                    "developer" -> DeveloperSettings(
                        preferences = preferences,
                        focusUiState = focusUiState,
                        onSearchQueryChange = { focusViewModel.onSearchQueryChange(it) },
                        onShowDatabaseIndicatorChange = { enabled -> coroutineScope.launch { preferencesRepository.setShowDatabaseIndicator(enabled) } },
                        onSmartRepairOnRefreshChange = { enabled -> coroutineScope.launch { preferencesRepository.setSmartRepairOnRefresh(enabled) } },
                        onSetRecapDebugForce = { enabled -> coroutineScope.launch { preferencesRepository.setRecapDebugForce(enabled) } },
                        onResetRecapLastOpened = { coroutineScope.launch { preferencesRepository.setRecapLastOpened("") } },
                        onNavigateToDatabaseDebug = { navController.navigate(Screen.DatabaseDebug.route) },
                        onNavigateToDataRepairment = { navController.navigate(Screen.DataRepairment.route) },
                        onTestGoalOverlay = { showGoalTestSheet = true },
                        onTestAchievementBanner = onTestAchievementBanner,
                        onTestUpdateSheet = {
                            coroutineScope.launch {
                                val release = updateManager.fetchLatestRelease()
                                if (release != null) {
                                    latestRelease = release
                                    showUpdateSheet = true
                                } else {
                                    Toast.makeText(context, "Failed to fetch latest release", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onTestWhatsNewSheet = {
                            coroutineScope.launch {
                                val release = updateManager.fetchReleaseForVersion(com.etrisad.zenith.BuildConfig.VERSION_NAME)
                                    ?: updateManager.fetchLatestRelease()
                                if (release != null) {
                                    whatsNewRelease = release
                                    showWhatsNewSheet = true
                                } else {
                                    Toast.makeText(context, "Failed to fetch release notes", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onNavigateToFontTest = { navController.navigate(Screen.FontTest.route) },
                        onNavigateToSystemUsageDebug = { navController.navigate(Screen.SystemUsageDebug.route) },
                        onNavigateToScreenTimeDebug = { navController.navigate(Screen.ScreenTimeDebug.route) },
                        onTriggerOnboardingPermissions = { onOpenPermissions() },
                        onResetOnboardingGuide = onResetOnboardingGuide,
                        onTriggerOnboardingStats = {
                            coroutineScope.launch {
                                preferencesRepository.setOnboardingStatsCompleted(false)
                                onTriggerOnboardingStats()
                                Toast.makeText(context, "Stats onboarding triggered", Toast.LENGTH_SHORT).show()
                                navController.popBackStack(Screen.Settings.route, false)
                            }
                        },
                        onTriggerOnboardingUpdate = {
                            coroutineScope.launch {
                                preferencesRepository.setOnboardingUpdateCompleted(false)
                                onTriggerOnboardingUpdate()
                                Toast.makeText(context, "Update onboarding triggered", Toast.LENGTH_SHORT).show()
                                navController.popBackStack(Screen.Settings.route, false)
                            }
                        },
                        onResetBedtimeStreak = { coroutineScope.launch { preferencesRepository.resetBedtimeStreak() } },
                        onResetStreakRecovery = {
                            coroutineScope.launch {
                                try {
                                    preferencesRepository.runManualStreakRecovery(app.shieldRepository)
                                    Toast.makeText(context, "Streak recovery completed successfully!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Recovery failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onUpdateAppStreak = { pkg, streak ->
                            coroutineScope.launch {
                                val shield = app.shieldRepository.getShieldByPackageName(pkg)
                                if (shield != null) {
                                    val now = System.currentTimeMillis()
                                    val todayStart = com.etrisad.zenith.util.DateTimeUtils.getDayStartForDate(now, preferences.dayStartHour, preferences.dayStartMinute)
                                    val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(todayStart))
                                    val minTimeAdded = now - (streak.toLong() + 1L) * 86_400_000L
                                    com.etrisad.zenith.data.preferences.StreakCalculator.setDevAppStreakOverride(context, pkg, streak, todayStr)
                                    app.shieldRepository.updateShield(
                                        shield.copy(
                                            currentStreak = streak,
                                            bestStreak = maxOf(shield.bestStreak, streak),
                                            timeAdded = minOf(shield.timeAdded, minTimeAdded),
                                            lastStreakUpdateTimestamp = now
                                        )
                                    )
                                }
                            }
                        },
                        onUpdateGlobalScreenTime = { time ->
                            coroutineScope.launch {
                                val todayStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                                    System.currentTimeMillis(),
                                    preferences.dayStartHour,
                                    preferences.dayStartMinute
                                )
                                preferencesRepository.setLastKnownDailyUsage(time, todayStr)
                            }
                        },
                        onUpdateAppScreenTime = { pkg, time ->
                            coroutineScope.launch {
                                val now = System.currentTimeMillis()
                                val todayStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                                    now,
                                    preferences.dayStartHour,
                                    preferences.dayStartMinute
                                )
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    val usm = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
                                    val rawSystemUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
                                        usageStatsManager = usm,
                                        dayStartHour = preferences.dayStartHour,
                                        dayStartMinute = preferences.dayStartMinute,
                                        applyDevOverrides = false
                                    ).appUsageMap[pkg] ?: 0L

                                    com.etrisad.zenith.util.DevUsageOverrideStore.setAppOverride(
                                        context = context,
                                        packageName = pkg,
                                        dateStr = todayStr,
                                        targetMillis = time,
                                        currentSystemMillis = rawSystemUsage
                                    )
                                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                                    SharedMonitoringState.lastKnownPackageUsage.remove(pkg)
                                    SharedMonitoringState.dailyUsageCache.remove(pkg)
                                    SharedMonitoringState.lastDailyUsageFetchTime = 0L

                                    val existingShield = app.shieldRepository.getShieldByPackageName(pkg)
                                    if (existingShield != null) {
                                        val limitMillis = existingShield.timeLimitMinutes * 60_000L
                                        val newRemaining = (limitMillis - time).coerceAtLeast(0L)
                                        if (time < limitMillis) {
                                            SharedMonitoringState.notifiedGoals.remove(pkg)
                                        }
                                        app.shieldRepository.updateShield(
                                            existingShield.copy(
                                                remainingTimeMillis = newRemaining
                                            )
                                        )
                                    }

                                    try {
                                        UsageSyncManager(context, app.shieldRepository, preferencesRepository)
                                            .syncUsageData(force = true)
                                    } catch (_: Exception) {
                                        app.shieldRepository.insertDailyUsage(
                                            com.etrisad.zenith.data.local.entity.DailyUsageEntity(
                                                packageName = pkg,
                                                date = todayStr,
                                                usageTimeMillis = time
                                            )
                                        )
                                    }
                                }
                                try {
                                    com.etrisad.zenith.service.AppUsageMonitorService.startMonitorService(
                                        context.applicationContext,
                                        "com.etrisad.zenith.action.REFRESH_DATA"
                                    )
                                    if (com.etrisad.zenith.service.ZenithService.isServiceRunning) {
                                        context.startService(
                                            android.content.Intent(context, com.etrisad.zenith.service.ZenithService::class.java).apply {
                                                action = "com.etrisad.zenith.action.REFRESH_DATA"
                                            }
                                        )
                                    }
                                } catch (_: Exception) {}
                                Toast.makeText(
                                    context,
                                    "Updated usage to ${formatMillis(time)}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onUpdateProfileLevel = { level ->
                            coroutineScope.launch {
                                preferencesRepository.setUserXpTotal(xpForLevel(level))
                                Toast.makeText(context, "Profile XP set to level $level (achievements frozen)", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onResetXpDebug = {
                            coroutineScope.launch {
                                val restored = preferencesRepository.clearXpDebugOverride()
                                Toast.makeText(
                                    context,
                                    if (restored) "Pre-debug XP restored" else "No XP override active",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onTestGoalCallerDelayed = {
                            try {
                                val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
                                val alarmIntent = android.content.Intent(context, com.etrisad.zenith.service.ZenithHeartbeatReceiver::class.java).apply {
                                    action = "com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE"
                                }
                                val pendingIntent = android.app.PendingIntent.getBroadcast(
                                    context, 9003, alarmIntent,
                                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                                )
                                alarmManager.setAndAllowWhileIdle(
                                    android.app.AlarmManager.RTC_WAKEUP,
                                    java.lang.System.currentTimeMillis() + 10 * 60 * 1000L,
                                    pendingIntent
                                )
                                Toast.makeText(context, "Test goal caller in 10 min", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        },
                            onTestUsageGlimpse = {
                            val isDark = when (preferences.themeConfig) {
                                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                                else -> {
                                    val nightModeFlags = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                                    nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
                                }
                            }
                            val glimpseManager = com.etrisad.zenith.ui.components.overlay.UsageGlimpseOverlayManager(context)
                            glimpseManager.show(
                                usageTodayMillis = 3600000L,
                                isDark = isDark,
                                fontOption = preferences.fontOption,
                                dynamicColor = preferences.dynamicColor,
                                expressiveColors = preferences.expressiveColors,
                                gsFlexSettings = preferences.gsFlexSettings
                            )
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(5000L)
                                glimpseManager.hide()
                            }
                        },
                        onTestAlarmOverlay = {
                            val intent = android.content.Intent(context, com.etrisad.zenith.service.AlarmOverlayActivity::class.java)
                            context.startActivity(intent)
                        },
                        onShowDbLogViewer = { showDbLogSheet = true },
                        onShowOverlayLogViewer = { showOverlayLogSheet = true }
                    )
                }
            }

        if (category.lowercase() == "performance") {
            ExtendedFloatingActionButton(
                onClick = { performanceApplyAction.value.invoke() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        end = 24.dp
                    ),
                icon = { ZenithIcon(ZenithIcons.Check, contentDescription = null) },
                text = { Text("Apply Settings") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }

        if (showGoalTestSheet) {
            com.etrisad.zenith.ui.components.AppGoalTestBottomSheet(
                focusViewModel = focusViewModel,
                onDismiss = { showGoalTestSheet = false }
            )
        }

        if (showWhatsNewSheet && whatsNewRelease != null) {
            val isDarkWhatsNew = when (preferences.themeConfig) {
                com.etrisad.zenith.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
            }
            com.etrisad.zenith.ui.components.UpdateBottomSheet(
                release = whatsNewRelease!!,
                useExpressiveColors = preferences.expressiveColors,
                isDark = isDarkWhatsNew,
                isWhatsNew = true,
                onDismiss = { showWhatsNewSheet = false },
                onUpdate = {}
            )
        }

        if (showUpdateSheet && latestRelease != null) {
            val isDark = when (preferences.themeConfig) {
                com.etrisad.zenith.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
            }
            com.etrisad.zenith.ui.components.UpdateBottomSheet(
                release = latestRelease!!,
                useExpressiveColors = preferences.expressiveColors,
                isDark = isDark,
                onDismiss = { showUpdateSheet = false },
                onUpdate = {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, latestRelease!!.htmlUrl.toUri())
                    context.startActivity(intent)
                    showUpdateSheet = false
                }
            )
        }

        if (showRestoreSheet && backupMetadata != null && pendingRestoreUri != null) {
            com.etrisad.zenith.ui.components.RestoreConfirmationBottomSheet(
                preferences = preferences,
                metadata = backupMetadata!!,
                onDismiss = {
                    showRestoreSheet = false
                    backupMetadata = null
                    pendingRestoreUri = null
                },
                onConfirm = {
                    coroutineScope.launch {
                        val currentBackupUri = preferences.backupDirectoryUri
                        val currentBackupInterval = preferences.backupIntervalHours
                        val currentAutoBackupEnabled = preferences.autoBackupEnabled

                        BackupUtils.restoreDatabase(context, pendingRestoreUri!!).onSuccess {
                            preferencesRepository.setBackupDirectoryUri(currentBackupUri)
                            preferencesRepository.setBackupIntervalHours(currentBackupInterval)
                            preferencesRepository.setAutoBackupEnabled(currentAutoBackupEnabled)

                            if (currentAutoBackupEnabled && currentBackupUri.isNotEmpty()) {
                                backupManager.scheduleBackup(currentBackupInterval, currentBackupUri)
                            }

                            Toast.makeText(
                                context,
                                com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.restoreSuccessful),
                                Toast.LENGTH_LONG
                            ).show()
                            BackupUtils.restartApp(context)
                        }.onFailure { e ->
                            Toast.makeText(
                                context,
                                String.format(
                                    com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.restoreFailed),
                                    e.message ?: ""
                                ),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    showRestoreSheet = false
                }
            )
        }

        if (showDbLogSheet) {
            DbLogBottomSheet(onDismiss = { showDbLogSheet = false })
        }
        if (showOverlayLogSheet) {
            OverlayLogBottomSheet(onDismiss = { showOverlayLogSheet = false })
        }
        if (showRecordedWebsitesSheet) {
            RecordedWebsitesBottomSheet(
                domains = recordedWebsites,
                onDismiss = { showRecordedWebsitesSheet = false },
                onDelete = { domain ->
                    coroutineScope.launch {
                        runCatching { app.shieldRepository.deleteWebsiteDomain(domain) }
                        recordedWebsites = recordedWebsites - domain
                    }
                }
            )
        }
        if (showCategorySettingsSheet) {
            CategorySettingsBottomSheet(
                existingCategory = null,
                onDismiss = { showCategorySettingsSheet = false },
                onSave = { name, description, iconKey, colorArgb ->
                    showCategorySettingsSheet = false
                },
                onDelete = null
            )
        }
    }
}
