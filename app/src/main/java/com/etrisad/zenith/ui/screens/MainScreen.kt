package com.etrisad.zenith.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import com.etrisad.zenith.ui.theme.LiquidGlassConfig
import com.etrisad.zenith.ui.theme.LocalLiquidGlassConfig
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.LocalZenithBackdrop
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.roundToInt
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.screens.profile.achievementTrackingKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.etrisad.zenith.crash.CrashSafetyOverlay
import com.etrisad.zenith.ui.components.PermissionBottomSheet
import com.etrisad.zenith.ui.components.onboarding.OnboardingStatsBottomSheet
import com.etrisad.zenith.ui.components.onboarding.OnboardingUpdateBottomSheet
import com.etrisad.zenith.ui.components.ZenithHeader
import com.etrisad.zenith.ui.components.TopSheet
import com.etrisad.zenith.ui.components.ActiveRouteTransition
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.LocalSharedTransitionScope
import com.etrisad.zenith.ui.components.LocalSharedTransitionsEnabled
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.featureSwitchSharedKey
import com.etrisad.zenith.ui.components.profileAvatarSharedKey
import com.etrisad.zenith.ui.components.renderInSharedChromeOverlay
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.navigation.navItems
import com.etrisad.zenith.ui.screens.focus.FocusScreen
import com.etrisad.zenith.ui.screens.home.HomeScreen
import com.etrisad.zenith.ui.screens.home.HomeCustomizeState
import com.etrisad.zenith.ui.screens.home.UsageStatsScreen
import com.etrisad.zenith.ui.screens.alarm.AlarmScreen
import com.etrisad.zenith.ui.screens.bedtime.BedtimeScreen
import com.etrisad.zenith.ui.screens.graceperiod.GracePeriodScreen
import com.etrisad.zenith.ui.screens.pomodoro.PomodoroScreen
import com.etrisad.zenith.ui.screens.profile.AchievementProgressBanner
import com.etrisad.zenith.ui.screens.profile.AchievementUnlockBanner
import com.etrisad.zenith.ui.screens.profile.AVATAR_BORDERS
import com.etrisad.zenith.ui.screens.profile.PROFILE_SHAPES
import com.etrisad.zenith.ui.screens.profile.AchievementsScreen
import com.etrisad.zenith.ui.screens.profile.LevelScreen
import com.etrisad.zenith.ui.screens.profile.avatarRing
import com.etrisad.zenith.ui.screens.profile.PendingUnlock
import com.etrisad.zenith.ui.screens.profile.ProfileBannerEvent
import com.etrisad.zenith.ui.screens.profile.ProfileScreen
import com.etrisad.zenith.ui.screens.profile.AchievementState
import com.etrisad.zenith.ui.screens.profile.ProfileViewModel
import com.etrisad.zenith.ui.screens.profile.ProfileViewModelFactory
import com.etrisad.zenith.ui.screens.profile.formatCompactDuration
import com.etrisad.zenith.ui.screens.profile.formatProgressNumber
import com.etrisad.zenith.ui.screens.profile.levelForHistoryKey
import com.etrisad.zenith.ui.screens.profile.nextThresholdFor
import com.etrisad.zenith.ui.screens.profile.prettyProfileDate
import com.etrisad.zenith.ui.screens.profile.requiredFor
import com.etrisad.zenith.ui.screens.profile.tierCountFor
import com.etrisad.zenith.ui.screens.profile.tierDisplayName
import com.etrisad.zenith.ui.screens.profile.tierIconsForLevel
import com.etrisad.zenith.ui.screens.recap.RecapScreen
import com.etrisad.zenith.ui.viewmodel.RecapViewModel
import com.etrisad.zenith.ui.viewmodel.RecapViewModelFactory
import com.etrisad.zenith.ui.screens.settings.EyeCareScreen
import com.etrisad.zenith.ui.screens.settings.LockdownSettings
import com.etrisad.zenith.ui.screens.settings.TamperProtectionSettings
import com.etrisad.zenith.ui.screens.settings.pausepoint.PausePointScreen
import com.etrisad.zenith.ui.screens.settings.pausepoint.PausePointTypeSettingsScreen
import com.etrisad.zenith.ui.components.pausepoint.PausePointTaskType
import com.etrisad.zenith.ui.screens.settings.SettingsScreen
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.BedtimeViewModel
import com.etrisad.zenith.ui.viewmodel.BedtimeViewModelFactory
import com.etrisad.zenith.ui.viewmodel.GracePeriodViewModel
import com.etrisad.zenith.ui.viewmodel.GracePeriodViewModelFactory
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModel
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModelFactory
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.ui.components.UpdateBottomSheet
import com.etrisad.zenith.ui.components.FeatureInfoSheet
import com.etrisad.zenith.ui.components.FeatureInfoRegistry
import com.etrisad.zenith.ui.onboarding.CURRENT_GUIDE_VERSION
import com.etrisad.zenith.ui.onboarding.GUIDED_PATH_ENABLED
import com.etrisad.zenith.ui.onboarding.GuideState
import com.etrisad.zenith.ui.onboarding.LocalOnboardingActions
import com.etrisad.zenith.ui.onboarding.LocalOnboardingScroll
import com.etrisad.zenith.ui.onboarding.LocalOnboardingTargets
import com.etrisad.zenith.ui.onboarding.OnboardingActionHub
import com.etrisad.zenith.ui.onboarding.OnboardingController
import com.etrisad.zenith.ui.onboarding.OnboardingOverlayHost
import com.etrisad.zenith.ui.onboarding.OnboardingPathCard
import com.etrisad.zenith.ui.onboarding.OnboardingScrollHub
import com.etrisad.zenith.ui.onboarding.OnboardingTargetRegistry
import com.etrisad.zenith.ui.onboarding.PathCardMode
import androidx.compose.ui.res.stringResource
import com.etrisad.zenith.R
import com.etrisad.zenith.data.preferences.UserPreferences
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

private fun isDeepRoute(route: String?): Boolean {
    if (route == null) return false
    return route.startsWith("usage_stats") ||
        route.startsWith("bedtime") ||
        route.startsWith("alarm") ||
        route.startsWith("grace_period") ||
        route.startsWith("eye_care") ||
        route.startsWith("reels_shield") ||
        route.startsWith("redirect_shield") ||
        route.startsWith("app_categories") ||
        route.startsWith("lockdown") ||
        route.startsWith("tamper_protection") ||
        route.startsWith("pomodoro") ||
        route.startsWith("recap") ||
        route.startsWith("profile") ||
        route.startsWith("achievements") ||
        route == Screen.Level.route ||
        route.startsWith("search") ||
        route.startsWith("pause_point") ||
        route == Screen.DatabaseDebug.route ||
        route == Screen.DataRepairment.route ||
        route == Screen.FontTest.route ||
        route.startsWith("gs_flex_customizer") ||
        route == Screen.SystemUsageDebug.route ||
        route == Screen.ScreenTimeDebug.route ||
        route.startsWith("overlay_appearance") ||
        route.startsWith("liquid_glass_customizer") ||
        route.startsWith("hud_appearance") ||
        route.startsWith("settings_category") ||
        route.startsWith("language_settings") ||
        route.startsWith("translation_") ||
        route.startsWith("app_detail") ||
        route.startsWith("category_detail")
}

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    kotlinx.coroutines.FlowPreview::class
)
@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    focusViewModel: FocusViewModel,
    shieldRepository: ShieldRepository,
    userPreferencesRepository: UserPreferencesRepository,
    windowSizeClass: WindowSizeClass,
    initialPackageName: String? = null,
    onInitialPackageHandled: () -> Unit = {},
    initialRecap: Boolean = false,
    onInitialRecapHandled: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bedtimeViewModel: BedtimeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = BedtimeViewModelFactory(context, userPreferencesRepository, shieldRepository)
    )
    val gracePeriodViewModel: GracePeriodViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = GracePeriodViewModelFactory(userPreferencesRepository)
    )
    val PomodoroViewModel: PomodoroViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = PomodoroViewModelFactory(context, userPreferencesRepository, shieldRepository)
    )
    val profileViewModel: ProfileViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = ProfileViewModelFactory(context, shieldRepository, userPreferencesRepository)
    )
    val navController = rememberNavController()
    LaunchedEffect(Unit) {
        combine(
            userPreferencesRepository.userPreferencesFlow
                .map { it.achievementTrackingKey() }
                .distinctUntilChanged(),
            shieldRepository.allShields
                .map { shields ->
                    shields.map {
                        it.packageName + it.type + it.bestStreak + it.timeLimitMinutes +
                            it.emergencyUseCount + it.isDelayAppEnabled +
                            it.isStrictModeEnabled + it.isGoalCallerEnabled +
                            it.isAutoQuitEnabled
                    }
                }
                .distinctUntilChanged(),
            shieldRepository.allSchedules
                .map { schedules -> schedules.map { it.id } }
                .distinctUntilChanged(),
            shieldRepository.getPomodoroTotalCountFlow()
                .catch { emit(-1) }
                .distinctUntilChanged()
        ) { _, _, _, _ -> Unit }
            .debounce(800)
            .catch { }
            .collect { profileViewModel.refresh(silent = true) }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentDestination = navBackStackEntry?.destination

    var activeTabRoute by rememberSaveable { mutableStateOf(Screen.Home.route) }
    LaunchedEffect(currentDestination) {
        navItems.find { item ->
            currentDestination?.hierarchy?.any { it.route == item.route } == true
        }?.let {
            activeTabRoute = it.route
        }
    }

    LaunchedEffect(initialPackageName) {
        if (initialPackageName != null) {
            val currentDetailRoute = Screen.AppDetail.createRoute(initialPackageName)
            if (currentRoute != currentDetailRoute) {
                navController.navigate(currentDetailRoute) {
                    val homeRoute = Screen.Home.route
                    if (currentRoute != null &&
                        currentRoute != homeRoute && 
                        !currentRoute.startsWith("app_detail")) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            onInitialPackageHandled()
        }
    }

    LaunchedEffect(initialRecap) {
        if (initialRecap) {
            navController.navigate(Screen.Recap.createRoute()) { launchSingleTop = true }
            onInitialRecapHandled()
        }
    }

    val isDeepScreen = isDeepRoute(currentRoute)

    val enterAlwaysScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val pinnedScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val zenithApp = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val translationRepository = zenithApp.translationRepository
    val translationCatalogs by translationRepository.catalogs.collectAsState()
    val appStrings = com.etrisad.zenith.i18n.LocalAppStrings.current
    var showExitSheet by remember { mutableStateOf(false) }
    val isMainTab = currentRoute == Screen.Home.route ||
        currentRoute == Screen.Focus.route ||
        currentRoute == Screen.Settings.route

    val backupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val text = translationRepository.exportBundle().getOrNull()
            if (text != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }.onSuccess {
                    android.widget.Toast.makeText(
                        context,
                        appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.backupDone),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { error ->
                    android.widget.Toast.makeText(
                        context,
                        appStrings.t(
                            com.etrisad.zenith.i18n.StringKey.Language.backupFailed,
                            error.message ?: ""
                        ),
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    androidx.activity.compose.BackHandler(
        enabled = isMainTab && translationCatalogs.isNotEmpty() && !showExitSheet
    ) { showExitSheet = true }

    if (showExitSheet) {
        val exitSheetState = androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        )
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showExitSheet = false },
            sheetState = exitSheetState,
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                androidx.compose.material3.Text(
                    text = appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.backupTitle),
                    style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                androidx.compose.foundation.layout.Spacer(
                    modifier = androidx.compose.ui.Modifier.height(8.dp)
                )
                androidx.compose.material3.Text(
                    text = appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.backupBody),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.foundation.layout.Spacer(
                    modifier = androidx.compose.ui.Modifier.height(16.dp)
                )
                com.etrisad.zenith.ui.components.ZenithButton(
                    onClick = {
                        showExitSheet = false
                        backupLauncher.launch("zenith-translations-backup.json")
                    },
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    text = appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.backupAll)
                )
                androidx.compose.foundation.layout.Spacer(
                    modifier = androidx.compose.ui.Modifier.height(8.dp)
                )
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    com.etrisad.zenith.ui.components.ZenithButton(
                        onClick = {
                            android.widget.Toast.makeText(
                                context,
                                appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.draftsSaved),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            showExitSheet = false
                            (context as? android.app.Activity)?.finish()
                        },
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        text = appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.exit),
                        type = com.etrisad.zenith.ui.components.ZenithButtonType.Tonal
                    )
                    com.etrisad.zenith.ui.components.ZenithButton(
                        onClick = { showExitSheet = false },
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        text = appStrings.t(com.etrisad.zenith.i18n.StringKey.Language.stay)
                    )
                }
                androidx.compose.foundation.layout.Spacer(
                    modifier = androidx.compose.ui.Modifier.height(16.dp)
                )
            }
        }
    }

    val scrollBehavior = if (isDeepScreen || currentRoute == Screen.Focus.route) pinnedScrollBehavior else enterAlwaysScrollBehavior

    val isSearchScreen = currentRoute?.startsWith("search") == true
    val lastNonSearchEntryRef = remember { arrayOfNulls<NavBackStackEntry>(1) }
    if (!isSearchScreen && navBackStackEntry != null) {
        lastNonSearchEntryRef[0] = navBackStackEntry
    }
    val headerBackStackEntry = if (isSearchScreen) lastNonSearchEntryRef[0] else navBackStackEntry
    val headerRoute = headerBackStackEntry?.destination?.route
    val headerIsDeepScreen = isDeepRoute(headerRoute)
    val headerScrollBehavior =
        if (headerIsDeepScreen || headerRoute == Screen.Focus.route) pinnedScrollBehavior else enterAlwaysScrollBehavior

    LaunchedEffect(currentRoute) {
        if (!isDeepScreen) {
            enterAlwaysScrollBehavior.state.heightOffset = 0f
            enterAlwaysScrollBehavior.state.contentOffset = 0f
        }
    }

    val preferencesResult by userPreferencesRepository.userPreferencesFlow.collectAsState(
        initial = com.etrisad.zenith.service.SharedMonitoringState.currentPreferences
    )

    if (preferencesResult == null) return

    val preferences = preferencesResult!!
    val systemReduceMotion = LocalReduceMotion.current
    val effectiveReduceMotion = systemReduceMotion || !preferences.sharedTransitionsEnabled
    val sharedTransitionsEnabled = !effectiveReduceMotion
    val animationDurationScale = preferences.animationDurationScale
    AppSharedTransition.setAnimationDurationScale(animationDurationScale)

    val visibleNavEntries by navController.visibleEntries.collectAsState()
    val activeRouteTransition = AppSharedTransition.resolveActiveRouteTransition(
        enabled = sharedTransitionsEnabled,
        visibleEntries = visibleNavEntries,
        currentEntry = navBackStackEntry,
        previousEntry = navController.previousBackStackEntry
    )
    AppSharedTransition.setActiveRouteTransition(activeRouteTransition)

    val focusUiState by focusViewModel.uiState.collectAsState()
    val headerProfile by profileViewModel.uiState.collectAsState()
    val headerBorder = remember(
        preferences.userAvatarBorder, headerProfile.level
    ) {
        AVATAR_BORDERS.find { it.id == preferences.userAvatarBorder }
            ?.takeIf { it.requiredLevel <= headerProfile.level }
    }
    val headerShapeDef = remember(
        preferences.userProfileShape, headerProfile.level
    ) {
        PROFILE_SHAPES.find { it.id == preferences.userProfileShape }
            ?.takeIf { it.requiredLevel <= headerProfile.level } ?: PROFILE_SHAPES.first()
    }
    val headerShape = headerShapeDef.shapeResolver()

    val useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    val scope = rememberCoroutineScope()
    var showPauseSheet by remember { mutableStateOf(false) }
    var showDisableLockdownSheet by remember { mutableStateOf(false) }
    val performanceBackInterceptor = remember { mutableStateOf<() -> Boolean>({ false }) }
    val pausePointBackInterceptor = remember { mutableStateOf<() -> Boolean>({ false }) }

    var showBatchDeleteSheet by remember { mutableStateOf(false) }
    var showBatchPauseSheet by remember { mutableStateOf(false) }
    val headerSwitchKey: String? = when {
        headerRoute?.startsWith("bedtime") == true && preferences.bedtimeEnabled -> "bedtime"
        headerRoute?.startsWith("grace_period") == true && preferences.gracePeriodEnabled -> "grace"
        headerRoute?.startsWith("eye_care") == true && preferences.eyeCareEnabled -> "eye"
        headerRoute?.startsWith("lockdown") == true && preferences.lockdownEnabled -> "lockdown"
        headerRoute?.startsWith("reels_shield") == true && preferences.reelsShieldEnabled -> "reels"
        headerRoute?.startsWith("redirect_shield") == true && preferences.redirectShieldEnabled -> "redirect"
        (headerRoute?.startsWith("pause_point?") == true || headerRoute == "pause_point") && preferences.pausePointEnabled -> "pause"
        headerRoute?.startsWith("alarm") == true -> "alarm"
        else -> null
    }

    val homeCustomizeState = remember { HomeCustomizeState() }
    LaunchedEffect(currentRoute) {
        if (currentRoute != Screen.Home.route) {
            homeCustomizeState.menuOpen = false
            homeCustomizeState.targetOpen = false
            homeCustomizeState.quickEditOpen = false
        }
    }

    var showFeatureInfoSheet by remember { mutableStateOf(false) }
    var showPermissionSheet by remember { mutableStateOf(false) }
    var showOnboardingStatsSheet by remember { mutableStateOf(false) }
    var showOnboardingUpdateSheet by remember { mutableStateOf(false) }
    var permissionsMissing by remember { mutableStateOf(false) }

    val updateManager = remember { GitHubUpdateManager(context) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var whatsNewRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var whatsNewChecked by remember { mutableStateOf(false) }
    var showNotifCenter by remember { mutableStateOf(false) }

    val guideTargets = remember { OnboardingTargetRegistry() }
    val guideActions = remember { OnboardingActionHub() }
    val guideScroll = remember { OnboardingScrollHub() }
    val guidePrefsRef = rememberUpdatedState(preferences)
    fun isCurrentGuideRoute(target: String): Boolean {
        val entry = navController.currentBackStackEntry ?: return false
        val destination = entry.destination.route ?: return false
        if (destination == target || destination.substringBefore("?") == target.substringBefore("?")) return true
        return destination.startsWith("settings_category") &&
            target == Screen.SettingsCategory.createRoute(
                entry.arguments?.getString("category").orEmpty()
            )
    }
    fun navigateGuideRoute(route: String) {
        if (isCurrentGuideRoute(route)) return
        if (route == Screen.Home.route || route == Screen.Focus.route || route == Screen.Settings.route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }
    val guideController = remember(userPreferencesRepository, navController) {
        OnboardingController(
            context = context,
            repository = userPreferencesRepository,
            scope = scope,
            navigateTo = { navigateGuideRoute(it) },
            prefsProvider = { guidePrefsRef.value },
            onProgressChanged = { profileViewModel.refresh(silent = true) }
        )
    }
    var showGuideCard by remember { mutableStateOf(false) }
    var showGuideResumeCard by remember { mutableStateOf(false) }
    var showGuidedPathHub by remember { mutableStateOf(false) }
    val guideModalsVisible =
        showPermissionSheet || showOnboardingStatsSheet || showOnboardingUpdateSheet ||
            showFeatureInfoSheet || showUpdateSheet || showWhatsNewSheet
    val guideFirstRunEligible =
        GUIDED_PATH_ENABLED &&
            preferences.onboardingStatsCompleted &&
            (!com.etrisad.zenith.BuildConfig.SHOW_UPDATES || preferences.onboardingUpdateCompleted) &&
            !permissionsMissing &&
            !preferences.isInLockdown() &&
            preferences.onboardingGuideVersion < CURRENT_GUIDE_VERSION

    LaunchedEffect(guideFirstRunEligible, currentRoute, guideModalsVisible, showGuideCard) {
        if (!guideFirstRunEligible || showGuideCard) return@LaunchedEffect
        if (currentRoute != Screen.Home.route) return@LaunchedEffect
        if (guideModalsVisible) return@LaunchedEffect
        delay(600)
        showGuideCard = true
        userPreferencesRepository.markOnboardingGuideShown(CURRENT_GUIDE_VERSION)
    }

    LaunchedEffect(Unit) {
        delay(900)
        if (preferences.onboardingGuideStep.isNotBlank() &&
            !preferences.onboardingGuideMastered
        ) {
            showGuideResumeCard = true
        }
    }

    val guideCardMode = when {
        showGuideResumeCard -> PathCardMode.RESUME
        showGuideCard -> PathCardMode.INTRO
        else -> null
    }
    val questCompleted = focusUiState.activeShields.isNotEmpty() || focusUiState.activeGoals.isNotEmpty()
    val masterySummary = stringResource(
        R.string.onboarding_mastery_summary,
        "${preferences.screenTimeTargetMinutes} min",
        focusUiState.activeShields.size,
        focusUiState.activeGoals.size,
        focusUiState.activeSchedules.size
    )

    LaunchedEffect(
        whatsNewChecked,
        preferences.onboardingStatsCompleted,
        preferences.onboardingUpdateCompleted,
        preferences.lastSeenVersionCode,
        showPermissionSheet,
        showOnboardingStatsSheet,
        showOnboardingUpdateSheet,
        showUpdateSheet,
        showFeatureInfoSheet,
        showWhatsNewSheet
    ) {
        if (whatsNewChecked || showWhatsNewSheet) return@LaunchedEffect
        val currentVersionCode = com.etrisad.zenith.BuildConfig.VERSION_CODE
        val lastSeen = preferences.lastSeenVersionCode
        if (lastSeen == currentVersionCode) {
            whatsNewChecked = true
            return@LaunchedEffect
        }
        if (showPermissionSheet || showOnboardingStatsSheet || showOnboardingUpdateSheet ||
            showUpdateSheet || showFeatureInfoSheet
        ) return@LaunchedEffect
        val onboardingDone = preferences.onboardingStatsCompleted &&
            (!com.etrisad.zenith.BuildConfig.SHOW_UPDATES || preferences.onboardingUpdateCompleted)
        if (!onboardingDone) return@LaunchedEffect
        if (lastSeen >= currentVersionCode || lastSeen == 0 || !com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
            // Fresh install, downgrade, or offline store flavor: remember current version without network fetch.
            whatsNewChecked = true
            userPreferencesRepository.setLastSeenVersionCode(currentVersionCode)
            return@LaunchedEffect
        }
        val release = updateManager.fetchReleaseForVersion(com.etrisad.zenith.BuildConfig.VERSION_NAME)
        whatsNewChecked = true
        if (release != null) {
            whatsNewRelease = release
            showWhatsNewSheet = true
        }
    }

    LaunchedEffect(preferences.checkUpdateOnStart) {
        if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES && preferences.checkUpdateOnStart) {
            val result = updateManager.checkForUpdates()
            if (result is GitHubUpdateManager.UpdateResult.NewUpdate) {
                latestRelease = result.release
                showUpdateSheet = true
            }
        }
    }

    fun updatePermissionsBadge() {
        val hasUsage = com.etrisad.zenith.util.hasUsageStatsPermission(context)
        val hasOvl = android.provider.Settings.canDrawOverlays(context)
        val hasNotif = com.etrisad.zenith.util.hasNotificationPermission(context)
        val hasNotifPolicy = (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).isNotificationPolicyAccessGranted
        val hasAccess = com.etrisad.zenith.util.isAccessibilityServiceEnabled(context)
        val allMain = hasUsage && hasOvl && hasNotif && hasNotifPolicy
        val allRequired = if (preferences.accessibilityRequired) allMain && hasAccess else allMain
        permissionsMissing = !allRequired
    }

    val currentCheckPermissions by rememberUpdatedState {
        val hasUsageStats = com.etrisad.zenith.util.hasUsageStatsPermission(context)
        val hasOverlay = android.provider.Settings.canDrawOverlays(context)
        val hasNotifications = com.etrisad.zenith.util.hasNotificationPermission(context)
        val hasNotificationPolicy = (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).isNotificationPolicyAccessGranted
        val hasAccessibility = com.etrisad.zenith.util.isAccessibilityServiceEnabled(context)

        permissionsMissing = !(hasUsageStats && hasOverlay && hasNotifications && hasNotificationPolicy)

        val mainGranted = hasUsageStats && hasOverlay && hasNotifications && hasNotificationPolicy

        if (!mainGranted) {
            showPermissionSheet = true
        } else {
            scope.launch {
                val latestPrefs = userPreferencesRepository.userPreferencesFlow.first()
                val accessibilityRequiredAndMissing = latestPrefs.accessibilityRequired && !hasAccessibility

                if (accessibilityRequiredAndMissing) {
                    showPermissionSheet = true
                } else {
                    val allOnboardingGranted = hasAccessibility || !latestPrefs.accessibilityRequired

                    if (allOnboardingGranted) {
                        if (!latestPrefs.onboardingStatsCompleted) {
                            showOnboardingStatsSheet = true
                        } else {
                            showOnboardingStatsSheet = false
                            if (!latestPrefs.onboardingUpdateCompleted && com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                                showOnboardingUpdateSheet = true
                            }
                        }
                    }
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    
    LaunchedEffect(
        lifecycleOwner,
        preferences.accessibilityRequired,
        preferences.onboardingStatsCompleted,
        preferences.onboardingUpdateCompleted,
        preferences.whitelistInitialized
    ) {
        currentCheckPermissions()

        if (!preferences.whitelistInitialized) {
            val hasUsageStats = com.etrisad.zenith.util.hasUsageStatsPermission(context)
            val hasOverlay = android.provider.Settings.canDrawOverlays(context)
            if (hasUsageStats && hasOverlay) {
                userPreferencesRepository.initializeDefaultWhitelist()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updatePermissionsBadge()
                profileViewModel.refresh(silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showPermissionSheet) {
        PermissionBottomSheet(
            preferencesRepository = userPreferencesRepository,
            onDismissRequest = {
                showPermissionSheet = false
                scope.launch { userPreferencesRepository.initializeDefaultWhitelist() }
                updatePermissionsBadge()
            },
            onAllPermissionsGranted = {
                showPermissionSheet = false
                scope.launch { userPreferencesRepository.initializeDefaultWhitelist() }
                currentCheckPermissions()
            }
        )
    }

    if (showOnboardingStatsSheet) {
        OnboardingStatsBottomSheet(
            repository = userPreferencesRepository,
            onDismiss = {
                showOnboardingStatsSheet = false
                if (!preferences.onboardingUpdateCompleted && com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                    showOnboardingUpdateSheet = true
                }
            }
        )
    }

    if (showOnboardingUpdateSheet) {
        OnboardingUpdateBottomSheet(
            repository = userPreferencesRepository,
            onDismiss = {
                showOnboardingUpdateSheet = false
            }
        )
    }

    if (showFeatureInfoSheet) {
        LaunchedEffect(currentRoute, navBackStackEntry?.arguments?.getString("category")) {
            val route = currentRoute ?: return@LaunchedEffect
            val cat = navBackStackEntry?.arguments?.getString("category") ?: ""
            val key = if (cat.isNotBlank()) "$route:$cat" else route
            userPreferencesRepository.addInfoVisitedRoute(key)
        }
        FeatureInfoSheet(
            info = FeatureInfoRegistry.infoFor(
                currentRoute,
                navBackStackEntry?.arguments?.getString("category")
            ),
            onDismissRequest = { showFeatureInfoSheet = false }
        )
    }
    val mainBackgroundColor = MaterialTheme.colorScheme.background
    val mainBackdrop = rememberLayerBackdrop {
        drawRect(mainBackgroundColor)
        drawContent()
    }
    val liquidGlassConfig = remember(
        preferences.liquidGlassEnabled,
        preferences.liquidGlassBlurDp,
        preferences.liquidGlassRefraction,
        preferences.liquidGlassVibrance,
        preferences.liquidGlassPrism
    ) {
        LiquidGlassConfig(
            enabled = preferences.liquidGlassEnabled,
            frostBlurDp = preferences.liquidGlassBlurDp,
            refractionScale = preferences.liquidGlassRefraction,
            vibrance = preferences.liquidGlassVibrance,
            chromaticAberration = preferences.liquidGlassPrism
        )
    }
    val liquidGlassEnabled = liquidGlassConfig.enabled
    CompositionLocalProvider(
        LocalOnboardingTargets provides guideTargets,
        LocalOnboardingActions provides guideActions,
        LocalOnboardingScroll provides guideScroll,
        LocalReduceMotion provides effectiveReduceMotion,
        LocalSharedTransitionsEnabled provides sharedTransitionsEnabled,
        LocalAnimationDurationScale provides animationDurationScale,
        LocalLiquidGlassConfig provides liquidGlassConfig,
        LocalLiquidGlassEnabled provides liquidGlassEnabled,
        LocalZenithBackdrop provides if (liquidGlassEnabled) mainBackdrop else null
    ) {
    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
    Box(modifier = Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier.fillMaxSize()
    ) {
        val showNavRail = !isDeepScreen

        if (useNavigationRail) {
            AnimatedVisibility(
                visible = showNavRail,
                modifier = Modifier.renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME),
                enter = slideInHorizontally(initialOffsetX = { -it }) + expandHorizontally(expandFrom = Alignment.Start),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + shrinkHorizontally(shrinkTowards = Alignment.Start)
            ) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    header = {
                        AnimatedVisibility(
                            visible = activeTabRoute == Screen.Settings.route,
                            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleIn(
                                    initialScale = 0.8f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleOut(targetScale = 0.8f)
                        ) {
                            FloatingSearchButton(
                                onClick = {
                                    navController.navigate(Screen.Search.createRoute()) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                                size = 52.dp
                            )
                        }
                    }
                ) {
                    val currentDestination = navBackStackEntry?.destination
                    navItems.forEach { screen ->
                        val selected = activeTabRoute == screen.route
                        NavigationRailItem(
                            icon = {
                                ZenithIcon(
                                    symbol = screen.icon,
                                    contentDescription = null,
                                    filled = selected
                                )
                            },
                            label = { Text(screen.title) },
                            selected = selected,
                            onClick = {
                                if (currentDestination?.route != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        Scaffold(
            modifier = Modifier
                .weight(1f)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                val topBarOverlayMod = if (activeRouteTransition.usesContainerOverlay) {
                    Modifier.renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME)
                } else {
                    Modifier
                }
                Box(modifier = topBarOverlayMod.fillMaxWidth()) {
                // Keep top bar height reserved during SearchScreen transitions so
                // Scaffold's innerPadding never collapses and the previous screen doesn't jump.
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(64.dp)
                )
                val isSharedSearchBarTransition =
                    activeRouteTransition is ActiveRouteTransition.SearchBar ||
                        (isSearchScreen && navBackStackEntry?.arguments?.getString("origin") == AppSharedTransition.ORIGIN_FLOATING_SEARCH_PILL)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isSearchScreen,
                    enter = if (isSharedSearchBarTransition) {
                        fadeIn(
                            animationSpec = ZenithMotion.defaultEffects(durationScale = animationDurationScale)
                        )
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { if (headerIsDeepScreen) it else -it / 3 },
                            animationSpec = ZenithMotion.slowSpatial(durationScale = animationDurationScale)
                        ) + fadeIn(
                            animationSpec = ZenithMotion.defaultEffects(durationScale = animationDurationScale)
                        )
                    },
                    exit = if (isSharedSearchBarTransition) {
                        fadeOut(
                            animationSpec = ZenithMotion.defaultEffects(durationScale = animationDurationScale)
                        )
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { if (headerIsDeepScreen) it else -it / 3 },
                            animationSpec = ZenithMotion.slowSpatial(durationScale = animationDurationScale)
                        ) + fadeOut(
                            animationSpec = ZenithMotion.defaultEffects(durationScale = animationDurationScale)
                        )
                    },
                    label = "ZenithHeaderSearchVisibility"
                ) {
                ZenithHeader(
                    currentRoute = headerRoute,
                    scrollBehavior = headerScrollBehavior,
                    isNavRailVisible = useNavigationRail && !headerIsDeepScreen,
                    overMedia = headerRoute?.startsWith("profile") == true,
                    userName = preferences.userName,
                    categoryName = headerBackStackEntry?.arguments?.getString("category"),
                    pausePointTypeName = headerBackStackEntry?.arguments?.getString("type")
                        ?.let { runCatching { PausePointTaskType.valueOf(it).displayName }.getOrNull() },
                    categoryDetailName = headerBackStackEntry?.arguments?.getString("category")
                        ?.let { com.etrisad.zenith.data.model.CategoryCatalog(preferences).get(it).label },
                    onBack = {
                        if (isSearchScreen) return@ZenithHeader
                        val intercepted = when {
                            headerRoute?.startsWith("settings_category") == true ->
                                performanceBackInterceptor.value()
                            headerRoute?.startsWith("pause_point?") == true || headerRoute == "pause_point" ->
                                pausePointBackInterceptor.value()
                            else -> false
                        }
                        if (!intercepted) navController.popBackStack()
                    },
                    showInfoButton = preferences.headerInfoButtonEnabled && (
                        (FeatureInfoRegistry.infoFor(
                            headerRoute,
                            headerBackStackEntry?.arguments?.getString("category")
                        ) != null && !focusUiState.isSelectionMode) ||
                        headerRoute?.startsWith("category_detail") == true
                    ),
                    onInfoClick = {
                        if (isSearchScreen) return@ZenithHeader
                        if (headerRoute?.startsWith("category_detail") == true) {
                            homeViewModel.openCategoryInfoDialog()
                        } else {
                            showFeatureInfoSheet = true
                        }
                    },
                    infoNextToAction = !headerIsDeepScreen || headerRoute?.startsWith("app_detail") == true,
                    navigationIcon = {
                        AnimatedContent(
                            targetState = when {
                                headerRoute == Screen.Home.route -> "home"
                                headerRoute == Screen.Focus.route -> "focus"
                                headerRoute == Screen.Settings.route && !preferences.floatingTabBarEnabled && !useNavigationRail -> "settings_search"
                                else -> "none"
                            },
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) +
                                        slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(
                                        fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleOut(targetScale = 0.92f) +
                                        slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                    )
                            },
                            label = "LeftActionsContent"
                        ) { state ->
                            if (state == "home") {
                                IconButton(
                                    onClick = {
                                        if (!homeCustomizeState.quickEditOpen) {
                                            homeCustomizeState.menuOpen = true
                                        }
                                    },
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(48.dp)
                                        .clip(CircleShape)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Tune,
                                        contentDescription = "Customize Home",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (state == "focus") {
                                val isSelected = focusUiState.isSelectionMode
                                val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val isPressed by interactionSource.collectIsPressedAsState()
                                val scale by animateFloatAsState(
                                    targetValue = if (isPressed) 0.92f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                                    label = "SelectScale"
                                )

                                IconButton(
                                    onClick = { focusViewModel.toggleSelectionMode() },
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .scale(scale),
                                    interactionSource = interactionSource
                                ) {
                                    ZenithIcon(
                                        symbol = if (isSelected) ZenithIcons.Close else ZenithIcons.Checklist,
                                        contentDescription = "Select",
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (state == "settings_search") {
                                IconButton(
                                    onClick = {
                                        navController.navigate(Screen.Search.createRoute()) {
                                            launchSingleTop = true
                                        }
                                    },
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(48.dp)
                                        .clip(CircleShape)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Search,
                                        contentDescription = "Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Box(contentAlignment = Alignment.CenterEnd) {
                            val isSelectionMode = headerRoute == Screen.Focus.route && focusUiState.isSelectionMode
                            val hasSelection = focusUiState.selectedShields.isNotEmpty() || focusUiState.selectedSchedules.isNotEmpty()

                            val isProfileAvatarTransition =
                                activeRouteTransition is ActiveRouteTransition.ProfileAvatar ||
                                    (headerRoute?.startsWith("profile") == true &&
                                        headerBackStackEntry?.arguments?.getString("origin") == AppSharedTransition.ORIGIN_HEADER_AVATAR)

                            AnimatedContent(
                                targetState = when {
                                    isSelectionMode -> "selection"
                                    headerRoute?.startsWith("app_detail") == true ||
                                    headerRoute?.startsWith("category_detail") == true -> "edit"
                                    !headerIsDeepScreen -> "user"
                                    else -> "none"
                                },
                                transitionSpec = {
                                    val isUserProfileSwap = sharedTransitionsEnabled &&
                                        isProfileAvatarTransition &&
                                        ((initialState == "user" && targetState == "none") ||
                                            (initialState == "none" && targetState == "user"))
                                    if (isUserProfileSwap) {
                                        fadeIn(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing))
                                            .togetherWith(
                                                fadeOut(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing))
                                            )
                                    } else {
                                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) +
                                                slideInHorizontally(initialOffsetX = { it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                            .togetherWith(
                                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                scaleOut(targetScale = 0.92f) +
                                                slideOutHorizontally(targetOffsetX = { it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                            )
                                    }
                                },
                                label = "RightActionsContent"
                            ) { state ->
                                when (state) {
                                    "selection" -> {
                                        Row(
                                            modifier = Modifier.padding(end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { showBatchPauseSheet = true },
                                                enabled = focusUiState.selectedShields.isNotEmpty(),
                                                modifier = Modifier.size(48.dp).clip(CircleShape)
                                            ) {
                                                ZenithIcon(
                                                    symbol = ZenithIcons.PauseCircle,
                                                    contentDescription = "Pause Selected",
                                                    tint = if (focusUiState.selectedShields.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                            IconButton(
                                                onClick = { showBatchDeleteSheet = true },
                                                enabled = hasSelection,
                                                modifier = Modifier.size(48.dp).clip(CircleShape)
                                            ) {
                                                ZenithIcon(
                                                    symbol = ZenithIcons.Delete,
                                                    contentDescription = "Delete Selected",
                                                    tint = if (hasSelection) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                    }
                                    "edit" -> {
                                        val isCategory = headerRoute?.startsWith("category_detail") == true
                                        val detailLocked = !isCategory && preferences.isInLockdown()
                                        IconButton(
                                            onClick = {
                                                if (isCategory) {
                                                    homeViewModel.openCategoryEditSheet()
                                                } else {
                                                    if (!detailLocked) homeViewModel.openSettingsSheet()
                                                    else Toast.makeText(context, "Locked during lockdown hours", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.padding(end = 12.dp).size(48.dp).clip(CircleShape)
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Edit,
                                                contentDescription = if (isCategory) "Edit Category" else "Edit App Settings",
                                                tint = if (detailLocked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    "user" -> {
                                        val hasCustomAvatar = preferences.userAvatarUri.isNotEmpty()
                                        var headerImgError by remember(preferences.userAvatarUri) {
                                            mutableStateOf(false)
                                        }
                                        val showPhotoAvatar = hasCustomAvatar && !headerImgError
                                        val avatarSharedModifier = if (showPhotoAvatar) {
                                            Modifier.appSharedElement(
                                                key = profileAvatarSharedKey(),
                                                zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                                                alwaysActive = true,
                                                animatedVisibilityScopeOverride = this@AnimatedContent,
                                                clipShape = headerShape
                                            )
                                        } else {
                                            Modifier.appSharedBounds(
                                                key = profileAvatarSharedKey(),
                                                scaleToBounds = true,
                                                zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                                                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
                                                exit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                                                alwaysActive = true,
                                                animatedVisibilityScopeOverride = this@AnimatedContent,
                                                clipShape = headerShape
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                navController.navigate(
                                                    Screen.Profile.createRoute(
                                                        sharedOrigin = AppSharedTransition.ORIGIN_HEADER_AVATAR
                                                    )
                                                )
                                            },
                                            modifier = Modifier.padding(end = 12.dp).size(48.dp).clip(CircleShape)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .then(avatarSharedModifier),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (!showPhotoAvatar) {
                                                    ZenithIcon(
                                                        symbol = ZenithIcons.AccountCircle,
                                                        contentDescription = "User Profile",
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                } else {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(context)
                                                            .data(preferences.userAvatarUri)
                                                            .memoryCacheKey("profile_avatar_${preferences.userAvatarUri}")
                                                            .crossfade(false)
                                                            .build(),
                                                        contentDescription = "User Profile",
                                                        contentScale = ContentScale.Crop,
                                                        onError = { headerImgError = true },
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .then(
                                                                if (headerBorder != null) {
                                                                    Modifier
                                                                        .avatarRing(
                                                                            headerBorder, 2.dp,
                                                                            SolidColor(
                                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                                                            ),
                                                                            animate = false,
                                                                            shape = headerShape
                                                                        )
                                                                        .padding(2.dp)
                                                                } else {
                                                                    Modifier
                                                                        .border(
                                                                            1.dp,
                                                                            SolidColor(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                                                            headerShape
                                                                        )
                                                                        .padding(1.dp)
                                                                }
                                                            )
                                                            .clip(headerShape)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            var lastHeaderSwitchKey by remember { mutableStateOf<String?>(null) }
                            LaunchedEffect(headerSwitchKey) {
                                if (headerSwitchKey != null) lastHeaderSwitchKey = headerSwitchKey
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = headerSwitchKey != null,
                                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                label = "HeaderSwitchSlot"
                            ) {
                                val switchAnimScope = this
                                Box(
                                    modifier = Modifier
                                        .padding(end = 16.dp)
                                        .width(52.dp)
                                        .height(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimatedContent(
                                        targetState = headerSwitchKey ?: lastHeaderSwitchKey,
                                        transitionSpec = {
                                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                                .togetherWith(
                                                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                                )
                                        },
                                        label = "HeaderSwitchContent"
                                    ) { key ->
                                        val sharedSwitchMod = if (key != null && key != "alarm") {
                                            Modifier.appSharedElement(
                                                key = featureSwitchSharedKey(key),
                                                zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                                                alwaysActive = true,
                                                animatedVisibilityScopeOverride = switchAnimScope
                                            )
                                        } else {
                                            Modifier
                                        }
                                        when (key) {
                                            "bedtime" -> HeaderSwitch(
                                                checked = preferences.bedtimeEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    if (preferences.bedtimeEnabled) {
                                                        showPauseSheet = true
                                                    } else {
                                                        bedtimeViewModel.setBedtimeEnabled(true)
                                                    }
                                                }
                                            )
                                            "grace" -> HeaderSwitch(
                                                checked = preferences.gracePeriodEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    gracePeriodViewModel.setGracePeriodEnabled(!preferences.gracePeriodEnabled)
                                                }
                                            )
                                            "eye" -> HeaderSwitch(
                                                checked = preferences.eyeCareEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        userPreferencesRepository.setEyeCareEnabled(!preferences.eyeCareEnabled)
                                                    }
                                                }
                                            )
                                            "lockdown" -> HeaderSwitch(
                                                checked = preferences.lockdownEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    if (preferences.lockdownEnabled) {
                                                        if (preferences.isInLockdown()) {
                                                            showDisableLockdownSheet = true
                                                        } else {
                                                            scope.launch {
                                                                userPreferencesRepository.setLockdownEnabled(false)
                                                            }
                                                        }
                                                    } else {
                                                        scope.launch {
                                                            userPreferencesRepository.setLockdownEnabled(true)
                                                        }
                                                    }
                                                }
                                            )
                                            "reels" -> HeaderSwitch(
                                                checked = preferences.reelsShieldEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        val newEnabled = !preferences.reelsShieldEnabled
                                                        userPreferencesRepository.setReelsShieldEnabled(newEnabled)
                                                        if (newEnabled) {
                                                            com.etrisad.zenith.service.AppUsageMonitorService.startMonitorService(
                                                                context,
                                                                fromForeground = true
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                            "redirect" -> HeaderSwitch(
                                                checked = preferences.redirectShieldEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        userPreferencesRepository.setRedirectShieldEnabled(!preferences.redirectShieldEnabled)
                                                    }
                                                }
                                            )
                                            "pause" -> HeaderSwitch(
                                                checked = preferences.pausePointEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        userPreferencesRepository.setPausePointEnabled(!preferences.pausePointEnabled)
                                                    }
                                                }
                                            )
                                            "alarm" -> HeaderSwitch(
                                                checked = preferences.alarmMasterEnabled,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        val newEnabled = !preferences.alarmMasterEnabled
                                                        userPreferencesRepository.setAlarmMasterEnabled(newEnabled)
                                                        if (newEnabled) {
                                                            if (!com.etrisad.zenith.receiver.AlarmBroadcastReceiver.hasExactAlarmPermission(context)) {
                                                                com.etrisad.zenith.receiver.AlarmBroadcastReceiver.promptExactAlarmPermission(context)
                                                            }
                                                            com.etrisad.zenith.receiver.AlarmBroadcastReceiver.requestBatteryOptimizationExemption(context)
                                                            val alarms = userPreferencesRepository.parseAlarms(preferences.alarmsJson)
                                                            val enabledAlarms = alarms.filter { it.enabled }
                                                            com.etrisad.zenith.receiver.AlarmBroadcastReceiver.rescheduleAllAlarms(context, enabledAlarms)
                                                            com.etrisad.zenith.worker.AlarmWatchdogWorker.enqueue(context)
                                                        } else {
                                                            val alarms = userPreferencesRepository.parseAlarms(preferences.alarmsJson)
                                                            for (alarm in alarms) {
                                                                com.etrisad.zenith.receiver.AlarmBroadcastReceiver.cancelAlarm(context, alarm.timeString, alarm.id)
                                                            }
                                                            com.etrisad.zenith.receiver.AlarmBroadcastReceiver.cancelAlarm(context)
                                                            com.etrisad.zenith.worker.AlarmWatchdogWorker.cancel(context)
                                                            try {
                                                                com.etrisad.zenith.receiver.AlarmBroadcastReceiver.cancelAllAlarmNotifications(context)
                                                            } catch (_: Exception) { }
                                                        }
                                                    }
                                                }
                                            )
                                            else -> Box(modifier = Modifier.size(0.dp))
                                        }
                                    }
                                }
                            }

                        }
                    }
                )
                }
                }
            }
        ) { innerPadding ->
            if (showBatchDeleteSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showBatchDeleteSheet = false },
                    onConfirm = {
                        focusViewModel.deleteSelected()
                        showBatchDeleteSheet = false
                    },
                    leverCount = 3,
                    showTimeSelection = false
                )
            }
            if (showBatchPauseSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showBatchPauseSheet = false },
                    onConfirm = { hours ->
                        val minutes = if (hours == null) -1 else hours * 60
                        focusViewModel.pauseSelected(minutes)
                        showBatchPauseSheet = false
                    },
                    leverCount = 5,
                    showTimeSelection = true
                )
            }
            if (showPauseSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showPauseSheet = false },
                    onConfirm = { _ ->
                        bedtimeViewModel.setBedtimeEnabled(false)
                        showPauseSheet = false
                    },
                    leverCount = 10,
                    puzzleTimeoutSeconds = 10,
                    showTimeSelection = false
                )
            }
            if (showDisableLockdownSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showDisableLockdownSheet = false },
                    onConfirm = { _ ->
                        scope.launch {
                            userPreferencesRepository.setLockdownEnabled(false)
                        }
                        showDisableLockdownSheet = false
                    },
                    leverCount = 10,
                    puzzleTimeoutSeconds = 10,
                    showTimeSelection = false
                )
            }
    if (showWhatsNewSheet && whatsNewRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        UpdateBottomSheet(
            release = whatsNewRelease!!,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            isWhatsNew = true,
            onDismiss = {
                showWhatsNewSheet = false
                scope.launch {
                    userPreferencesRepository.setLastSeenVersionCode(
                        com.etrisad.zenith.BuildConfig.VERSION_CODE
                    )
                }
            },
            onUpdate = {}
        )
    }
    if (showUpdateSheet && latestRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        UpdateBottomSheet(
            release = latestRelease!!,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            onDismiss = { showUpdateSheet = false },
            onUpdate = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(latestRelease!!.htmlUrl))
                context.startActivity(intent)
                showUpdateSheet = false
            }
        )
    }
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (liquidGlassEnabled) Modifier.layerBackdrop(mainBackdrop) else Modifier),
                    enterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val isTargetDeep = isDeepRoute(targetRoute)

                        val animationSpec = ZenithMotion.slowSpatial<IntOffset>(
                            durationScale = animationDurationScale
                        )

                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, targetState)) {
                            AppSharedTransition.routeEnterFade
                        } else if (isTargetDeep) {
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = animationSpec
                            ) + fadeIn()
                        } else {
                            val initialIndex = navItems.indexOfFirst { it.route == initialRoute }
                            val targetIndex = navItems.indexOfFirst { it.route == targetRoute }

                            if (targetIndex > initialIndex && initialIndex != -1) {
                                slideInHorizontally(
                                    initialOffsetX = { it },
                                    animationSpec = animationSpec
                                ) + fadeIn()
                            } else {
                                slideInHorizontally(
                                    initialOffsetX = { -it },
                                    animationSpec = animationSpec
                                ) + fadeIn()
                            }
                        }
                    },
                    exitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val isTargetDeep = isDeepRoute(targetRoute)
                        val isInitialDeep = isDeepRoute(initialRoute)

                        val animationSpec = ZenithMotion.slowSpatial<IntOffset>(
                            durationScale = animationDurationScale
                        )

                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, targetState)) {
                            AppSharedTransition.routeExitFade
                        } else if (isTargetDeep) {
                            slideOutHorizontally(
                                targetOffsetX = { -it / 3 },
                                animationSpec = animationSpec
                            ) + fadeOut()
                        } else if (isInitialDeep) {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = animationSpec
                            ) + fadeOut()
                        } else {
                            val initialIndex = navItems.indexOfFirst { it.route == initialRoute }
                            val targetIndex = navItems.indexOfFirst { it.route == targetRoute }

                            if (targetIndex > initialIndex) {
                                slideOutHorizontally(
                                    targetOffsetX = { -it / 3 },
                                    animationSpec = animationSpec
                                ) + fadeOut()
                            } else {
                                slideOutHorizontally(
                                    targetOffsetX = { it / 3 },
                                    animationSpec = animationSpec
                                ) + fadeOut()
                            }
                        }
                    },
                    popEnterTransition = {
                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, initialState)) {
                            AppSharedTransition.routeEnterFade
                        } else {
                            slideInHorizontally(
                                initialOffsetX = { -it / 3 },
                                animationSpec = ZenithMotion.slowSpatial(
                                    durationScale = animationDurationScale
                                )
                            ) + fadeIn(animationSpec = ZenithMotion.defaultEffects(animationDurationScale))
                        }
                    },
                    popExitTransition = {
                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, initialState)) {
                            AppSharedTransition.routeExitFade
                        } else {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = ZenithMotion.slowSpatial(
                                    durationScale = animationDurationScale
                                )
                            ) + fadeOut(animationSpec = ZenithMotion.defaultEffects(animationDurationScale))
                        }
                    }
                ) {
                    val originNavArgs = listOf(
                        androidx.navigation.navArgument("origin") {
                            type = androidx.navigation.NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                    composable(Screen.Home.route) {
                        val homeScope = rememberCoroutineScope()
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        HomeScreen(
                            homeViewModel,
                            userPreferencesRepository,
                            innerPadding,
                            onSeeFullList = {
                                navController.navigate(
                                    Screen.UsageStats.createRoute(AppSharedTransition.ORIGIN_HOME_TOP_APPS_LIST)
                                )
                            },
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onBedtimeClick = {
                                navController.navigate(
                                    Screen.Bedtime.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            onAlarmClick = {
                                navController.navigate(
                                    Screen.Alarm.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            onPomodoroClick = {
                                navController.navigate(
                                    Screen.Pomodoro.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            onStatsClick = {
                                navController.navigate(
                                    Screen.UsageStats.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            customizeState = homeCustomizeState,
                            onNavigateRoute = { route -> navController.navigate(route) },
                            onDeleteShield = { shield -> homeViewModel.deleteShield(shield) },
                            onDismissUninstalled = { pkg ->
                                homeScope.launch {
                                    userPreferencesRepository.setDismissedUninstalledApp(
                                        pkg,
                                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                                    )
                                }
                            }
                        )
                        }
                    }
                    composable(Screen.Focus.route) {
                        val focusScope = rememberCoroutineScope()
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        FocusScreen(
                            focusViewModel,
                            innerPadding,
                            scrollBehavior = scrollBehavior,
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onDeleteShield = { shield -> focusViewModel.deleteShield(shield) },
                            onDismissUninstalled = { pkg ->
                                focusScope.launch {
                                    userPreferencesRepository.setDismissedUninstalledApp(
                                        pkg,
                                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                                    )
                                }
                            }
                        )
                        }
                    }
                    composable(Screen.Settings.route) {
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            SettingsScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                navController = navController,
                                onOpenPermissions = { showPermissionSheet = true },
                                permissionsMissing = permissionsMissing,
                                onOpenGuidedPath = {
                                    showGuidedPathHub = true
                                },
                                showFloatingSearchPill = preferences.floatingTabBarEnabled && !useNavigationRail,
                                onOpenSearch = {
                                    navController.navigate(
                                        Screen.Search.createRoute(
                                            sharedOrigin = AppSharedTransition.ORIGIN_FLOATING_SEARCH_PILL
                                        )
                                    ) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.Search.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.search.SearchScreen(
                                preferencesRepository = userPreferencesRepository,
                                developerModeEnabled = preferences.developerModeEnabled,
                                sharedOrigin = sharedOrigin,
                                onBack = { navController.popBackStack() },
                                onNavigate = { destination ->
                                    when (destination) {
                                        is com.etrisad.zenith.ui.screens.search.SearchDestination.Route -> {
                                            navController.navigate(destination.route) {
                                                launchSingleTop = true
                                            }
                                        }
                                        is com.etrisad.zenith.ui.screens.search.SearchDestination.Tab -> {
                                            navController.navigate(destination.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                        com.etrisad.zenith.ui.screens.search.SearchDestination.Permissions -> {
                                            showPermissionSheet = true
                                        }
                                        com.etrisad.zenith.ui.screens.search.SearchDestination.GuidedPath -> {
                                            navController.popBackStack()
                                            showGuidedPathHub = true
                                        }
                                    }
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.LanguageSettings.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.LanguageSettingsScreen(
                                preferences = preferences,
                                preferencesRepository = userPreferencesRepository,
                                translationRepository = (context.applicationContext as com.etrisad.zenith.ZenithApplication).translationRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin,
                                onOpenTranslations = {
                                    navController.navigate(
                                        Screen.TranslationLanguages.createRoute(AppSharedTransition.ORIGIN_LANGUAGE_SETTINGS)
                                    )
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.TranslationLanguages.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        val translationRepository =
                            (context.applicationContext as com.etrisad.zenith.ZenithApplication).translationRepository
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.TranslationLanguageListScreen(
                                translationRepository = translationRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin,
                                onOpenLanguage = { locale ->
                                    navController.navigate(Screen.TranslationStrings.createRoute(locale))
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.TranslationStrings.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("locale") {
                                type = androidx.navigation.NavType.StringType
                            }
                        )
                    ) { backStackEntry ->
                        val locale = android.net.Uri.decode(
                            backStackEntry.arguments?.getString("locale").orEmpty()
                        )
                        val translationRepository =
                            (context.applicationContext as com.etrisad.zenith.ZenithApplication).translationRepository
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.TranslationStringListScreen(
                                locale = locale,
                                translationRepository = translationRepository,
                                innerPadding = innerPadding
                            )
                        }
                    }
                    composable(
                        route = Screen.AppCategories.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.AppCategoriesScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Bedtime.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            BedtimeScreen(bedtimeViewModel, innerPadding, sharedOrigin = sharedOrigin)
                        }
                    }
                    composable(
                        route = Screen.Alarm.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            AlarmScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                onBack = { navController.popBackStack() },
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.GracePeriod.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            GracePeriodScreen(gracePeriodViewModel, innerPadding, sharedOrigin = sharedOrigin)
                        }
                    }
                    composable(
                        route = Screen.EyeCare.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            EyeCareScreen(
                                preferences = preferences,
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.ReelsShield.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.ReelsShieldScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.RedirectShield.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.RedirectShieldScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Lockdown.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            LockdownSettings(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.TamperProtection.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            TamperProtectionSettings(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Pomodoro.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            PomodoroScreen(
                                viewModel = PomodoroViewModel,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Profile.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            ProfileScreen(
                                profileViewModel = profileViewModel,
                                homeViewModel = homeViewModel,
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin,
                                onAppClick = { target ->
                                    navController.navigate(
                                        Screen.AppDetail.createRoute(
                                            packageName = target.packageName,
                                            sharedOrigin = target.sharedOrigin,
                                            appName = target.appName,
                                            streak = target.streak
                                        )
                                    )
                                },
                                onSeeAllAchievements = {
                                    navController.navigate(
                                        Screen.Achievements.createRoute(
                                            sharedOrigin = AppSharedTransition.ORIGIN_PROFILE_ACHIEVEMENTS
                                        )
                                    )
                                },
                                onOpenLevel = {
                                    navController.navigate(Screen.Level.route)
                                },
                                onOpenRecap = {
                                    navController.navigate(
                                        Screen.Recap.createRoute(
                                            sharedOrigin = AppSharedTransition.ORIGIN_PROFILE_RECAP
                                        )
                                    )
                                },
                                onOpenGuidedPathHub = {
                                    showGuidedPathHub = true
                                }
                            )
                        }
                    }
                    composable(Screen.Level.route) {
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            LevelScreen(
                                profileViewModel = profileViewModel,
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding
                            )
                        }
                    }
                    composable(
                        route = Screen.Achievements.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("highlightId") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val highlightId = backStackEntry.arguments?.getString("highlightId")
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            AchievementsScreen(
                                profileViewModel = profileViewModel,
                                innerPadding = innerPadding,
                                highlightAchievementId = highlightId,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.PausePoint.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            PausePointScreen(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                onTaskTypeClick = { taskType ->
                                    navController.navigate(Screen.PausePointTypeSettings.createRoute(taskType.name))
                                },
                                onBack = { navController.popBackStack() },
                                backInterceptor = pausePointBackInterceptor,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.PausePointTypeSettings.route,
                        arguments = listOf(androidx.navigation.navArgument("type") {
                            type = androidx.navigation.NavType.StringType
                        })
                    ) { backStackEntry ->
                        val typeName = backStackEntry.arguments?.getString("type") ?: ""
                        val taskType = runCatching {
                            PausePointTaskType.valueOf(typeName)
                        }.getOrNull()
                        if (taskType != null) {
                            CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                                PausePointTypeSettingsScreen(
                                    taskType = taskType,
                                    preferences = preferences,
                                    innerPadding = innerPadding,
                                    preferencesRepository = userPreferencesRepository
                                )
                            }
                        } else {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        }
                    }
                    composable(
                        route = Screen.Recap.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
                        val recapViewModel: RecapViewModel =
                            androidx.lifecycle.viewmodel.compose.viewModel(
                                factory = RecapViewModelFactory(app, app.recapRepository)
                            )
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            RecapScreen(
                                viewModel = recapViewModel,
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.UsageStats.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        UsageStatsScreen(
                            viewModel = homeViewModel,
                            focusViewModel = focusViewModel,
                            userPreferencesRepository = userPreferencesRepository,
                            innerPadding = innerPadding,
                            showDatabaseIndicator = preferences.showDatabaseIndicator,
                            sharedOrigin = sharedOrigin,
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onCategoryClick = { category, origin ->
                                navController.navigate(
                                    Screen.CategoryDetail.createRoute(
                                        category = category.id,
                                        sharedOrigin = origin
                                    )
                                )
                            }
                        )
                        }
                    }
                    composable(Screen.DatabaseDebug.route) {
                        com.etrisad.zenith.ui.screens.settings.DatabaseDebugScreen(
                            viewModel = homeViewModel,
                            innerPadding = innerPadding,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.DataRepairment.route) {
                        com.etrisad.zenith.ui.screens.settings.DataRepairmentScreen(
                            viewModel = homeViewModel,
                            innerPadding = innerPadding
                        )
                    }
                    composable(Screen.FontTest.route) {
                        com.etrisad.zenith.ui.screens.home.FontTestScreen(
                            onBack = { navController.popBackStack() },
                            innerPadding = innerPadding
                        )
                    }
                    composable(
                        route = Screen.GSFlexCustomizer.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.GSFlexCustomizerScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.OverlayAppearance.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.OverlayAppearanceScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.LiquidGlassCustomizer.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.LiquidGlassCustomizerScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.HudAppearance.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.HudAppearanceScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(Screen.SystemUsageDebug.route) {
                        com.etrisad.zenith.ui.screens.settings.SystemUsageDebugScreen(
                            viewModel = homeViewModel,
                            innerPadding = innerPadding,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.ScreenTimeDebug.route) {
                        com.etrisad.zenith.ui.screens.settings.ScreenTimeDebugScreen(
                            innerPadding = innerPadding,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = Screen.AppDetail.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("packageName") {
                                type = androidx.navigation.NavType.StringType
                            },
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            androidx.navigation.navArgument("appName") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            androidx.navigation.navArgument("streak") {
                                type = androidx.navigation.NavType.IntType
                                defaultValue = 0
                            }
                        )
                    ) { backStackEntry ->
                        val packageName = backStackEntry.arguments?.getString("packageName") ?: ""
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        val initialAppName = backStackEntry.arguments?.getString("appName") ?: ""
                        val initialStreak = backStackEntry.arguments?.getInt("streak") ?: 0
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        com.etrisad.zenith.ui.screens.home.AppDetailScreen(
                            packageName = packageName,
                            initialAppName = initialAppName,
                            initialStreak = initialStreak,
                            sharedOrigin = sharedOrigin,
                            viewModel = homeViewModel,
                            userPreferencesRepository = userPreferencesRepository,
                            innerPadding = innerPadding,
                            onOpenCategoryDetails = { category ->
                                navController.navigate(
                                    Screen.CategoryDetail.createRoute(
                                        category = category.id,
                                        sharedOrigin = AppSharedTransition.ORIGIN_APP_DETAIL_CATEGORY
                                    )
                                )
                            },
                            onReOpen = {
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = packageName,
                                        sharedOrigin = sharedOrigin,
                                        appName = initialAppName,
                                        streak = initialStreak
                                    )
                                )
                            }
                        )
                        }
                    }
                    composable(
                        route = Screen.CategoryDetail.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("category") {
                                type = androidx.navigation.NavType.StringType
                            },
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val categoryId = backStackEntry.arguments?.getString("category") ?: ""
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.home.CategoryDetailScreen(
                                categoryId = categoryId,
                                sharedOrigin = sharedOrigin,
                                viewModel = homeViewModel,
                                userPreferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                onAppClick = { target ->
                                    navController.navigate(
                                        Screen.AppDetail.createRoute(
                                            packageName = target.packageName,
                                            sharedOrigin = target.sharedOrigin,
                                            appName = target.appName,
                                            streak = target.streak
                                        )
                                    )
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.SettingsCategory.route,
                        arguments = listOf(androidx.navigation.navArgument("category") {
                            type = androidx.navigation.NavType.StringType
                        })
                    ) { backStackEntry ->
                        val category = backStackEntry.arguments?.getString("category") ?: ""
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.SettingsCategoryScreen(
                                category = category,
                                preferencesRepository = userPreferencesRepository,
                                navController = navController,
                                innerPadding = innerPadding,
                                onOpenPermissions = { showPermissionSheet = true },
                                onTriggerOnboardingStats = { showOnboardingStatsSheet = true },
                                onTriggerOnboardingUpdate = { showOnboardingUpdateSheet = true },
                                onResetOnboardingGuide = {
                                    scope.launch { userPreferencesRepository.resetOnboardingGuide() }
                                    showGuideCard = true
                                    showGuideResumeCard = false
                                    Toast.makeText(context, "Guided Path reset", Toast.LENGTH_SHORT).show()
                                },
                                onTestAchievementBanner = {
                                    profileViewModel.testUnlockBanner()
                                    navController.navigate(Screen.Profile.createRoute())
                                },
                                performanceBackInterceptor = performanceBackInterceptor
                            )
                        }
                    }
                }

                if (!useNavigationRail) {
                    val showBottomBar =
                        !isDeepScreen &&
                            !(currentRoute == Screen.Home.route && homeCustomizeState.quickEditOpen)

                    val bottomBarOverlayMod = if (activeRouteTransition.usesContainerOverlay) {
                        Modifier.renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME)
                    } else {
                        Modifier
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showBottomBar,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(bottomBarOverlayMod),
                        enter = slideInVertically(initialOffsetY = { it }) + expandVertically(expandFrom = Alignment.Top),
                        exit = slideOutVertically(targetOffsetY = { it }) + shrinkVertically(shrinkTowards = Alignment.Top)
                    ) {
                        AnimatedContent(
                            targetState = preferences.floatingTabBarEnabled,
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                        scaleIn(initialScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                            scaleOut(targetScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                            },
                            label = "TabBarTransition"
                        ) { isFloating ->
                            if (isFloating) {
                                val currentDestination = navBackStackEntry?.destination
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 36.dp, start = 12.dp, end = 12.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    val navPillContent: @Composable RowScope.() -> Unit = {
                                        navItems.forEach { screen ->
                                            val selected = activeTabRoute == screen.route
                                            ShortNavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    if (currentDestination?.route != screen.route) {
                                                        navController.navigate(screen.route) {
                                                            popUpTo(navController.graph.findStartDestination().id) {
                                                                saveState = true
                                                            }
                                                            launchSingleTop = true
                                                            restoreState = true
                                                        }
                                                    }
                                                },
                                                icon = {
                                                    val extraHeight by animateDpAsState(
                                                        targetValue = if (selected) 16.dp else 0.dp,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessLow
                                                        ),
                                                        label = "indicatorHeight"
                                                    )
                                                    Box(
                                                        modifier = Modifier.height(26.dp + extraHeight),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        ZenithIcon(
                                                            symbol = screen.icon,
                                                            contentDescription = screen.title,
                                                            modifier = Modifier.size(26.dp),
                                                            filled = selected
                                                        )
                                                    }
                                                },
                                                label = {
                                                    androidx.compose.animation.AnimatedVisibility(
                                                        visible = selected,
                                                        enter = fadeIn() + slideInHorizontally(
                                                            initialOffsetX = { -15 },
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                                stiffness = Spring.StiffnessLow
                                                            )
                                                        ) + expandHorizontally(expandFrom = Alignment.Start),
                                                        exit = fadeOut() + slideOutHorizontally(
                                                            targetOffsetX = { -15 }) + shrinkHorizontally(
                                                            shrinkTowards = Alignment.Start
                                                        )
                                                    ) {
                                                        Text(
                                                            text = screen.title,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(start = 2.dp, end = 4.dp)
                                                        )
                                                    }
                                                },
                                                iconPosition = NavigationItemIconPosition.Start,
                                                colors = ShortNavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColorTopIconPosition = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColorStartIconPosition = MaterialTheme.colorScheme.onPrimary,
                                                    selectedIndicatorColor = if (liquidGlassEnabled) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    },
                                                    unselectedIconColor = if (liquidGlassEnabled) {
                                                        MaterialTheme.colorScheme.onSurface
                                                    } else {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    },
                                                    unselectedTextColor = Color.Transparent
                                                ),
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }

                                    if (liquidGlassEnabled) {
                                        Row(
                                            modifier = Modifier
                                                .zenithLiquidGlass(
                                                    shape = { RoundedCornerShape(100) },
                                                    refractionHeight = 20.dp,
                                                    refractionAmount = 28.dp
                                                )
                                                .animateContentSize()
                                                .height(68.dp)
                                                .padding(horizontal = 4.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            content = navPillContent
                                        )
                                    } else {
                                        HorizontalFloatingToolbar(
                                            expanded = true,
                                            modifier = Modifier
                                                .animateContentSize()
                                                .height(68.dp),
                                            shape = RoundedCornerShape(100),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                                                toolbarContainerColor = MaterialTheme.colorScheme.primaryContainer
                                            ),
                                            content = navPillContent
                                        )
                                    }
                                }
                            } else {
                                NavigationBar(
                                    modifier = Modifier.zenithLiquidGlass(
                                        shape = { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) },
                                        blurScale = 1.15f,
                                        refractionHeight = 16.dp,
                                        refractionAmount = 22.dp
                                    ),
                                    containerColor = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.surface
                                ) {
                                    navItems.forEach { screen ->
                                        val selected = activeTabRoute == screen.route
                                        NavigationBarItem(
                                            icon = {
                                                ZenithIcon(
                                                    symbol = screen.icon,
                                                    contentDescription = null,
                                                    filled = selected
                                                )
                                            },
                                            label = { Text(screen.title) },
                                            selected = selected,
                                            onClick = {
                                                if (currentDestination?.route != screen.route) {
                                                    navController.navigate(screen.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) {
                                                            saveState = true
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val guideHidesBanners = guideController.state !is GuideState.Idle &&
                    guideController.state !is GuideState.Dismissed
                if (!guideHidesBanners) {
                    GlobalAchievementBanners(
                        profileViewModel = profileViewModel,
                        navController = navController,
                        onOpenCenter = { showNotifCenter = true },
                        onOpenAchievement = { defId ->
                            navController.navigate(Screen.Achievements.createRoute(defId))
                        },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                OnboardingOverlayHost(
                    controller = guideController,
                    suspended = guideModalsVisible || permissionsMissing || preferences.isInLockdown(),
                    masterySummary = masterySummary,
                    questCompleted = questCompleted
                )

                if (showGuidedPathHub) {
                    com.etrisad.zenith.ui.onboarding.GuidedPathHubBottomSheet(
                        controller = guideController,
                        onDismiss = { showGuidedPathHub = false }
                    )
                }

                val cardMode = guideCardMode
                val overlayIdle = guideController.state is GuideState.Idle ||
                    guideController.state is GuideState.Dismissed
                var lastCardMode by remember { mutableStateOf(PathCardMode.INTRO) }
                LaunchedEffect(cardMode) { if (cardMode != null) lastCardMode = cardMode }
                GuidePathCardHost(
                    mode = lastCardMode,
                    visible = cardMode != null && currentRoute == Screen.Home.route &&
                        !guideModalsVisible && overlayIdle,
                    onPrimary = {
                        if (lastCardMode == PathCardMode.RESUME) guideController.resume()
                        else guideController.startFirstChapter()
                        showGuideCard = false
                        showGuideResumeCard = false
                    },
                    onDismiss = {
                        showGuideCard = false
                        showGuideResumeCard = false
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 100.dp)
                )

                CrashSafetyOverlay()
            }
        }
    }
    }
    run {
        val centerPending by profileViewModel.pendingBanners.collectAsState()
        val centerProfile by profileViewModel.uiState.collectAsState()
        NotificationCenterSheet(
            visible = showNotifCenter,
            pending = centerPending,
            achievements = centerProfile.achievements,
            onOpenPending = { event ->
                profileViewModel.consumeBanner(event.key)
                showNotifCenter = false
                val defId = when (event) {
                    is ProfileBannerEvent.Unlock -> event.defId
                    is ProfileBannerEvent.Progress -> event.defId
                }
                navController.navigate(Screen.Achievements.createRoute(defId))
            },
                            onDismissOne = { profileViewModel.consumeBanner(it) },
                            onClearAll = { profileViewModel.clearAllBanners() },
                            onOpenRecent = {
                                showNotifCenter = false
                                navController.navigate(Screen.Achievements.createRoute())
                            },
            onDismiss = { showNotifCenter = false }
        )
    }
        }
    }
    }
}

@Composable
private fun NotificationCenterSheet(
    visible: Boolean,
    pending: List<ProfileBannerEvent>,
    achievements: List<AchievementState>,
    onOpenPending: (ProfileBannerEvent) -> Unit,
    onDismissOne: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenRecent: () -> Unit,
    onDismiss: () -> Unit
) {
    val recent = remember(achievements, pending) {
        val pendingKeys = pending.mapNotNull { event ->
            (event as? ProfileBannerEvent.Unlock)?.let { it.defId to it.tierValue }
        }.toSet()
        achievements.flatMap { state ->
            state.unlockedDates.mapNotNull { (key, date) ->
                if (state.def.id to key in pendingKeys) null
                else {
                    val level = levelForHistoryKey(state.def, key)
                    if (level < 1) null else Triple(state.def, level, date)
                }
            }
        }.sortedByDescending { it.third }.take(8)
    }
    TopSheet(
        visible = visible,
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onClearAll,
                    enabled = pending.isNotEmpty()
                ) { Text("Clear all") }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "New",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (pending.isEmpty()) {
                Text(
                    text = "You're all caught up",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    pending.forEachIndexed { index, event ->
                        val def = achievements.find {
                            it.def.id == when (event) {
                                is ProfileBannerEvent.Unlock -> event.defId
                                is ProfileBannerEvent.Progress -> event.defId
                            }
                        }?.def
                        val (title, subtitle) = when (event) {
                            is ProfileBannerEvent.Unlock -> {
                                val name = def?.let { tierDisplayName(it, event.tierLevel) }
                                    ?: "Achievement unlocked"
                                name to "Achievement unlocked - ${prettyProfileDate(event.date)}"
                            }
                            is ProfileBannerEvent.Progress -> {
                                val level = def?.let { tierCountFor(it, event.after) } ?: 0
                                val name = def?.let { tierDisplayName(it, level) } ?: "Progress"
                                name to "${formatProgressNumber(event.defId, event.before)} → ${
                                    formatProgressNumber(event.defId, event.after)
                                }"
                            }
                        }
                        Card(
                            onClick = { onOpenPending(event) },
                            shape = notifGroupShape(index, pending.size),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = def?.icon ?: ZenithIcons.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onDismissOne(event.key) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Earlier",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (recent.isEmpty()) {
                Text(
                    text = "No earlier notifications",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    recent.forEachIndexed { index, (def, level, date) ->
                        Card(
                            onClick = onOpenRecent,
                            shape = notifGroupShape(index, recent.size),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = def.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = tierDisplayName(def, level),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                Text(
                                    text = prettyProfileDate(date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                )
            }
        }
    }
}

@Composable
private fun notifGroupShape(index: Int, total: Int): Shape {
    val (tlT, trT, blT, brT) = when {
        total <= 1 -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
        index == 0 -> listOf(24.dp, 24.dp, 8.dp, 8.dp)
        index == total - 1 -> listOf(8.dp, 8.dp, 24.dp, 24.dp)
        else -> listOf(8.dp, 8.dp, 8.dp, 8.dp)
    }
    val tl by animateDpAsState(tlT, animationSpec = tween(260), label = "notifTl")
    val tr by animateDpAsState(trT, animationSpec = tween(260), label = "notifTr")
    val bl by animateDpAsState(blT, animationSpec = tween(260), label = "notifBl")
    val br by animateDpAsState(brT, animationSpec = tween(260), label = "notifBr")
    return RoundedCornerShape(topStart = tl, topEnd = tr, bottomStart = bl, bottomEnd = br)
}

@Composable
private fun GlobalAchievementBanners(
    profileViewModel: ProfileViewModel,
    navController: androidx.navigation.NavController,
    onOpenCenter: () -> Unit,
    onOpenAchievement: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pendingBanners by profileViewModel.pendingBanners.collectAsState()
    val profileUiState by profileViewModel.uiState.collectAsState()
    val currentBanner = pendingBanners.firstOrNull()
    var bannerDrag by remember { mutableFloatStateOf(0f) }
    var bannerReleased by remember { mutableStateOf(true) }
    val bannerDensity = LocalDensity.current
    val bannerFollowOffset by animateFloatAsState(
        targetValue = if (bannerReleased) 0f else bannerDrag,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "BannerDragFollow"
    )
    LaunchedEffect(currentBanner) {
        if (currentBanner != null) {
            val isFull = (currentBanner as? ProfileBannerEvent.Progress)?.let { banner ->
                val def = profileUiState.achievements.find { it.def.id == banner.defId }?.def
                def == null || nextThresholdFor(def, banner.after) == null
            } ?: false
            delay(
                if (currentBanner is ProfileBannerEvent.Progress) {
                    if (isFull) 5000L else 3200L
                } else 4500L
            )
            profileViewModel.consumeBanner(currentBanner.key)
        }
    }
    AnimatedContent(
        targetState = currentBanner,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 72.dp, start = 16.dp, end = 16.dp)
            .offset { IntOffset(0, bannerFollowOffset.roundToInt()) }
            .draggable(
                state = rememberDraggableState {
                    bannerReleased = false
                    bannerDrag += it
                },
                orientation = Orientation.Vertical,
                onDragStopped = {
                    val threshold = with(bannerDensity) { 56.dp.toPx() }
                    when {
                        bannerDrag > threshold -> onOpenCenter()
                        bannerDrag < -threshold -> profileViewModel.clearAllBanners()
                    }
                    bannerDrag = 0f
                    bannerReleased = true
                }
            ),
        transitionSpec = {
            val slideBouncy = spring<IntOffset>(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
            val fade = spring<Float>(stiffness = Spring.StiffnessMediumLow)
            if (targetState != null) {
                (slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = slideBouncy
                ) + fadeIn(animationSpec = fade) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )).togetherWith(
                    slideOutVertically(
                        targetOffsetY = { -it },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(animationSpec = fade)
                )
            } else {
                (fadeIn(animationSpec = fade) + scaleIn(initialScale = 0.92f)).togetherWith(
                    slideOutVertically(
                        targetOffsetY = { -it },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(animationSpec = fade)
                )
            }.apply { targetContentZIndex = if (targetState != null) 1f else 0f }
        },
        label = "AchievementBannerSwap"
    ) { banner ->
        if (banner == null) {
            Box(Modifier.fillMaxWidth())
        } else {
            val defId = when (banner) {
                is ProfileBannerEvent.Unlock -> banner.defId
                is ProfileBannerEvent.Progress -> banner.defId
            }
            val bannerState = remember(banner, profileUiState.achievements) {
                profileUiState.achievements.find { it.def.id == defId }
            }
            when (banner) {
                is ProfileBannerEvent.Unlock -> {
                    AchievementUnlockBanner(
                        unlock = PendingUnlock(
                            banner.defId, banner.tierLevel, banner.tierValue,
                            banner.date, banner.prevLevel
                        ),
                        state = bannerState,
                        onOpen = {
                            profileViewModel.consumeBanner(banner.key)
                            onOpenAchievement(banner.defId)
                        },
                        onDismiss = { profileViewModel.consumeBanner(banner.key) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ProfileBannerEvent.Progress -> {
                    val def = bannerState?.def
                    val levelBefore = def?.let { tierCountFor(it, banner.before) } ?: 0
                    val levelAfter = def?.let { tierCountFor(it, banner.after) } ?: 0
                    val isFull: Boolean
                    val beforeFraction: Float
                    val afterFraction: Float
                    val progressTitle: String
                    val tierSymbols: List<MaterialSymbol>
                    if (def != null && levelAfter > levelBefore) {
                        val req = requiredFor(def, levelAfter).coerceAtLeast(1L)
                        beforeFraction = (banner.before.toFloat() / req).coerceIn(0f, 1f)
                        afterFraction = 1f
                        progressTitle = tierDisplayName(def, levelAfter)
                        tierSymbols = tierIconsForLevel(levelAfter)
                        isFull = true
                    } else {
                        progressTitle = def?.let { tierDisplayName(it, levelAfter) } ?: "Progress"
                        val nextReq = def?.let { nextThresholdFor(it, banner.after) }?.required
                        beforeFraction = if (nextReq != null && nextReq > 0) (banner.before.toFloat() / nextReq).coerceIn(0f, 1f) else 1f
                        afterFraction = if (nextReq != null && nextReq > 0) (banner.after.toFloat() / nextReq).coerceIn(0f, 1f) else 1f
                        tierSymbols = emptyList()
                        isFull = false
                    }
                    AchievementProgressBanner(
                        title = progressTitle,
                        icon = bannerState?.def?.icon ?: ZenithIcons.EmojiEvents,
                        beforeLabel = formatProgressNumber(banner.defId, banner.before),
                        afterLabel = formatProgressNumber(banner.defId, banner.after),
                        beforeFraction = beforeFraction,
                        afterFraction = afterFraction,
                        isFull = isFull,
                        tierSymbols = tierSymbols,
                        onOpen = {
                            profileViewModel.consumeBanner(banner.key)
                            onOpenAchievement(banner.defId)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = {
            val thumbSize by animateDpAsState(
                targetValue = if (checked) 28.dp else 24.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "thumb_size"
            )
            val iconColor by animateColorAsState(
                targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "switch_icon_color"
            )
            Box(
                modifier = Modifier.size(thumbSize),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = checked,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow)))
                            .togetherWith(
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleOut(targetScale = 0.5f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                            )
                    },
                    label = "switch_icon_anim"
                ) { isChecked ->
                    ZenithIcon(
                        symbol = if (isChecked) ZenithIcons.Check else ZenithIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(if (isChecked) 18.dp else 16.dp),
                        tint = iconColor
                    )
                }
            }
        }
    )
}

@Composable
private fun GuidePathCardHost(
    mode: com.etrisad.zenith.ui.onboarding.PathCardMode,
    visible: Boolean,
    onPrimary: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) +
            slideInVertically(animationSpec = tween(320)) { height -> height / 3 },
        exit = fadeOut(tween(140)) +
            slideOutVertically(animationSpec = tween(180)) { height -> height / 4 },
        modifier = modifier
    ) {
        com.etrisad.zenith.ui.onboarding.OnboardingPathCard(
            mode = mode,
            onPrimary = onPrimary,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun FloatingSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 68.dp
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "FloatingSearchScale"
    )

    val baseCornerRadius = if (size >= 60.dp) 20.dp else 16.dp
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) (baseCornerRadius - 4.dp) else baseCornerRadius,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "FloatingSearchCorner"
    )

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val buttonShape = RoundedCornerShape(cornerRadius)

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(size)
            .then(
                if (liquidGlassEnabled) {
                    Modifier.zenithLiquidGlass(
                        shape = { buttonShape },
                        refractionHeight = 16.dp,
                        refractionAmount = 24.dp,
                        surfaceTint = MaterialTheme.colorScheme.tertiaryContainer.copy(
                            alpha = if (isDark) 0.40f else 0.52f
                        ),
                        layerBlock = {
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                } else {
                    Modifier.scale(scale)
                }
            ),
        shape = buttonShape,
        color = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ZenithIcon(
                symbol = ZenithIcons.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
