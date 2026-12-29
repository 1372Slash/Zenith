package com.etrisad.zenith.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.onboarding.onboardingAnchor

@Composable
fun FocusTrackingSettings(
    preferences: UserPreferences,
    onNavigateToPomodoro: () -> Unit,
    onNavigateToGracePeriod: () -> Unit,
    onNavigateToEyeCare: () -> Unit,
    onNavigateToAppCategories: () -> Unit,
    onWebsiteAutoTrackingEnabledChange: (Boolean) -> Unit,
    onBatteryStatsResetEnabledChange: (Boolean) -> Unit,
    onRecapDurationUseDaysHoursChange: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val F = StringKey.Features

    Column {
        PreferenceCategory(title = strings.t(F.focusBreaks))

        Box(modifier = Modifier.onboardingAnchor("features.pomodoro")) {
            SettingsActionItem(
                title = strings.t(F.pomodoro),
                summary = strings.t(F.pomodoroDesc),
                onClick = onNavigateToPomodoro,
                icon = ZenithIcons.Timer,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("pomodoro", AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.grace_period")) {
            SettingsActionItem(
                title = strings.t(F.gracePeriod),
                summary = strings.t(F.gracePeriodDesc),
                onClick = onNavigateToGracePeriod,
                icon = ZenithIcons.FreeBreakfast,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("grace_period", AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.eye_care")) {
            SettingsActionItem(
                title = strings.t(F.eyeCare),
                summary = strings.t(F.eyeCareDesc, preferences.eyeCareWorkMinutes),
                onClick = onNavigateToEyeCare,
                icon = ZenithIcons.RemoveRedEye,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("eye_care", AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.usageInsights))

        SettingsActionItem(
            title = strings.t(F.appCategories),
            summary = if (preferences.appCategories.isEmpty()) {
                strings.t(F.appCategoriesEmpty)
            } else {
                strings.t(F.appCategoriesCount, preferences.appCategories.size)
            },
            onClick = onNavigateToAppCategories,
            icon = ZenithIcons.Label,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            containerSharedKey = remember {
                featureContainerSharedKey("app_categories", AppSharedTransition.ORIGIN_SETTINGS_FOCUS_TRACKING)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.website_tracking")) {
            SettingsToggle(
                title = strings.t(F.autoTrackWebsites),
                description = strings.t(F.autoTrackWebsitesDesc),
                checked = preferences.websiteAutoTrackingEnabled,
                onCheckedChange = onWebsiteAutoTrackingEnabledChange,
                icon = ZenithIcons.Language,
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
            shape = RoundedCornerShape(8.dp)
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
    }
}
