package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.config.UpdateConfig
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.PerformanceConfig
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.detectPreset
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.ui.components.ActiveRouteTransition
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.floatingSearchPillSharedKey
import com.etrisad.zenith.ui.components.settingsCategoryContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.LocalZenithBackdrop
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.etrisad.zenith.util.DiagnosticReportUtils
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun SettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    navController: NavController,
    onOpenPermissions: () -> Unit,
    permissionsMissing: Boolean = false,
    onOpenGuidedPath: () -> Unit = {},
    showFloatingSearchPill: Boolean = false,
    onOpenSearch: () -> Unit = {}
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as ZenithApplication
    
    val updateManager = remember { GitHubUpdateManager(context) }
    var checkingForUpdate by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showChangelogSheet by remember { mutableStateOf(false) }
    var showMajorChangelogSheet by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var allReleases by remember { mutableStateOf<List<GitHubRelease>>(emptyList()) }
    var majorReleases by remember { mutableStateOf<List<GitHubRelease>>(emptyList()) }
    var showWhitelistSheet by remember { mutableStateOf(false) }
    var showAppExclusionsSheet by remember { mutableStateOf(false) }
    var showDiagnosticSheet by remember { mutableStateOf(false) }
    var diagnosticTargetUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var diagnosticDisplayName by remember { mutableStateOf<String?>(null) }
    var diagnosticExporting by remember { mutableStateOf(false) }
    var diagnosticError by remember { mutableStateOf<String?>(null) }
    var diagnosticSuccess by remember { mutableStateOf(false) }
    var diagnosticUnderstood by remember { mutableStateOf(false) }

    val diagnosticFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            uri?.let {
                diagnosticTargetUri = it
                diagnosticDisplayName = DiagnosticReportUtils.getDisplayName(context, it) ?: "diagnostic.zip"
                diagnosticError = null
                diagnosticSuccess = false
            }
        }
    )

    LaunchedEffect(Unit) {
        if (BuildConfig.SHOW_UPDATES && preferences.checkUpdateOnStart) {
            coroutineScope.launch {
                when (val result = updateManager.checkForUpdates()) {
                    is GitHubUpdateManager.UpdateResult.NewUpdate -> {
                        latestRelease = result.release
                    }
                    else -> {}
                }
            }
        }
    }

    val onCheckForUpdate: () -> Unit = {
        if (BuildConfig.SHOW_UPDATES && !checkingForUpdate) {
            coroutineScope.launch {
                checkingForUpdate = true
                when (val result = updateManager.checkForUpdates()) {
                    is GitHubUpdateManager.UpdateResult.NewUpdate -> {
                        latestRelease = result.release
                        showUpdateSheet = true
                    }
                    is GitHubUpdateManager.UpdateResult.NoUpdate -> {
                        Toast.makeText(context, strings.t(com.etrisad.zenith.i18n.StringKey.Hub.upToDate), Toast.LENGTH_SHORT).show()
                    }
                    is GitHubUpdateManager.UpdateResult.Error -> {
                        Toast.makeText(
                            context,
                            strings.t(com.etrisad.zenith.i18n.StringKey.Hub.updateFailed, result.message),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                checkingForUpdate = false
            }
        }
    }

    val onViewChangelog: () -> Unit = {
        if (BuildConfig.SHOW_UPDATES) {
            coroutineScope.launch {
                val releases = updateManager.fetchAllReleases()
                if (releases != null) {
                    allReleases = releases
                    showChangelogSheet = true
                } else {
                    Toast.makeText(context, strings.t(com.etrisad.zenith.i18n.StringKey.Hub.changelogFailed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val onViewMajorChangelog: () -> Unit = {
        if (BuildConfig.SHOW_UPDATES) {
            coroutineScope.launch {
                val releases = updateManager.fetchAllReleases()
                val filtered = releases?.filter { 
                    it.tagName.removePrefix("v").startsWith("1.6") 
                } ?: emptyList()

                majorReleases = if (filtered.isNotEmpty()) {
                    filtered
                } else {
                    UpdateConfig.FALLBACK_MAJOR_RELEASES
                }
                showMajorChangelogSheet = true
            }
        }
    }

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val isSharedSearchActive = AppSharedTransition.activeRouteTransition is ActiveRouteTransition.SearchBar
    val settingsBgColor = MaterialTheme.colorScheme.background
    val settingsBackdrop = rememberLayerBackdrop {
        drawRect(settingsBgColor)
        drawContent()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (liquidGlassEnabled && !isSharedSearchActive) Modifier.layerBackdrop(settingsBackdrop) else Modifier)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + if (preferences.floatingTabBarEnabled) 156.dp else 100.dp
            )
        ) {
            item {
                FeaturedCarousel(
                    updateAvailable = latestRelease,
                    onUpdateClick = { showUpdateSheet = true },
                    onNavigate = { route ->
                        if (route == Screen.Focus.route || route == Screen.Home.route) {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        } else {
                            navController.navigate(route)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                GeneralSettings(
                    onOpenGuidedPath = onOpenGuidedPath,
                    preferences = preferences,
                    onSetTarget = { mins -> coroutineScope.launch { preferencesRepository.setScreenTimeTarget(mins) } },
                    onSetBlockAppsOnTargetReached = { enabled -> coroutineScope.launch { preferencesRepository.setBlockAppsOnTargetReached(enabled) } },
                    onSetEmergencyRecharge = { mins -> coroutineScope.launch { preferencesRepository.setEmergencyRechargeDuration(mins) } },
                    onSetDelayAppDuration = { secs -> coroutineScope.launch { preferencesRepository.setDelayAppDuration(secs) } },
                    onSetDayStartTime = { hour, minute -> coroutineScope.launch { preferencesRepository.setDayStartTime(hour, minute) } },
                    onSetBlockingMode = { mode -> coroutineScope.launch { preferencesRepository.setBlockingMode(mode) } },
                    onShowWhitelistSheetChange = { showWhitelistSheet = it },
                    onShowAppExclusionsSheetChange = { showAppExclusionsSheet = it },
                    onOpenPermissions = onOpenPermissions,
                    permissionsMissing = permissionsMissing
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.categories))

                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.protection),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.protectionSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("protection")) },
                    icon = ZenithIcons.Shield,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("protection") }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.focusTracking),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.focusTrackingSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("focus_tracking")) },
                    icon = ZenithIcons.AutoFixHigh,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("focus_tracking") }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.notificationsOverlays),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.notificationsOverlaysSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("notifications_overlays")) },
                    icon = ZenithIcons.NotificationsActive,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("notifications_overlays") }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.appearance),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.appearanceSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Appearance")) },
                    icon = ZenithIcons.Palette,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("appearance") }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                val perfPreset = preferences.buildPerformanceConfig().detectPreset()
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.performance),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.performanceSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Performance")) },
                    icon = ZenithIcons.Timer,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("performance") },
                    badge = {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = perfPreset.labelRes,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.privacy),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.privacySummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Privacy")) },
                    icon = ZenithIcons.Security,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("privacy") }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.data),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.dataSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Data Management")) },
                    icon = ZenithIcons.Storage,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("data management") }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.experimental),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.experimentalSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("experimental")) },
                    icon = ZenithIcons.Science,
                    shape = RoundedCornerShape(
                        topStart = 8.dp, topEnd = 8.dp,
                        bottomStart = if (preferences.developerModeEnabled) 8.dp else 24.dp,
                        bottomEnd = if (preferences.developerModeEnabled) 8.dp else 24.dp
                    ),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("experimental") },
                    badge = {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "BETA",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )

                if (preferences.developerModeEnabled) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsActionItem(
                        title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.developer),
                        summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.developerSummary),
                        onClick = { navController.navigate(Screen.SettingsCategory.createRoute("developer")) },
                        icon = ZenithIcons.Build,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                        containerSharedKey = remember { settingsCategoryContainerSharedKey("developer") }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                AboutSettings(
                    developerModeEnabled = preferences.developerModeEnabled,
                    onDeveloperModeChange = { enabled -> coroutineScope.launch { preferencesRepository.setDeveloperModeEnabled(enabled) } },
                    checkUpdateOnStart = preferences.checkUpdateOnStart,
                    onCheckUpdateOnStartChange = { enabled -> coroutineScope.launch { preferencesRepository.setCheckUpdateOnStart(enabled) } },
                    isCheckingForUpdate = checkingForUpdate,
                    onCheckForUpdate = onCheckForUpdate,
                    onViewChangelog = onViewChangelog,
                    onViewMajorChangelog = onViewMajorChangelog,
                    onExportDiagnostics = {
                        diagnosticError = null
                        diagnosticSuccess = false
                        diagnosticExporting = false
                        showDiagnosticSheet = true
                    },
                    onHelpTranslate = {
                        navController.navigate(
                            Screen.LanguageSettings.createRoute(
                                com.etrisad.zenith.ui.components.AppSharedTransition.ORIGIN_SETTINGS_ABOUT
                            )
                        )
                    }
                )
            }
        }

        if (showFloatingSearchPill) {
            CompositionLocalProvider(
                LocalZenithBackdrop provides if (liquidGlassEnabled) settingsBackdrop else null
            ) {
                SettingsFloatingSearchPill(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 114.dp)
                )
            }
        }
    }

    if (showMajorChangelogSheet && majorReleases.isNotEmpty()) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        com.etrisad.zenith.ui.components.ChangelogBottomSheet(
            releases = majorReleases,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            title = UpdateConfig.CHANGELOG_TITLE,
            subtitle = "Updates & Improvements in v1.6",
            onDismiss = { showMajorChangelogSheet = false }
        )
    }

    if (showUpdateSheet && latestRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        com.etrisad.zenith.ui.components.UpdateBottomSheet(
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

    if (showChangelogSheet && allReleases.isNotEmpty()) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        com.etrisad.zenith.ui.components.ChangelogBottomSheet(
            releases = allReleases,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            title = "Changelog History",
            subtitle = "All release versions and updates",
            onDismiss = { showChangelogSheet = false }
        )
    }

    if (showWhitelistSheet) {
        val isBlacklist = preferences.blockingMode == BlockingMode.BLACKLIST
        WhitelistBottomSheet(
            initialWhitelisted = if (isBlacklist) preferences.blacklistedPackages else preferences.whitelistedPackages,
            title = if (isBlacklist) "Blocked Apps" else "Bypass Restrictions",
            subtitle = if (isBlacklist) "Only these apps can be interrupted by shields, goals, schedules, Pomodoro and the Mindful Gateway. Everything else stays allowed."
                       else "Still tracked in stats, but skips schedules, shields, and goals.",
            autoSelectSystemApps = !isBlacklist,
            onDismiss = { showWhitelistSheet = false },
            onSave = { packages ->
                coroutineScope.launch {
                    if (isBlacklist) preferencesRepository.setBlacklistedPackages(packages)
                    else preferencesRepository.setWhitelistedPackages(packages)
                }
                showWhitelistSheet = false
            }
        )
    }

    if (showAppExclusionsSheet) {
        AppExclusionsBottomSheet(
            initialPrivateApps = preferences.privatePackages,
            initialUsageOnlyApps = preferences.excludedFromTrackingPackages,
            onDismiss = { showAppExclusionsSheet = false },
            onSave = { privateApps, usageOnlyApps ->
                applyAppExclusions(
                    privateApps = privateApps,
                    usageOnlyApps = usageOnlyApps,
                    preferencesRepository = preferencesRepository,
                    shieldRepository = app.shieldRepository,
                    scope = coroutineScope,
                    context = app
                )
                showAppExclusionsSheet = false
            }
        )
    }

    if (showDiagnosticSheet) {
        DiagnosticExportBottomSheet(
            targetDisplayName = diagnosticDisplayName,
            isExporting = diagnosticExporting,
            exportError = diagnosticError,
            exportSuccess = diagnosticSuccess,
            understandChecked = diagnosticUnderstood,
            onUnderstandChange = { diagnosticUnderstood = it },
            onPickFile = { diagnosticFileLauncher.launch(DiagnosticReportUtils.defaultFileName()) },
            onExport = {
                val target = diagnosticTargetUri ?: return@DiagnosticExportBottomSheet
                if (diagnosticExporting || !diagnosticUnderstood) return@DiagnosticExportBottomSheet
                coroutineScope.launch {
                    diagnosticExporting = true
                    diagnosticError = null
                    try {
                        val prefs = preferencesRepository.userPreferencesFlow.first()
                        DiagnosticReportUtils.export(context, target, prefs, userConfirmed = diagnosticUnderstood)
                            .onSuccess {
                                diagnosticExporting = false
                                diagnosticSuccess = true
                            }
                            .onFailure { e ->
                                diagnosticExporting = false
                                diagnosticError = e.message ?: "Export failed"
                                Toast.makeText(context, "Export failed. Please try again.", Toast.LENGTH_LONG).show()
                            }
                    } catch (e: Exception) {
                        diagnosticExporting = false
                        diagnosticError = e.message ?: "Export failed"
                    }
                }
            },
            onOpenGitHub = {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(DiagnosticReportUtils.GITHUB_ISSUES_URL)
                )
                context.startActivity(intent)
            },
            onDismiss = {
                if (!diagnosticExporting) showDiagnosticSheet = false
            }
        )
    }
}

@Composable
private fun SettingsFloatingSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "FloatingSearchPillScale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "FloatingSearchPillCorner"
    )

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isSharedSearchActive = AppSharedTransition.activeRouteTransition is ActiveRouteTransition.SearchBar
    val useGlassSurface = liquidGlassEnabled && !isSharedSearchActive
    val pillShape = RoundedCornerShape(cornerRadius)
    val sharedClipShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .height(44.dp)
            .appSharedBounds(
                key = floatingSearchPillSharedKey(),
                zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit,
                clipShape = sharedClipShape,
                boundsTransform = AppSharedTransition.searchBarBoundsTransform
            ),
        propagateMinConstraints = true
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxHeight()
                .then(
                    if (useGlassSurface) {
                        Modifier.zenithLiquidGlass(
                            shape = { pillShape },
                            refractionHeight = 14.dp,
                            refractionAmount = 20.dp,
                            surfaceTint = MaterialTheme.colorScheme.tertiaryContainer.copy(
                                alpha = if (isDark) 0.40f else 0.52f
                            ),
                            layerBlock = {
                                scaleX = scale
                                scaleY = scale
                            }
                        )
                    } else if (isSharedSearchActive) {
                        Modifier
                    } else {
                        Modifier.scale(scale)
                    }
                ),
            shape = if (isSharedSearchActive) sharedClipShape else pillShape,
            color = if (useGlassSurface) Color.Transparent else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.sharedSkipToLookaheadSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Screen.Search.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
