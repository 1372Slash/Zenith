package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.PerformanceConfig
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.detectPreset
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.util.DiagnosticReportUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    navController: NavController,
    onOpenPermissions: () -> Unit,
    permissionsMissing: Boolean = false,
    onOpenGuidedPath: () -> Unit = {}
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
        if (preferences.checkUpdateOnStart) {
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
        if (!checkingForUpdate) {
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
                    listOf(
                        GitHubRelease(
                            tagName = "v1.6.4",
                            name = "Zenith v1.6.4 - Gleam Update",
                            body = "# Zenith v1.6.4\n[QOL]\n## What's New\n* ✨ Added Gleam major update badge and interactive changelog viewer in About.\n* 🎨 Enhanced image rendering inside changelog dialogs and bottom sheets.\n* 🚀 Improved Guided Path onboarding animations.",
                            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.4",
                            publishedAt = "2026-11-01T00:00:00Z",
                            assets = emptyList()
                        ),
                        GitHubRelease(
                            tagName = "v1.6.3.1",
                            name = "Zenith v1.6.3.1",
                            body = "# Zenith v1.6.3.1\n[Bug Fixes]\n* 🐛 Bug fixes and stability improvements.",
                            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.3.1",
                            publishedAt = "2026-11-01T00:00:00Z",
                            assets = emptyList()
                        ),
                        GitHubRelease(
                            tagName = "v1.6.3",
                            name = "Zenith v1.6.3",
                            body = "# Zenith v1.6.3\n[Performances]\n* 🚀 Performance optimizations and dependency updates.",
                            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.3",
                            publishedAt = "2026-10-28T00:00:00Z",
                            assets = emptyList()
                        )
                    )
                }
                showMajorChangelogSheet = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 100.dp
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
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.features),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.featuresSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Features")) },
                    icon = Icons.Outlined.AutoFixHigh,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.appearance),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.appearanceSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Appearance")) },
                    icon = Icons.Outlined.Palette,
                    shape = RoundedCornerShape(8.dp)
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                val perfPreset = preferences.buildPerformanceConfig().detectPreset()
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.performance),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.performanceSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Performance")) },
                    icon = Icons.Outlined.Timer,
                    shape = RoundedCornerShape(8.dp),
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
                    icon = Icons.Outlined.Security,
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.data),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.dataSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Data Management")) },
                    icon = Icons.Outlined.Storage,
                    shape = RoundedCornerShape(
                        topStart = 8.dp, topEnd = 8.dp,
                        bottomStart = if (preferences.developerModeEnabled) 8.dp else 24.dp,
                        bottomEnd = if (preferences.developerModeEnabled) 8.dp else 24.dp
                    )
                )

                if (preferences.developerModeEnabled) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsActionItem(
                        title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.developer),
                        summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.developerSummary),
                        onClick = { navController.navigate(Screen.SettingsCategory.createRoute("developer")) },
                        icon = Icons.Outlined.Build,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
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
                    onHelpTranslate = { navController.navigate(Screen.LanguageSettings.route) }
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
            title = "Gleam Changelog",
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
                    scope = coroutineScope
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
