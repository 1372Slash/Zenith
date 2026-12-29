package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import android.app.WallpaperManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.data.preferences.ForegroundNotificationStatusMode
import com.etrisad.zenith.data.preferences.MindfulGatewayDefaults
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.util.hasCalendarPermission
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.MultiAppPickerBottomSheet
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.focus.ZenithScrollField
import com.etrisad.zenith.ui.components.focus.rememberZenithScrollFieldState
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.viewmodel.PickerTab
import com.etrisad.zenith.util.InstalledAppsCache
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun FeaturesSettings(
    preferences: UserPreferences,
    onTotalUsagePillEnabledChange: (Boolean) -> Unit,
    onForegroundNotificationStatusModeChange: (ForegroundNotificationStatusMode) -> Unit,
    onSessionUsageOverlayEnabledChange: (Boolean) -> Unit,
    onSessionUsageOverlaySizeChange: (Int) -> Unit,
    onSessionUsageOverlayOpacityChange: (Int) -> Unit,
    onUsageGlimpseEnabledChange: (Boolean) -> Unit,
    onNavigateToEyeCare: () -> Unit,
    onMindfulGatewayEnabledChange: (Boolean) -> Unit,
    onEarlyKickEnabledChange: (Boolean) -> Unit,
    onInterceptAudioFocusEnabledChange: (Boolean) -> Unit,
    onBatteryStatsResetEnabledChange: (Boolean) -> Unit,
    onShowCurrentEventEnabledChange: (Boolean) -> Unit,
    onDailyRecapEnabledChange: (Boolean) -> Unit,
    onWeeklyInsightEnabledChange: (Boolean) -> Unit,
    onTrendMilestoneEnabledChange: (Boolean) -> Unit,
    onRecapNotificationEnabledChange: (Boolean) -> Unit,
    onRecapDurationUseDaysHoursChange: (Boolean) -> Unit = {},
    onIncentiveLockEnabledChange: (Boolean) -> Unit,
    onIncentiveLockDisableRequest: () -> Unit,
    onIncentiveLockCancelDisableRequest: () -> Unit,
    onNavigateToGracePeriod: () -> Unit,
    onWebsiteAutoTrackingEnabledChange: (Boolean) -> Unit,
    onWebsiteBlockerBlockAdultChange: (Boolean) -> Unit,
    onWebsiteBlockerKeywordsChange: (List<String>) -> Unit,
    onNavigateToLockdown: () -> Unit,
    onNavigateToTamperProtection: () -> Unit,
    onNavigateToPomodoro: () -> Unit,
    onNavigateToPausePoint: () -> Unit = {},
    onMindfulGatewayDefaultsSave: (
        maxUses: Int,
        refreshMinutes: Int,
        maxEmergencyUses: Int,
        remindersEnabled: Boolean,
        strictModeEnabled: Boolean,
        pausePointEnabled: Boolean,
        endOverlayEnabled: Boolean,
        autoQuitEnabled: Boolean,
    ) -> Unit,
    onMindfulGatewayExcludedPackagesChange: (Set<String>) -> Unit = {},
    onNavigateToReelsShield: () -> Unit = {},
    onNavigateToRedirectShield: () -> Unit = {},
    onNavigateToAppCategories: () -> Unit = {},
    onEditCategories: () -> Unit = {},
    goalCount: Int
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val F = com.etrisad.zenith.i18n.StringKey.Features
    val calendarPermissionGranted = remember { hasCalendarPermission(context) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showGatewayDefaultsSheet by remember { mutableStateOf(false) }
    var showGatewayExcludedSheet by remember { mutableStateOf(false) }
    var showKeywordsSheet by remember { mutableStateOf(false) }

    if (showKeywordsSheet) {
        WebsiteBlockerKeywordsBottomSheet(
            initialKeywords = preferences.websiteBlockerKeywords,
            onDismiss = { showKeywordsSheet = false },
            onSave = onWebsiteBlockerKeywordsChange
        )
    }

    if (showGatewayDefaultsSheet) {
        MindfulGatewayDefaultsBottomSheet(
            initialMaxUses = preferences.mindfulGatewayMaxUses,
            initialRefreshMinutes = preferences.mindfulGatewayRefreshMinutes,
            initialMaxEmergencyUses = preferences.mindfulGatewayMaxEmergencyUses,
            initialRemindersEnabled = preferences.mindfulGatewayRemindersEnabled,
            initialStrictModeEnabled = preferences.mindfulGatewayStrictModeEnabled,
            initialPausePointEnabled = preferences.mindfulGatewayPausePointEnabled,
            initialEndOverlayEnabled = preferences.mindfulGatewayEndOverlayEnabled,
            initialAutoQuitEnabled = preferences.mindfulGatewayAutoQuitEnabled,
            onDismiss = { showGatewayDefaultsSheet = false },
            onSave = onMindfulGatewayDefaultsSave
        )
    }

    if (showGatewayExcludedSheet) {
        MindfulGatewayExcludedAppsPickerSheet(
            initialExcluded = preferences.mindfulGatewayExcludedPackages,
            title = strings.t(F.mindfulGatewayExcludedApps),
            subtitle = strings.t(F.mindfulGatewayExcludedAppsSubtitle),
            onDismiss = { showGatewayExcludedSheet = false },
            onSave = { packages ->
                onMindfulGatewayExcludedPackagesChange(packages)
                showGatewayExcludedSheet = false
            }
        )
    }

    if (showConfirmSheet) {
        com.etrisad.zenith.ui.components.ConfirmBottomSheet(
            onDismiss = { showConfirmSheet = false },
            onConfirm = {
                onIncentiveLockDisableRequest()
                showConfirmSheet = false
            },
            leverCount = 10,
            showTimeSelection = false
        )
    }

    Column {
        PreferenceCategory(title = strings.t(F.overlays))

        SettingsToggle(
            title = strings.t(F.totalUsagePill),
            description = strings.t(F.totalUsagePillDesc),
            checked = preferences.totalUsagePillEnabled,
            onCheckedChange = onTotalUsagePillEnabledChange,
            icon = ZenithIcons.Public,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.sessionOverlay),
            description = strings.t(F.sessionOverlayDesc),
            checked = preferences.sessionUsageOverlayEnabled,
            onCheckedChange = onSessionUsageOverlayEnabledChange,
            icon = ZenithIcons.Timer,
            shape = RoundedCornerShape(8.dp)
        )

        AnimatedVisibility(
            visible = preferences.sessionUsageOverlayEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                HUDAppearanceSettings(
                    size = preferences.sessionUsageOverlaySize,
                    opacity = preferences.sessionUsageOverlayOpacity,
                    onSizeChange = onSessionUsageOverlaySizeChange,
                    onOpacityChange = onSessionUsageOverlayOpacityChange,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.usageGlimpse),
            description = strings.t(F.usageGlimpseDesc),
            checked = preferences.usageGlimpseEnabled,
            onCheckedChange = onUsageGlimpseEnabledChange,
            icon = ZenithIcons.Visibility,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.showCurrentEvent),
            description = if (calendarPermissionGranted) strings.t(F.showCurrentEventDesc)
            else strings.t(F.showCurrentEventNoPermission),
            checked = preferences.showCurrentEvent,
            onCheckedChange = { enabled ->
                if (calendarPermissionGranted) {
                    onShowCurrentEventEnabledChange(enabled)
                } else {
                    Toast.makeText(context, strings.t(F.showCurrentEventPermissionToast), Toast.LENGTH_SHORT).show()
                }
            },
            icon = ZenithIcons.CalendarMonth,
            enabled = calendarPermissionGranted,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.notifications))

        ForegroundNotificationStatusSelector(
            selectedMode = preferences.foregroundNotificationStatusMode,
            onModeChange = onForegroundNotificationStatusModeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.dailyFocusRecap),
            description = strings.t(F.dailyFocusRecapDesc),
            checked = preferences.dailyRecapEnabled,
            onCheckedChange = onDailyRecapEnabledChange,
            icon = ZenithIcons.Today,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.weeklyInsight),
            description = strings.t(F.weeklyInsightDesc),
            checked = preferences.weeklyInsightEnabled,
            onCheckedChange = onWeeklyInsightEnabledChange,
            icon = ZenithIcons.Assessment,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.trendMilestones),
            description = strings.t(F.trendMilestonesDesc),
            checked = preferences.trendMilestoneEnabled,
            onCheckedChange = onTrendMilestoneEnabledChange,
            icon = ZenithIcons.EmojiEvents,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.recap))

        SettingsToggle(
            title = strings.t(F.monthlyRecap),
            description = strings.t(F.monthlyRecapDesc),
            checked = preferences.recapNotificationEnabled,
            onCheckedChange = onRecapNotificationEnabledChange,
            icon = ZenithIcons.AutoAwesome,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.recapDurationDaysHours),
            description = strings.t(F.recapDurationDaysHoursDesc),
            checked = preferences.recapDurationUseDaysHours,
            onCheckedChange = onRecapDurationUseDaysHoursChange,
            icon = ZenithIcons.Schedule,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.entryControl))

        Box(modifier = Modifier.onboardingAnchor("features.mindful_gateway")) {
            SettingsToggle(
                title = strings.t(F.mindfulGateway),
                description = strings.t(F.mindfulGatewayDesc),
                checked = preferences.mindfulGatewayEnabled,
                onCheckedChange = onMindfulGatewayEnabledChange,
                icon = ZenithIcons.AutoFixHigh,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = preferences.mindfulGatewayEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(F.mindfulGatewayDefaults),
                    summary = strings.t(F.mindfulGatewayDefaultsDesc),
                    onClick = { showGatewayDefaultsSheet = true },
                    icon = ZenithIcons.Tune,
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(F.mindfulGatewayExcludedApps),
                    summary = when (val excludedCount = preferences.mindfulGatewayExcludedPackages.size) {
                        0 -> strings.t(F.mindfulGatewayExcludedAppsNone)
                        1 -> strings.t(F.mindfulGatewayExcludedAppsOne)
                        else -> strings.t(F.mindfulGatewayExcludedAppsCount, excludedCount)
                    },
                    onClick = { showGatewayExcludedSheet = true },
                    icon = ZenithIcons.Apps,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        val isDisablingIncentiveLock = preferences.incentiveLockDisableRequestTimestamp > 0

        SettingsToggle(
            title = strings.t(F.incentiveLock),
            description = strings.t(F.incentiveLockDesc),
            checked = preferences.incentiveLockEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    if (goalCount > 0) {
                        onIncentiveLockEnabledChange(true)
                    } else {
                        Toast.makeText(context, strings.t(F.incentiveLockAddGoal), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    showConfirmSheet = true
                }
            },
            icon = ZenithIcons.Lock,
            enabled = (preferences.incentiveLockEnabled || goalCount > 0) && !isDisablingIncentiveLock,
            shape = RoundedCornerShape(8.dp)
        )

        AnimatedVisibility(
            visible = isDisablingIncentiveLock,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val deactivationTime = preferences.incentiveLockDisableRequestTimestamp + 3600000L
            var timeLeftMillis by remember(preferences.incentiveLockDisableRequestTimestamp) { 
                mutableLongStateOf(deactivationTime - System.currentTimeMillis()) 
            }
            
            LaunchedEffect(preferences.incentiveLockDisableRequestTimestamp) {
                if (preferences.incentiveLockDisableRequestTimestamp > 0) {
                    while (timeLeftMillis > 0) {
                        timeLeftMillis = deactivationTime - System.currentTimeMillis()
                        if (timeLeftMillis <= 0) {
                            onIncentiveLockEnabledChange(false)
                            onIncentiveLockCancelDisableRequest()
                        }
                        delay(1000)
                    }
                }
            }

            Column {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZenithIcon(
                            ZenithIcons.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                strings.t(F.incentiveLockDisabling),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                            val minutesLeft = (timeLeftMillis / 60000).coerceAtLeast(0)
                            val secondsLeft = ((timeLeftMillis % 60000) / 1000).coerceAtLeast(0)
                            val timeStr = String.format("%02d:%02d", minutesLeft, secondsLeft)
                            val targetTimeStr = com.etrisad.zenith.util.DateTimeUtils.formatClockTimeMillis(deactivationTime, is24Hour)
                            Text(
                                strings.t(F.incentiveLockDisablingIn, timeStr, targetTimeStr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = onIncentiveLockCancelDisableRequest) {
                            ZenithIcon(
                                ZenithIcons.Close,
                                contentDescription = strings.t(com.etrisad.zenith.i18n.StringKey.Language.cancel),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.grace_period")) {
            SettingsActionItem(
                title = strings.t(F.gracePeriod),
                summary = strings.t(F.gracePeriodDesc),
                onClick = onNavigateToGracePeriod,
                icon = ZenithIcons.FreeBreakfast,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember { featureContainerSharedKey("grace_period", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.eye_care")) {
            SettingsActionItem(
                title = strings.t(F.eyeCare),
                summary = strings.t(F.eyeCareDesc, preferences.eyeCareWorkMinutes),
                onClick = onNavigateToEyeCare,
                icon = ZenithIcons.RemoveRedEye,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember { featureContainerSharedKey("eye_care", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.pomodoro")) {
            SettingsActionItem(
                title = strings.t(F.pomodoro),
                summary = strings.t(F.pomodoroDesc),
                onClick = onNavigateToPomodoro,
                icon = ZenithIcons.Visibility,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember { featureContainerSharedKey("pomodoro", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.lockdown")) {
            SettingsActionItem(
                title = strings.t(F.lockdown),
                summary = if (preferences.lockdownEnabled && preferences.isInLockdown()) strings.t(F.lockdownRestricted)
                else strings.t(F.lockdownDesc),
                onClick = onNavigateToLockdown,
                icon = ZenithIcons.Lock,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                containerSharedKey = remember { featureContainerSharedKey("lockdown", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.shortVideo))

        Box(modifier = Modifier.onboardingAnchor("features.reels_shield")) {
            SettingsActionItem(
                title = strings.t(F.reelsShield),
                summary = if (preferences.reelsShieldEnabled) {
                    strings.t(F.reelsShieldOn, preferences.reelsShieldDailyLimit, preferences.reelsShieldPackages.size)
                } else {
                    strings.t(F.reelsShieldOff)
                },
                onClick = onNavigateToReelsShield,
                icon = ZenithIcons.SwapVert,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                containerSharedKey = remember { featureContainerSharedKey("reels_shield", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.protection))

        SettingsActionItem(
            title = strings.t(F.redirectShield),
            summary = if (preferences.redirectShieldEnabled) {
                strings.t(F.redirectShieldOn, preferences.redirectShieldApps.size, preferences.redirectShieldTriggerApps.size)
            } else {
                strings.t(F.redirectShieldOff)
            },
            onClick = onNavigateToRedirectShield,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            containerSharedKey = remember { featureContainerSharedKey("redirect_shield", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = strings.t(F.tamperProtection),
            summary = if (preferences.tamperProtectionEnabled) strings.t(F.tamperProtectionOn)
            else strings.t(F.tamperProtectionOff),
            onClick = onNavigateToTamperProtection,
            icon = ZenithIcons.AdminPanelSettings,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = remember { featureContainerSharedKey("tamper_protection", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.pausePointSection))

        Box(modifier = Modifier.onboardingAnchor("features.pause_point")) {
            SettingsActionItem(
                title = strings.t(F.pausePoint),
                summary = if (preferences.pausePointEnabled) {
                    val count = preferences.pausePointTaskTypes.size
                    if (count == 0) strings.t(F.pausePointEnabledNone)
                    else strings.t(F.pausePointEnabledTypes, count)
                } else strings.t(F.pausePointDisabled),
                onClick = onNavigateToPausePoint,
                icon = ZenithIcons.PauseCircle,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                containerSharedKey = remember { featureContainerSharedKey("pause_point", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.triggers))

        SettingsToggle(
            title = strings.t(F.pauseMedia),
            description = strings.t(F.pauseMediaDesc),
            checked = preferences.interceptAudioFocusEnabled,
            onCheckedChange = onInterceptAudioFocusEnabledChange,
            icon = ZenithIcons.MusicNote,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.early_kick")) {
            SettingsToggle(
                title = strings.t(F.earlyKick),
                description = strings.t(F.earlyKickDesc),
                checked = preferences.earlyKickEnabled,
                onCheckedChange = onEarlyKickEnabledChange,
                icon = ZenithIcons.ExitToApp,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.batteryReset),
            description = strings.t(F.batteryResetDesc),
            checked = preferences.batteryStatsResetEnabled,
            onCheckedChange = onBatteryStatsResetEnabledChange,
            icon = ZenithIcons.BatteryChargingFull,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.website))

        Box(modifier = Modifier.onboardingAnchor("features.website_tracking")) {
            SettingsToggle(
                title = strings.t(F.autoTrackWebsites),
                description = strings.t(F.autoTrackWebsitesDesc),
                checked = preferences.websiteAutoTrackingEnabled,
                onCheckedChange = onWebsiteAutoTrackingEnabledChange,
                icon = ZenithIcons.Language,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        SettingsToggle(
            title = strings.t(F.blockAdultWebsites),
            description = strings.t(F.blockAdultWebsitesDesc),
            checked = preferences.websiteBlockerBlockAdult,
            onCheckedChange = onWebsiteBlockerBlockAdultChange,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = strings.t(F.blockedKeywords),
            summary = strings.t(F.blockedKeywordsSummary, preferences.websiteBlockerKeywords.size),
            onClick = { showKeywordsSheet = true },
            icon = ZenithIcons.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.usageTracking))

        SettingsActionItem(
            title = strings.t(F.appCategories),
            summary = if (preferences.appCategories.isEmpty()) {
                strings.t(F.appCategoriesEmpty)
            } else {
                strings.t(F.appCategoriesCount, preferences.appCategories.size)
            },
            onClick = onNavigateToAppCategories,
            icon = ZenithIcons.Label,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = remember { featureContainerSharedKey("app_categories", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )
    }
}

@Composable
fun ForegroundNotificationStatusSelector(
    selectedMode: ForegroundNotificationStatusMode,
    onModeChange: (ForegroundNotificationStatusMode) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Status Notification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Text(
                        text = "Choose what Zenith shows while monitoring is active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val modeOptions = listOf(
                ForegroundNotificationStatusMode.DAILY_USAGE to "Usage",
                ForegroundNotificationStatusMode.ACTIVE_FOCUS to "Focus",
                ForegroundNotificationStatusMode.DEFAULT to "Default"
            )

            ZenithToggleButtonGroup(
                options = modeOptions.map { ZenithToggleOption(text = it.second) },
                selectedIndices = setOf(modeOptions.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)),
                onToggle = { index -> onModeChange(modeOptions[index].first) },
                size = ZenithButtonSize.Medium,
                isInsideContainer = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HUDAppearanceSettings(
    size: Int,
    opacity: Int,
    onSizeChange: (Int) -> Unit,
    onOpacityChange: (Int) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val context = LocalContext.current
    val wallpaperDrawable = remember {
        try {
            WallpaperManager.getInstance(context).drawable
        } catch (_: Exception) {
            null
        }
    }

    var localSize by remember(size) { mutableFloatStateOf(size.toFloat()) }
    var localOpacity by remember(opacity) { mutableFloatStateOf(opacity.toFloat()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "HUD Appearance",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(ZenithIcons.PhotoSizeSelectSmall, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = localSize,
                    onValueChange = { localSize = it },
                    onValueChangeFinished = { onSizeChange(localSize.toInt()) },
                    valueRange = 50f..200f,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                )
                ZenithIcon(ZenithIcons.PhotoSizeSelectLarge, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "Size: ${localSize.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(ZenithIcons.Opacity, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = localOpacity,
                    onValueChange = { localOpacity = it },
                    onValueChangeFinished = { onOpacityChange(localOpacity.toInt()) },
                    valueRange = 20f..100f,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                )
                ZenithIcon(ZenithIcons.Contrast, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "Opacity: ${localOpacity.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "Preview",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (wallpaperDrawable != null) {
                    androidx.compose.foundation.Image(
                        painter = rememberDrawablePainter(wallpaperDrawable),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
                }

                val animatedScale by animateFloatAsState(
                    targetValue = localSize / 100f,
                    label = "HUDScale"
                )
                val animatedOpacity by animateFloatAsState(
                    targetValue = localOpacity / 100f,
                    label = "HUDOpacity"
                )

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            alpha = animatedOpacity
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { 0.75f },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        stroke = Stroke(width = 6.dp.value),
                        trackStroke = Stroke(width = 6.dp.value),
                        wavelength = 20.dp,
                        waveSpeed = 0.dp
                    )
                    Text(
                        text = "15m",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindfulGatewayDefaultsBottomSheet(
    initialMaxUses: Int,
    initialRefreshMinutes: Int,
    initialMaxEmergencyUses: Int,
    initialRemindersEnabled: Boolean,
    initialStrictModeEnabled: Boolean,
    initialPausePointEnabled: Boolean,
    initialEndOverlayEnabled: Boolean,
    initialAutoQuitEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val safeInitialMaxUses = initialMaxUses.coerceAtLeast(0)
    val maxUsesItemCount = maxOf(100, safeInitialMaxUses + 1)
    val maxUsesState = rememberZenithScrollFieldState(
        itemCount = maxUsesItemCount,
        index = safeInitialMaxUses
    )
    var refreshMinutes by remember { mutableIntStateOf(initialRefreshMinutes) }
    val safeInitialMaxEmergency = initialMaxEmergencyUses.coerceAtLeast(0)
    val maxEmergencyItemCount = maxOf(21, safeInitialMaxEmergency + 1)
    val maxEmergencyState = rememberZenithScrollFieldState(
        itemCount = maxEmergencyItemCount,
        index = safeInitialMaxEmergency
    )
    var remindersEnabled by remember { mutableStateOf(initialRemindersEnabled) }
    var strictModeEnabled by remember { mutableStateOf(initialStrictModeEnabled) }
    var pausePointEnabled by remember { mutableStateOf(initialPausePointEnabled) }
    var endOverlayEnabled by remember { mutableStateOf(initialEndOverlayEnabled) }
    var autoQuitEnabled by remember { mutableStateOf(initialAutoQuitEnabled) }

    val refreshOptions = listOf(
        "Every 30 Minutes" to 30,
        "Every 1 Hour" to 60,
        "Every 2 Hours" to 120,
        "Every 6 Hours" to 360,
        "Every 12 Hours" to 720,
        "Every 24 Hours" to 1440
    )

    val currentMaxUses = maxUsesState.selectedOption
    val currentMaxEmergency = maxEmergencyState.selectedOption

    val hasChanges = currentMaxUses != initialMaxUses ||
        refreshMinutes != initialRefreshMinutes ||
        currentMaxEmergency != initialMaxEmergencyUses ||
        remindersEnabled != initialRemindersEnabled ||
        strictModeEnabled != initialStrictModeEnabled ||
        pausePointEnabled != initialPausePointEnabled ||
        endOverlayEnabled != initialEndOverlayEnabled ||
        autoQuitEnabled != initialAutoQuitEnabled

    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Mindful Gateway Defaults",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Default behavior for every mindful pause",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Zenith ships with these defaults, so nothing changes until you edit them",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "Limits")

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Times of Uses",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Skip allowance per refresh period",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithScrollField(
                                    state = maxUsesState,
                                    contentDescription = "Select skip allowance between 0 and ${maxUsesItemCount - 1}",
                                    modifier = Modifier.size(width = 68.dp, height = 60.dp),
                                    parentContainerColor = containerColor,
                                    compact = true,
                                    fieldAccessibilityDescription = { index ->
                                        if (index == 1) "$index use" else "$index uses"
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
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
                                        symbol = ZenithIcons.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Refresh Period",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Usage reset interval",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithDropdown(
                                    options = refreshOptions,
                                    selectedOption = refreshMinutes,
                                    onOptionSelected = { refreshMinutes = it },
                                    width = 160.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Emergency Uses",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Emergency access uses",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithScrollField(
                                    state = maxEmergencyState,
                                    contentDescription = "Select emergency access uses between 0 and ${maxEmergencyItemCount - 1}",
                                    modifier = Modifier.size(width = 68.dp, height = 60.dp),
                                    parentContainerColor = containerColor,
                                    compact = true,
                                    fieldAccessibilityDescription = { index ->
                                        if (index == 1) "$index emergency use" else "$index emergency uses"
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "Settings")

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "Show Reminders",
                                description = "Get notified before limit is reached",
                                checked = remindersEnabled,
                                onCheckedChange = { remindersEnabled = it },
                                icon = ZenithIcons.NotificationsActive,
                                shape = topShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "Strict Mode",
                                description = "No extensions allowed after limit",
                                checked = strictModeEnabled,
                                onCheckedChange = { strictModeEnabled = it },
                                icon = ZenithIcons.GppGood,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "Pause Point",
                                description = "Guard each app open with a Pause Point task",
                                checked = pausePointEnabled,
                                onCheckedChange = { pausePointEnabled = it },
                                icon = ZenithIcons.PauseCircle,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "End Overlay",
                                description = "Show shield screen when a session ends",
                                checked = endOverlayEnabled,
                                onCheckedChange = { value ->
                                    endOverlayEnabled = value
                                    if (!value) autoQuitEnabled = true
                                },
                                icon = ZenithIcons.Layers,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "Auto Quit",
                                description = "Exit app automatically when session ends",
                                checked = autoQuitEnabled,
                                onCheckedChange = { value ->
                                    autoQuitEnabled = value
                                    if (!value) endOverlayEnabled = true
                                },
                                icon = ZenithIcons.ExitToApp,
                                shape = bottomShape
                            )
                        }

                        Spacer(modifier = Modifier.height(120.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                                )
                            )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
                            startY = 0f,
                            endY = 40f
                        )
                    )
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                ZenithGroupedButton {
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                launch { maxUsesState.animateScrollToOption(MindfulGatewayDefaults.MAX_USES_PER_PERIOD.coerceIn(0, maxUsesItemCount - 1)) }
                                launch { maxEmergencyState.animateScrollToOption(MindfulGatewayDefaults.MAX_EMERGENCY_USES.coerceIn(0, maxEmergencyItemCount - 1)) }
                            }
                            refreshMinutes = MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES
                            remindersEnabled = MindfulGatewayDefaults.REMINDERS_ENABLED
                            strictModeEnabled = MindfulGatewayDefaults.STRICT_MODE_ENABLED
                            pausePointEnabled = MindfulGatewayDefaults.PAUSE_POINT_ENABLED
                            endOverlayEnabled = MindfulGatewayDefaults.END_OVERLAY_ENABLED
                            autoQuitEnabled = MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            onSave(
                                MindfulGatewayDefaults.MAX_USES_PER_PERIOD,
                                MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES,
                                MindfulGatewayDefaults.MAX_EMERGENCY_USES,
                                MindfulGatewayDefaults.REMINDERS_ENABLED,
                                MindfulGatewayDefaults.STRICT_MODE_ENABLED,
                                MindfulGatewayDefaults.PAUSE_POINT_ENABLED,
                                MindfulGatewayDefaults.END_OVERLAY_ENABLED,
                                MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            )
                        },
                        text = "Reset",
                        type = ZenithButtonType.Tonal,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        weight = 1f,
                        isFirst = true,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onSave(
                                    currentMaxUses,
                                    refreshMinutes,
                                    currentMaxEmergency,
                                    remindersEnabled,
                                    strictModeEnabled,
                                    pausePointEnabled,
                                    endOverlayEnabled,
                                    autoQuitEnabled
                                )
                                onDismiss()
                            }
                        },
                        text = "Save Defaults",
                        weight = 1.5f,
                        isFirst = false,
                        isLast = true,
                        enabled = hasChanges
                    )
                }
            }
        }
    }
}

@Composable
private fun MindfulGatewayExcludedAppsPickerSheet(
    initialExcluded: Set<String>,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    val initialOrder = remember { initialExcluded }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var installedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedApps by remember { mutableStateOf(initialExcluded) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val (loadedApps, installedSet) = withContext(Dispatchers.IO) {
            val launchable = InstalledAppsCache.getLaunchableApps(context)
                .map { AppInfo(packageName = it.packageName, appName = it.label) }
                .sortedWith(compareBy<AppInfo>({ it.packageName !in initialOrder }, { it.appName.lowercase() }))
            val allInstalled = InstalledAppsCache.getInstalledPackageNames(context)
            launchable to allInstalled
        }
        apps = loadedApps
        installedPackages = installedSet
    }

    val uiState = remember(apps, installedPackages, searchQuery, selectedApps) {
        FocusUiState(
            installedApps = apps,
            installedPackages = installedPackages,
            topApps = emptyList(),
            searchQuery = searchQuery,
            selectedAppsForSchedule = selectedApps,
            pickerTab = PickerTab.APPS
        )
    }

    MultiAppPickerBottomSheet(
        uiState = uiState,
        onDismiss = onDismiss,
        onAppToggled = { packageName ->
            selectedApps = if (packageName in selectedApps) {
                selectedApps - packageName
            } else {
                selectedApps + packageName
            }
        },
        onConfirm = { onSave(selectedApps) },
        onSearchQueryChange = { searchQuery = it },
        showTabs = false,
        title = title,
        subtitle = subtitle,
        allowEmptySelection = true,
        confirmIcon = ZenithIcons.Check
    )
}
