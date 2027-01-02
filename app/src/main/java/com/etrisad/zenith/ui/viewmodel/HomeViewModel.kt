package com.etrisad.zenith.ui.viewmodel

import android.app.usage.UsageStatsManager
import android.app.usage.UsageEvents
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.UsageGraphLogBuffer
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.model.IncentiveTier
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import kotlinx.coroutines.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter

@Immutable
data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val totalTimeVisible: Long,
    val hasDatabaseRecord: Boolean = false,
    val hasSystemData: Boolean = false,
    val isLive: Boolean = false,
    val sessionCount: Int = 0,
    val lastTimeUsed: Long = 0L
)

data class AppDetailUiState(
    val packageName: String = "",
    val appName: String = "",
    val type: FocusType? = null,
    val todayUsage: Long = 0L,
    val yesterdayUsage: Long = 0L,
    val averageUsage: Long = 0L,
    val totalSessions: Int = 0,
    val peakHour: Int = -1,
    val percentageChange: Float = 0f,
    val usageHistory: List<DailyUsage> = emptyList(),
    val hourlyUsage: List<Long> = emptyList(),
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val shieldEntity: ShieldEntity? = null,
    val isPaused: Boolean = false,
    val pauseEndTimestamp: Long = 0L,
    val sinceLastChargeUsage: Long = 0L,
    val lastResetTimestamp: Long = 0L,
    val batteryStatsResetEnabled: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isLoading: Boolean = true
)

data class HourlyUsageInfo(
    val hour: Int,
    val usageTimeMillis: Long,
    val apps: List<AppUsageInfo> = emptyList(),
    val hasDatabaseRecord: Boolean = false,
    val hasSystemData: Boolean = false,
    val isLive: Boolean = false
)

@Immutable
data class HomeUiState(
    val totalScreenTime: Long = 0L,
    val yesterdayScreenTime: Long = 0L,
    val percentageChange: Float = 0f,
    val dailyUsageHistory: List<DailyUsage> = emptyList(),
    val hourlyUsage: List<HourlyUsageInfo> = emptyList(),
    val snapshotStamps: List<AppUsageInfo> = emptyList(),
    val topApps: List<AppUsageInfo> = emptyList(),
    val allAppsUsage: List<AppUsageInfo> = emptyList(),
    val websiteUsage: List<AppUsageInfo> = emptyList(),
    val activeShields: List<ShieldEntity> = emptyList(),
    val activeGoals: List<ShieldEntity> = emptyList(),
    val shieldSortType: ShieldSortType = ShieldSortType.ALPHABETICAL,
    val goalSortType: ShieldSortType = ShieldSortType.ALPHABETICAL,
    val hourlySortType: HourlySortType = HourlySortType.USAGE_TIME,
    val globalCurrentStreak: Int = 0,
    val globalBestStreak: Int = 0,
    val targetMillis: Long = 0L,
    val weeklyAvgTime: Long = 0L,
    val weeklyTopApps: List<AppUsageInfo> = emptyList(),
    val shieldUsage: Long = 0L,
    val goalUsage: Long = 0L,
    val otherUsage: Long = 0L,
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartTime: String = "22:00",
    val bedtimeEndTime: String = "07:00",
    val bedtimeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val selectedDateMillis: Long = 0L,
    val isLoading: Boolean = true,
    val uninstalledShieldPackageNames: Set<String> = emptySet(),
    val incentiveProgress: Float = 0f,
    val incentiveTier: IncentiveTier = IncentiveTier.UNLOCKED,
    val bonusUsesLeft: Int = 0
)

enum class StatsRange(val days: Int, val label: String) {
    MONTHLY(30, "Monthly"),
    YEARLY(365, "Yearly")
}

@OptIn(kotlinx.coroutines.FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    context: Context,
    private val shieldRepository: ShieldRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val context = context.applicationContext

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _selectedStatsRange = MutableStateFlow(StatsRange.MONTHLY)
    val selectedStatsRange: StateFlow<StatsRange> = _selectedStatsRange.asStateFlow()

    private val _selectedPeriodOffset = MutableStateFlow(0)
    val selectedPeriodOffset: StateFlow<Int> = _selectedPeriodOffset.asStateFlow()

    fun selectStatsRange(range: StatsRange) {
        _selectedStatsRange.value = range
        _selectedPeriodOffset.value = 0
    }
    fun prevPeriod() { _selectedPeriodOffset.value = _selectedPeriodOffset.value + 1 }
    fun nextPeriod() { if (_selectedPeriodOffset.value > 0) _selectedPeriodOffset.value = _selectedPeriodOffset.value - 1 }

    private val _perAppStatsRange = MutableStateFlow(StatsRange.MONTHLY)
    val perAppStatsRange: StateFlow<StatsRange> = _perAppStatsRange.asStateFlow()
    private val _perAppPeriodOffset = MutableStateFlow(0)
    val perAppPeriodOffset: StateFlow<Int> = _perAppPeriodOffset.asStateFlow()
    fun selectPerAppRange(range: StatsRange) { _perAppStatsRange.value = range; _perAppPeriodOffset.value = 0 }
    fun prevPerAppPeriod() { _perAppPeriodOffset.value = _perAppPeriodOffset.value + 1 }
    fun nextPerAppPeriod() { if (_perAppPeriodOffset.value > 0) _perAppPeriodOffset.value = _perAppPeriodOffset.value - 1 }
    fun getPerAppPeriodLabel(range: StatsRange, offset: Int): String = getPeriodLabel(range, offset)
    fun getPeriodRangeLabel(range: StatsRange, offset: Int): String {
        val (startStr, endStr) = getDateRangeForPeriod(range, offset)
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val start = try { parser.parse(startStr)?.time ?: 0L } catch (_: Exception) { 0L }
        val end = try { parser.parse(endStr)?.time ?: 0L } catch (_: Exception) { 0L }
        if (start == 0L || end == 0L) return getPeriodLabel(range, offset)
        return com.etrisad.zenith.util.DateTimeUtils.formatDateRange(start, end)
    }

    fun getPeriodLabel(range: StatsRange, offset: Int): String {
        val cal = java.util.Calendar.getInstance()
        return when (range) {
            StatsRange.MONTHLY -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.MONTH, -offset)
                val fmt = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault())
                if (offset == 0) "This month" else fmt.format(cal.time)
            }
            StatsRange.YEARLY -> {
                cal.set(java.util.Calendar.DAY_OF_YEAR, 1)
                cal.add(java.util.Calendar.YEAR, -offset)
                val fmt = java.text.SimpleDateFormat("yyyy", java.util.Locale.getDefault())
                fmt.format(cal.time)
            }
        }
    }

    private fun getDateRangeForPeriod(range: StatsRange, offset: Int): Pair<String, String> {
        val cal = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        return when (range) {
            StatsRange.MONTHLY -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.MONTH, -offset)
                val start = fmt.format(cal.time)
                cal.set(java.util.Calendar.DAY_OF_MONTH, cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                val end = fmt.format(cal.time)
                start to end
            }
            StatsRange.YEARLY -> {
                cal.set(java.util.Calendar.DAY_OF_YEAR, 1)
                cal.add(java.util.Calendar.YEAR, -offset)
                val start = fmt.format(cal.time)
                cal.set(java.util.Calendar.MONTH, 11)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 31)
                val end = fmt.format(cal.time)
                start to end
            }
        }
    }
    fun getPeriodDayMillis(range: StatsRange, offset: Int): List<Long> {
        val (startStr, endStr) = getDateRangeForPeriod(range, offset)
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val startDate = try { parser.parse(startStr) } catch (_: Exception) { null } ?: return emptyList()
        val endDate = try { parser.parse(endStr) } catch (_: Exception) { null } ?: return emptyList()
        if (endDate.before(startDate)) return emptyList()
        val cal = java.util.Calendar.getInstance().apply {
            time = startDate
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = java.util.Calendar.getInstance().apply {
            time = endDate
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return buildList {
            while (!cal.time.after(endCal.time)) {
                add(cal.timeInMillis)
                cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    fun getLongTermAppUsage(range: StatsRange): Flow<List<AppUsageInfo>> {
        return getLongTermAppUsage(range, 0)
    }
    fun getLongTermTotal(range: StatsRange, offset: Int): Flow<Long> {
        return getLongTermAppUsage(range, offset).map { list -> list.sumOf { it.totalTimeVisible } }
    }
    val earliestDataDate: StateFlow<String?> = flow {
        emit(shieldRepository.getEarliestDataDate())
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Lazily, null)
    fun dataStartNoteFor(periodDays: List<Long>): String? {
        val earliest = earliestDataDate.value ?: return null
        if (periodDays.isEmpty()) return null
        val keyFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH)
        if (keyFmt.format(java.util.Date(periodDays.first())) < earliest) {
            val parsed = try { keyFmt.parse(earliest) } catch (_: Exception) { null } ?: return null
            val pretty = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.ENGLISH)
            return "Data available since ${pretty.format(parsed)}"
        }
        return null
    }

    fun getLongTermAppUsage(range: StatsRange, offset: Int): Flow<List<AppUsageInfo>> {
        val (startDate, endDate) = getDateRangeForPeriod(range, offset)
        return combine(
            shieldRepository.getUsageBetween(startDate, endDate),
            userPreferencesRepository.userPreferencesFlow
        ) { entities, prefs ->
            val excludePackages = UsagePackageFilter.buildExcludedPackages(
                context = context,
                excludedFromTracking = prefs.excludedFromTrackingPackages,
                privatePackages = prefs.privatePackages
            )
            val filtered = entities.filter {
                it.date in startDate..endDate &&
                    it.packageName !in TOTAL_SUMMARY_PACKAGES &&
                    it.packageName !in excludePackages
            }
            val grouped = filtered.groupBy { it.packageName }.mapValues { (_, list) -> list.sumOf { it.usageTimeMillis } }
            grouped.entries.sortedByDescending { it.value }.map { (pkg, total) ->
                AppUsageInfo(pkg, appDisplayName(pkg), total)
            }
        }.flowOn(Dispatchers.Default)
    }

    fun getLongTermDailyHistory(range: StatsRange, offset: Int): Flow<List<DailyUsage>> {
        val (startDate, endDate) = getDateRangeForPeriod(range, offset)
        return combine(
            shieldRepository.getUsageBetween(startDate, endDate),
            userPreferencesRepository.userPreferencesFlow
        ) { entities, prefs ->
            val excludePackages = UsagePackageFilter.buildExcludedPackages(
                context = context,
                excludedFromTracking = prefs.excludedFromTrackingPackages,
                privatePackages = prefs.privatePackages
            )
            val byDate = entities.filter { it.date in startDate..endDate }.groupBy { it.date }
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            byDate.entries.sortedBy { it.key }.map { (dateStr, list) ->
                val total = ScreenUsageHelper.computeFilteredDailyTotal(list, excludePackages) ?: 0L
                val millis = try { fmt.parse(dateStr)?.time ?: 0L } catch (_: Exception) { 0L }
                DailyUsage(date = millis, totalTime = total, hasDatabaseRecord = true, hasSystemData = false, isLive = false)
            }
        }.flowOn(Dispatchers.Default)
    }

    fun getPerAppDailyHistory(packageName: String, range: StatsRange, offset: Int): Flow<List<DailyUsage>> {
        val (startDate, endDate) = getDateRangeForPeriod(range, offset)
        return shieldRepository.getUsageBetween(startDate, endDate).map { entities ->
            val filtered = entities.filter { it.date in startDate..endDate && it.packageName == packageName }
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            filtered.groupBy { it.date }.entries.sortedBy { it.key }.map { (dateStr, list) ->
                val total = list.sumOf { it.usageTimeMillis }
                val millis = try { fmt.parse(dateStr)?.time ?: 0L } catch (_: Exception) { 0L }
                DailyUsage(date = millis, totalTime = total, hasDatabaseRecord = true, hasSystemData = false, isLive = false)
            }
        }.flowOn(Dispatchers.Default)
    }

    fun getPerAppTotalForPeriod(packageName: String, range: StatsRange, offset: Int): Flow<Long> {
        val (startDate, endDate) = getDateRangeForPeriod(range, offset)
        return shieldRepository.getUsageBetween(startDate, endDate).map { entities ->
            entities.filter { it.date in startDate..endDate && it.packageName == packageName }.sumOf { it.usageTimeMillis }
        }.flowOn(Dispatchers.Default)
    }

    private fun appDisplayName(pkg: String): String {
        appInfoCache[pkg]?.let { return it }
        return try {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            val name = context.packageManager.getApplicationLabel(info).toString()
            appInfoCache[pkg] = name
            name
        } catch (_: Exception) {
            if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(pkg)) {
                val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(pkg)
                com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(domain, "https://$domain")
            } else pkg
        }
    }

    private fun graphDay(dateStr: String, shownTotal: Long, dbTotal: Long?, sysTotal: Long?): String {
        val base = "$dateStr:t=$shownTotal,db=${dbTotal ?: "-"},sys=${sysTotal ?: "-"}"
        return if (shownTotal == 0L && (sysTotal ?: 0L) > 0L) "$base,ZERO_BUT_SYS" else base
    }

    suspend fun getGlobalWeekHistory(chunkOffset: Int): List<DailyUsage> = withContext(Dispatchers.IO) {
        val dateFormat = usageHistoryManager.getDateFormat()
        val preferSystem = preferSystemUsageHistory
        val fallback = usageHistoryManager.globalFallbackMap.value
        val excludePackages = currentEffectiveExcludedPackages()
        val dbgDays = ArrayList<String>(7)
        val result = (6 downTo 0).map { k ->
            val daysAgo = chunkOffset * 7 + k
            val dStart = usageHistoryManager.getMidnight(daysAgo)
            val dStr = dateFormat.format(Date(dStart))
            val entities = shieldRepository.getDailyUsagesForDateSync(dStr)
            val dbTotal = ScreenUsageHelper.computeFilteredDailyTotal(entities, excludePackages)
            val sysTotal = if (preferSystem) computeFilteredFallbackTotal(fallback[dStr], excludePackages) else null
            val total = dbTotal ?: sysTotal ?: 0L
            dbgDays.add(graphDay(dStr, total, dbTotal, sysTotal))
            DailyUsage(
                date = dStart,
                totalTime = total,
                hasDatabaseRecord = entities.isNotEmpty(),
                hasSystemData = fallback[dStr] != null && preferSystem,
                isLive = false
            )
        }
        val filled = result.count { it.totalTime > 0 }
        val withDb = result.count { it.hasDatabaseRecord }
        DbLogBuffer.d("ZenithDB", "HIST_CHUNK_GLOBAL: offset=$chunkOffset filled=$filled/7 withDb=$withDb")
        UsageGraphLogBuffer.d("GRAPH_WEEK", "OLDER_CHUNK: offset=$chunkOffset preferSystem=$preferSystem days=[${dbgDays.joinToString(" ")}]")
        result
    }
    suspend fun getPerAppWeekHistory(packageName: String, chunkOffset: Int): List<DailyUsage> = withContext(Dispatchers.IO) {
        val dateFormat = usageHistoryManager.getDateFormat()
        val isWebsite = com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(packageName)
        val domain = if (isWebsite) com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(packageName) else null
        val dbgDays = ArrayList<String>(7)
        val result = (6 downTo 0).map { k ->
            val daysAgo = chunkOffset * 7 + k
            val dStart = usageHistoryManager.getMidnight(daysAgo)
            val dStr = dateFormat.format(Date(dStart))
            if (isWebsite) {
                val row = shieldRepository.getWebsiteUsage(dStr, domain!!)
                val total = row?.usageTimeMillis ?: 0L
                dbgDays.add(graphDay(dStr, total, if (row != null) total else null, null))
                DailyUsage(dStart, total, row != null, false, false)
            } else {
                val row = shieldRepository.getUsageByDateAndPackage(dStr, packageName)
                val total = row?.usageTimeMillis ?: 0L
                dbgDays.add(graphDay(dStr, total, if (row != null) total else null, null))
                DailyUsage(dStart, total, row != null, false, false)
            }
        }
        val filled = result.count { it.totalTime > 0 }
        DbLogBuffer.d("ZenithDB", "HIST_CHUNK_APP: offset=$chunkOffset filled=$filled/7 isWebsite=$isWebsite")
        UsageGraphLogBuffer.d("GRAPH_WEEK", "OLDER_CHUNK_APP: offset=$chunkOffset pkg=$packageName isWebsite=$isWebsite days=[${dbgDays.joinToString(" ")}]")
        result
    }
    suspend fun getSnapshotWeekStamps(chunkOffset: Int): List<AppUsageInfo> = withContext(Dispatchers.IO) {
        val dateFormat = usageHistoryManager.getDateFormat()
        val preferSystem = preferSystemUsageHistory
        val fallback = usageHistoryManager.globalFallbackMap.value
        val excludePackages = currentEffectiveExcludedPackages()
        val result = (6 downTo 0).map { k ->
            val daysAgo = chunkOffset * 7 + k
            val dStart = usageHistoryManager.getMidnight(daysAgo)
            val dStr = dateFormat.format(Date(dStart))
            val entities = shieldRepository.getDailyUsagesForDateSync(dStr)
            val top = entities.filter {
                it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages
            }.maxByOrNull { it.usageTimeMillis }
            val hasSys = fallback[dStr]?.isNotEmpty() == true && preferSystem
            if (top != null) {
                AppUsageInfo(top.packageName, appDisplayName(top.packageName), top.usageTimeMillis, hasDatabaseRecord = true, hasSystemData = hasSys, isLive = false)
            } else {
                AppUsageInfo("", "", 0L, hasDatabaseRecord = entities.isNotEmpty(), hasSystemData = hasSys, isLive = false)
            }
        }
        val filled = result.count { it.totalTimeVisible > 0 }
        DbLogBuffer.d("ZenithDB", "HIST_CHUNK_SNAPSHOT: offset=$chunkOffset filled=$filled/7")
        result
    }

    private fun currentEffectiveExcludedPackages(
        snapshot: UsagePackageFilter.PackageSnapshot = UsagePackageFilter.getSnapshot(context)
    ): Set<String> {
        return UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = currentExcludedFromTracking.ifEmpty { SharedMonitoringState.excludedFromTrackingPackages },
            privatePackages = currentPrivatePackages.ifEmpty { SharedMonitoringState.privatePackages },
            snapshot = snapshot
        )
    }

    private fun computeFilteredFallbackTotal(
        records: List<UsageRecord.Live>?,
        excludePackages: Set<String>
    ): Long? {
        if (records.isNullOrEmpty()) return null
        val appRecords = records.filter { it.packageName != "TOTAL" }
        if (appRecords.isNotEmpty()) {
            return appRecords
                .filter { it.packageName !in excludePackages }
                .sumOf { it.usageTimeMillis }
                .coerceIn(0L, 86_400_000L)
        }
        return records.find { it.packageName == "TOTAL" }?.usageTimeMillis?.coerceIn(0L, 86_400_000L)
    }

    companion object {
        private val TOTAL_SUMMARY_PACKAGES = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")
    }

    private val appInfoCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var refreshJob: Job? = null
    private val refreshMutex = Mutex()

    @Volatile private var dayStartHour: Int = 0
    @Volatile private var dayStartMinute: Int = 0

    private val usageHistoryManager = UsageHistoryManager(context, shieldRepository, userPreferencesRepository, viewModelScope)
    private val shieldOperationsManager = ShieldOperationsManager(context, shieldRepository)

    val fullUsageHistory: Flow<List<UsageHistoryGroup>> get() = usageHistoryManager.fullUsageHistory
    val repairableData: Flow<List<UsageHistoryGroup>> get() = usageHistoryManager.repairableData
    val isRepairing: StateFlow<Boolean> get() = usageHistoryManager.isRepairing
    val systemOnlyUsageHistory: StateFlow<List<DailyUsage>> get() = usageHistoryManager.systemOnlyUsageHistory
    val todayHourlyUsage: Flow<List<HourlyUsageEntity>> get() = usageHistoryManager.todayHourlyUsage

    fun fetchSystemOnlyUsageHistory() = usageHistoryManager.fetchSystemOnlyUsageHistory()
    suspend fun setAllowRepairNonUnavailable(enabled: Boolean) = usageHistoryManager.setAllowRepairNonUnavailable(enabled)
    suspend fun repairData(date: String, mode: RepairMode = RepairMode.SYSTEM) = usageHistoryManager.repairData(date, mode)

    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val homeScreenPreferences: StateFlow<UserPreferences> = userPreferences
        .map { it }
        .distinctUntilChanged { old, new ->
            old.screenTimeTargetMinutes == new.screenTimeTargetMinutes &&
                    old.blockAppsOnTargetReached == new.blockAppsOnTargetReached &&
                    old.homeQuickActions == new.homeQuickActions &&
                    old.showDatabaseIndicator == new.showDatabaseIndicator &&
                    old.expressiveColors == new.expressiveColors &&
                    old.homeFocusCardStyle == new.homeFocusCardStyle &&
                    old.heroGradientBallsEnabled == new.heroGradientBallsEnabled &&
                    old.heroBallsIdleAnimationEnabled == new.heroBallsIdleAnimationEnabled &&
                    old.heroAmbientGlowScale == new.heroAmbientGlowScale &&
                    old.bedtimeEnabled == new.bedtimeEnabled &&
                    old.bedtimeStartTime == new.bedtimeStartTime &&
                    old.bedtimeEndTime == new.bedtimeEndTime &&
                    old.bedtimeDays == new.bedtimeDays &&
                    old.pomodoroEnabled == new.pomodoroEnabled &&
                    old.pomodoroSessionEndTimestamp == new.pomodoroSessionEndTimestamp &&
                    old.pomodoroBreakEndTimestamp == new.pomodoroBreakEndTimestamp &&
                    old.pomodoroSessionDurationMinutes == new.pomodoroSessionDurationMinutes &&
                    old.pomodoroBreakDurationMinutes == new.pomodoroBreakDurationMinutes &&
                    old.recapLastOpened == new.recapLastOpened
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    @Volatile private var allShields: List<ShieldEntity> = emptyList()
    @Volatile private var latestLiveShields: List<ShieldEntity> = emptyList()
    @Volatile private var allHistory: List<DailyUsageEntity> = emptyList()
    @Volatile private var globalHistory: List<DailyUsageEntity> = emptyList()
    @Volatile private var dismissedUninstalledApps: Map<String, String> = emptyMap()

    private val _appDetailUiState = MutableStateFlow(AppDetailUiState())
    val appDetailUiState: StateFlow<AppDetailUiState> = _appDetailUiState.asStateFlow()

    private var appDetailJob: Job? = null
    @Volatile private var detailFallbackMap: Map<String, Long> = emptyMap()
    @Volatile private var currentTargetMinutes: Int = 0
    @Volatile private var prefGlobalBestStreak: Int = 0
    @Volatile private var preferSystemUsageHistory: Boolean = true
    @Volatile private var currentExcludedFromTracking: Set<String> = emptySet()
    @Volatile private var currentPrivatePackages: Set<String> = emptySet()

    init {
        DbLogBuffer.d("ZenithDB", "HOME_VM_INIT: HomeViewModel created")
        viewModelScope.launch {
            try {
                shieldRepository.isShieldsLoaded.first { it }

                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -21)
                val thresholdDate = usageHistoryManager.getDateFormat().format(cal.time)
                try {
                    shieldRepository.deleteOldHourlyUsage(thresholdDate)
                } catch (e: Exception) {
                }

                setupDataObservers()

                viewModelScope.launch(Dispatchers.Default) {
                    try {
                        syncDataNowInternal(isInitial = true)
                    } catch (e: Exception) {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }

                startRealTimeUpdates()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
    private fun recentUsageFlow() = shieldRepository.getRecentUsage(21).onEach {
        DbLogBuffer.d("ZenithDB", "DATA_OBSERVER: recentUsageFlow emitted ${it.size} items")
    }
    private fun globalUsageFlow() = shieldRepository.getLastNDaysGlobalUsage(60).onEach {
        DbLogBuffer.d("ZenithDB", "DATA_OBSERVER: globalUsageFlow emitted ${it.size} items")
    }
    private val prefsFlow = userPreferencesRepository.userPreferencesFlow.onEach {
        DbLogBuffer.d("ZenithDB", "DATA_OBSERVER: userPrefsFlow emitted")
    }

    private data class ObserverSnapshot(
        val usageSize: Int,
        val usageFingerprint: Int,
        val globalSize: Int,
        val globalFingerprint: Int,
        val preferSystemUsageHistory: Boolean,
        val onboardingStatsCompleted: Boolean,
        val excludedFromTrackingPackages: Set<String>,
        val privatePackages: Set<String>,
        val dayStartHour: Int,
        val dayStartMinute: Int,
        val screenTimeTargetMinutes: Int,
        val forceFullFallback: Boolean
    )

    private fun buildObserverSnapshot(
        usage: List<DailyUsageEntity>,
        global: List<DailyUsageEntity>,
        prefs: UserPreferences
    ): ObserverSnapshot {
        DbLogBuffer.d("ZenithDB", "DATA_OBSERVER: recentUsage=${usage.size} records, globalUsage=${global.size} records")
        if (usage.isEmpty() && global.isEmpty()) {
            DbLogBuffer.w("ZenithDB", "DATA_OBSERVER: BOTH recentUsage AND globalUsage are EMPTY!")
        }
        val exclusionsChanged = lastExcludedFromTracking != prefs.excludedFromTrackingPackages ||
            lastPrivatePackages != prefs.privatePackages
        val dayBoundaryChanged = lastDayStartHour != prefs.dayStartHour ||
            lastDayStartMinute != prefs.dayStartMinute
        val forceUpdate = (lastPreferSystem != null && lastPreferSystem != prefs.preferSystemUsageHistory) ||
                (lastOnboardingCompleted != null && lastOnboardingCompleted != prefs.onboardingStatsCompleted) ||
                exclusionsChanged || dayBoundaryChanged

        lastPreferSystem = prefs.preferSystemUsageHistory
        lastOnboardingCompleted = prefs.onboardingStatsCompleted
        lastExcludedFromTracking = prefs.excludedFromTrackingPackages
        lastPrivatePackages = prefs.privatePackages
        lastDayStartHour = prefs.dayStartHour
        lastDayStartMinute = prefs.dayStartMinute

        allHistory = usage
        globalHistory = global

        currentTargetMinutes = prefs.screenTimeTargetMinutes
        prefGlobalBestStreak = prefs.globalBestStreak
        preferSystemUsageHistory = prefs.preferSystemUsageHistory
        currentExcludedFromTracking = prefs.excludedFromTrackingPackages
        currentPrivatePackages = prefs.privatePackages
        dayStartHour = prefs.dayStartHour.also { usageHistoryManager.dayStartHour = it }
        dayStartMinute = prefs.dayStartMinute.also { usageHistoryManager.dayStartMinute = it }

        dismissedUninstalledApps = prefs.dismissedUninstalledApps
        _uiState.update { it.copy(
            bedtimeEnabled = prefs.bedtimeEnabled,
            bedtimeStartTime = prefs.bedtimeStartTime,
            bedtimeEndTime = prefs.bedtimeEndTime,
            bedtimeDays = prefs.bedtimeDays
        ) }

        return ObserverSnapshot(
            usageSize = usage.size,
            usageFingerprint = usage.hashCode(),
            globalSize = global.size,
            globalFingerprint = global.hashCode(),
            preferSystemUsageHistory = prefs.preferSystemUsageHistory,
            onboardingStatsCompleted = prefs.onboardingStatsCompleted,
            excludedFromTrackingPackages = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages,
            dayStartHour = prefs.dayStartHour,
            dayStartMinute = prefs.dayStartMinute,
            screenTimeTargetMinutes = prefs.screenTimeTargetMinutes,
            forceFullFallback = forceUpdate
        )
    }

    private var lastPreferSystem: Boolean? = null
    private var lastOnboardingCompleted: Boolean? = null
    private var lastExcludedFromTracking: Set<String>? = null
    private var lastPrivatePackages: Set<String>? = null
    private var lastDayStartHour: Int? = null
    private var lastDayStartMinute: Int? = null

    private fun setupDataObservers() {
        viewModelScope.launch {
            shieldRepository.allShields.collect { shields ->
                allShields = shields
                val liveShields = withContext(Dispatchers.IO) {
                    try {
                        val usm = this@HomeViewModel.context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                        val accurateUsageMap = ScreenUsageHelper.fetchAppUsageTodayTillNow(usm, dayStartHour = dayStartHour, dayStartMinute = dayStartMinute)
                        shields.map { shield ->
                            val usage = if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(shield.packageName)) {
                                val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(shield.packageName)
                                val todayDate = DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)
                                shieldRepository.getWebsiteUsage(todayDate, domain)?.usageTimeMillis ?: 0L
                            } else {
                                accurateUsageMap[shield.packageName] ?: 0L
                            }
                            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
                            val liveRemaining = (limitMillis - usage).coerceAtLeast(0L)
                            val finalRemaining = if (shield.remainingTimeMillis > 0 && liveRemaining > shield.remainingTimeMillis) {
                                shield.remainingTimeMillis
                            } else {
                                liveRemaining
                            }
                            shield.copy(remainingTimeMillis = finalRemaining)
                        }
                    } catch (e: Exception) {
                        shields
                    }
                }
                latestLiveShields = liveShields
                _uiState.update { it.copy(
                    activeShields = sortShields(liveShields.filter { it.type == FocusType.SHIELD }, it.shieldSortType),
                    activeGoals = sortShields(liveShields.filter { it.type == FocusType.GOAL }, it.goalSortType)
                ) }
                updateUninstalledShieldPackages()
                val currentIncentiveProgress = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        shieldRepository.getIncentiveGoalProgress().first()
                    }
                } catch (e: Exception) {
                    DbLogBuffer.e("ZenithDB", "getIncentiveGoalProgress failed: ${e.message}")
                    0f
                }
                val currentIncentiveTier = IncentiveTier.fromProgress(currentIncentiveProgress)
                val currentBonusUsesLeft = if (currentIncentiveTier.bonusUses < Int.MAX_VALUE) {
                    try { shieldRepository.getIncentiveBonusUsesLeft() } catch (e: Exception) { 0 }
                } else 0
                _uiState.update { it.copy(
                    incentiveProgress = currentIncentiveProgress,
                    incentiveTier = currentIncentiveTier,
                    bonusUsesLeft = currentBonusUsesLeft
                ) }
                val currentPkg = _appDetailUiState.value.packageName
                if (currentPkg.isNotEmpty()) {
                    val shield = liveShields.find { it.packageName == currentPkg }
                    _appDetailUiState.update { it.copy(
                        shieldEntity = shield,
                        type = shield?.type,
                        isPaused = shield?.isPaused ?: false,
                        pauseEndTimestamp = shield?.pauseEndTimestamp ?: 0L,
                        currentStreak = shield?.currentStreak ?: 0,
                        bestStreak = shield?.bestStreak ?: 0
                    ) }
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            var observerAttempt = 0
            while (currentCoroutineContext().isActive) {
                try {
                    combine(
                        recentUsageFlow(),
                        globalUsageFlow(),
                        prefsFlow
                    ) { usage, global, prefs -> buildObserverSnapshot(usage, global, prefs) }
                        .debounce(300).distinctUntilChanged().collect { snapshot ->
                            try {
                                refreshMutex.withLock {
                                    if (snapshot.forceFullFallback) {
                                        usageHistoryManager.updateGlobalFallbackInternal(forceFull = true)
                                    }
                                    performUsageStatsRefresh(showLoading = false)
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                            }
                        }
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    observerAttempt++
                    DbLogBuffer.e("ZenithDB", "DATA_OBSERVER_DIED[$observerAttempt]: ${e::class.simpleName}: ${e.message} dbOpen=${shieldRepository.isDatabaseOpen()}, rebinding and retrying")
                    try {
                        shieldRepository.rebindDatabase(
                            com.etrisad.zenith.data.local.database.ZenithDatabase.getDatabase(context)
                        )
                    } catch (_: Exception) {}
                    delay(5000)
                }
            }
        }

        observeWebsiteUsage()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeWebsiteUsage() {
        viewModelScope.launch {
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                try {
                    _uiState.map { it.selectedDateMillis }
                        .distinctUntilChanged()
                        .flatMapLatest { millis ->
                            val dateStr = usageHistoryManager.getDateFormat().format(Date(millis))
                            shieldRepository.getWebsiteUsageForDate(dateStr)
                        }
                        .flowOn(Dispatchers.Default)
                        .collect { entities ->
                            val usage = entities.map { entity ->
                                val domain = entity.domain
                                val displayName = com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(domain, "https://$domain")
                                val pkgName = com.etrisad.zenith.data.website.WebsiteRepository.createPackageName(domain)
                                AppUsageInfo(
                                    packageName = pkgName,
                                    appName = displayName,
                                    totalTimeVisible = entity.usageTimeMillis,
                                    hasDatabaseRecord = true,
                                    isLive = false
                                )
                            }.sortedByDescending { it.totalTimeVisible }
                            _uiState.update { it.copy(websiteUsage = usage) }
                        }
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    attempt++
                    DbLogBuffer.e("ZenithDB", "WEBSITE_OBSERVER_DIED[$attempt]: ${e::class.simpleName}: ${e.message}, rebinding and retrying")
                    rebindDatabaseHandles("websiteObserver")
                    delay(5000)
                }
            }
        }
    }

    fun onRefresh() {
        shieldOperationsManager.triggerServiceRefresh()
        viewModelScope.launch {
            try {
                userPreferencesRepository.refreshAppStreaks(shieldRepository)
                userPreferencesRepository.refreshWebStreaks(shieldRepository)
                val prefs = userPreferencesRepository.userPreferencesFlow.first()
                if (prefs.smartRepairOnRefresh) {
                    resetCarryover()
                } else {
                    syncDataNow()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithDB", "REFRESH_SWIPE_FAILED: ${e::class.simpleName}: ${e.message}")
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun syncDataNow() {
        viewModelScope.launch {
            syncDataNowInternal()
        }
    }

    private suspend fun syncDataNowInternal(isInitial: Boolean = false) {
        shieldOperationsManager.triggerServiceRefresh()
        refreshMutex.withLock {
            if (!isInitial) _uiState.update { it.copy(isLoading = true) }
            try {
                val syncManager = UsageSyncManager(this@HomeViewModel.context, shieldRepository, userPreferencesRepository)
                kotlinx.coroutines.withTimeoutOrNull(25000) {
                    syncManager.syncUsageData(force = !isInitial)
                }
                usageHistoryManager.updateGlobalFallbackInternal(forceFull = isInitial)
            } catch (e: Exception) {
            } finally {
                userPreferencesRepository.refreshAppStreaks(shieldRepository)
                userPreferencesRepository.refreshWebStreaks(shieldRepository)
                performUsageStatsRefresh(showLoading = false)
            }
        }
    }

    fun resetCarryover() {
        shieldOperationsManager.triggerServiceRefresh()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val today = DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)

                ScreenUsageHelper.clearCache()
                UsagePackageFilter.invalidateCache()
                UsageSyncManager.invalidateSyncCache()
                userPreferencesRepository.setLastSyncTimestamp(usageHistoryManager.getMidnight(0))

                shieldRepository.deleteHourlyUsageForDate(today)

                val syncManager = UsageSyncManager(this@HomeViewModel.context, shieldRepository, userPreferencesRepository)
                kotlinx.coroutines.withTimeoutOrNull(25000) {
                    syncManager.syncUsageData(force = true)
                }
                usageHistoryManager.updateGlobalFallbackInternal(forceFull = true)
            } catch (e: Exception) {
            } finally {
                userPreferencesRepository.refreshAppStreaks(shieldRepository)
                userPreferencesRepository.refreshWebStreaks(shieldRepository)
                refreshUsageStats(showLoading = false)
            }
        }
    }

    fun deleteHourlyPackageUsageToday(packageName: String) {
        viewModelScope.launch {
            val today = DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)
            shieldRepository.deleteHourlyUsageForPackage(today, packageName)
            refreshUsageStats(showLoading = false)
        }
    }

    fun deleteHourlyUsageAtHour(hour: Int, packageName: String) {
        viewModelScope.launch {
            val today = DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)
            shieldRepository.deleteHourlyUsageAtHour(today, hour, packageName)
            refreshUsageStats(showLoading = false)
        }
    }

    fun selectDate(dateMillis: Long?) {
        val now = System.currentTimeMillis()
        val date = if (dateMillis != null) {
            com.etrisad.zenith.util.DateTimeUtils.getDayStartForDate(dateMillis, dayStartHour, dayStartMinute)
        } else {
            com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
        }
        val dateStr = try {
            usageHistoryManager.getDateFormat().format(Date(date))
        } catch (_: Exception) {
            date.toString()
        }
        val shownBar = _uiState.value.dailyUsageHistory.find { it.date == date }
        UsageGraphLogBuffer.d("GRAPH_TAP", "BAR_TAP: date=$dateStr tapped=${dateMillis != null} inWindow=${shownBar != null} shownTotal=${shownBar?.totalTime ?: -1} shownDb=${shownBar?.hasDatabaseRecord ?: false} shownSys=${shownBar?.hasSystemData ?: false} shownLive=${shownBar?.isLive ?: false} refreshActive=${refreshJob?.isActive == true}")
        if (_uiState.value.selectedDateMillis == date && refreshJob?.isActive == true) {
            DbLogBuffer.d("ZenithDB", "SELECT_DATE_SKIP: date=$dateStr refreshActive=true")
            return
        }
        DbLogBuffer.d("ZenithDB", "SELECT_DATE: date=$dateStr tapped=${dateMillis != null}")
        _uiState.update { it.copy(
            selectedDateMillis = date,
            isLoading = true
        ) }
        refreshUsageStats(showLoading = true)
    }

    private fun refreshUsageStats(showLoading: Boolean = true) {
        val previousJob = refreshJob
        refreshJob = viewModelScope.launch(Dispatchers.Default) {
            previousJob?.cancel()
            try {
                previousJob?.join()
            } catch (_: kotlinx.coroutines.CancellationException) {
            }
            refreshMutex.withLock {
                performUsageStatsRefresh(showLoading)
            }
        }
    }
    private suspend fun loadRecentUsageFallback(days: Int): List<DailyUsageEntity> {
        return try {
            withContext(Dispatchers.IO) { shieldRepository.getRecentUsage(days).first() }
        } catch (e: IllegalStateException) {
            rebindDatabaseHandles("recentUsageFallback")
            withContext(Dispatchers.IO) { shieldRepository.getRecentUsage(days).first() }
        }
    }

    private suspend fun loadGlobalUsageFallback(days: Int): List<DailyUsageEntity> {
        return try {
            withContext(Dispatchers.IO) { shieldRepository.getLastNDaysGlobalUsage(days).first() }
        } catch (e: IllegalStateException) {
            rebindDatabaseHandles("globalUsageFallback")
            withContext(Dispatchers.IO) { shieldRepository.getLastNDaysGlobalUsage(days).first() }
        }
    }

    private suspend fun rebindDatabaseHandles(reason: String) {
        try {
            shieldRepository.rebindDatabase(
                com.etrisad.zenith.data.local.database.ZenithDatabase.getDatabase(context)
            )
            DbLogBuffer.d("ZenithDB", "DB_REBOUND[$reason]: handles re-pointed, dbOpen=${shieldRepository.isDatabaseOpen()}")
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "DB_REBIND_FAILED[$reason]: ${e::class.simpleName}: ${e.message}")
        }
    }

    private suspend fun performUsageStatsRefresh(showLoading: Boolean = true) {
        if (showLoading) _uiState.update { it.copy(isLoading = true) }
        val refreshId = System.currentTimeMillis() % 100000
        DbLogBuffer.d("ZenithDB", "REFRESH_START[$refreshId]: allHistory=${allHistory.size} allShields=${allShields.size} globalHistory=${globalHistory.size}")

        try {
        if (allHistory.isEmpty()) {
            DbLogBuffer.w("ZenithDB", "REFRESH[$refreshId]: allHistory EMPTY, falling back to direct Room query")
            try {
                allHistory = loadRecentUsageFallback(30)
                DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: FALLBACK allHistory loaded ${allHistory.size} records")
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithDB", "REFRESH[$refreshId]: FALLBACK allHistory failed: ${e::class.simpleName}: ${e.message} dbOpen=${shieldRepository.isDatabaseOpen()}")
            }
        }
        if (globalHistory.isEmpty()) {
            DbLogBuffer.w("ZenithDB", "REFRESH[$refreshId]: globalHistory EMPTY, falling back to direct Room query")
            try {
                globalHistory = loadGlobalUsageFallback(60)
                DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: FALLBACK globalHistory loaded ${globalHistory.size} records")
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithDB", "REFRESH[$refreshId]: FALLBACK globalHistory failed: ${e::class.simpleName}: ${e.message} dbOpen=${shieldRepository.isDatabaseOpen()}")
            }
        }

        val usm = this@HomeViewModel.context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = this@HomeViewModel.context.packageManager

        val packageSnapshot = withContext(Dispatchers.IO) {
            UsagePackageFilter.getSnapshot(this@HomeViewModel.context)
        }
        val excludePackages = currentEffectiveExcludedPackages(packageSnapshot)

        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: launcherApps=${packageSnapshot.launcherApps.size} launcherPkg=${packageSnapshot.defaultLauncherPackage} exclude=$excludePackages")

        val now = System.currentTimeMillis()
        val selectedDate = _uiState.value.selectedDateMillis
        val todayStart = usageHistoryManager.getMidnight(0)
        val timeSinceMidnight = (now - todayStart).coerceAtLeast(0L)

        val effectiveSelectedDate = if (selectedDate == 0L) {
            todayStart
        } else {
            DateTimeUtils.getDayStartForDate(selectedDate, dayStartHour, dayStartMinute)
        }
        if (selectedDate == 0L) {
            _uiState.update { it.copy(selectedDateMillis = todayStart) }
        }
        val isSelectedToday = effectiveSelectedDate == todayStart

        val dayStart = effectiveSelectedDate
        val dayEnd = DateTimeUtils.getNextDayStartTime(dayStart, dayStartHour, dayStartMinute).coerceAtMost(now)

        val dateFormat = usageHistoryManager.getDateFormat()

        val todayDateStr = dateFormat.format(Date(todayStart))
        val hasAnyDevOverride = com.etrisad.zenith.util.DevUsageOverrideStore.hasAnyAppOverride(todayDateStr)
        val todayTotalCap = if (hasAnyDevOverride) 86_400_000L else timeSinceMidnight

        val todayDetailed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ScreenUsageHelper.fetchDetailedUsageToday(
                usm,
                includeHourly = isSelectedToday,
                dayStartHour = dayStartHour,
                dayStartMinute = dayStartMinute
            )
        }
        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: todayDetailed apps=${todayDetailed.appUsageMap.size} hourlyKeys=${todayDetailed.hourlyUsageMap.size}")
        val filteredTodayUsage = todayDetailed.appUsageMap.filter { (pkg, usage) ->
            usage > 0L && UsagePackageFilter.isTrackableUserApp(this@HomeViewModel.context, pkg, excludePackages, packageSnapshot)
        }.mapValues { (pkg, usage) ->
            val cap = if (com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(pkg, todayDateStr)) {
                86_400_000L
            } else {
                timeSinceMidnight
            }
            usage.coerceAtMost(cap)
        }

        val appTotals = mutableMapOf<String, Long>()
        val appSessionCounts = mutableMapOf<String, Int>()
        val hourlyAppUsage = mutableMapOf<Int, MutableMap<String, Long>>()
        val lastUsedMap = mutableMapOf<String, Long>()

        val selectedDateStr = dateFormat.format(Date(effectiveSelectedDate))
        val allHistoryByDate = allHistory.groupBy { it.date }
        val selectedDayHistory = allHistoryByDate[selectedDateStr].orEmpty()

        val dbHourly = try {
            withTimeout(15000) { shieldRepository.getHourlyUsageForDateSync(selectedDateStr) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: STEP_HOURLY_DONE dbHourlySize=${dbHourly.size}")

        if (isSelectedToday) {
            appTotals.putAll(filteredTodayUsage)
            todayDetailed.sessionCounts.forEach { (pkg, count) ->
                if (pkg in appTotals) {
                    appSessionCounts[pkg] = count
                }
            }
            todayDetailed.hourlyUsageMap.forEach { (hour, pkgMap) ->
                val filteredPkgMap = pkgMap.filter { (pkg, dur) ->
                    dur > 0L && UsagePackageFilter.isTrackableUserApp(this@HomeViewModel.context, pkg, excludePackages, packageSnapshot)
                }
                if (filteredPkgMap.isNotEmpty()) {
                    hourlyAppUsage[hour] = filteredPkgMap.toMutableMap()
                }
            }
            lastUsedMap.putAll(todayDetailed.lastUsedMap)
        } else {
            val dbAppRecords = selectedDayHistory.filter {
                it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages
            }

            if (dbAppRecords.isNotEmpty()) {
                dbAppRecords.forEach { record ->
                    if (record.usageTimeMillis > 0L) {
                        appTotals[record.packageName] = record.usageTimeMillis
                    }
                }
            } else if (preferSystemUsageHistory && dayEnd > dayStart) {
                val maxDayDuration = (dayEnd - dayStart).coerceIn(0L, 86_400_000L)
                val pastDetailed = withContext(Dispatchers.IO) {
                    ScreenUsageHelper.fetchUsageForWindow(
                        usageStatsManager = usm,
                        windowStart = dayStart,
                        windowEnd = dayEnd,
                        includeHourly = dbHourly.isEmpty(),
                        isLiveWindow = false
                    )
                }
                if (pastDetailed.hadRawEvents) {
                    pastDetailed.appUsageMap.forEach { (pkg, dur) ->
                        if (dur > 0L && UsagePackageFilter.isTrackableUserApp(this@HomeViewModel.context, pkg, excludePackages, packageSnapshot)) {
                            appTotals[pkg] = dur.coerceAtMost(maxDayDuration)
                        }
                    }
                    appSessionCounts.putAll(pastDetailed.sessionCounts)
                    lastUsedMap.putAll(pastDetailed.lastUsedMap)
                    if (dbHourly.isEmpty()) {
                        pastDetailed.hourlyUsageMap.forEach { (hour, pkgMap) ->
                            val filteredPkgMap = pkgMap.filter { (pkg, dur) ->
                                dur > 0L && UsagePackageFilter.isTrackableUserApp(this@HomeViewModel.context, pkg, excludePackages, packageSnapshot)
                            }
                            if (filteredPkgMap.isNotEmpty()) {
                                hourlyAppUsage[hour] = filteredPkgMap.toMutableMap()
                            }
                        }
                    }
                } else {
                    val bucketFallback = withContext(Dispatchers.IO) {
                        ScreenUsageHelper.fetchHistoricalBucketFallback(usm, dayStart, dayEnd)
                    }
                    bucketFallback.forEach { (pkg, dur) ->
                        if (dur > 0L && UsagePackageFilter.isTrackableUserApp(this@HomeViewModel.context, pkg, excludePackages, packageSnapshot)) {
                            appTotals[pkg] = dur.coerceAtMost(maxDayDuration)
                        }
                    }
                }
            }
        }

        val totalToday = filteredTodayUsage.values.sum().coerceAtMost(todayTotalCap)

        val missingPkgs = appTotals.keys.filter { !appInfoCache.containsKey(it) }
        if (missingPkgs.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                coroutineScope {
                    missingPkgs.map { pkg ->
                        async {
                            try {
                                val appInfo = pm.getApplicationInfo(pkg, 0)
                                val label = pm.getApplicationLabel(appInfo).toString()
                                appInfoCache[pkg] = label
                            } catch (_: Exception) {}
                        }
                    }.awaitAll()
                }
            }
        }

        val appList = appTotals.mapNotNull { (pkg, time) ->
            val existing = if (isSelectedToday) _uiState.value.allAppsUsage.find { it.packageName == pkg } else null
            val sessions = appSessionCounts[pkg] ?: existing?.sessionCount ?: (if (time > 4000) 1 else 0)
            val lastUsed = lastUsedMap[pkg] ?: existing?.lastTimeUsed ?: 0L
            AppUsageInfo(pkg, appDisplayName(pkg), time, sessionCount = sessions, lastTimeUsed = lastUsed)
        }

        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: appList=${appList.size} appTotals=${appTotals.size} filteredToday=${filteredTodayUsage.size} selectedDayHistory=${selectedDayHistory.size}")

        val allAppsUsage = appList.sortedByDescending { it.totalTimeVisible }
        val topApps = allAppsUsage.take(5)

        val websiteUsage = try {
            val websiteEntities = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                shieldRepository.getWebsiteUsageListForDate(selectedDateStr)
            }
            websiteEntities.map { entity ->
                val domain = entity.domain
                val displayName = com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(domain, "https://$domain")
                val pkgName = com.etrisad.zenith.data.website.WebsiteRepository.createPackageName(domain)
                AppUsageInfo(
                    packageName = pkgName,
                    appName = displayName,
                    totalTimeVisible = entity.usageTimeMillis,
                    hasDatabaseRecord = true,
                    isLive = false
                )
            }.sortedByDescending { it.totalTimeVisible }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "REFRESH[$refreshId]: WEBSITE_FAILED ${e::class.simpleName}: ${e.message}")
            emptyList()
        }
        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: STEP_WEBSITE_DONE websiteSize=${websiteUsage.size}")
        val appSum = allAppsUsage.sumOf { it.totalTimeVisible }

        val storedShieldUsage = selectedDayHistory.find { it.packageName == "SHIELD_TOTAL" }?.usageTimeMillis
        val storedGoalUsage = selectedDayHistory.find { it.packageName == "GOAL_TOTAL" }?.usageTimeMillis
        val storedOtherUsage = selectedDayHistory.find { it.packageName == "OTHER_TOTAL" }?.usageTimeMillis
        val hasExcludedStoredRow = selectedDayHistory.any {
            it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName in excludePackages
        }

        val liveShields = allShields.map { shield ->
            val usage = if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(shield.packageName)) {
                val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(shield.packageName)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    shieldRepository.getWebsiteUsage(todayDateStr, domain)?.usageTimeMillis ?: 0L
                }
            } else {
                todayDetailed.appUsageMap[shield.packageName] ?: 0L
            }
            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
            val liveRemaining = (limitMillis - usage).coerceAtLeast(0L)
            val hasDevOverrideForPkg = com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(shield.packageName, todayDateStr)
            val finalRemaining = if (!hasDevOverrideForPkg && shield.remainingTimeMillis > 0 && liveRemaining > shield.remainingTimeMillis) {
                shield.remainingTimeMillis
            } else {
                liveRemaining
            }
            shield.copy(remainingTimeMillis = finalRemaining)
        }
        DbLogBuffer.d("ZenithDB", "REFRESH[$refreshId]: STEP_SHIELDS_DONE shieldsSize=${liveShields.size}")

        val actualTodayTotal = totalToday.coerceAtMost(todayTotalCap)
        val selectedDayTotal = if (isSelectedToday) {
            actualTodayTotal
        } else {
            val dbTotal = ScreenUsageHelper.computeFilteredDailyTotal(selectedDayHistory, excludePackages)
            val fallbackTotal = if (preferSystemUsageHistory) {
                computeFilteredFallbackTotal(usageHistoryManager.globalFallbackMap.value[selectedDateStr], excludePackages)
            } else null

            dbTotal ?: fallbackTotal ?: appSum.coerceAtMost(86_400_000L)
        }

        val (finalShieldUsage, finalGoalUsage, finalOtherUsage) = if (
            isSelectedToday || hasExcludedStoredRow || (storedShieldUsage == null && storedGoalUsage == null)
        ) {
            val shieldPkgs = liveShields.asSequence().filter { it.type == FocusType.SHIELD }.map { it.packageName }.toSet()
            val goalPkgs = liveShields.asSequence().filter { it.type == FocusType.GOAL }.map { it.packageName }.toSet()

            var s = 0L
            var g = 0L
            allAppsUsage.forEach { app ->
                if (app.packageName in shieldPkgs) s += app.totalTimeVisible
                else if (app.packageName in goalPkgs) g += app.totalTimeVisible
            }
            val o = (selectedDayTotal - (s + g)).coerceAtLeast(0L)
            Triple(s, g, o)
        } else {
            Triple(storedShieldUsage ?: 0L, storedGoalUsage ?: 0L, storedOtherUsage ?: 0L)
        }

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val filteredDbHourlyByHour = dbHourly
            .filter {
                it.packageName != "TOTAL" &&
                    it.packageName !in excludePackages &&
                    !WebsiteRepository.isWebsitePackageName(it.packageName)
            }
            .groupBy { it.hour }

        val hourlyUsage = (0..23).map { hour ->
            val appsInHour = if (isSelectedToday || hourlyAppUsage.isNotEmpty()) {
                val pkgMap = hourlyAppUsage[hour] ?: emptyMap()
                pkgMap.mapNotNull { (pkg, duration) ->
                    if (duration > 0L) {
                        AppUsageInfo(pkg, appDisplayName(pkg), duration.coerceAtMost(3_600_000L), lastTimeUsed = lastUsedMap[pkg] ?: 0L)
                    } else null
                }
            } else {
                val hourRows = filteredDbHourlyByHour[hour].orEmpty()
                hourRows.mapNotNull { row ->
                    if (row.usageTimeMillis > 0L) {
                        AppUsageInfo(
                            row.packageName,
                            appDisplayName(row.packageName),
                            row.usageTimeMillis.coerceAtMost(3_600_000L),
                            lastTimeUsed = lastUsedMap[row.packageName] ?: 0L
                        )
                    } else null
                }
            }.let { list ->
                if (_uiState.value.hourlySortType == HourlySortType.USAGE_TIME) list.sortedByDescending { it.totalTimeVisible }
                else list.sortedByDescending { it.lastTimeUsed }
            }

            val hourUsageTotal = appsInHour.sumOf { it.totalTimeVisible }.coerceIn(0L, 3_600_000L)

            HourlyUsageInfo(
                hour = hour,
                usageTimeMillis = hourUsageTotal,
                apps = appsInHour,
                hasDatabaseRecord = dbHourly.any { it.hour == hour },
                hasSystemData = hourUsageTotal > 0L,
                isLive = isSelectedToday && hour == currentHour
            )
        }

        val yesterdayDateStr = dateFormat.format(Date(usageHistoryManager.getMidnight(1)))
        val yesterdayEntities = allHistoryByDate[yesterdayDateStr].orEmpty()
        val totalYesterday = ScreenUsageHelper.computeFilteredDailyTotal(yesterdayEntities, excludePackages)
            ?: globalHistory.find { it.date == yesterdayDateStr }?.usageTimeMillis
            ?: (if (preferSystemUsageHistory) {
                computeFilteredFallbackTotal(usageHistoryManager.globalFallbackMap.value[yesterdayDateStr], excludePackages)
            } else null)
            ?: 0L

        val history = (0 until 21).map { i ->
            val dStart = usageHistoryManager.getMidnight(i)
            val dStr = dateFormat.format(Date(dStart))

            val dayEntities = allHistoryByDate[dStr].orEmpty()
            val dbEntry = globalHistory.find { it.date == dStr }
            val hasDbRecord = dayEntities.isNotEmpty() || dbEntry != null
            val hasSystemData = usageHistoryManager.globalFallbackMap.value[dStr] != null && preferSystemUsageHistory
            val dayTotal = when {
                i == 0 -> actualTodayTotal
                dStr == selectedDateStr -> selectedDayTotal
                else -> {
                    val dbTotal = ScreenUsageHelper.computeFilteredDailyTotal(dayEntities, excludePackages)
                        ?: dbEntry?.usageTimeMillis
                    val fallbackTotal = if (preferSystemUsageHistory) {
                        computeFilteredFallbackTotal(usageHistoryManager.globalFallbackMap.value[dStr], excludePackages)
                    } else null

                    dbTotal ?: fallbackTotal ?: 0L
                }
            }
            DailyUsage(
                date = dStart,
                totalTime = dayTotal,
                hasDatabaseRecord = hasDbRecord,
                hasSystemData = hasSystemData,
                isLive = i == 0
            )
        }

        val graphDbTotals = globalHistory.asSequence()
            .filter { it.packageName == "TOTAL" }
            .associate { it.date to it.usageTimeMillis }
        val graphFallback = usageHistoryManager.globalFallbackMap.value
        val graphDays = history.joinToString(" ") { day ->
            val dayStr = dateFormat.format(Date(day.date))
            val dbVal = ScreenUsageHelper.computeFilteredDailyTotal(allHistoryByDate[dayStr].orEmpty(), excludePackages)
                ?: graphDbTotals[dayStr]
            val sysVal = computeFilteredFallbackTotal(graphFallback[dayStr], excludePackages)
            graphDay(dayStr, day.totalTime, dbVal, sysVal)
        }
        val zeroWithSys = history.count { day ->
            day.totalTime == 0L &&
                (computeFilteredFallbackTotal(graphFallback[dateFormat.format(Date(day.date))], excludePackages) ?: 0L) > 0L
        }
        UsageGraphLogBuffer.d("GRAPH_HOME", "BARS[$refreshId]: preferSystem=$preferSystemUsageHistory selected=$selectedDateStr window=${history.size} days=[$graphDays]")
        if (zeroWithSys > 0) {
            UsageGraphLogBuffer.w("GRAPH_HOME", "BARS_ZERO_WITH_SYS[$refreshId]: $zeroWithSys/${history.size} bar(s) show 0 while system usage has data (preferSystem=$preferSystemUsageHistory)")
        }

        val percentageChange = when {
            totalYesterday > 0 -> ((actualTodayTotal - totalYesterday).toFloat() / totalYesterday) * 100
            actualTodayTotal > 0     -> 100f
            else               -> 0f
        }
        val historyByDate = allHistory.filter {
            it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages
        }.groupBy { it.date }
        val snapshotStamps = ArrayList<AppUsageInfo>(21)

        for (i in 0 until 21) {
            val dStart = usageHistoryManager.getMidnight(i)
            val dStr = dateFormat.format(Date(dStart))
            val dbDayApps = historyByDate[dStr] ?: emptyList()

            val topEntry = if (i == 0) {
                filteredTodayUsage.maxByOrNull { it.value }?.let { it.key to it.value }
            } else if (dbDayApps.isNotEmpty()) {
                val dbMax = dbDayApps.maxByOrNull { it.usageTimeMillis }!!
                dbMax.packageName to dbMax.usageTimeMillis
            } else if (preferSystemUsageHistory) {
                usageHistoryManager.globalFallbackMap.value[dStr]
                    ?.filter { it.packageName != "TOTAL" && it.packageName !in excludePackages }
                    ?.maxByOrNull { it.usageTimeMillis }
                    ?.let { it.packageName to it.usageTimeMillis }
            } else {
                null
            }

            val topPkg = topEntry?.first
            var usageT = topEntry?.second ?: 0L
            if (i == 0 && usageT > timeSinceMidnight) usageT = timeSinceMidnight

            val hasDb = dbDayApps.isNotEmpty()
            val hasSys = usageHistoryManager.globalFallbackMap.value[dStr]?.isNotEmpty() == true && preferSystemUsageHistory

            if (topPkg != null && (i == 0 || hasDb || (preferSystemUsageHistory && hasSys))) {
                snapshotStamps.add(AppUsageInfo(topPkg, appDisplayName(topPkg), usageT, hasDatabaseRecord = hasDb, hasSystemData = hasSys, isLive = i == 0))
            } else {
                snapshotStamps.add(AppUsageInfo("", "", 0L, hasDatabaseRecord = hasDb, hasSystemData = hasSys, isLive = i == 0))
            }
        }
        val (liveStreak, finalBestStreak) = userPreferencesRepository.refreshGlobalStreak(shieldRepository)

        val prevState = _uiState.value
        val freshIsTransientlyEmpty = !packageSnapshot.isReady &&
            isSelectedToday &&
            allAppsUsage.isEmpty() &&
            (prevState.totalScreenTime > 0L || prevState.allAppsUsage.isNotEmpty())
        val barsLostAllData = !packageSnapshot.isReady &&
            history.all { it.totalTime == 0L } &&
            prevState.dailyUsageHistory.any { it.totalTime > 0L } &&
            allHistory.isEmpty() && globalHistory.isEmpty()

        UsageGraphLogBuffer.d("GRAPH_UI", "COMMIT[$refreshId]: transientEmptyGuard=$freshIsTransientlyEmpty barsLostAllData=$barsLostAllData prevBars=${prevState.dailyUsageHistory.size} newBars=${history.size} prevTotal=${prevState.totalScreenTime} newTotal=$selectedDayTotal")
        latestLiveShields = liveShields
        _uiState.update { state -> state.copy(
            totalScreenTime      = if (freshIsTransientlyEmpty) state.totalScreenTime else selectedDayTotal,
            yesterdayScreenTime  = totalYesterday,
            percentageChange     = if (freshIsTransientlyEmpty) state.percentageChange else percentageChange,
            dailyUsageHistory    = if (freshIsTransientlyEmpty || barsLostAllData) state.dailyUsageHistory else history.reversed(),
            hourlyUsage          = hourlyUsage,
            snapshotStamps       = if (freshIsTransientlyEmpty || barsLostAllData) state.snapshotStamps else snapshotStamps.reversed(),
            topApps              = if (freshIsTransientlyEmpty) state.topApps else topApps,
            allAppsUsage         = if (freshIsTransientlyEmpty) state.allAppsUsage else allAppsUsage,
            websiteUsage         = websiteUsage,
            shieldUsage          = if (freshIsTransientlyEmpty) state.shieldUsage else finalShieldUsage,
            goalUsage            = if (freshIsTransientlyEmpty) state.goalUsage else finalGoalUsage,
            otherUsage           = if (freshIsTransientlyEmpty) state.otherUsage else finalOtherUsage,
            activeShields = sortShields(liveShields.filter { it.type == FocusType.SHIELD }, state.shieldSortType),
            activeGoals   = sortShields(liveShields.filter { it.type == FocusType.GOAL }, state.goalSortType),
            globalCurrentStreak = liveStreak,
            globalBestStreak = finalBestStreak,
            targetMillis = currentTargetMinutes * 60 * 1000L,
            isLoading = false
        ) }

        DbLogBuffer.d("ZenithDB", "REFRESH_DONE[$refreshId]: totalScreenTime=${_uiState.value.totalScreenTime} appListSize=${_uiState.value.allAppsUsage.size} hourlySize=${_uiState.value.hourlyUsage.size} shields=${_uiState.value.activeShields.size} websiteSize=${_uiState.value.websiteUsage.size}")

        } catch (e: kotlinx.coroutines.CancellationException) {
            val scopeActive = viewModelScope.isActive
            val jobActive = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.isActive
            val header = "REFRESH_CANCELLED[$refreshId]: scopeActive=$scopeActive jobActive=$jobActive"
            DbLogBuffer.e("ZenithDB", header)
            val stackLines = e.stackTraceToString().lines().take(8)
            for (line in stackLines) {
                DbLogBuffer.e("ZenithDB", "  $line")
            }
            if (jobActive == false) throw e
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "REFRESH_FAILED[$refreshId]: ${e::class.simpleName}: ${e.message}")
        }
    }

    fun loadAppDetail(packageName: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && _appDetailUiState.value.packageName == packageName && appDetailJob?.isActive == true) return
        val isNew = _appDetailUiState.value.packageName != packageName
        appDetailJob?.cancel()
        if (isNew) _appDetailUiState.value = AppDetailUiState(packageName = packageName, isLoading = true)
        else _appDetailUiState.update { it.copy(isLoading = true) }
        appDetailJob = viewModelScope.launch {
            try {
                val usm = this@HomeViewModel.context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val pm = this@HomeViewModel.context.packageManager; val dateFormat = usageHistoryManager.getDateFormat()
                var appName = packageName
                if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(packageName)) {
                    val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(packageName)
                    appName = com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(domain, "https://$domain")
                } else {
                    try {
                        val appInfo = pm.getApplicationInfo(packageName, 0)
                        appName = pm.getApplicationLabel(appInfo).toString()
                        appInfoCache[packageName] = appName
                    } catch (_: Exception) {}
                }

                _appDetailUiState.update { it.copy(appName = appName) }
                if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(packageName)) {
                    val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(packageName)
                    combine(shieldRepository.getWebsiteUsageForDomain(domain), shieldRepository.getShieldByPackageNameFlow(packageName), userPreferencesRepository.userPreferencesFlow) { websiteHistory, shield, prefs ->
                        try {
                            val todayStr = dateFormat.format(Date(usageHistoryManager.getMidnight(0)))
                            val yesterdayStr = dateFormat.format(Date(usageHistoryManager.getMidnight(1)))
                            val todayWeb = websiteHistory.find { it.date == todayStr }
                            val yesterdayWeb = websiteHistory.find { it.date == yesterdayStr }
                            val todayU = todayWeb?.usageTimeMillis ?: 0L
                            val yesterdayU = yesterdayWeb?.usageTimeMillis ?: 0L

                            val hourlyEntities = withContext(Dispatchers.IO) { shieldRepository.getHourlyUsageForDateSync(todayStr) }
                            val hourlyU = MutableList(24) { 0L }
                            hourlyEntities.filter { it.packageName == packageName }.forEach { hourlyU[it.hour] = it.usageTimeMillis }
                            val peakH = hourlyU.indices.maxByOrNull { hourlyU[it] } ?: -1

                            val history = (0 until 21).map { i ->
                                val dStart = usageHistoryManager.getMidnight(i)
                                val dStr = dateFormat.format(Date(dStart))
                                val we = websiteHistory.find { it.date == dStr }
                                DailyUsage(dStart, we?.usageTimeMillis ?: 0L, we != null, false, i == 0)
                            }

                            _appDetailUiState.update { it.copy(
                                packageName = packageName,
                                appName = appName,
                                type = shield?.type,
                                todayUsage = todayU,
                                yesterdayUsage = yesterdayU,
                                averageUsage = if (history.any { it.totalTime > 0 }) history.filter { it.totalTime > 0 }.map { it.totalTime }.average().toLong() else 0L,
                                totalSessions = 0,
                                peakHour = peakH,
                                percentageChange = if (yesterdayU > 0) (todayU - yesterdayU).toFloat() / yesterdayU * 100 else if (todayU > 0) 100f else 0f,
                                usageHistory = history.reversed(),
                                hourlyUsage = hourlyU,
                                currentStreak = shield?.currentStreak ?: 0,
                                bestStreak = shield?.bestStreak ?: 0,
                                shieldEntity = shield,
                                isPaused = shield?.isPaused ?: false,
                                pauseEndTimestamp = shield?.pauseEndTimestamp ?: 0L,
                                sinceLastChargeUsage = 0L,
                                lastResetTimestamp = 0L,
                                batteryStatsResetEnabled = false,
                                isLoading = false
                            ) }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            _appDetailUiState.update { it.copy(isLoading = false) }
                        }
                    }.catch { e ->
                        _appDetailUiState.update { it.copy(isLoading = false) }
                    }.collect()
                } else {
                    detailFallbackMap = withContext(Dispatchers.IO) { if (detailFallbackMap.isEmpty() || forceRefresh || isNew) usageHistoryManager.updatePackageFallback(packageName) else detailFallbackMap }
                    combine(shieldRepository.getLastNDaysUsageForPackage(packageName, 21), shieldRepository.getShieldByPackageNameFlow(packageName), userPreferencesRepository.userPreferencesFlow) { historyDB, shield, prefs ->
                        try {
                            val detailed = withContext(Dispatchers.IO) { kotlinx.coroutines.withTimeoutOrNull(5000) { ScreenUsageHelper.fetchDetailedUsageToday(usm, includeHourly = true, dayStartHour = dayStartHour, dayStartMinute = dayStartMinute) } }
                            val todayStrForDetail = dateFormat.format(Date(usageHistoryManager.getMidnight(0)))
                            val dbFallbackHourly = if (detailed == null) {
                                withContext(Dispatchers.IO) { shieldRepository.getHourlyUsageForDateSync(todayStrForDetail) }
                                    .filter { it.packageName == packageName }
                            } else null
                            val todayU = if (detailed != null) {
                                detailed.appUsageMap[packageName] ?: 0L
                            } else {
                                historyDB.find { it.date == todayStrForDetail }?.usageTimeMillis ?: 0L
                            }
                            val sessions = detailed?.sessionCounts?.get(packageName) ?: 0
                            val hourlyU = MutableList(24) { h ->
                                detailed?.hourlyUsageMap?.get(h)?.get(packageName)
                                    ?: dbFallbackHourly?.find { it.hour == h }?.usageTimeMillis ?: 0L
                            }; val peakH = hourlyU.indices.maxByOrNull { hourlyU[it] } ?: -1
                            val yesterdayStr = dateFormat.format(Date(usageHistoryManager.getMidnight(1)))
                            val yesterdayU = historyDB.find { it.date == yesterdayStr }?.usageTimeMillis ?: if (prefs.preferSystemUsageHistory) detailFallbackMap[yesterdayStr] ?: 0L else 0L
                            val history = (0 until 21).map { i -> val dStart = usageHistoryManager.getMidnight(i); val dStr = dateFormat.format(Date(dStart)); val dbE = historyDB.find { it.date == dStr }; val dTotal = if (i == 0) todayU else dbE?.usageTimeMillis ?: if (prefs.preferSystemUsageHistory) detailFallbackMap[dStr] ?: 0L else 0L; DailyUsage(dStart, dTotal, dbE != null, detailFallbackMap[dStr] != null, i == 0) }

                            val detailDays = history.joinToString(" ") { day ->
                                val dayStr = dateFormat.format(Date(day.date))
                                graphDay(dayStr, day.totalTime, historyDB.find { it.date == dayStr }?.usageTimeMillis, detailFallbackMap[dayStr])
                            }
                            UsageGraphLogBuffer.d("GRAPH_APP_DETAIL", "HISTORY: pkg=$packageName preferSystem=${prefs.preferSystemUsageHistory} window=${history.size} days=[$detailDays]")

                            val lastCharge = prefs.lastChargeTimestamp
                            val manualReset = prefs.manualResetTimestamps[packageName] ?: 0L
                            val resetTime = maxOf(lastCharge, manualReset)
                            var sinceLastCharge = 0L

                            if (resetTime > 0) {
                                val usageSince = withContext(Dispatchers.IO) { ScreenUsageHelper.fetchAppUsageSince(usm, resetTime) }
                                sinceLastCharge = usageSince[packageName] ?: 0L
                            }

                            _appDetailUiState.update { it.copy(
                                packageName = packageName,
                                appName = appName,
                                type = shield?.type,
                                todayUsage = todayU,
                                yesterdayUsage = yesterdayU,
                                averageUsage = if (history.any { it.totalTime > 0 }) history.filter { it.totalTime > 0 }.map { it.totalTime }.average().toLong() else 0L,
                                totalSessions = sessions.coerceAtLeast(if (todayU > 0) 1 else 0),
                                peakHour = peakH,
                                percentageChange = if (yesterdayU > 0) (todayU - yesterdayU).toFloat() / yesterdayU * 100 else if (todayU > 0) 100f else 0f,
                                usageHistory = history.reversed(),
                                hourlyUsage = hourlyU,
                                currentStreak = shield?.currentStreak ?: 0,
                                bestStreak = shield?.bestStreak ?: 0,
                                shieldEntity = shield,
                                isPaused = shield?.isPaused ?: false,
                                pauseEndTimestamp = shield?.pauseEndTimestamp ?: 0L,
                                sinceLastChargeUsage = sinceLastCharge,
                                lastResetTimestamp = resetTime,
                                batteryStatsResetEnabled = prefs.batteryStatsResetEnabled,
                                isLoading = false
                            ) }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            _appDetailUiState.update { it.copy(isLoading = false) }
                        }
                    }.catch { e ->
                        _appDetailUiState.update { it.copy(isLoading = false) }
                    }.collect()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _appDetailUiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun pauseShield(durationHours: Int?) {
        val shield = _appDetailUiState.value.shieldEntity ?: return
        viewModelScope.launch {
            val updated = shieldOperationsManager.pauseShield(shield, durationHours)
            _appDetailUiState.update { it.copy(shieldEntity = updated, isPaused = true, pauseEndTimestamp = updated.pauseEndTimestamp) }
        }
    }

    fun resumeShield() {
        val shield = _appDetailUiState.value.shieldEntity ?: return
        viewModelScope.launch {
            val updated = shieldOperationsManager.resumeShield(shield)
            _appDetailUiState.update { it.copy(shieldEntity = updated, isPaused = false, pauseEndTimestamp = 0L) }
        }
    }

    fun resetAppUsage(packageName: String) {
        shieldOperationsManager.resetAppUsage(packageName, userPreferencesRepository, viewModelScope)
    }

    fun setBatteryStatsResetEnabled(enabled: Boolean) {
        shieldOperationsManager.setBatteryStatsResetEnabled(enabled, userPreferencesRepository, viewModelScope)
    }

    fun onShieldSortTypeChange(sortType: ShieldSortType) {
        val baseShields = latestLiveShields.filter { it.type == FocusType.SHIELD }
        _uiState.update { state ->
            val source = baseShields.ifEmpty { state.activeShields }
            state.copy(shieldSortType = sortType, activeShields = sortShields(source, sortType))
        }
    }

    fun onGoalSortTypeChange(sortType: ShieldSortType) {
        val baseGoals = latestLiveShields.filter { it.type == FocusType.GOAL }
        _uiState.update { state ->
            val source = baseGoals.ifEmpty { state.activeGoals }
            state.copy(goalSortType = sortType, activeGoals = sortShields(source, sortType))
        }
    }

    fun onHourlySortTypeChange(sortType: HourlySortType) {
        _uiState.update { it.copy(hourlySortType = sortType) }
        refreshUsageStats(showLoading = false)
    }

    fun setUsageStatsShowCategories(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setUsageStatsShowCategories(enabled) }
    }

    private fun updateShieldedLists() {
        refreshUsageStats(showLoading = false)
    }

    private fun updateUninstalledShieldPackages() {
        if (allShields.isEmpty()) return
        viewModelScope.launch {
            val pm = context.packageManager
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            val uninstalled = withContext(Dispatchers.IO) {
                allShields
                    .map { it.packageName }
                    .filter { pkg ->
                        if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(pkg)) {
                            false
                        } else {
                            try {
                                pm.getApplicationInfo(pkg, 0)
                                false
                            } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
                                true
                            }
                        }
                    }
                    .filter { pkg -> dismissedUninstalledApps[pkg] != todayStr }
                    .toSet()
            }
            _uiState.update { it.copy(uninstalledShieldPackageNames = uninstalled) }
        }
    }

    private fun sortShields(shields: List<ShieldEntity>, sortType: ShieldSortType): List<ShieldEntity> {
        return when (sortType) {
            ShieldSortType.ALPHABETICAL -> shields.sortedBy { it.appName.lowercase() }
            ShieldSortType.REMAINING_TIME -> shields.sortedBy {
                if (it.timeLimitMinutes > 0) {
                    it.remainingTimeMillis.toDouble() / (it.timeLimitMinutes * 60 * 1000L)
                } else if (it.maxUsesPerPeriod > 0) {
                    (it.maxUsesPerPeriod - it.currentPeriodUses).coerceAtLeast(0).toDouble() / it.maxUsesPerPeriod
                } else 0.0
            }
        }
    }

    private var isActive = true

    fun setActive(active: Boolean) {
        isActive = active
    }

    private fun startRealTimeUpdates() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var lastDayStart = usageHistoryManager.getMidnight(0)
            while (true) {
                try {
                    if (!isActive) {
                        delay(30_000L)
                        continue
                    }
                    val currentDayStart = usageHistoryManager.getMidnight(0)
                    if (currentDayStart != lastDayStart) {
                        val previousDayStart = lastDayStart
                        lastDayStart = currentDayStart
                        ScreenUsageHelper.clearCache()
                        UsageSyncManager.invalidateSyncCache()
                        appInfoCache.clear()
                        usageHistoryManager.clearGlobalFallback()
                        detailFallbackMap = emptyMap()
                        if (_uiState.value.selectedDateMillis == previousDayStart) {
                            _uiState.update { it.copy(selectedDateMillis = currentDayStart) }
                        }
                    }
                    refreshMutex.withLock {
                        performUsageStatsRefresh(showLoading = false)
                        refreshCurrentAppDetailUsage()
                    }
                    val remainingToTarget = (currentTargetMinutes * 60 * 1000L - _uiState.value.totalScreenTime).coerceAtLeast(0L)
                    val interval = when {
                        remainingToTarget < 30_000L -> 15_000L
                        remainingToTarget < 300_000L -> 30_000L
                        else -> 60_000L
                    }
                    delay(interval)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    val jobActive = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.isActive ?: false
                    if (!jobActive) throw e
                    DbLogBuffer.w("ZenithDB", "REALTIME_CANCELLED: scopeActive=true message=${e.message}")
                    delay(5000)
                } catch (e: Exception) {
                    delay(5000)
                }
            }
        }
    }

    private suspend fun refreshCurrentAppDetailUsage() {
        val pkg = _appDetailUiState.value.packageName
        if (pkg.isEmpty()) return

        if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(pkg)) {
            val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(pkg)
            val dateFormat = usageHistoryManager.getDateFormat()
            val todayStr = dateFormat.format(Date(usageHistoryManager.getMidnight(0)))
            val websiteUsage = withContext(Dispatchers.IO) {
                shieldRepository.getWebsiteUsage(todayStr, domain)
            }
            val currentTodayUsage = websiteUsage?.usageTimeMillis ?: 0L

            val hourlyEntities = withContext(Dispatchers.IO) {
                shieldRepository.getHourlyUsageForDateSync(todayStr)
            }
            val appHourlyUsage = MutableList(24) { 0L }
            hourlyEntities.filter { it.packageName == pkg }.forEach { appHourlyUsage[it.hour] = it.usageTimeMillis }
            val peakHour = appHourlyUsage.indices.maxByOrNull { appHourlyUsage[it] } ?: -1

            val yesterdayUsage = _appDetailUiState.value.yesterdayUsage
            val percentageChange = when {
                yesterdayUsage > 0 -> ((currentTodayUsage - yesterdayUsage).toFloat() / yesterdayUsage) * 100
                currentTodayUsage > 0 -> 100f
                else -> 0f
            }

            _appDetailUiState.update { it.copy(
                todayUsage = currentTodayUsage,
                percentageChange = percentageChange,
                totalSessions = 0,
                hourlyUsage = appHourlyUsage,
                peakHour = peakHour
            ) }
        } else {
            val usm = this@HomeViewModel.context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val detailedUsage = withContext(Dispatchers.IO) {
                ScreenUsageHelper.fetchDetailedUsageToday(usm, includeHourly = true, dayStartHour = dayStartHour, dayStartMinute = dayStartMinute)
            }
            val currentTodayUsage = detailedUsage.appUsageMap[pkg] ?: 0L

            val appHourlyUsage = MutableList(24) { hour ->
                detailedUsage.hourlyUsageMap[hour]?.get(pkg) ?: 0L
            }
            val peakHour = appHourlyUsage.indices.maxByOrNull { appHourlyUsage[it] } ?: -1

            val yesterdayUsage = _appDetailUiState.value.yesterdayUsage
            val percentageChange = when {
                yesterdayUsage > 0 -> ((currentTodayUsage - yesterdayUsage).toFloat() / yesterdayUsage) * 100
                currentTodayUsage > 0 -> 100f
                else -> 0f
            }

            _appDetailUiState.update { it.copy(
                todayUsage = currentTodayUsage,
                percentageChange = percentageChange,
                totalSessions = detailedUsage.sessionCounts[pkg]?.coerceAtLeast(if (currentTodayUsage > 0) 1 else 0) ?: it.totalSessions,
                hourlyUsage = appHourlyUsage,
                peakHour = peakHour
            ) }
        }
    }

    fun clearAppDetail(packageName: String) {
        if (_appDetailUiState.value.packageName == packageName) { appDetailJob?.cancel(); _appDetailUiState.value = AppDetailUiState() }
    }

    fun openSettingsSheet() { _appDetailUiState.update { it.copy(isSettingsSheetOpen = true) } }
    fun closeSettingsSheet() { _appDetailUiState.update { it.copy(isSettingsSheetOpen = false) } }

    data class CategoryDetailUiState(
        val isEditSheetOpen: Boolean = false,
        val isInfoDialogOpen: Boolean = false
    )

    private val _categoryDetailUiState = MutableStateFlow(CategoryDetailUiState())
    val categoryDetailUiState: StateFlow<CategoryDetailUiState> = _categoryDetailUiState.asStateFlow()

    fun openCategoryEditSheet() { _categoryDetailUiState.update { it.copy(isEditSheetOpen = true) } }
    fun closeCategoryEditSheet() { _categoryDetailUiState.update { it.copy(isEditSheetOpen = false) } }
    fun openCategoryInfoDialog() { _categoryDetailUiState.update { it.copy(isInfoDialogOpen = true) } }
    fun closeCategoryInfoDialog() { _categoryDetailUiState.update { it.copy(isInfoDialogOpen = false) } }

    fun saveFocus(
        packageName: String, appName: String, timeLimitMinutes: Int, maxEmergencyUses: Int, isRemindersEnabled: Boolean,
        isStrictModeEnabled: Boolean, isAutoQuitEnabled: Boolean, isEndOverlayEnabled: Boolean = true, isPausePointEnabled: Boolean = true, maxUsesPerPeriod: Int, refreshPeriodMinutes: Int,
        goalReminderPeriodMinutes: Int, isDelayAppEnabled: Boolean, isGoalCallerEnabled: Boolean = false,
        isGoalCallerSoundEnabled: Boolean = true, goalCallerSoundUri: String? = null,
        limitPeriod: LimitPeriod = LimitPeriod.DAILY,
        isHUDEnabled: Boolean = true,
        isGoalOverlayEnabled: Boolean = true,
        isSessionPromptEnabled: Boolean = true,
        activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
    ) {
        val type = _appDetailUiState.value.type ?: FocusType.SHIELD
        shieldOperationsManager.saveFocus(
            packageName, appName, timeLimitMinutes, maxEmergencyUses, isRemindersEnabled,
            isStrictModeEnabled, isAutoQuitEnabled, isEndOverlayEnabled, isPausePointEnabled, maxUsesPerPeriod, refreshPeriodMinutes,
            goalReminderPeriodMinutes, isDelayAppEnabled, isGoalCallerEnabled, isGoalCallerSoundEnabled,
            goalCallerSoundUri, limitPeriod, type, viewModelScope, ::closeSettingsSheet,
            isHUDEnabled = isHUDEnabled, isGoalOverlayEnabled = isGoalOverlayEnabled, isSessionPromptEnabled = isSessionPromptEnabled, activeDays = activeDays
        )
    }

    fun deleteShieldFromDetail() {
        val shield = _appDetailUiState.value.shieldEntity ?: return
        viewModelScope.launch {
            shieldOperationsManager.deleteShieldFromDetail(shield)
            _appDetailUiState.update { it.copy(type = null, shieldEntity = null) }
        }
    }

    fun deleteShield(shield: ShieldEntity) {
        viewModelScope.launch {
            shieldOperationsManager.deleteShield(shield)
        }
    }

    fun formatDuration(millis: Long): String = shieldOperationsManager.formatDuration(millis)
    fun formatLongDuration(millis: Long): String = shieldOperationsManager.formatLongDuration(millis)
    suspend fun getDayAppBreakdown(dateMillis: Long): List<AppUsageInfo> = withContext(Dispatchers.IO) {
        val dateStr = usageHistoryManager.getDateFormat().format(Date(dateMillis))
        val excludePackages = currentEffectiveExcludedPackages()
        val apps = shieldRepository.getDailyUsagesForDateSync(dateStr)
            .filter { it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages }
            .map { AppUsageInfo(it.packageName, appDisplayName(it.packageName), it.usageTimeMillis) }
        val websites = try {
            shieldRepository.getWebsiteUsageListForDate(dateStr).map {
                val pkg = com.etrisad.zenith.data.website.WebsiteRepository.createPackageName(it.domain)
                val label = com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(it.domain, "https://${it.domain}")
                AppUsageInfo(pkg, label, it.usageTimeMillis)
            }
        } catch (_: Exception) { emptyList() }
        (apps + websites).sortedByDescending { it.totalTimeVisible }
    }

    fun onVisibleWeekChanged(chunkOffset: Int) {
        DbLogBuffer.d("ZenithDB", "VISIBLE_WEEK: offset=$chunkOffset")
        viewModelScope.launch {
            val history = _uiState.value.dailyUsageHistory
            val excludePackages = currentEffectiveExcludedPackages()
            if (chunkOffset <= 2) {
                if (history.isEmpty()) {
                    DbLogBuffer.d("ZenithDB", "VISIBLE_WEEK_SKIP: offset=$chunkOffset reason=history_empty")
                    return@launch
                }
                val pages = history.chunked(7)
                val pageIndex = (pages.size - 1) - chunkOffset
                if (pageIndex !in pages.indices) {
                    DbLogBuffer.d("ZenithDB", "VISIBLE_WEEK_SKIP: offset=$chunkOffset reason=page_out_of_range pages=${pages.size}")
                    return@launch
                }
                val weekDays = pages[pageIndex]; val avg = if (weekDays.isNotEmpty()) weekDays.map { it.totalTime }.average().toLong() else 0L
                val dateFormat = usageHistoryManager.getDateFormat(); val appUsageMap = mutableMapOf<String, Long>()
                val preferSystem = userPreferencesRepository.userPreferencesFlow.first().preferSystemUsageHistory
                val todayStr = dateFormat.format(Date(usageHistoryManager.getMidnight(0)))
                weekDays.forEach { day ->
                    val dateStr = dateFormat.format(Date(day.date))
                    val dbDayApps = allHistory.filter {
                        it.date == dateStr && it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages
                    }
                    if (dbDayApps.isNotEmpty()) {
                        dbDayApps.forEach {
                            appUsageMap[it.packageName] = (appUsageMap[it.packageName] ?: 0L) + it.usageTimeMillis
                        }
                    } else if (dateStr == todayStr) {
                        _uiState.value.allAppsUsage.forEach {
                            if (it.packageName !in excludePackages) {
                                appUsageMap[it.packageName] = (appUsageMap[it.packageName] ?: 0L) + it.totalTimeVisible
                            }
                        }
                    } else if (preferSystem) {
                        usageHistoryManager.globalFallbackMap.value[dateStr]?.forEach {
                            if (it.packageName != "TOTAL" && it.packageName !in excludePackages) {
                                appUsageMap[it.packageName] = (appUsageMap[it.packageName] ?: 0L) + it.usageTimeMillis
                            }
                        }
                    }
                }
                val topApps = appUsageMap.entries.sortedByDescending { it.value }.take(3).map { (pkg, time) ->
                    AppUsageInfo(pkg, appDisplayName(pkg), time)
                }
                _uiState.update { it.copy(weeklyAvgTime = avg, weeklyTopApps = topApps) }
                DbLogBuffer.d("ZenithDB", "VISIBLE_WEEK_DONE: offset=$chunkOffset avg=${avg}ms topApps=${topApps.size}")
            } else {
                val dateFormat = usageHistoryManager.getDateFormat()
                val appUsageMap = mutableMapOf<String, Long>()
                var total = 0L
                withContext(Dispatchers.IO) {
                    for (k in 6 downTo 0) {
                        val dStr = dateFormat.format(Date(usageHistoryManager.getMidnight(chunkOffset * 7 + k)))
                        val entities = shieldRepository.getDailyUsagesForDateSync(dStr)
                        total += ScreenUsageHelper.computeFilteredDailyTotal(entities, excludePackages) ?: 0L
                        entities.forEach {
                            if (it.packageName !in TOTAL_SUMMARY_PACKAGES && it.packageName !in excludePackages) {
                                appUsageMap[it.packageName] = (appUsageMap[it.packageName] ?: 0L) + it.usageTimeMillis
                            }
                        }
                    }
                }
                val avg = total / 7
                val topApps = appUsageMap.entries.sortedByDescending { it.value }.take(3).map { (pkg, time) ->
                    AppUsageInfo(pkg, appDisplayName(pkg), time)
                }
                _uiState.update { it.copy(weeklyAvgTime = avg, weeklyTopApps = topApps) }
                DbLogBuffer.d("ZenithDB", "VISIBLE_WEEK_DONE: offset=$chunkOffset avg=${avg}ms apps=${appUsageMap.size} total=${total}ms")
            }
        }
    }

    override fun onCleared() {
        DbLogBuffer.e("ZenithDB", "HOME_VM_CLEARED: HomeViewModel being destroyed - viewModelScope will cancel all coroutines")
        super.onCleared()
    }

}
