package com.etrisad.zenith.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.util.ScreenTimeDiagnosticCollector
import com.etrisad.zenith.util.ScreenTimeDiagnosticSnapshot
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

private val GroupTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val GroupMiddleShape = RoundedCornerShape(8.dp)
private val GroupBottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScreenTimeDebugScreen(
    innerPadding: PaddingValues,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ZenithApplication
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf<ScreenTimeDiagnosticSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSyncing by remember { mutableStateOf(false) }
    var redactAppNames by remember { mutableStateOf(false) }
    var showRawReport by remember { mutableStateOf(false) }

    fun loadDiagnostics() {
        scope.launch {
            isLoading = true
            try {
                snapshot = ScreenTimeDiagnosticCollector.collect(
                    context = context,
                    repository = app.shieldRepository,
                    preferencesRepository = app.userPreferencesRepository
                )
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadDiagnostics()
    }

    fun copyReportToClipboard(report: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Zenith Usage Diagnostics", report))
        Toast.makeText(
            context,
            if (redactAppNames) "Redacted report copied to clipboard" else "Diagnostic report copied to clipboard",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun shareReport(report: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Zenith Usage Diagnostics")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        context.startActivity(Intent.createChooser(intent, "Share Diagnostic Report"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val data = snapshot
        if (isLoading && data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ZenithContainedLoadingIndicator(modifier = Modifier.size(72.dp))
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Collecting usage diagnostics...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (data != null) {
            val aliasMap = remember(data) { data.buildPackageAliasMap() }
            val reportText = remember(data, redactAppNames) {
                data.toCopyableReport(redactAppNames = redactAppNames)
            }
            fun displayPkg(raw: String): String = ScreenTimeDiagnosticCollector.maskPackage(
                rawPkg = raw,
                redactAppNames = redactAppNames,
                aliasMap = aliasMap,
                ownPackageName = data.ownPackageName,
                defaultLauncherPkg = data.defaultLauncherPkg
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp
                )
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ZenithButton(
                                onClick = { copyReportToClipboard(reportText) },
                                text = "Copy Report",
                                icon = ZenithIcons.ContentCopy,
                                type = ZenithButtonType.Filled,
                                size = ZenithButtonSize.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            ZenithButton(
                                onClick = { shareReport(reportText) },
                                text = "Share",
                                icon = ZenithIcons.Share,
                                type = ZenithButtonType.Tonal,
                                size = ZenithButtonSize.Medium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ZenithButton(
                                onClick = {
                                    if (!isSyncing) {
                                        scope.launch {
                                            isSyncing = true
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    ScreenUsageHelper.clearCache()
                                                    UsagePackageFilter.invalidateCache()
                                                    UsageSyncManager.invalidateSyncCache()
                                                    UsageSyncManager(
                                                        context,
                                                        app.shieldRepository,
                                                        app.userPreferencesRepository
                                                    ).syncUsageData(force = true)
                                                }
                                                Toast.makeText(context, "Force re-sync completed", Toast.LENGTH_SHORT).show()
                                                snapshot = ScreenTimeDiagnosticCollector.collect(
                                                    context = context,
                                                    repository = app.shieldRepository,
                                                    preferencesRepository = app.userPreferencesRepository
                                                )
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Sync failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                            } finally {
                                                isSyncing = false
                                            }
                                        }
                                    }
                                },
                                text = if (isSyncing) "Syncing..." else "Force Re-Sync",
                                icon = ZenithIcons.Sync,
                                type = ZenithButtonType.Outlined,
                                size = ZenithButtonSize.Medium,
                                enabled = !isSyncing && !isLoading,
                                isLoading = isSyncing,
                                modifier = Modifier.weight(1f)
                            )
                            ZenithButton(
                                onClick = { loadDiagnostics() },
                                text = "Refresh",
                                icon = ZenithIcons.Refresh,
                                type = ZenithButtonType.Outlined,
                                size = ZenithButtonSize.Medium,
                                enabled = !isLoading && !isSyncing,
                                isLoading = isLoading
                            )
                        }
                    }
                }

                item {
                    PreferenceCategory(title = "Engine Comparison (Today)")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Active Engine", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(data.activeEngineMode, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Local Raw Event Cache", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (data.rawEventCacheEnabled) "ON (${data.rawEventCacheCount} events)" else "OFF (${data.rawEventCacheCount} cached)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Standard (Zenith)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    ScreenTimeDiagnosticCollector.formatMs(data.standardEngineTodayMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Digital Wellbeing Style", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    ScreenTimeDiagnosticCollector.formatMs(data.wellbeingEngineTodayMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("StayFree Style", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    ScreenTimeDiagnosticCollector.formatMs(data.stayFreeEngineTodayMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }

                item {
                    PreferenceCategory(title = "Privacy")
                    SettingsToggle(
                        title = "Redact App Names",
                        description = "Mask package names as App #1, App #2 in screen & report (private apps are always hidden)",
                        checked = redactAppNames,
                        onCheckedChange = { redactAppNames = it },
                        icon = ZenithIcons.PrivacyTip,
                        shape = GroupTopShape
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = GroupBottomShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (redactAppNames) {
                                    "Redaction ON: Totals, hourly buckets, and event sequences stay intact (minimal impact for general time-drift or overnight bugs). Drawback: harder to diagnose bugs tied to a specific app, browser, or OEM package filter."
                                } else {
                                    "Redaction OFF: Full package names are shown to help diagnose app-specific or launcher/filter bugs. Turn ON to protect your app list — minor drawback: hides which specific app triggered an issue."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    PreferenceCategory(title = "Health & Today")
                    val hasWarnings = data.warnings.isNotEmpty()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = GroupTopShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (hasWarnings) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ZenithIcon(
                                    symbol = if (hasWarnings) ZenithIcons.WarningAmber else ZenithIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = if (hasWarnings) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (hasWarnings) "${data.warnings.size} Anomaly Warning(s)" else "All Health Checks Passed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasWarnings) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (hasWarnings) {
                                data.warnings.forEach { warn ->
                                    Text(
                                        text = "• $warn",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            } else {
                                Text(
                                    text = "Captured ${data.capturedAtFormatted} (${data.timezoneId} UTC${data.utcOffset})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    DiagGroupCard(
                        title = "Today Cross-Check (${data.todayDate})",
                        icon = ZenithIcons.Today,
                        shape = GroupBottomShape
                    ) {
                        DiagKeyValue("Elapsed Today", ScreenTimeDiagnosticCollector.formatMs(data.elapsedTodayMs))
                        DiagKeyValue("Live Events (Filtered)", ScreenTimeDiagnosticCollector.formatMs(data.liveGlobalMs))
                        DiagKeyValue("Widget Global", ScreenTimeDiagnosticCollector.formatMs(data.widgetComputedGlobalMs))
                        DiagKeyValue("DB TOTAL Row", data.dbTodayTotalMs?.let { ScreenTimeDiagnosticCollector.formatMs(it) } ?: "null")
                        DiagKeyValue("DB App Sum (Filtered)", ScreenTimeDiagnosticCollector.formatMs(data.dbTodayAppSumFilteredMs))
                        DiagKeyValue("DB Hourly TOTAL Sum", ScreenTimeDiagnosticCollector.formatMs(data.dbTodayHourlySumMs))
                        DiagKeyValue("Websites Today", "${data.websiteTodayCount} (${ScreenTimeDiagnosticCollector.formatMs(data.websiteTodayTotalMs)})")
                        DiagKeyValue(
                            "Omitted Live",
                            "excl=${ScreenTimeDiagnosticCollector.formatMs(data.excludedAppsLiveTotalMs)} | non-app=${ScreenTimeDiagnosticCollector.formatMs(data.untrackableAppsLiveTotalMs)}"
                        )
                        DiagKeyValue("System Buckets", data.systemBucketSummary)
                    }
                }

                item {
                    val hasHourly = data.hourlyBreakdownToday.isNotEmpty()
                    PreferenceCategory(title = "Usage Breakdown")

                    if (hasHourly) {
                        DiagGroupCard(
                            title = "Hourly Breakdown Today (Non-Zero)",
                            icon = ZenithIcons.Schedule,
                            shape = GroupTopShape
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Hour  | Events     | DB TOTAL   | DB Apps",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                data.hourlyBreakdownToday.forEach { hr ->
                                    val hStr = String.format(Locale.US, "%02d:00", hr.hour)
                                    val evStr = ScreenTimeDiagnosticCollector.formatMs(hr.eventsMs).padEnd(10)
                                    val dbStr = ScreenTimeDiagnosticCollector.formatMs(hr.dbTotalMs).padEnd(10)
                                    val appStr = ScreenTimeDiagnosticCollector.formatMs(hr.dbAppSumMs)
                                    Text(
                                        text = "$hStr | $evStr | $dbStr | $appStr",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    DiagGroupCard(
                        title = "7-Day History (Events vs DB)",
                        icon = ZenithIcons.DateRange,
                        shape = if (hasHourly) GroupMiddleShape else GroupTopShape
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Date        | Events     | DB TOTAL   | Hourly     | Raw",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            data.sevenDayHistory.forEach { day ->
                                val mark = if (day.isToday) "*" else " "
                                val evStr = ScreenTimeDiagnosticCollector.formatMs(day.eventsTotalMs).padEnd(10)
                                val dbStr = (day.dbTotalMs?.let { ScreenTimeDiagnosticCollector.formatMs(it) } ?: "null").padEnd(10)
                                val hrStr = ScreenTimeDiagnosticCollector.formatMs(day.hourlyTotalMs).padEnd(10)
                                Text(
                                    text = "$mark${day.date} | $evStr | $dbStr | $hrStr | ${if (day.hadRawEvents) "Y" else "N"}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    DiagGroupCard(
                        title = "Top Apps Today (Live vs DB)",
                        icon = ZenithIcons.Apps,
                        shape = GroupBottomShape
                    ) {
                        if (data.topAppsToday.isEmpty()) {
                            Text(
                                text = "No app usage recorded today yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            data.topAppsToday.forEach { appRow ->
                                val badge = when {
                                    appRow.isExcluded -> " [EXCL]"
                                    !appRow.isTrackable -> " [NON-APP]"
                                    else -> ""
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${displayPkg(appRow.packageName)}$badge",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "L:${ScreenTimeDiagnosticCollector.formatMs(appRow.liveMs)} / D:${ScreenTimeDiagnosticCollector.formatMs(appRow.dbMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    PreferenceCategory(title = "System & Telemetry")

                    DiagGroupCard(
                        title = "Background, Restrictions & Sync",
                        icon = ZenithIcons.SyncLock,
                        shape = GroupTopShape
                    ) {
                        DiagKeyValue("Usage Permission", data.hasUsagePermission.toString())
                        DiagKeyValue("Battery Unrestricted", data.ignoringBatteryOptimizations.toString())
                        DiagKeyValue("Exact Alarms", data.canScheduleExactAlarms.toString())
                        DiagKeyValue("Screen State", "PM=${data.powerManagerInteractive} | Holder=${data.appStateScreenOn}")
                        DiagKeyValue("Accessibility", data.accessibilityRunning.toString())
                        DiagKeyValue("Foreground App", displayPkg(data.activeForegroundPkg))
                        DiagKeyValue("Last Raw Event Age", if (data.lastRawEventAgeMs >= 0) ScreenTimeDiagnosticCollector.formatMs(data.lastRawEventAgeMs) else "none")
                        DiagKeyValue("Day Start", data.dayStartLabel)
                        DiagKeyValue("History Mode", if (data.preferSystemHistory) "System Data" else "Start Fresh")
                        DiagKeyValue("Installed / Origin", "${data.firstInstallFormatted} / ${data.trackingOriginDate}")
                        DiagKeyValue("History Rebuilt V2", data.historyRebuiltV2.toString())
                        DiagKeyValue("Last Sync", data.lastSyncFormatted)
                        DiagKeyValue("Workers", data.workerStates.joinToString("\n"))
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    DiagGroupCard(
                        title = "Device, Focus & Event Telemetry",
                        icon = ZenithIcons.Memory,
                        shape = GroupMiddleShape
                    ) {
                        DiagKeyValue("App / Flavor", "${data.appVersion} [${data.buildFlavor}] (${data.performanceLevel})")
                        DiagKeyValue("Device", data.deviceInfo)
                        DiagKeyValue("Android", data.androidVersion)
                        DiagKeyValue("Locale / Days", "${data.localeTag} [${data.narrowWeekdays.joinToString(" ")}]")
                        DiagKeyValue("Launcher Apps", "${data.launcherAppsCount} (home=${displayPkg(data.defaultLauncherPkg)})")
                        DiagKeyValue("Excluded / Private", "${data.excludedCount} / ${data.privateCount}")
                        DiagKeyValue("Focus Counts", "shields=${data.activeShieldsCount} goals=${data.activeGoalsCount} sched=${data.activeSchedulesCount}")
                        DiagKeyValue("Target / Streak", "${data.screenTimeTargetMinutes}m | ${data.globalCurrentStreak}/${data.globalBestStreak} | Bed=${data.bedtimeSummary}")
                        DiagKeyValue("Keyguard Tracked", data.keyguardTracked.toString())
                        DiagKeyValue("First Screen Event", data.firstScreenEventType)
                        DiagKeyValue("Boundary Events", "${data.midnightBoundaryEvents.size} around ${data.dayStartLabel}")
                        DiagKeyValue(
                            "Event Counts",
                            data.rawEventCounts.entries.joinToString(", ") { "${it.key}:${it.value}" }.ifEmpty { "none" }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        shape = GroupBottomShape
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showRawReport = !showRawReport }
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = ZenithIcons.Code,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Full Copyable Text Report",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                ZenithIcon(
                                    symbol = if (showRawReport) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            AnimatedVisibility(visible = showRawReport) {
                                SelectionContainer {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = reportText,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagGroupCard(
    title: String,
    icon: MaterialSymbol,
    shape: Shape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = shape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            content()
        }
    }
}

@Composable
private fun DiagKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
