package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.screens.profile.levelForXp
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.AppPickerBottomSheet
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.overlay.InterceptBottomSheet
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun DeveloperSettings(
    preferences: UserPreferences,
    focusUiState: FocusUiState,
    onSearchQueryChange: (String) -> Unit,
    onShowDatabaseIndicatorChange: (Boolean) -> Unit,
    onSmartRepairOnRefreshChange: (Boolean) -> Unit,
    onNavigateToDatabaseDebug: () -> Unit,
    onNavigateToDataRepairment: () -> Unit,
    onTestGoalOverlay: () -> Unit,
    onTestUpdateSheet: () -> Unit,
    onTestWhatsNewSheet: () -> Unit = {},
    onNavigateToFontTest: () -> Unit,
    onNavigateToSystemUsageDebug: () -> Unit,
    onNavigateToScreenTimeDebug: () -> Unit = {},
    onTriggerOnboardingPermissions: () -> Unit,
    onTriggerOnboardingStats: () -> Unit,
    onTriggerOnboardingUpdate: () -> Unit,
    onResetOnboardingGuide: () -> Unit = {},
    onResetBedtimeStreak: () -> Unit,
    onResetStreakRecovery: () -> Unit,
    onUpdateAppStreak: (String, Int) -> Unit,
    onUpdateGlobalScreenTime: (Long) -> Unit,
    onUpdateAppScreenTime: (String, Long) -> Unit,
    onUpdateProfileLevel: (Int) -> Unit = {},
    onResetXpDebug: () -> Unit = {},
    onTestUsageGlimpse: () -> Unit,
    onTestGoalCallerDelayed: () -> Unit,
    onTestAlarmOverlay: () -> Unit,
    onTestAchievementBanner: () -> Unit = {},
    onShowDbLogViewer: () -> Unit = {},
    onShowOverlayLogViewer: () -> Unit = {},
    onSetRecapDebugForce: (Boolean) -> Unit = {},
    onResetRecapLastOpened: () -> Unit = {}
) {
    var showAppPickerForStreak by remember { mutableStateOf(false) }
    var showAppPickerForUsage by remember { mutableStateOf(false) }
    var showGlobalUsageDialog by remember { mutableStateOf(false) }
    var showProfileLevelDialog by remember { mutableStateOf(false) }

    var selectedAppInfo by remember { mutableStateOf<AppInfo?>(null) }
    var showStreakEditSheet by remember { mutableStateOf(false) }
    var showAppUsageEditSheet by remember { mutableStateOf(false) }
    var showBottomSheetTest by remember { mutableStateOf(false) }
    var bottomSheetExpandValue by remember { mutableFloatStateOf(0f) }
    var showTtsTestSheet by remember { mutableStateOf(false) }
    var triggerComposeCrash by remember { mutableStateOf(false) }
    if (triggerComposeCrash) {
        throw IllegalStateException("Zenith test crash (composition)")
    }

    if (preferences.developerModeEnabled) {
        Column {
            PreferenceCategory(title = "Database Editor")

            SettingsActionItem(
                title = "Edit App Streak",
                summary = "Manually override current streak for any shielded app",
                onClick = { showAppPickerForStreak = true },
                icon = ZenithIcons.TrendingUp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Edit Global Screen Time",
                summary = "Override total screen time for today",
                onClick = { showGlobalUsageDialog = true },
                icon = ZenithIcons.Public,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Edit App Screen Time",
                summary = "Override today's usage for a specific app",
                onClick = { showAppPickerForUsage = true },
                icon = ZenithIcons.Smartphone,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Edit Profile Level",
                summary = "Level ${levelForXp(preferences.userXpTotal)} (${preferences.userXpTotal} XP) - jump to any level; XP achievements stay frozen at pre-debug value",
                onClick = { showProfileLevelDialog = true },
                icon = ZenithIcons.EmojiEvents,
                shape = if (preferences.userXpDebugBase >= 0L) RoundedCornerShape(8.dp)
                else RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            if (preferences.userXpDebugBase >= 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "Reset XP Debug Override",
                    summary = "Restore pre-debug XP (${preferences.userXpDebugBase} XP) and drop the override",
                    onClick = onResetXpDebug,
                    icon = ZenithIcons.RestartAlt,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "Database & Data")

            SettingsToggle(
                title = "Database Source Indicator",
                description = "Show indicator for database records in usage graphs",
                checked = preferences.showDatabaseIndicator,
                onCheckedChange = onShowDatabaseIndicatorChange,
                icon = ZenithIcons.Storage,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = "Smart Repair on Refresh",
                description = "Enable resetCarryover() when pulling to refresh on dashboard",
                checked = preferences.smartRepairOnRefresh,
                onCheckedChange = onSmartRepairOnRefreshChange,
                icon = ZenithIcons.AutoFixHigh,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Database Records",
                summary = "View and manage all recorded usage data",
                onClick = onNavigateToDatabaseDebug,
                icon = ZenithIcons.SdStorage,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "View System Usage Fetch",
                summary = "View 1:1 usage history duplication from system only",
                onClick = onNavigateToSystemUsageDebug,
                icon = ZenithIcons.Analytics,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Usage Diagnostics",
                summary = "Inspect live events, DB, hourly data, and copy/share report",
                onClick = onNavigateToScreenTimeDebug,
                icon = ZenithIcons.Troubleshoot,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Data Repairment",
                summary = "Fix missing or incorrect usage history",
                onClick = onNavigateToDataRepairment,
                icon = ZenithIcons.Build,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "Logs")

            SettingsActionItem(
                title = "DB Log Viewer",
                summary = "View database and goal/shield operation logs in real-time",
                onClick = onShowDbLogViewer,
                icon = ZenithIcons.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Overlay Log Viewer",
                summary = "View overlay show/hide lifecycle and detection logs in real-time",
                onClick = onShowOverlayLogViewer,
                icon = ZenithIcons.Visibility,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "Onboarding Triggers")

            SettingsActionItem(
                title = "Trigger Permission Sheet",
                summary = "Open the initial permission onboarding sheet",
                onClick = onTriggerOnboardingPermissions,
                icon = ZenithIcons.AdminPanelSettings,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Reset & Trigger Stats Onboarding",
                summary = "Reset flag and show statistic experience choice",
                onClick = onTriggerOnboardingStats,
                icon = ZenithIcons.BarChart,
                shape = RoundedCornerShape(8.dp)
            )

            if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "Reset & Trigger Update Onboarding",
                    summary = "Reset flag and show update preference choice",
                    onClick = onTriggerOnboardingUpdate,
                    icon = ZenithIcons.Update,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Reset Guided Path",
                summary = "Clear chapter progress, badges and the guide version",
                onClick = onResetOnboardingGuide,
                icon = ZenithIcons.Explore,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Reset Bedtime Streak",
                summary = "Reset current and best bedtime streaks to 0",
                onClick = onResetBedtimeStreak,
                icon = ZenithIcons.Bedtime,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Run Streak Recovery",
                summary = "Manually verify and restore streaks from system history",
                onClick = onResetStreakRecovery,
                icon = ZenithIcons.RestartAlt,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "Recap & Story Testing")

            SettingsToggle(
                title = "Force Unlock Recap",
                description = "Bypass rules and force monthly/yearly recap to be unlocked and playable",
                checked = preferences.recapDebugForce,
                onCheckedChange = onSetRecapDebugForce,
                icon = ZenithIcons.LockOpen,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            val toastContext = LocalContext.current
            SettingsActionItem(
                title = "Reset Recap Last Opened",
                summary = "Clear last opened record so 'Your recap is here' banner appears on HomeScreen (last week test)",
                onClick = {
                    onResetRecapLastOpened()
                    Toast.makeText(toastContext, "Recap last opened reset", Toast.LENGTH_SHORT).show()
                },
                icon = ZenithIcons.Restore,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "UI & Functional Testing")

            SettingsActionItem(
                title = "Test Goal Overlay",
                summary = "Immediately trigger the full screen caller overlay",
                onClick = onTestGoalOverlay,
                icon = ZenithIcons.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Goal Caller (10 min)",
                summary = "Schedule a test goal caller alarm to fire after 10 minutes (tests screen-off behavior)",
                onClick = onTestGoalCallerDelayed,
                icon = ZenithIcons.Alarm,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Usage Glimpse",
                summary = "Show the 5-minute usage glimpse HUD immediately",
                onClick = onTestUsageGlimpse,
                icon = ZenithIcons.Visibility,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Achievement Banner",
                summary = "Queue a fake unlock and open Profile to see the in-app notification",
                onClick = onTestAchievementBanner,
                icon = ZenithIcons.EmojiEvents,
                shape = RoundedCornerShape(8.dp)
            )

            if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "Test Update Sheet",
                    summary = "Immediately trigger the new update bottom sheet",
                    onClick = onTestUpdateSheet,
                    icon = ZenithIcons.NewReleases,
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "Test What's New Sheet",
                    summary = "Preview the close-only What's New sheet shown after an app update",
                    onClick = onTestWhatsNewSheet,
                    icon = ZenithIcons.AutoAwesome,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Variable Font",
                summary = "Demo variable axes with Google Sans Flex",
                onClick = onNavigateToFontTest,
                icon = ZenithIcons.FontDownload,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Bottom Sheet Expand",
                summary = "Interactive test for InterceptBottomSheet expand behavior",
                onClick = { showBottomSheetTest = true },
                icon = ZenithIcons.OpenInFull,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test TTS",
                summary = "Test Text-to-Speech engine with custom text",
                onClick = { showTtsTestSheet = true },
                icon = ZenithIcons.VolumeUp,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            var showTestAlarmDialog by remember { mutableStateOf(false) }

            SettingsActionItem(
                title = "Test Alarm Overlay",
                summary = "Immediately trigger the alarm full screen overlay",
                onClick = { showTestAlarmDialog = true },
                icon = ZenithIcons.Alarm,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            if (showTestAlarmDialog) {
                TestAlarmBottomSheet(
                    onDismiss = { showTestAlarmDialog = false }
                )
            }

            if (showTtsTestSheet) {
                TtsTestBottomSheet(
                    onDismiss = { showTtsTestSheet = false }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            PreferenceCategory(title = "Crash & Safety")

            val crashContext = LocalContext.current
            SettingsActionItem(
                title = "Test Crash (Main Thread)",
                summary = "Throw an uncaught exception on the UI thread and open the crash screen",
                onClick = { throw RuntimeException("Zenith test crash (main thread)") },
                icon = ZenithIcons.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Crash (Background Thread)",
                summary = "Throw an uncaught exception on a worker thread and open the crash screen",
                onClick = {
                    Thread { throw RuntimeException("Zenith test crash (background thread)") }.start()
                },
                icon = ZenithIcons.BugReport,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Crash (Background, 5s)",
                summary = "Crashes 5 seconds after you leave the app; verifies the background notification fallback",
                onClick = {
                    Thread {
                        try {
                            Thread.sleep(5000)
                        } catch (_: InterruptedException) {
                        }
                        throw RuntimeException("Zenith test crash (delayed background)")
                    }.start()
                },
                icon = ZenithIcons.BugReport,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Test Crash (Composition)",
                summary = "Throw while this screen recomposes and open the crash screen",
                onClick = { triggerComposeCrash = true },
                icon = ZenithIcons.Warning,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Open Last Crash Report",
                summary = if (com.etrisad.zenith.crash.CrashStore.hasAnyCrash(crashContext)) {
                    "View the most recent crash caught by Zenith"
                } else {
                    "No crash has been caught yet"
                },
                onClick = {
                    crashContext.startActivity(
                        android.content.Intent(
                            crashContext,
                            com.etrisad.zenith.crash.CrashActivity::class.java
                        )
                    )
                },
                icon = ZenithIcons.ReportProblem,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "Restart in Safe Mode",
                summary = "Bootstrap without loading user data; useful when the app keeps crashing",
                onClick = {
                    com.etrisad.zenith.crash.SafeMode.setEnabled(crashContext, true)
                    com.etrisad.zenith.crash.SafeMode.restartApp(crashContext)
                },
                icon = ZenithIcons.HealthAndSafety,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showBottomSheetTest) {
        var showContentB by remember { mutableStateOf(false) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenHeightDp = with(density) {
            androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
        }
        val contentHeight = screenHeightDp * (0.3f + bottomSheetExpandValue * 0.6f)

        Dialog(
            onDismissRequest = { showBottomSheetTest = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            Box(Modifier.fillMaxSize()) {
                InterceptBottomSheet(
                    visible = true,
                    backgroundAlpha = 0.6f,
                    isLandscape = false,
                    showBedtimePill = false,
                    contentKey = showContentB
                ) { key ->
                    Column(
                        modifier = Modifier
                            .height(contentHeight)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (key == true) {
                            ZenithIcon(
                                symbol = ZenithIcons.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "Content B, Shield",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "This demonstrates content transition.\nTap the button below to toggle.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ZenithIcon(
                                symbol = ZenithIcons.PauseCircle,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.tertiary
                            )

                            Text(
                                text = "Content A, Pause Point",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Slide to adjust height.\nBottom stays fixed, top expands.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Text(
                            text = "Height: ${(30 + bottomSheetExpandValue * 60).toInt()}% of screen",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Slider(
                            value = bottomSheetExpandValue,
                            onValueChange = { bottomSheetExpandValue = it },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { showContentB = !showContentB },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = if (key == true) "Show Content A" else "Show Content B",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { showBottomSheetTest = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Medium)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showAppPickerForStreak) {
        AppPickerBottomSheet(
            uiState = focusUiState.copy(selectedFocusType = FocusType.SHIELD),
            title = "Select App for Streak Edit",
            onDismiss = { showAppPickerForStreak = false },
            onAppSelected = {
                selectedAppInfo = it
                showAppPickerForStreak = false
                showStreakEditSheet = true
            },
            onSearchQueryChange = onSearchQueryChange
        )
    }

    if (showAppPickerForUsage) {
        AppPickerBottomSheet(
            uiState = focusUiState.copy(selectedFocusType = FocusType.SHIELD),
            title = "Select App for Usage Edit",
            onDismiss = { showAppPickerForUsage = false },
            onAppSelected = {
                selectedAppInfo = it
                showAppPickerForUsage = false
                showAppUsageEditSheet = true
            },
            onSearchQueryChange = onSearchQueryChange
        )
    }

    if (showStreakEditSheet && selectedAppInfo != null) {
        val shield = focusUiState.activeShields.find { it.packageName == selectedAppInfo!!.packageName }
            ?: focusUiState.activeGoals.find { it.packageName == selectedAppInfo!!.packageName }

        EditValueBottomSheet(
            title = "Edit Streak: ${selectedAppInfo!!.appName}",
            currentValueLabel = "Current Streak",
            currentValue = "${shield?.currentStreak ?: 0} days",
            inputValueLabel = "New Streak (days)",
            initialValue = shield?.currentStreak?.toString() ?: "0",
            onDismiss = { showStreakEditSheet = false },
            onConfirm = { newValue ->
                onUpdateAppStreak(selectedAppInfo!!.packageName, newValue.toIntOrNull() ?: 0)
                showStreakEditSheet = false
            }
        )
    }

    if (showGlobalUsageDialog) {
        val currentGlobalUsage = preferences.lastKnownDailyUsage

        EditValueBottomSheet(
            title = "Edit Global Screen Time",
            currentValueLabel = "Recorded Today",
            currentValue = formatMillis(currentGlobalUsage),
            inputValueLabel = "New Usage (minutes)",
            initialValue = (currentGlobalUsage / 60000).toString(),
            onDismiss = { showGlobalUsageDialog = false },
            onConfirm = { newValue ->
                val minutes = newValue.toLongOrNull() ?: 0L
                onUpdateGlobalScreenTime(minutes * 60 * 1000)
                showGlobalUsageDialog = false
            }
        )
    }

    if (showProfileLevelDialog) {
        val currentLevel = levelForXp(preferences.userXpTotal)
        EditValueBottomSheet(
            title = "Edit Profile Level",
            currentValueLabel = "Current",
            currentValue = "Level $currentLevel (${preferences.userXpTotal} XP)",
            inputValueLabel = "New Level",
            initialValue = currentLevel.toString(),
            onDismiss = { showProfileLevelDialog = false },
            onConfirm = { newValue ->
                onUpdateProfileLevel((newValue.toIntOrNull() ?: currentLevel).coerceAtLeast(1))
                showProfileLevelDialog = false
            }
        )
    }

    if (showAppUsageEditSheet && selectedAppInfo != null) {
        val context = LocalContext.current
        val usageStatsManager = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val dayStartHour = preferences.dayStartHour
        val dayStartMinute = preferences.dayStartMinute
        val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
            System.currentTimeMillis(),
            dayStartHour,
            dayStartMinute
        )
        val hasOverride = com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(selectedAppInfo!!.packageName, todayDateStr)
        val todayUsage = remember(selectedAppInfo, showAppUsageEditSheet, hasOverride) {
            ScreenUsageHelper.fetchDetailedUsageToday(
                usageStatsManager,
                dayStartHour = dayStartHour,
                dayStartMinute = dayStartMinute
            ).appUsageMap[selectedAppInfo!!.packageName] ?: 0L
        }

        EditValueBottomSheet(
            title = "Edit Usage: ${selectedAppInfo!!.appName}",
            currentValueLabel = if (hasOverride) "Current Usage (Edited)" else "System Recorded",
            currentValue = formatMillis(todayUsage),
            inputValueLabel = "New Usage (minutes)",
            initialValue = (todayUsage / 60000).toString(),
            onDismiss = { showAppUsageEditSheet = false },
            onConfirm = { newValue ->
                val minutes = newValue.toLongOrNull() ?: 0L
                onUpdateAppScreenTime(selectedAppInfo!!.packageName, minutes * 60 * 1000)
                showAppUsageEditSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditValueBottomSheet(
    title: String,
    currentValueLabel: String,
    currentValue: String,
    inputValueLabel: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var inputValue by remember(initialValue) { mutableStateOf(initialValue) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentValueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = currentValue,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = inputValue,
                onValueChange = { inputValue = it.filter { char -> char.isDigit() } },
                label = { Text(inputValueLabel) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onConfirm(inputValue)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Text("Update Data", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestAlarmBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var mathChallengeEnabled by remember { mutableStateOf(false) }
    var gradualVolumeEnabled by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Debug Alarm Overlay",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Configure and trigger a test alarm overlay.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                onClick = { mathChallengeEnabled = !mathChallengeEnabled },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                        filled = mathChallengeEnabled
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Math Challenge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Solve a math problem to dismiss",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = mathChallengeEnabled,
                        onCheckedChange = { mathChallengeEnabled = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                onClick = { gradualVolumeEnabled = !gradualVolumeEnabled },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                        filled = gradualVolumeEnabled
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gradual Volume",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ramp up volume over 30 seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = gradualVolumeEnabled,
                        onCheckedChange = { gradualVolumeEnabled = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        val intent = android.content.Intent(
                            context,
                            com.etrisad.zenith.service.AlarmOverlayActivity::class.java
                        ).apply {
                            putExtra(
                                com.etrisad.zenith.service.AlarmOverlayActivity.EXTRA_TEST_MATH_CHALLENGE,
                                mathChallengeEnabled
                            )
                            putExtra(
                                com.etrisad.zenith.service.AlarmOverlayActivity.EXTRA_TEST_GRADUAL_VOLUME,
                                gradualVolumeEnabled
                            )
                        }
                        try {
                            sheetState.hide()
                        } catch (_: Exception) {
                        }
                        context.startActivity(intent)
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "Test Alarm",
                type = ZenithButtonType.Filled,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "Cancel",
                type = ZenithButtonType.Outlined,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TtsTestBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var textInput by remember { mutableStateOf("Welcome to Zenith. This is a Text-to-Speech test.") }
    var tts by remember { mutableStateOf<android.speech.tts.TextToSpeech?>(null) }
    var ttsStatus by remember { mutableStateOf("Initializing...") }
    var availableLocales by remember { mutableStateOf<List<java.util.Locale>>(emptyList()) }
    var selectedLocale by remember { mutableStateOf(java.util.Locale.getDefault()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            var engine: android.speech.tts.TextToSpeech? = null
            engine = android.speech.tts.TextToSpeech(context) { status ->
                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                    engine?.let { e ->
                        availableLocales = e.availableLanguages?.toList() ?: emptyList()
                        selectedLocale = java.util.Locale.getDefault()
                        val result = e.setLanguage(selectedLocale)
                        ttsStatus = when (result) {
                            android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE -> "Ready (${selectedLocale.displayName})"
                            android.speech.tts.TextToSpeech.LANG_AVAILABLE -> "Ready (${selectedLocale.displayName})"
                            android.speech.tts.TextToSpeech.LANG_MISSING_DATA -> "Missing language data"
                            android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED -> "Language not supported"
                            else -> "Ready"
                        }
                    }
                } else {
                    ttsStatus = "TTS init failed (status: $status)"
                }
            }
            tts = engine
        } catch (e: Exception) {
            ttsStatus = "TTS error: ${e.message}"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            tts?.stop()
            tts?.shutdown()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "TTS Test",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Test Android Text-to-Speech engine compatibility",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = if (ttsStatus.startsWith("Ready")) ZenithIcons.CheckCircle else ZenithIcons.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TTS Engine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ttsStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!ttsStatus.startsWith("Ready")) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            text = "Zenith uses your device's built-in Text-to-Speech engine. If a language is missing, consider installing Google Speech Services from the Play Store.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onClick = {
                                context.startActivity(
                                    android.content.Intent(android.speech.tts.TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ZenithIcon(
                                    symbol = ZenithIcons.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open TTS Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text("Text to speak") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                minLines = 3,
                maxLines = 6
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            tts?.setLanguage(selectedLocale)
                            tts?.speak(textInput, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "tts_utterance")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(16.dp),
                    enabled = ttsStatus.startsWith("Ready") && textInput.isNotBlank()
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Speak", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        tts?.stop()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(16.dp),
                    enabled = ttsStatus.startsWith("Ready")
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop", fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (availableLocales.isNotEmpty()) {
                val localeOptions = remember(availableLocales) {
                    availableLocales
                        .distinctBy { it.language }
                        .sortedBy { it.displayName }
                        .map { it.displayName to it.toLanguageTag() }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Language",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Language for spoken alarm alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ZenithDropdown(
                            options = localeOptions,
                            selectedOption = selectedLocale.toLanguageTag(),
                            onOptionSelected = { tag ->
                                val locale = java.util.Locale.forLanguageTag(tag)
                                selectedLocale = locale
                                tts?.setLanguage(locale)
                                ttsStatus = "Ready (${locale.displayName})"
                            },
                            width = 200.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        try {
                            sheetState.hide()
                        } catch (_: Exception) {
                        }
                        tts?.stop()
                        tts?.shutdown()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "Close",
                type = ZenithButtonType.Outlined,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )
        }
    }
}

internal fun formatMillis(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
