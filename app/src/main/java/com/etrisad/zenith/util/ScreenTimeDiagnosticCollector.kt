package com.etrisad.zenith.util

import android.app.AlarmManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.work.WorkManager
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.UsageGraphLogBuffer
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.service.AppStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScreenTimeDayComparison(
    val date: String,
    val isToday: Boolean,
    val dbTotalMs: Long?,
    val dbAppSumFilteredMs: Long,
    val eventsTotalMs: Long,
    val hourlyTotalMs: Long,
    val hadRawEvents: Boolean
) {
    val deltaMs: Long get() = eventsTotalMs - (dbTotalMs ?: 0L)
}

data class HourlyComparisonRow(
    val hour: Int,
    val eventsMs: Long,
    val dbTotalMs: Long,
    val dbAppSumMs: Long
)

data class ScreenTimeAppComparison(
    val packageName: String,
    val liveMs: Long,
    val dbMs: Long,
    val sessions: Int,
    val isTrackable: Boolean,
    val isExcluded: Boolean
)

data class RawEventPreview(
    val timestampFormatted: String,
    val eventTypeName: String,
    val packageLabel: String,
    val classSuffix: String = ""
)

data class ScreenTimeDiagnosticSnapshot(
    val capturedAtMillis: Long,
    val capturedAtFormatted: String,
    val appVersion: String,
    val buildFlavor: String,
    val ownPackageName: String,
    val androidVersion: String,
    val deviceInfo: String,
    val timezoneId: String,
    val utcOffset: String,
    val localeTag: String,
    val narrowWeekdays: List<String>,
    val hasUsagePermission: Boolean,
    val powerManagerInteractive: Boolean,
    val appStateScreenOn: Boolean,
    val accessibilityRunning: Boolean,
    val powerSaveMode: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val canScheduleExactAlarms: Boolean,
    val activeForegroundPkg: String,
    val dayStartLabel: String,
    val preferSystemHistory: Boolean,
    val smartRepairOnRefresh: Boolean,
    val performanceLevel: String,
    val cacheDurationMs: Long,
    val firstInstallFormatted: String,
    val trackingOriginDate: String,
    val lastSyncFormatted: String,
    val lastSyncAgeMs: Long,
    val historyRebuiltV2: Boolean,
    val workerStates: List<String>,
    val launcherAppsCount: Int,
    val defaultLauncherPkg: String,
    val homePackagesCount: Int,
    val imePackagesCount: Int,
    val excludedCount: Int,
    val privateCount: Int,
    val activeShieldsCount: Int,
    val activeGoalsCount: Int,
    val activeSchedulesCount: Int,
    val screenTimeTargetMinutes: Int,
    val globalCurrentStreak: Int,
    val globalBestStreak: Int,
    val bedtimeSummary: String,
    val websiteTodayTotalMs: Long,
    val websiteTodayCount: Int,
    val todayDate: String,
    val elapsedTodayMs: Long,
    val liveGlobalMs: Long,
    val widgetComputedGlobalMs: Long,
    val dbTodayTotalMs: Long?,
    val dbTodayAppSumFilteredMs: Long,
    val dbTodayHourlySumMs: Long,
    val excludedAppsLiveTotalMs: Long,
    val untrackableAppsLiveTotalMs: Long,
    val lastRawEventAgeMs: Long,
    val rawEventCounts: Map<String, Int>,
    val keyguardTracked: Boolean,
    val firstScreenEventType: String,
    val hadRawEventsToday: Boolean,
    val systemBucketSummary: String,
    val hourlyBreakdownToday: List<HourlyComparisonRow>,
    val topAppsToday: List<ScreenTimeAppComparison>,
    val sevenDayHistory: List<ScreenTimeDayComparison>,
    val midnightBoundaryEvents: List<RawEventPreview>,
    val recentRawEvents: List<RawEventPreview>,
    val recentSyncLogs: List<String>,
    val recentGraphLogs: List<String>,
    val warnings: List<String>,
    val activeEngineMode: String = "STANDARD",
    val rawEventCacheEnabled: Boolean = false,
    val rawEventCacheCount: Int = 0,
    val standardEngineTodayMs: Long = 0L,
    val wellbeingEngineTodayMs: Long = 0L,
    val stayFreeEngineTodayMs: Long = 0L
) {
    fun buildPackageAliasMap(): Map<String, String> =
        ScreenTimeDiagnosticCollector.buildPackageAliasMap(this)

    fun toCopyableReport(redactAppNames: Boolean = false): String =
        ScreenTimeDiagnosticCollector.formatReport(this, redactAppNames = redactAppNames)
}

object ScreenTimeDiagnosticCollector {

    private val SUMMARY_PACKAGES = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")
    private const val LOOKBACK_12H_MS = 12 * 60 * 60 * 1000L
    private const val MIDNIGHT_TRACE_WINDOW_MS = 30 * 60 * 1000L
    private const val REBUILD_PREFS = "zenith_usage_sync_state"
    private const val KEY_HISTORY_REBUILT_V2 = "history_rebuilt_v2"
    private val UNIQUE_WORK_NAMES = listOf(
        "UsageSyncWorker",
        "DailyUsageSyncWorker",
        "MidnightResetWorker",
        "StreakRefreshWorker"
    )
    private val LOG_PKG_REGEX = Regex("""pkg=([a-zA-Z0-9_.\-:]+)""")

    suspend fun collect(
        context: Context,
        repository: ShieldRepository,
        preferencesRepository: UserPreferencesRepository
    ): ScreenTimeDiagnosticSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val locale = Locale.getDefault()
        val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US).withZone(zone)
        val timeMsFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.US).withZone(zone)

        val prefs = preferencesRepository.userPreferencesFlow.first()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val hasPerm = hasUsageStatsPermission(context)
        val pmInteractive = powerManager?.isInteractive ?: true
        val holderScreenOn = AppStateHolder.isScreenOn.value
        val a11yRunning = AppStateHolder.isAccessibilityServiceRunning.value
        val powerSave = powerManager?.isPowerSaveMode ?: AppStateHolder.isPowerSaveMode.value
        val ignoringBatteryOpt = try {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        } catch (_: Exception) {
            false
        }
        val canExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager?.canScheduleExactAlarms() ?: false
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }

        val snapshot = UsagePackageFilter.getSnapshot(context, forceRefresh = true)
        val excluded = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages,
            snapshot = snapshot
        )
        val privateSet = prefs.privatePackages

        val dayStartHour = prefs.dayStartHour
        val dayStartMinute = prefs.dayStartMinute
        val todayStart = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
        val elapsedToday = (now - todayStart).coerceAtLeast(0L)
        val dateFormat = DateTimeUtils.getDateFormat()
        val todayStr = dateFormat.format(Date(todayStart))

        val firstInstallTime = try {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        } catch (_: Exception) {
            0L
        }
        val firstInstallFormatted = if (firstInstallTime > 0L) {
            isoFormatter.format(Instant.ofEpochMilli(firstInstallTime))
        } else {
            "unknown"
        }
        val installDayStart = if (firstInstallTime > 0L) {
            DateTimeUtils.getDayStartTime(firstInstallTime, dayStartHour, dayStartMinute)
        } else {
            todayStart
        }
        val sevenDaysAgoCal = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, -7)
        }
        val sevenDaysAgoStart = DateTimeUtils.getDayStartForDate(sevenDaysAgoCal.timeInMillis, dayStartHour, dayStartMinute)
        val trackingOriginStart = if (prefs.preferSystemUsageHistory) {
            sevenDaysAgoStart
        } else {
            maxOf(sevenDaysAgoStart, installDayStart)
        }
        val trackingOriginDate = dateFormat.format(Date(trackingOriginStart))

        val mondaySample = LocalDate.of(2026, 4, 6)
        val narrowWeekdays = (0L..6L).map { offset ->
            val ts = mondaySample.plusDays(offset).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            DateTimeUtils.formatNarrowWeekday(ts, locale, zone)
        }

        val workerStates = UNIQUE_WORK_NAMES.map { name ->
            try {
                val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get()
                if (infos.isEmpty()) {
                    "$name=NONE"
                } else {
                    val info = infos.first()
                    "$name=${info.state}(tries=${info.runAttemptCount})"
                }
            } catch (_: Exception) {
                "$name=ERR"
            }
        }

        val eventCounts = LinkedHashMap<String, Int>()
        val recentRaw = ArrayDeque<RawEventPreview>(45)
        val midnightEvents = ArrayList<RawEventPreview>(16)
        var keyguardHiddenCount = 0
        var firstScreenEvent = "NONE"
        var lastRawEventTs = 0L

        val rawEventListForComparison = ArrayList<ScreenUsageHelper.RawUsageEvent>(1024)
        if (hasPerm) {
            try {
                val queryStart = (todayStart - LOOKBACK_12H_MS).coerceAtLeast(0L)
                val usageEvents = usm.queryEvents(queryStart, now)
                val ev = UsageEvents.Event()
                val midLow = todayStart - MIDNIGHT_TRACE_WINDOW_MS
                val midHigh = todayStart + MIDNIGHT_TRACE_WINDOW_MS
                while (usageEvents != null && usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(ev)
                    rawEventListForComparison.add(
                        ScreenUsageHelper.RawUsageEvent(
                            packageName = ev.packageName,
                            className = ev.className,
                            timeStamp = ev.timeStamp,
                            eventType = ev.eventType
                        )
                    )
                    if (ev.timeStamp > lastRawEventTs) lastRawEventTs = ev.timeStamp
                    val typeName = eventTypeLabel(ev.eventType)
                    if (ev.timeStamp >= todayStart) {
                        eventCounts[typeName] = (eventCounts[typeName] ?: 0) + 1
                    }
                    if (ev.eventType == UsageEvents.Event.KEYGUARD_HIDDEN) {
                        keyguardHiddenCount++
                    }
                    if (firstScreenEvent == "NONE" && isScreenLifecycleEvent(ev.eventType)) {
                        firstScreenEvent = "$typeName@${timeMsFormatter.format(Instant.ofEpochMilli(ev.timeStamp))}"
                    }
                    if (isSignificantEvent(ev.eventType)) {
                        val pkg = ev.packageName.orEmpty()
                        val safePkg = when {
                            pkg.isBlank() -> "-"
                            pkg in privateSet -> "<private>"
                            else -> pkg
                        }
                        val clsShort = if (pkg in privateSet) "" else ev.className.orEmpty().substringAfterLast('.')
                        val preview = RawEventPreview(
                            timestampFormatted = timeMsFormatter.format(Instant.ofEpochMilli(ev.timeStamp)),
                            eventTypeName = typeName,
                            packageLabel = safePkg,
                            classSuffix = clsShort
                        )
                        if (ev.timeStamp in midLow..midHigh && midnightEvents.size < 16) {
                            midnightEvents += preview
                        }
                        if (recentRaw.size >= 40) recentRaw.removeFirst()
                        recentRaw.addLast(preview)
                    }
                }
            } catch (_: Exception) {
            }
        }
        val lastRawEventAgeMs = if (lastRawEventTs > 0L) (now - lastRawEventTs).coerceAtLeast(0L) else -1L

        val systemBucketSummary = if (hasPerm) {
            try {
                val dailyBuckets = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, todayStart, now).orEmpty()
                val minFirst = dailyBuckets.minOfOrNull { it.firstTimeStamp }
                val maxLast = dailyBuckets.maxOfOrNull { it.lastTimeStamp }
                val spanStr = if (minFirst != null && maxLast != null) {
                    "${isoFormatter.format(Instant.ofEpochMilli(minFirst))}..${isoFormatter.format(Instant.ofEpochMilli(maxLast))}"
                } else {
                    "empty"
                }
                val yestCal = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                val yestStart = DateTimeUtils.getDayStartForDate(yestCal.timeInMillis, dayStartHour, dayStartMinute)
                val yestBucketSum = ScreenUsageHelper.fetchHistoricalBucketFallback(usm, yestStart, todayStart)
                    .filter { (pkg, dur) -> dur > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot) }
                    .values.sum()
                "todayBuckets=${dailyBuckets.size} ($spanStr) | yestBucketFallback=${formatMs(yestBucketSum)}"
            } catch (_: Exception) {
                "unavailable"
            }
        } else {
            "no-permission"
        }

        val todayEventsResult = if (hasPerm) {
            ScreenUsageHelper.fetchUsageForWindow(
                usageStatsManager = usm,
                windowStart = todayStart,
                windowEnd = now,
                includeHourly = true,
                isLiveWindow = true,
                isInteractiveAtEnd = pmInteractive
            )
        } else {
            ScreenUsageHelper.UsageResult(emptyMap(), emptyMap(), emptyMap())
        }

        val todayDbRows = runCatching { repository.getDailyUsagesForDateSync(todayStr) }.getOrDefault(emptyList())
        val todayDbByPkg = todayDbRows.associateBy { it.packageName }
        val todayDbTotal = todayDbByPkg["TOTAL"]?.usageTimeMillis
        val todayDbFilteredSum = ScreenUsageHelper.computeFilteredDailyTotal(todayDbRows, excluded, elapsedToday) ?: 0L
        val todayHourlyRows = runCatching { repository.getHourlyUsageForDateSync(todayStr) }.getOrDefault(emptyList())
        val todayHourlySum = todayHourlyRows
            .filter { it.packageName == "TOTAL" }
            .sumOf { it.usageTimeMillis }

        val hourlyDbByHour = todayHourlyRows.groupBy { it.hour }
        val hourlyBreakdown = (0..23).mapNotNull { hour ->
            val evHourMap = todayEventsResult.hourlyUsageMap[hour].orEmpty()
            var evSum = 0L
            for ((pkg, dur) in evHourMap) {
                if (dur > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)) {
                    evSum += dur
                }
            }
            evSum = evSum.coerceAtMost(3_600_000L)
            val dbRowsForHour = hourlyDbByHour[hour].orEmpty()
            val dbTotal = dbRowsForHour.find { it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L
            val dbAppSum = dbRowsForHour
                .filter { it.packageName != "TOTAL" && it.packageName !in excluded && !WebsiteRepository.isWebsitePackageName(it.packageName) }
                .sumOf { it.usageTimeMillis }
            if (evSum > 0L || dbTotal > 0L || dbAppSum > 0L) {
                HourlyComparisonRow(hour = hour, eventsMs = evSum, dbTotalMs = dbTotal, dbAppSumMs = dbAppSum)
            } else {
                null
            }
        }

        var liveGlobal = 0L
        var excludedLiveTotal = 0L
        var untrackableLiveTotal = 0L
        val appComparisons = ArrayList<ScreenTimeAppComparison>()

        val allTodayPkgs = (todayEventsResult.appUsageMap.keys + todayDbRows.map { it.packageName })
            .filter { it !in SUMMARY_PACKAGES && !WebsiteRepository.isWebsitePackageName(it) }
            .distinct()

        for (pkg in allTodayPkgs) {
            val live = (todayEventsResult.appUsageMap[pkg] ?: 0L).coerceAtMost(elapsedToday)
            val db = todayDbByPkg[pkg]?.usageTimeMillis ?: 0L
            val isExcluded = pkg in excluded
            val isTrackable = UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)
            if (isTrackable) {
                liveGlobal += live
            } else if (isExcluded) {
                excludedLiveTotal += live
            } else {
                untrackableLiveTotal += live
            }

            if (pkg !in privateSet && (live > 0L || db > 0L)) {
                appComparisons += ScreenTimeAppComparison(
                    packageName = pkg,
                    liveMs = live,
                    dbMs = db,
                    sessions = todayEventsResult.sessionCounts[pkg] ?: 0,
                    isTrackable = isTrackable,
                    isExcluded = isExcluded
                )
            }
        }
        liveGlobal = liveGlobal.coerceAtMost(elapsedToday)

        val widgetGlobal = runCatching {
            ScreenUsageHelper.computeTodayGlobalScreenTime(context, repository, prefs)
        }.getOrDefault(0L)

        val allShields = runCatching { repository.allShields.first() }.getOrDefault(emptyList())
        val shieldsCount = allShields.count { it.type == FocusType.SHIELD }
        val goalsCount = allShields.count { it.type == FocusType.GOAL }
        val schedulesCount = runCatching { repository.allSchedules.first().count { it.isActive } }.getOrDefault(0)
        val todayWebsites = runCatching { repository.getWebsiteUsageListForDate(todayStr) }.getOrDefault(emptyList())
        val websiteTotalMs = todayWebsites.sumOf { it.usageTimeMillis }

        val sevenDay = ArrayList<ScreenTimeDayComparison>(7)
        for (daysAgo in 0..6) {
            val dStart = if (daysAgo == 0) {
                todayStart
            } else {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    add(Calendar.DAY_OF_YEAR, -daysAgo)
                }
                DateTimeUtils.getDayStartForDate(cal.timeInMillis, dayStartHour, dayStartMinute)
            }
            val dEnd = if (daysAgo == 0) {
                now
            } else {
                DateTimeUtils.getNextDayStartTime(dStart, dayStartHour, dayStartMinute)
            }
            val dStr = dateFormat.format(Date(dStart))
            val maxDur = (dEnd - dStart).coerceIn(0L, 86_400_000L)

            val dbRows = if (daysAgo == 0) todayDbRows else runCatching {
                repository.getDailyUsagesForDateSync(dStr)
            }.getOrDefault(emptyList())
            val dbTotal = dbRows.find { it.packageName == "TOTAL" }?.usageTimeMillis
            val dbFiltered = ScreenUsageHelper.computeFilteredDailyTotal(dbRows, excluded, maxDur) ?: 0L

            val hourlySum = if (daysAgo == 0) {
                todayHourlySum
            } else {
                runCatching { repository.getHourlyUsageForDateSync(dStr) }
                    .getOrDefault(emptyList())
                    .filter { it.packageName == "TOTAL" }
                    .sumOf { it.usageTimeMillis }
            }

            val eventsRes = if (daysAgo == 0) {
                todayEventsResult
            } else if (hasPerm) {
                ScreenUsageHelper.fetchUsageForWindow(
                    usageStatsManager = usm,
                    windowStart = dStart,
                    windowEnd = dEnd,
                    includeHourly = false,
                    isLiveWindow = false
                )
            } else {
                ScreenUsageHelper.UsageResult(emptyMap(), emptyMap(), emptyMap())
            }

            var eventsTotal = 0L
            for ((pkg, dur) in eventsRes.appUsageMap) {
                if (dur > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)) {
                    eventsTotal += dur
                }
            }
            eventsTotal = eventsTotal.coerceAtMost(maxDur)

            sevenDay += ScreenTimeDayComparison(
                date = dStr,
                isToday = daysAgo == 0,
                dbTotalMs = dbTotal,
                dbAppSumFilteredMs = dbFiltered,
                eventsTotalMs = eventsTotal,
                hourlyTotalMs = hourlySum,
                hadRawEvents = eventsRes.hadRawEvents
            )
        }

        val rebuildStore = context.getSharedPreferences(REBUILD_PREFS, Context.MODE_PRIVATE)
        val rebuiltV2 = rebuildStore.getBoolean(KEY_HISTORY_REBUILT_V2, false)
        val lastSyncTs = prefs.lastSyncTimestamp
        val lastSyncFormatted = if (lastSyncTs > 0L) isoFormatter.format(Instant.ofEpochMilli(lastSyncTs)) else "never"
        val lastSyncAge = if (lastSyncTs > 0L) (now - lastSyncTs).coerceAtLeast(0L) else -1L

        val recentSyncLogs = runCatching {
            DbLogBuffer.getAll()
                .filter {
                    it.message.contains("USAGE_SYNC") ||
                        it.message.contains("MIDNIGHT") ||
                        it.message.contains("DAILY_WORKER") ||
                        it.message.contains("REBUILD") ||
                        it.message.contains("REFRESH_FAILED")
                }
                .takeLast(15)
                .map { it.format() }
        }.getOrDefault(emptyList())

        val recentGraphLogs = runCatching {
            UsageGraphLogBuffer.getAll()
                .takeLast(10)
                .map { it.format() }
        }.getOrDefault(emptyList())

        val rawFg = AppStateHolder.foregroundApp.value.orEmpty()
        val safeFg = when {
            rawFg.isBlank() -> "none"
            rawFg in privateSet -> "<private>"
            else -> rawFg
        }

        val warnings = buildList {
            if (!hasPerm) add("USAGE_STATS permission is NOT granted")
            if (pmInteractive != holderScreenOn) {
                add("Screen-state mismatch: PowerManager.isInteractive=$pmInteractive vs AppStateHolder.isScreenOn=$holderScreenOn")
            }
            if (!ignoringBatteryOpt) {
                add("Battery optimization is active (background sync/midnight reset may be delayed by OEM)")
            }
            if (!canExactAlarm) {
                add("Exact alarm permission not granted (midnight reset may be deferred)")
            }
            if (!snapshot.isReady) add("PackageManager returned 0 launcher apps")
            if (todayDbTotal != null && kotlin.math.abs(liveGlobal - todayDbTotal) > 5 * 60_000L) {
                add("Today Live vs DB TOTAL drift > 5m (live=${formatMs(liveGlobal)}, db=${formatMs(todayDbTotal)})")
            }
            if (todayHourlySum > liveGlobal + 10 * 60_000L) {
                add("Today Hourly DB sum exceeds Live total by > 10m (hourly=${formatMs(todayHourlySum)}, live=${formatMs(liveGlobal)})")
            }
            if (liveGlobal == 0L && elapsedToday > 10 * 60_000L && todayEventsResult.hadRawEvents) {
                add("Live total is 0s despite raw events present (check launcher/exclusion filter)")
            }
            if (eventCounts["KG_SHOW"] != null && keyguardHiddenCount == 0) {
                add("ROM emitted KEYGUARD_SHOWN without KEYGUARD_HIDDEN (fallback guard active)")
            }
            val yesterday = sevenDay.getOrNull(1)
            if (yesterday != null && yesterday.hadRawEvents &&
                yesterday.dbTotalMs != null &&
                kotlin.math.abs(yesterday.eventsTotalMs - yesterday.dbTotalMs) > 10 * 60_000L
            ) {
                add("Yesterday DB vs Events drift > 10m (db=${formatMs(yesterday.dbTotalMs)}, events=${formatMs(yesterday.eventsTotalMs)})")
            }
        }

        val comparisonExclude: (String) -> Boolean = { pkg ->
            !UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)
        }
        val stdCompMs = if (hasPerm && rawEventListForComparison.isNotEmpty()) {
            ScreenUsageHelper.calculateUsageFromEvents(
                events = rawEventListForComparison,
                windowStart = todayStart,
                windowEnd = now,
                zoneId = zone,
                includeHourly = false,
                isLiveWindow = true,
                isInteractiveAtEnd = pmInteractive,
                isPrivatePackage = { it in privateSet },
                isExcludedFromGlobalTotal = comparisonExclude
            ).totalGlobalUsage
        } else 0L
        val dwbCompMs = if (hasPerm && rawEventListForComparison.isNotEmpty()) {
            ExperimentalScreenUsageEngine.calculateWellbeingStyle(
                events = rawEventListForComparison,
                windowStart = todayStart,
                windowEnd = now,
                zoneId = zone,
                includeHourly = false,
                isLiveWindow = true,
                isInteractiveAtEnd = pmInteractive,
                isPrivatePackage = { it in privateSet },
                isExcludedFromGlobalTotal = comparisonExclude
            ).totalGlobalUsage
        } else 0L
        val sfCompMs = if (hasPerm && rawEventListForComparison.isNotEmpty()) {
            ExperimentalScreenUsageEngine.calculateStayFreeStyle(
                events = rawEventListForComparison,
                windowStart = todayStart,
                windowEnd = now,
                zoneId = zone,
                includeHourly = false,
                isLiveWindow = true,
                isInteractiveAtEnd = pmInteractive,
                isPrivatePackage = { it in privateSet },
                isExcludedFromGlobalTotal = comparisonExclude
            ).totalGlobalUsage
        } else 0L
        val cachedRawCount = RawUsageEventCache.getCachedEventCount(context)

        val utcOffset = zone.rules.getOffset(Instant.ofEpochMilli(now)).id
        val bedtimeSummary = if (prefs.bedtimeEnabled) {
            "ON (${prefs.bedtimeStartTime}-${prefs.bedtimeEndTime})"
        } else {
            "OFF"
        }

        ScreenTimeDiagnosticSnapshot(
            capturedAtMillis = now,
            capturedAtFormatted = isoFormatter.format(Instant.ofEpochMilli(now)),
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            buildFlavor = BuildConfig.FLAVOR,
            ownPackageName = context.packageName,
            androidVersion = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} [${Build.DISPLAY}]",
            timezoneId = zone.id,
            utcOffset = utcOffset,
            localeTag = locale.toLanguageTag(),
            narrowWeekdays = narrowWeekdays,
            hasUsagePermission = hasPerm,
            powerManagerInteractive = pmInteractive,
            appStateScreenOn = holderScreenOn,
            accessibilityRunning = a11yRunning,
            powerSaveMode = powerSave,
            ignoringBatteryOptimizations = ignoringBatteryOpt,
            canScheduleExactAlarms = canExactAlarm,
            activeForegroundPkg = safeFg,
            dayStartLabel = String.format(Locale.US, "%02d:%02d", dayStartHour, dayStartMinute),
            preferSystemHistory = prefs.preferSystemUsageHistory,
            smartRepairOnRefresh = prefs.smartRepairOnRefresh,
            performanceLevel = prefs.performanceLevel.name,
            cacheDurationMs = ScreenUsageHelper.cacheDuration,
            firstInstallFormatted = firstInstallFormatted,
            trackingOriginDate = trackingOriginDate,
            lastSyncFormatted = lastSyncFormatted,
            lastSyncAgeMs = lastSyncAge,
            historyRebuiltV2 = rebuiltV2,
            workerStates = workerStates,
            launcherAppsCount = snapshot.launcherApps.size,
            defaultLauncherPkg = snapshot.defaultLauncherPackage ?: "none",
            homePackagesCount = snapshot.homePackages.size,
            imePackagesCount = snapshot.inputMethodPackages.size,
            excludedCount = prefs.excludedFromTrackingPackages.size,
            privateCount = privateSet.size,
            activeShieldsCount = shieldsCount,
            activeGoalsCount = goalsCount,
            activeSchedulesCount = schedulesCount,
            screenTimeTargetMinutes = prefs.screenTimeTargetMinutes,
            globalCurrentStreak = prefs.globalCurrentStreak,
            globalBestStreak = prefs.globalBestStreak,
            bedtimeSummary = bedtimeSummary,
            websiteTodayTotalMs = websiteTotalMs,
            websiteTodayCount = todayWebsites.size,
            todayDate = todayStr,
            elapsedTodayMs = elapsedToday,
            liveGlobalMs = liveGlobal,
            widgetComputedGlobalMs = widgetGlobal,
            dbTodayTotalMs = todayDbTotal,
            dbTodayAppSumFilteredMs = todayDbFilteredSum,
            dbTodayHourlySumMs = todayHourlySum,
            excludedAppsLiveTotalMs = excludedLiveTotal,
            untrackableAppsLiveTotalMs = untrackableLiveTotal,
            lastRawEventAgeMs = lastRawEventAgeMs,
            rawEventCounts = eventCounts,
            keyguardTracked = keyguardHiddenCount > 0,
            activeEngineMode = prefs.screenTimeEngineMode.name,
            rawEventCacheEnabled = prefs.experimentalRawEventCacheEnabled,
            rawEventCacheCount = cachedRawCount,
            standardEngineTodayMs = stdCompMs,
            wellbeingEngineTodayMs = dwbCompMs,
            stayFreeEngineTodayMs = sfCompMs,
            firstScreenEventType = firstScreenEvent,
            hadRawEventsToday = todayEventsResult.hadRawEvents,
            systemBucketSummary = systemBucketSummary,
            hourlyBreakdownToday = hourlyBreakdown,
            topAppsToday = appComparisons.sortedByDescending { maxOf(it.liveMs, it.dbMs) }.take(15),
            sevenDayHistory = sevenDay,
            midnightBoundaryEvents = midnightEvents,
            recentRawEvents = recentRaw.toList(),
            recentSyncLogs = recentSyncLogs,
            recentGraphLogs = recentGraphLogs,
            warnings = warnings
        )
    }

    fun buildPackageAliasMap(s: ScreenTimeDiagnosticSnapshot): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        var nextIndex = 1
        fun register(pkg: String) {
            if (pkg.isBlank() || pkg == "-" || pkg == "none" || pkg == "<private>" || pkg == "android") return
            if (pkg == s.ownPackageName) {
                map[pkg] = "<zenith>"
                return
            }
            if (pkg == s.defaultLauncherPkg && pkg != "none") {
                map[pkg] = "<launcher>"
                return
            }
            if (pkg !in map) {
                map[pkg] = "App #${nextIndex++}"
            }
        }
        s.topAppsToday.forEach { register(it.packageName) }
        register(s.activeForegroundPkg)
        s.midnightBoundaryEvents.forEach { register(it.packageLabel) }
        s.recentRawEvents.forEach { register(it.packageLabel) }
        return map
    }

    fun maskPackage(
        rawPkg: String,
        redactAppNames: Boolean,
        aliasMap: Map<String, String>,
        ownPackageName: String,
        defaultLauncherPkg: String
    ): String {
        if (!redactAppNames) return rawPkg
        if (rawPkg.isBlank() || rawPkg == "-" || rawPkg == "none" || rawPkg == "<private>" || rawPkg == "android") {
            return rawPkg
        }
        if (rawPkg == ownPackageName) return "<zenith>"
        if (rawPkg == defaultLauncherPkg && rawPkg != "none") return "<launcher>"
        return aliasMap[rawPkg] ?: "App (redacted)"
    }

    private fun maskLogLine(line: String, redactAppNames: Boolean, aliasMap: Map<String, String>, ownPkg: String, launcherPkg: String): String {
        if (!redactAppNames) return line
        return LOG_PKG_REGEX.replace(line) { match ->
            val pkg = match.groupValues[1]
            "pkg=${maskPackage(pkg, true, aliasMap, ownPkg, launcherPkg)}"
        }
    }

    fun formatReport(s: ScreenTimeDiagnosticSnapshot, redactAppNames: Boolean = false): String {
        val aliasMap = if (redactAppNames) buildPackageAliasMap(s) else emptyMap()
        fun pkg(raw: String): String = maskPackage(raw, redactAppNames, aliasMap, s.ownPackageName, s.defaultLauncherPkg)
        fun cls(raw: String): String = when {
            raw.isBlank() -> ""
            redactAppNames -> "/Activity"
            else -> "/$raw"
        }

        return buildString {
            appendLine("=== ZENITH USAGE DIAGNOSTICS ===")
            appendLine("Captured: ${s.capturedAtFormatted} (${s.timezoneId} UTC${s.utcOffset})")
            appendLine("Privacy : redactAppNames=$redactAppNames (private apps always redacted)")
            appendLine("App     : ${s.appVersion} [${s.buildFlavor}] | Perf=${s.performanceLevel} | Cache=${formatMs(s.cacheDurationMs)}")
            appendLine("Device  : ${s.deviceInfo} | ${s.androidVersion}")
            appendLine("Locale  : ${s.localeTag} | Weekdays(M-S): ${s.narrowWeekdays.joinToString(" ")}")
            appendLine()

            appendLine("--- HEALTH & RESTRICTIONS ---")
            if (s.warnings.isEmpty()) {
                appendLine("Status: OK (no anomalies detected)")
            } else {
                appendLine("Warnings (${s.warnings.size}):")
                s.warnings.forEach { appendLine("  ! $it") }
            }
            appendLine("UsagePerm=${s.hasUsagePermission} | PM.isInteractive=${s.powerManagerInteractive} | AppState.isScreenOn=${s.appStateScreenOn} | A11y=${s.accessibilityRunning}")
            appendLine("BatteryUnrestricted=${s.ignoringBatteryOptimizations} | ExactAlarms=${s.canScheduleExactAlarms} | PowerSave=${s.powerSaveMode}")
            appendLine("ForegroundApp=${pkg(s.activeForegroundPkg)} | LastRawEventAge=${if (s.lastRawEventAgeMs >= 0) formatMs(s.lastRawEventAgeMs) else "none"}")
            appendLine("DayStart=${s.dayStartLabel} | PreferSystem=${s.preferSystemHistory} | SmartRepair=${s.smartRepairOnRefresh} | HistoryRebuiltV2=${s.historyRebuiltV2}")
            appendLine("Installed=${s.firstInstallFormatted} | TrackingOrigin=${s.trackingOriginDate}")
            appendLine("LastSync=${s.lastSyncFormatted} (age=${if (s.lastSyncAgeMs >= 0) formatMs(s.lastSyncAgeMs) else "n/a"})")
            appendLine("Workers: ${s.workerStates.joinToString(" | ")}")
            appendLine("Packages: launcher=${s.launcherAppsCount} defaultHome=${pkg(s.defaultLauncherPkg)} homes=${s.homePackagesCount} imes=${s.imePackagesCount} excluded=${s.excludedCount} private=${s.privateCount}")
            appendLine("Focus: shields=${s.activeShieldsCount} goals=${s.activeGoalsCount} schedules=${s.activeSchedulesCount} bedtime=${s.bedtimeSummary} target=${s.screenTimeTargetMinutes}m streak=${s.globalCurrentStreak}/${s.globalBestStreak}")
            appendLine("WebsitesToday: count=${s.websiteTodayCount} total=${formatMs(s.websiteTodayTotalMs)}")
            appendLine()

            appendLine("--- TODAY CROSS-CHECK (${s.todayDate}) ---")
            appendLine("ElapsedToday : ${formatMs(s.elapsedTodayMs)}")
            appendLine("LiveEvents   : ${formatMs(s.liveGlobalMs)} (hadRawEvents=${s.hadRawEventsToday})")
            appendLine("WidgetGlobal : ${formatMs(s.widgetComputedGlobalMs)}")
            appendLine("DB TOTAL     : ${s.dbTodayTotalMs?.let { formatMs(it) } ?: "null"}")
            appendLine("DB AppSumFlt : ${formatMs(s.dbTodayAppSumFilteredMs)}")
            appendLine("DB HourlySum : ${formatMs(s.dbTodayHourlySumMs)}")
            appendLine("OmittedLive  : excluded=${formatMs(s.excludedAppsLiveTotalMs)} untrackable=${formatMs(s.untrackableAppsLiveTotalMs)}")
            appendLine("SystemBuckets: ${s.systemBucketSummary}")
            appendLine()

            appendLine("--- HOURLY BREAKDOWN TODAY (NON-ZERO) ---")
            if (s.hourlyBreakdownToday.isEmpty()) {
                appendLine("(none)")
            } else {
                for (hr in s.hourlyBreakdownToday) {
                    val hLabel = String.format(Locale.US, "%02d:00", hr.hour)
                    appendLine("$hLabel | events=${formatMs(hr.eventsMs)} | dbTotal=${formatMs(hr.dbTotalMs)} | dbApps=${formatMs(hr.dbAppSumMs)}")
                }
            }
            appendLine()

            appendLine("--- 7-DAY COMPARISON (DB vs EVENTS) ---")
            for (d in s.sevenDayHistory) {
                val tag = if (d.isToday) "*" else " "
                val dbStr = d.dbTotalMs?.let { formatMs(it) } ?: "null"
                appendLine("$tag${d.date} | events=${formatMs(d.eventsTotalMs)} | db=$dbStr | hourly=${formatMs(d.hourlyTotalMs)} | raw=${d.hadRawEvents}")
            }
            appendLine()

            appendLine("--- TOP APPS TODAY (LIVE vs DB) ---")
            if (s.topAppsToday.isEmpty()) {
                appendLine("(none)")
            } else {
                for (app in s.topAppsToday) {
                    val flags = buildList {
                        if (!app.isTrackable) add("untrackable")
                        if (app.isExcluded) add("excluded")
                    }.joinToString(",").ifEmpty { "ok" }
                    appendLine("${pkg(app.packageName)} | live=${formatMs(app.liveMs)} | db=${formatMs(app.dbMs)} | sess=${app.sessions} | $flags")
                }
            }
            appendLine()

            appendLine("--- RAW EVENT TELEMETRY ---")
            appendLine("KeyguardTracked=${s.keyguardTracked} | FirstScreenEvent=${s.firstScreenEventType}")
            appendLine("CountsToday: ${s.rawEventCounts.entries.joinToString(", ") { "${it.key}=${it.value}" }.ifEmpty { "none" }}")
            if (s.midnightBoundaryEvents.isNotEmpty()) {
                appendLine("Day-boundary events (+/-30m around ${s.dayStartLabel}):")
                for (ev in s.midnightBoundaryEvents) {
                    appendLine("  ${ev.timestampFormatted} ${ev.eventTypeName} ${pkg(ev.packageLabel)}${cls(ev.classSuffix)}")
                }
            }
            appendLine("Last ${s.recentRawEvents.size} significant events:")
            for (ev in s.recentRawEvents) {
                appendLine("  ${ev.timestampFormatted} ${ev.eventTypeName} ${pkg(ev.packageLabel)}${cls(ev.classSuffix)}")
            }

            if (s.recentSyncLogs.isNotEmpty()) {
                appendLine()
                appendLine("--- RECENT SYNC LOGS ---")
                s.recentSyncLogs.forEach {
                    appendLine("  ${maskLogLine(it, redactAppNames, aliasMap, s.ownPackageName, s.defaultLauncherPkg)}")
                }
            }
            if (s.recentGraphLogs.isNotEmpty()) {
                appendLine()
                appendLine("--- RECENT GRAPH LOGS ---")
                s.recentGraphLogs.forEach {
                    appendLine("  ${maskLogLine(it, redactAppNames, aliasMap, s.ownPackageName, s.defaultLauncherPkg)}")
                }
            }
            appendLine("=== END DIAGNOSTICS ===")
        }
    }

    fun formatMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return when {
            h > 0L -> "${h}h ${m}m ${s}s"
            m > 0L -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }

    private fun isScreenLifecycleEvent(type: Int): Boolean =
        type == UsageEvents.Event.SCREEN_INTERACTIVE ||
            type == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
            type == UsageEvents.Event.DEVICE_SHUTDOWN ||
            type == UsageEvents.Event.DEVICE_STARTUP

    private fun isSignificantEvent(type: Int): Boolean =
        type == UsageEvents.Event.ACTIVITY_RESUMED ||
            type == UsageEvents.Event.ACTIVITY_PAUSED ||
            type == UsageEvents.Event.ACTIVITY_STOPPED ||
            type == UsageEvents.Event.SCREEN_INTERACTIVE ||
            type == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
            type == UsageEvents.Event.KEYGUARD_SHOWN ||
            type == UsageEvents.Event.KEYGUARD_HIDDEN ||
            type == UsageEvents.Event.DEVICE_SHUTDOWN ||
            type == UsageEvents.Event.DEVICE_STARTUP

    private fun eventTypeLabel(type: Int): String = when (type) {
        UsageEvents.Event.ACTIVITY_RESUMED -> "RESUMED"
        UsageEvents.Event.ACTIVITY_PAUSED -> "PAUSED"
        UsageEvents.Event.ACTIVITY_STOPPED -> "STOPPED"
        UsageEvents.Event.SCREEN_INTERACTIVE -> "SCR_ON"
        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> "SCR_OFF"
        UsageEvents.Event.KEYGUARD_SHOWN -> "KG_SHOW"
        UsageEvents.Event.KEYGUARD_HIDDEN -> "KG_HIDE"
        UsageEvents.Event.DEVICE_SHUTDOWN -> "SHUTDOWN"
        UsageEvents.Event.DEVICE_STARTUP -> "STARTUP"
        else -> "EV_$type"
    }
}
