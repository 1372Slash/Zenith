package com.etrisad.zenith.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.PreferenceCategory

@Composable
fun PrivacySettings(
    preferences: UserPreferences,
    onAppExclusionsChange: (Set<String>, Set<String>) -> Unit,
    onAccessibilityLimitedModeChange: (Boolean) -> Unit,
    onNotificationInterceptionEnabledChange: (Boolean) -> Unit,
    onNotificationExcludedPackagesChange: (Set<String>) -> Unit,
    onStoreInterceptedNotificationContentChange: (Boolean) -> Unit,
    onManageRecordedWebsites: () -> Unit = {}
) {
    var showAppExclusionsSheet by remember { mutableStateOf(false) }
    var showNotifExcludedSheet by remember { mutableStateOf(false) }
    var showPrivacyInfoSheet by remember { mutableStateOf(false) }
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val exclusionSummary = appExclusionSummary(
        preferences.privatePackages,
        preferences.excludedFromTrackingPackages
    )

    Column {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.title))

        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.privateHiddenApps),
            summary = exclusionSummary,
            onClick = { showAppExclusionsSheet = true },
            icon = Icons.Outlined.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.recordedWebsites),
            summary = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.recordedWebsitesDesc),
            onClick = onManageRecordedWebsites,
            icon = Icons.Outlined.Language,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.guarantees),
            summary = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.guaranteesDesc),
            onClick = { showPrivacyInfoSheet = true },
            icon = Icons.Outlined.Info,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.accessibilityMode))

        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.limitedAccessibility),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.limitedAccessibilityDesc),
            checked = preferences.accessibilityLimitedMode,
            onCheckedChange = onAccessibilityLimitedModeChange,
            icon = Icons.Outlined.AccessibilityNew,
            shape = RoundedCornerShape(24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.notificationPrivacy))

        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.notificationInterception),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.notificationInterceptionDesc),
            checked = preferences.notificationInterceptionEnabled,
            onCheckedChange = onNotificationInterceptionEnabledChange,
            icon = Icons.Outlined.NotificationsActive,
            shape = if (preferences.notificationInterceptionEnabled)
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else RoundedCornerShape(24.dp)
        )

        if (preferences.notificationInterceptionEnabled) {
            Spacer(modifier = Modifier.height(4.dp))

            SettingsActionItem(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.excludedNotificationApps),
                summary = if (preferences.notificationExcludedPackages.isEmpty())
                    strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.noAppsExcluded)
                else strings.t(
                    com.etrisad.zenith.i18n.StringKey.Privacy.appsNeverIntercepted,
                    preferences.notificationExcludedPackages.size
                ),
                onClick = { showNotifExcludedSheet = true },
                icon = Icons.Outlined.NotificationsOff,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            SettingsToggle(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.storeNotificationContents),
                description = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.storeNotificationContentsDesc),
                checked = preferences.storeInterceptedNotificationContent,
                onCheckedChange = onStoreInterceptedNotificationContentChange,
                icon = Icons.AutoMirrored.Outlined.Notes,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.storageBackup))

        CardGroup(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        ) {
            BackupInfoRow(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.cloudBackupTitle),
                description = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.cloudBackupDesc)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        CardGroup(
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        ) {
            BackupInfoRow(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.localBackupsTitle),
                description = strings.t(com.etrisad.zenith.i18n.StringKey.Privacy.localBackupsDesc)
            )
        }
    }

    if (showAppExclusionsSheet) {
        AppExclusionsBottomSheet(
            initialPrivateApps = preferences.privatePackages,
            initialUsageOnlyApps = preferences.excludedFromTrackingPackages,
            onDismiss = { showAppExclusionsSheet = false },
            onSave = { privateApps, usageOnlyApps ->
                onAppExclusionsChange(privateApps, usageOnlyApps)
                showAppExclusionsSheet = false
            }
        )
    }

    if (showNotifExcludedSheet) {
        NotificationExcludedAppsBottomSheet(
            initialExcluded = preferences.notificationExcludedPackages,
            onDismiss = { showNotifExcludedSheet = false },
            onSave = { pkgs ->
                onNotificationExcludedPackagesChange(pkgs)
                showNotifExcludedSheet = false
            }
        )
    }

    if (showPrivacyInfoSheet) {
        PrivacyInfoBottomSheet(
            onDismiss = { showPrivacyInfoSheet = false }
        )
    }
}

@Composable
private fun BackupInfoRow(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
