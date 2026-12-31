package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.ScreenTimeEngineMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.util.RawUsageEventCache
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExperimentalSettings(
    preferences: UserPreferences,
    onEngineModeChange: (ScreenTimeEngineMode) -> Unit,
    onRawEventCacheEnabledChange: (Boolean) -> Unit,
    onOpenScreenTimeDebug: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ZenithApplication
    val scope = rememberCoroutineScope()

    var isSyncing by remember { mutableStateOf(false) }
    var cachedEventCount by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(preferences.experimentalRawEventCacheEnabled) {
        cachedEventCount = withContext(Dispatchers.IO) {
            RawUsageEventCache.getCachedEventCount(context)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Experimental Features",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "These engines are optional and do not alter Zenith's Standard calculation method. Switch back to Standard anytime to restore original behavior.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    PreferenceCategory(title = "Screen Time Engine")

    val engineOptions = listOf(
        Triple(
            ScreenTimeEngineMode.STANDARD,
            "Standard (Default)",
            "Zenith's stable built-in calculator using screen interactive & keyguard state tracking."
        ),
        Triple(
            ScreenTimeEngineMode.WELLBEING_STYLE,
            "Digital Wellbeing Style (Beta)",
            "Pairs ACTIVITY_RESUMED -> ACTIVITY_STOPPED per activity without relying on SCREEN_INTERACTIVE, with 3h runaway cap (30s fallback), shutdown filtering, chunked API 35 queries, and interval merging."
        ),
        Triple(
            ScreenTimeEngineMode.STAYFREE_STYLE,
            "StayFree Style (Beta)",
            "Groups ACTIVITY_RESUMED -> ACTIVITY_PAUSED per package with 3s micro-gap bridging, 2h live session cap, interval merging, and <1s noise filtering."
        )
    )

    engineOptions.forEachIndexed { index, (mode, title, description) ->
        val shape = when (index) {
            0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            engineOptions.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            else -> RoundedCornerShape(8.dp)
        }
        val selected = preferences.screenTimeEngineMode == mode

        if (index > 0) Spacer(modifier = Modifier.height(4.dp))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable {
                    if (!selected) {
                        SharedMonitoringState.screenTimeEngineMode = mode
                        ScreenUsageHelper.clearCache()
                        UsageSyncManager.invalidateSyncCache()
                        onEngineModeChange(mode)
                    }
                },
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            SharedMonitoringState.screenTimeEngineMode = mode
                            ScreenUsageHelper.clearCache()
                            UsageSyncManager.invalidateSyncCache()
                            onEngineModeChange(mode)
                        }
                    }
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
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
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    PreferenceCategory(title = "Local Raw Event Cache")

    val cacheSummary = buildString {
        append("Incrementally stores raw UsageEvents in Room (up to 30 days) with a 15-minute overlap buffer so historical data survives Android's 7-10 day buffer purge.")
        cachedEventCount?.let { count ->
            append("\nCached events: $count")
        }
    }

    SettingsToggle(
        title = "Persist Raw Usage Events Locally",
        description = cacheSummary,
        checked = preferences.experimentalRawEventCacheEnabled,
        onCheckedChange = { enabled ->
            SharedMonitoringState.experimentalRawEventCacheEnabled = enabled
            ScreenUsageHelper.clearCache()
            onRawEventCacheEnabledChange(enabled)
        },
        icon = ZenithIcons.Storage,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsActionItem(
        title = if (isSyncing) "Recalculating & Syncing..." else "Recalculate Today & Sync Now",
        summary = "Clears in-memory usage cache and re-syncs today's usage using the selected engine.",
        onClick = {
            if (!isSyncing) {
                scope.launch {
                    isSyncing = true
                    try {
                        withContext(Dispatchers.IO) {
                            ScreenUsageHelper.clearCache()
                            UsageSyncManager.invalidateSyncCache()
                            if (preferences.experimentalRawEventCacheEnabled) {
                                val usm = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
                                RawUsageEventCache.syncIncremental(context, usm, force = true)
                            }
                            UsageSyncManager(
                                context = context,
                                repository = app.shieldRepository,
                                preferencesRepository = app.userPreferencesRepository
                            ).syncUsageData(force = true)
                            cachedEventCount = RawUsageEventCache.getCachedEventCount(context)
                        }
                        Toast.makeText(context, "Usage recalculated & synced", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Sync failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    } finally {
                        isSyncing = false
                    }
                }
            }
        },
        icon = ZenithIcons.Sync,
        shape = RoundedCornerShape(8.dp)
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsActionItem(
        title = "Clear Local Raw Event Cache",
        summary = "Removes locally cached raw usage events without deleting your daily/hourly stats.",
        onClick = {
            scope.launch {
                withContext(Dispatchers.IO) {
                    RawUsageEventCache.clearCache(context)
                    cachedEventCount = RawUsageEventCache.getCachedEventCount(context)
                }
                Toast.makeText(context, "Raw event cache cleared", Toast.LENGTH_SHORT).show()
            }
        },
        icon = ZenithIcons.Delete,
        shape = RoundedCornerShape(8.dp)
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsActionItem(
        title = "Compare Engines Side-by-Side",
        summary = "Open Screen Time Diagnostics to compare Standard vs Digital Wellbeing Style vs StayFree Style on today's raw events.",
        onClick = onOpenScreenTimeDebug,
        icon = ZenithIcons.Analytics,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    )
}
