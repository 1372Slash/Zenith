package com.etrisad.zenith.ui.viewmodel

import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.UsageGraphLogBuffer
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.AppStateHolder
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*

data class DailyUsage(
    val date: Long,
    val totalTime: Long,
    val hasDatabaseRecord: Boolean = false,
    val hasSystemData: Boolean = false,
    val isLive: Boolean = false
)

sealed class UsageRecord {
    data class Database(val entity: DailyUsageEntity) : UsageRecord()
    data class Live(val packageName: String, val usageTimeMillis: Long) : UsageRecord()
}

enum class RepairMode { SYSTEM, DATABASE_RECALC }

data class UsageHistoryGroup(
    val date: String,
    val records: List<UsageRecord>,
    val totalTimeMillis: Long,
    val hasDatabaseRecord: Boolean = false,
    val hasSystemData: Boolean = false,
    val isMissing: Boolean = false,
    val isLive: Boolean = false,
    val hasSnapshot: Boolean = false,
    val hasHourlyUsage: Boolean = false,
    val hasPiechartData: Boolean = false,
    val systemTotalMillis: Long = 0L,
    val databaseAppSumMillis: Long = 0L,
    val shieldTotalMillis: Long = 0L,
    val goalTotalMillis: Long = 0L,
    val otherTotalMillis: Long = 0L
)

@OptIn(kotlinx.coroutines.FlowPreview::class, ExperimentalCoroutinesApi::class)
class UsageHistoryManager(
    private val context: Context,
    private val shieldRepository: ShieldRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val scope: CoroutineScope
) {
    @Volatile
    var dayStartHour: Int = 0
    @Volatile
    var dayStartMinute: Int = 0

    suspend fun getLauncherInfo(): Pair<Set<String>, String?> = withContext(Dispatchers.IO) {
        val snapshot = UsagePackageFilter.getSnapshot(context)
        snapshot.launcherApps to snapshot.defaultLauncherPackage
    }

    private var midnightCacheTime = 0L
    private var midnightCacheKey = -1
    private val dayStartCache = mutableMapOf<Int, Long>()

    fun getMidnight(offsetDaysFromToday: Int = 0): Long {
        val now = System.currentTimeMillis()
        val key = dayStartHour * 60 + dayStartMinute
        synchronized(dayStartCache) {
            if (now - midnightCacheTime > 60_000L || midnightCacheKey != key) {
                dayStartCache.clear()
                midnightCacheTime = now
                midnightCacheKey = key
            }
            dayStartCache[offsetDaysFromToday]?.let { return it }
            var dayStart = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
            if (offsetDaysFromToday > 0) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = dayStart
                    add(Calendar.DAY_OF_YEAR, -offsetDaysFromToday)
                }
                dayStart = DateTimeUtils.getDayStartForDate(cal.timeInMillis, dayStartHour, dayStartMinute)
            }
            dayStartCache[offsetDaysFromToday] = dayStart
            return dayStart
        }
    }

    companion object {
        private val dateFormatTL = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }
        private val TOTAL_PACKAGES = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")
    }

    private data class AppRepairResult(
        val entities: List<DailyUsageEntity>,
        val appSum: Long,
        val shieldSum: Long,
        val goalSum: Long
    )

    private data class RepairTotals(
        val total: Long,
        val shieldTotal: Long,
        val goalTotal: Long,
        val otherTotal: Long
    )

    fun getDateFormat(): SimpleDateFormat = dateFormatTL.get()!!

    val allDatabaseUsage: Flow<List<DailyUsageEntity>> = shieldRepository.getRecentUsage(30)
        .debounce(300)
        .distinctUntilChanged()

    private val _globalFallbackMap = MutableStateFlow<Map<String, List<UsageRecord.Live>>>(emptyMap())
    val globalFallbackMap: StateFlow<Map<String, List<UsageRecord.Live>>> = _globalFallbackMap.asStateFlow()

    val fullUsageHistory: Flow<List<UsageHistoryGroup>> = combine(
        allDatabaseUsage,
        shieldRepository.getDatesWithHourlyUsage(),
        _globalFallbackMap,
        userPreferencesRepository.userPreferencesFlow
    ) { dbList, hourlyDates, fallbackMap, prefs ->
        val dateFormat = getDateFormat()
        val now = System.currentTimeMillis()
        val todayStartMillis = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val todayStr = dateFormat.format(Date(todayStartMillis))
        val preferSystem = prefs.preferSystemUsageHistory
        val excludePackages = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages
        )

        val earliestDateStr = dbList.lastOrNull()?.date
            ?: dateFormat.format(Calendar.getInstance().apply { timeInMillis = todayStartMillis; add(Calendar.DAY_OF_YEAR, -7) }.time)
        val earliestCal = Calendar.getInstance().apply {
            time = dateFormat.parse(earliestDateStr) ?: time
        }

        val groups = ArrayList<UsageHistoryGroup>(31)
        val cal = Calendar.getInstance().apply { timeInMillis = todayStartMillis }

        val dbRecordsByDate = dbList.groupBy { it.date }
        val hourlyDatesSet = hourlyDates.toSet()

        var dayCount = 0
        while (!cal.before(earliestCal) && dayCount < 30) {
            dayCount++
            val dateStr = dateFormat.format(cal.time)
            val isToday = dateStr == todayStr

            val rawDbRecords = dbRecordsByDate[dateStr] ?: emptyList()
            val dbRecords = rawDbRecords.filter { it.packageName in TOTAL_PACKAGES || it.packageName !in excludePackages }
            val dbTotal = ScreenUsageHelper.computeFilteredDailyTotal(rawDbRecords, excludePackages) ?: 0L

            val actualSystemRecords = (fallbackMap[dateStr] ?: emptyList())
                .filter { it.packageName == "TOTAL" || it.packageName !in excludePackages }
            val systemTotal = actualSystemRecords
                .filter { it.packageName != "TOTAL" }
                .sumOf { it.usageTimeMillis }
                .takeIf { it > 0L }
                ?: (actualSystemRecords.find { it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L)

            val hasHourly = hourlyDatesSet.contains(dateStr)
            val hasSnap = dbRecords.any { it.packageName !in TOTAL_PACKAGES }
            val hasPiechart = dbRecords.any {
                it.packageName == "SHIELD_TOTAL" || it.packageName == "GOAL_TOTAL" || it.packageName == "OTHER_TOTAL"
            }

            val dbShieldTotal = dbRecords.find { it.packageName == "SHIELD_TOTAL" }?.usageTimeMillis ?: 0L
            val dbGoalTotal = dbRecords.find { it.packageName == "GOAL_TOTAL" }?.usageTimeMillis ?: 0L
            val dbOtherTotal = dbRecords.find { it.packageName == "OTHER_TOTAL" }?.usageTimeMillis ?: 0L
            val dbAppSum = dbRecords.filter { it.packageName !in TOTAL_PACKAGES }
                .sumOf { it.usageTimeMillis }

            if (isToday) {
                val liveRecords = mutableListOf<UsageRecord>()
                dbRecords.forEach { liveRecords.add(UsageRecord.Database(it)) }
                if (actualSystemRecords.isNotEmpty()) {
                    liveRecords.addAll(actualSystemRecords)
                }
                groups.add(
                    UsageHistoryGroup(
                        date = dateStr,
                        records = liveRecords,
                        totalTimeMillis = if (preferSystem && actualSystemRecords.isNotEmpty()) systemTotal else dbTotal,
                        hasDatabaseRecord = dbRecords.isNotEmpty(),
                        hasSystemData = actualSystemRecords.isNotEmpty(),
                        isLive = true,
                        hasSnapshot = hasSnap,
                        hasHourlyUsage = hasHourly,
                        hasPiechartData = true,
                        systemTotalMillis = systemTotal,
                        databaseAppSumMillis = dbAppSum,
                        shieldTotalMillis = dbShieldTotal,
                        goalTotalMillis = dbGoalTotal,
                        otherTotalMillis = dbOtherTotal
                    )
                )
            } else if (dbRecords.isEmpty() && actualSystemRecords.isEmpty()) {
                groups.add(
                    UsageHistoryGroup(
                        date = dateStr,
                        records = emptyList(),
                        totalTimeMillis = 0L,
                        isMissing = true,
                        hasSnapshot = false,
                        hasHourlyUsage = hasHourly,
                        systemTotalMillis = 0L,
                        databaseAppSumMillis = 0L
                    )
                )
            } else if (dbRecords.isEmpty() && actualSystemRecords.isNotEmpty()) {
                groups.add(
                    UsageHistoryGroup(
                        date = dateStr,
                        records = actualSystemRecords,
                        totalTimeMillis = if (preferSystem) systemTotal else 0L,
                        hasSystemData = true,
                        hasSnapshot = false,
                        hasHourlyUsage = hasHourly,
                        systemTotalMillis = systemTotal,
                        databaseAppSumMillis = 0L
                    )
                )
            } else {
                val combinedRecords = mutableListOf<UsageRecord>()
                combinedRecords.addAll(dbRecords.map { UsageRecord.Database(it) })
                if (actualSystemRecords.isNotEmpty()) {
                    combinedRecords.addAll(actualSystemRecords)
                }
                groups.add(
                    UsageHistoryGroup(
                        date = dateStr,
                        records = combinedRecords,
                        totalTimeMillis = if (preferSystem && dbTotal == 0L && systemTotal > 0L) systemTotal else dbTotal,
                        hasDatabaseRecord = true,
                        hasSystemData = actualSystemRecords.isNotEmpty(),
                        hasSnapshot = hasSnap,
                        hasHourlyUsage = hasHourly,
                        hasPiechartData = hasPiechart,
                        systemTotalMillis = systemTotal,
                        databaseAppSumMillis = dbAppSum,
                        shieldTotalMillis = dbShieldTotal,
                        goalTotalMillis = dbGoalTotal,
                        otherTotalMillis = dbOtherTotal
                    )
                )
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        groups
    }.debounce(200)
        .flowOn(Dispatchers.Default)

    val repairableData: Flow<List<UsageHistoryGroup>> = combine(
        fullUsageHistory,
        userPreferencesRepository.userPreferencesFlow
    ) { groups, prefs ->
        if (prefs.allowRepairNonUnavailable) {
            groups.filter { (it.hasSystemData || it.hasDatabaseRecord) && !it.isLive }
        } else {
            groups.filter { (it.isMissing || !it.hasDatabaseRecord) && it.hasSystemData && !it.isLive }
        }
    }

    private val _isRepairing = MutableStateFlow(false)
    val isRepairing = _isRepairing.asStateFlow()

    private val _systemOnlyUsageHistory = MutableStateFlow<List<DailyUsage>>(emptyList())
    val systemOnlyUsageHistory: StateFlow<List<DailyUsage>> = _systemOnlyUsageHistory.asStateFlow()

    fun fetchSystemOnlyUsageHistory() {
        scope.launch(Dispatchers.Default) {
            try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val snapshot = UsagePackageFilter.getSnapshot(context)
                val excludePackages = UsagePackageFilter.buildExcludedPackages(
                    context = context,
                    excludedFromTracking = SharedMonitoringState.excludedFromTrackingPackages,
                    privatePackages = SharedMonitoringState.privatePackages,
                    snapshot = snapshot
                )

                val now = System.currentTimeMillis()
                val isInteractiveNow = pm?.isInteractive ?: AppStateHolder.isScreenOn.value
                val history = ArrayList<DailyUsage>(21)

                for (i in 0 until 21) {
                    val start = getMidnight(i)
                    val end = if (i == 0) now else getMidnight(i - 1)
                    val isToday = i == 0
                    val maxAllowed = (end - start).coerceIn(0L, 86_400_000L)

                    val windowUsage = withContext(Dispatchers.IO) {
                        ScreenUsageHelper.fetchUsageForWindow(
                            usageStatsManager = usm,
                            windowStart = start,
                            windowEnd = end,
                            includeHourly = false,
                            isLiveWindow = isToday,
                            isInteractiveAtEnd = if (isToday) isInteractiveNow else null
                        )
                    }

                    val rawMap = if (!isToday && !windowUsage.hadRawEvents && i >= 7) {
                        withContext(Dispatchers.IO) {
                            ScreenUsageHelper.fetchHistoricalBucketFallback(usm, start, end)
                        }
                    } else {
                        windowUsage.appUsageMap
                    }

                    var dayTotal = 0L
                    for ((pkg, time) in rawMap) {
                        if (time > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, snapshot)) {
                            dayTotal += time.coerceAtMost(maxAllowed)
                        }
                    }
                    dayTotal = dayTotal.coerceAtMost(maxAllowed)

                    history.add(
                        DailyUsage(
                            date = start,
                            totalTime = dayTotal,
                            hasDatabaseRecord = false,
                            hasSystemData = true,
                            isLive = isToday
                        )
                    )
                }

                _systemOnlyUsageHistory.value = history.reversed()
                val nonZero = history.count { it.totalTime > 0 }
                DbLogBuffer.d("ZenithDB", "SYS_HISTORY_DONE: days=${history.size} nonZero=$nonZero")
                val sysTotals = history.joinToString(" ") { "${getDateFormat().format(Date(it.date))}=${it.totalTime}" }
                UsageGraphLogBuffer.d("GRAPH_SYS", "SYS_ONLY_HISTORY: days=${history.size} nonZero=$nonZero totals=[$sysTotals]")
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithDB", "SYS_HISTORY_FAILED: ${e::class.simpleName}: ${e.message}")
            }
        }
    }

    suspend fun setAllowRepairNonUnavailable(enabled: Boolean) {
        userPreferencesRepository.setAllowRepairNonUnavailable(enabled)
    }

    private val refreshMutex = Mutex()

    suspend fun repairData(date: String, mode: RepairMode = RepairMode.SYSTEM) {
        refreshMutex.withLock {
            repairDataInternal(date, mode)
        }
    }

    suspend fun repairDataInternal(date: String, mode: RepairMode = RepairMode.SYSTEM) {
        val prefs = userPreferencesRepository.userPreferencesFlow.first()
        val now = System.currentTimeMillis()
        val todayStr = DateTimeUtils.getDayStartDateString(now, prefs.dayStartHour, prefs.dayStartMinute)
        val excludePackages = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages
        )

        val dbRecords = shieldRepository.getDailyUsagesForDateSync(date)
        val dbAppRecords = dbRecords.filterNot { it.packageName in TOTAL_PACKAGES || it.packageName in excludePackages }

        val recordsToUse = resolveRepairRecords(date, mode, prefs.allowRepairNonUnavailable, dbAppRecords, excludePackages)
        if (recordsToUse.isNullOrEmpty()) {
            DbLogBuffer.w("ZenithDB", "REPAIR_SKIP: date=$date mode=${mode.name} reason=no_source_records")
            return
        }

        _isRepairing.value = true
        try {
            shieldRepository.isShieldsLoaded.first { it }

            val allShields = shieldRepository.allShields.first()
            val shieldPkgs = allShields.filter { it.type == FocusType.SHIELD }.map { it.packageName }.toSet()
            val goalPkgs = allShields.filter { it.type == FocusType.GOAL }.map { it.packageName }.toSet()

            val appRepair = buildAppRepair(
                date = date,
                mode = mode,
                records = recordsToUse,
                existingByPackage = dbAppRecords.associateBy { it.packageName },
                shieldPackages = shieldPkgs,
                goalPackages = goalPkgs,
                excludePackages = excludePackages
            )
            val totals = computeRepairTotals(date, todayStr, prefs.dayStartHour, prefs.dayStartMinute, appRepair)

            val entitiesToInsert = ArrayList<DailyUsageEntity>(appRepair.entities.size + 4)
            entitiesToInsert.addAll(appRepair.entities)
            appendTotalEntities(entitiesToInsert, date, totals)

            shieldRepository.replaceDailyUsageForDate(date, entitiesToInsert)
            userPreferencesRepository.refreshGlobalStreak(shieldRepository)
            DbLogBuffer.d("ZenithDB", "REPAIR_DONE: date=$date mode=${mode.name} apps=${appRepair.entities.size} total=${totals.total}ms")
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "REPAIR_FAILED: date=$date mode=${mode.name} ${e::class.simpleName}: ${e.message}")
        } finally {
            _isRepairing.value = false
        }
    }

    private fun resolveRepairRecords(
        date: String,
        mode: RepairMode,
        allowRepairNonUnavailable: Boolean,
        dbAppRecords: List<DailyUsageEntity>,
        excludePackages: Set<String>
    ): List<UsageRecord.Live>? = when (mode) {
        RepairMode.SYSTEM -> _globalFallbackMap.value[date]
            ?.filter { it.packageName == "TOTAL" || it.packageName !in excludePackages }
            ?.takeIf { it.isNotEmpty() }
            ?: if (allowRepairNonUnavailable) {
                dbAppRecords.map { UsageRecord.Live(it.packageName, it.usageTimeMillis) }
            } else {
                null
            }
        RepairMode.DATABASE_RECALC -> dbAppRecords.map { UsageRecord.Live(it.packageName, it.usageTimeMillis) }
    }

    private fun buildAppRepair(
        date: String,
        mode: RepairMode,
        records: List<UsageRecord.Live>,
        existingByPackage: Map<String, DailyUsageEntity>,
        shieldPackages: Set<String>,
        goalPackages: Set<String>,
        excludePackages: Set<String>
    ): AppRepairResult {
        val entities = ArrayList<DailyUsageEntity>(records.size)
        var appSum = 0L
        var shieldSum = 0L
        var goalSum = 0L
        val now = System.currentTimeMillis()

        for (record in records) {
            if (record.packageName in TOTAL_PACKAGES || record.packageName in excludePackages) continue

            val existing = existingByPackage[record.packageName]
            val finalUsage = if (mode == RepairMode.SYSTEM) {
                record.usageTimeMillis
            } else {
                existing?.usageTimeMillis ?: record.usageTimeMillis
            }
            if (finalUsage <= 0L) continue

            entities += DailyUsageEntity(
                date = date,
                packageName = record.packageName,
                usageTimeMillis = finalUsage,
                lastUpdated = now
            )
            appSum += finalUsage
            when {
                record.packageName in shieldPackages -> shieldSum += finalUsage
                record.packageName in goalPackages -> goalSum += finalUsage
            }
        }

        return AppRepairResult(entities, appSum, shieldSum, goalSum)
    }

    private fun computeRepairTotals(
        date: String,
        todayStr: String,
        dayStartHour: Int,
        dayStartMinute: Int,
        appRepair: AppRepairResult
    ): RepairTotals {
        val maxAllowed = if (date == todayStr) {
            DateTimeUtils.getOffsetsFromDayStart(System.currentTimeMillis(), dayStartHour, dayStartMinute)
        } else {
            86_400_000L
        }
        val finalTotal = appRepair.appSum.coerceAtMost(maxAllowed)
        val finalShieldTotal = appRepair.shieldSum.coerceAtMost(finalTotal)
        val finalGoalTotal = appRepair.goalSum.coerceAtMost(finalTotal)
        val otherTotal = (finalTotal - (finalShieldTotal + finalGoalTotal)).coerceAtLeast(0L)

        return RepairTotals(finalTotal, finalShieldTotal, finalGoalTotal, otherTotal)
    }

    private fun appendTotalEntities(
        target: MutableList<DailyUsageEntity>,
        date: String,
        totals: RepairTotals
    ) {
        val now = System.currentTimeMillis()
        target += DailyUsageEntity(date = date, packageName = "TOTAL", usageTimeMillis = totals.total, lastUpdated = now)
        target += DailyUsageEntity(date = date, packageName = "SHIELD_TOTAL", usageTimeMillis = totals.shieldTotal, lastUpdated = now)
        target += DailyUsageEntity(date = date, packageName = "GOAL_TOTAL", usageTimeMillis = totals.goalTotal, lastUpdated = now)
        target += DailyUsageEntity(date = date, packageName = "OTHER_TOTAL", usageTimeMillis = totals.otherTotal, lastUpdated = now)
    }

    private fun systemFallbackSummary(): String {
        if (_globalFallbackMap.value.isEmpty()) return "empty"
        return _globalFallbackMap.value.entries
            .sortedBy { it.key }
            .joinToString(" ", limit = 14, truncated = "...") { (date, records) ->
                "$date=${records.find { it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L}"
            }
    }

    fun clearGlobalFallback() {
        UsageGraphLogBuffer.d("GRAPH_SYS", "FALLBACK_CLEARED: system fallback cache dropped previous=[${systemFallbackSummary()}]")
        _globalFallbackMap.value = emptyMap()
        lastFullFallbackRefresh = 0L
        lastTodayFallbackRefresh = 0L
    }

    private var lastFullFallbackRefresh = 0L
    private var lastTodayFallbackRefresh = 0L
    @Volatile
    private var isUpdatingFullHistory = false

    suspend fun updateGlobalFallback(forceFull: Boolean = false) {
        refreshMutex.withLock {
            updateGlobalFallbackInternal(forceFull)
        }
    }

    suspend fun updateGlobalFallbackInternal(forceFull: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceFull && now - lastTodayFallbackRefresh < 60_000L && _globalFallbackMap.value.isNotEmpty()) {
            DbLogBuffer.d("ZenithDB", "FALLBACK_THROTTLED: forceFull=false cacheDays=${_globalFallbackMap.value.size}")
            return@withContext
        }
        lastTodayFallbackRefresh = now
        val isFullNeeded = forceFull || _globalFallbackMap.value.isEmpty() || (now - lastFullFallbackRefresh > 3_600_000L)

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val snapshot = UsagePackageFilter.getSnapshot(context)
        val excludePackages = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = SharedMonitoringState.excludedFromTrackingPackages,
            privatePackages = SharedMonitoringState.privatePackages,
            snapshot = snapshot
        )

        if (isFullNeeded && !isUpdatingFullHistory) {
            lastFullFallbackRefresh = now
            if (forceFull) {
                updateFullHistoryFallbackInternal()
            } else {
                scope.launch(Dispatchers.IO) {
                    updateFullHistoryFallbackInternal()
                }
            }
        }

        val todayStart = getMidnight(0)
        val todayStr = getDateFormat().format(Date(todayStart))
        val elapsedToday = (now - todayStart).coerceAtLeast(0L)

        val todayDetailed = ScreenUsageHelper.fetchDetailedUsageToday(
            usm,
            dayStartHour = dayStartHour,
            dayStartMinute = dayStartMinute
        )
        val hasDevOverride = com.etrisad.zenith.util.DevUsageOverrideStore.hasAnyAppOverride(todayStr)
        val todayLiveRecords = todayDetailed.appUsageMap.mapNotNull { (pkg, time) ->
            if (time <= 0L || !UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, snapshot)) {
                null
            } else {
                val cap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(pkg, todayStr)) {
                    86_400_000L
                } else {
                    elapsedToday
                }
                UsageRecord.Live(pkg, time.coerceAtMost(cap))
            }
        }.toMutableList()

        val totalCap = if (hasDevOverride) 86_400_000L else elapsedToday
        val todayTotal = todayLiveRecords.sumOf { it.usageTimeMillis }.coerceAtMost(totalCap)
        if (todayTotal > 0L) {
            todayLiveRecords.add(UsageRecord.Live("TOTAL", todayTotal))
        }

        _globalFallbackMap.update { current ->
            val mutable = current.toMutableMap()
            if (todayLiveRecords.isNotEmpty()) {
                mutable[todayStr] = todayLiveRecords
            } else {
                mutable.remove(todayStr)
            }
            mutable
        }

        val todayApps = todayLiveRecords.count { it.packageName != "TOTAL" }
        DbLogBuffer.d("ZenithDB", "FALLBACK_TODAY: date=$todayStr apps=$todayApps total=${todayTotal}ms fullNeeded=$isFullNeeded")
        UsageGraphLogBuffer.d("GRAPH_SYS", "FALLBACK_TODAY: date=$todayStr apps=$todayApps total=${todayTotal}ms fullNeeded=$isFullNeeded cache=[${systemFallbackSummary()}]")
    }

    private suspend fun updateFullHistoryFallbackInternal() {
        if (isUpdatingFullHistory) {
            DbLogBuffer.d("ZenithDB", "FALLBACK_FULL_SKIP: reason=already_running")
            return
        }
        isUpdatingFullHistory = true
        try {
            val now = System.currentTimeMillis()
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val snapshot = UsagePackageFilter.getSnapshot(context)
            val excludePackages = UsagePackageFilter.buildExcludedPackages(
                context = context,
                excludedFromTracking = SharedMonitoringState.excludedFromTrackingPackages,
                privatePackages = SharedMonitoringState.privatePackages,
                snapshot = snapshot
            )
            val results = fetchFallbackForDays(1..20, usm, snapshot, excludePackages, now)
            val filled = results.count { it.second.isNotEmpty() }
            _globalFallbackMap.update { current ->
                val mutable = current.toMutableMap()
                for ((dateKey, records) in results) {
                    if (records.isNotEmpty()) mutable[dateKey] = records
                    else mutable.remove(dateKey)
                }
                mutable
            }
            DbLogBuffer.d("ZenithDB", "FALLBACK_FULL_DONE: filled=$filled/20 days=${_globalFallbackMap.value.size}")
            UsageGraphLogBuffer.d("GRAPH_SYS", "FALLBACK_FULL: filled=$filled/20 cache=[${systemFallbackSummary()}]")
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "FALLBACK_FULL_FAILED: ${e::class.simpleName}: ${e.message}")
        } finally {
            isUpdatingFullHistory = false
        }
    }

    private suspend fun fetchFallbackForDays(
        range: IntRange,
        usm: UsageStatsManager,
        snapshot: UsagePackageFilter.PackageSnapshot,
        excludePackages: Set<String>,
        now: Long
    ): List<Pair<String, List<UsageRecord.Live>>> = coroutineScope {
        range.map { i ->
            async {
                val dateFormat = getDateFormat()
                val start = getMidnight(i)
                val end = if (i == 0) now else getMidnight(i - 1)
                val dateStr = dateFormat.format(Date(start))
                val maxAllowedForDay = if (i == 0) (now - start).coerceAtLeast(0L) else 86_400_000L

                val windowResult = ScreenUsageHelper.fetchUsageForWindow(
                    usageStatsManager = usm,
                    windowStart = start,
                    windowEnd = end,
                    includeHourly = false,
                    isLiveWindow = i == 0,
                    isInteractiveAtEnd = if (i == 0) AppStateHolder.isScreenOn.value else null
                )

                val sourceMap = if (i > 0 && !windowResult.hadRawEvents && i >= 7) {
                    ScreenUsageHelper.fetchHistoricalBucketFallback(usm, start, end)
                } else {
                    windowResult.appUsageMap
                }

                val dayRecords = mutableListOf<UsageRecord.Live>()
                var dayTotalSum = 0L
                sourceMap.forEach { (pkg, time) ->
                    if (time <= 0L) return@forEach
                    if (!UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, snapshot)) return@forEach
                    val cappedTime = time.coerceAtMost(maxAllowedForDay)
                    dayTotalSum += cappedTime
                    dayRecords.add(UsageRecord.Live(pkg, cappedTime))
                }
                if (dayTotalSum > 0L) {
                    val finalTotal = dayTotalSum.coerceAtMost(maxAllowedForDay)
                    dayRecords.add(UsageRecord.Live("TOTAL", finalTotal))
                    dateStr to dayRecords.sortedByDescending { it.usageTimeMillis }
                } else {
                    dateStr to emptyList()
                }
            }
        }.awaitAll()
    }

    suspend fun updatePackageFallback(packageName: String): Map<String, Long> = withContext(Dispatchers.IO) {
        if (packageName in SharedMonitoringState.privatePackages) return@withContext emptyMap()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val dateFormat = getDateFormat()
        val result = HashMap<String, Long>()
        val now = System.currentTimeMillis()
        for (i in 0..30) {
            val start = getMidnight(i)
            val end = if (i == 0) now else getMidnight(i - 1)
            val dateStr = dateFormat.format(Date(start))
            val maxAllowed = (end - start).coerceIn(0L, 86_400_000L)
            val windowResult = ScreenUsageHelper.fetchUsageForWindow(
                usageStatsManager = usm,
                windowStart = start,
                windowEnd = end,
                includeHourly = false,
                isLiveWindow = i == 0,
                isInteractiveAtEnd = if (i == 0) AppStateHolder.isScreenOn.value else null
            )
            val dayUsage = if (i > 0 && !windowResult.hadRawEvents && i >= 7) {
                ScreenUsageHelper.fetchHistoricalBucketFallback(usm, start, end)[packageName] ?: 0L
            } else {
                windowResult.appUsageMap[packageName] ?: 0L
            }
            if (dayUsage > 0L) {
                result[dateStr] = dayUsage.coerceAtMost(maxAllowed)
            }
        }
        result
    }

    val todayHourlyUsage: Flow<List<HourlyUsageEntity>> = allDatabaseUsage.flatMapLatest {
        val today = DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)
        shieldRepository.getHourlyUsageForDate(today)
    }.flowOn(Dispatchers.Default)
}
