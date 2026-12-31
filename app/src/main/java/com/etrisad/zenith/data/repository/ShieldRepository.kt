package com.etrisad.zenith.data.repository

import com.etrisad.zenith.data.local.dao.DailyUsageDao
import com.etrisad.zenith.data.local.dao.HourlyUsageDao
import com.etrisad.zenith.data.local.dao.ScheduleDao
import com.etrisad.zenith.data.local.dao.ShieldDao
import com.etrisad.zenith.data.local.dao.WebsiteUsageDao
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.WebsiteUsageEntity
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.IncentiveTier
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.SharedMonitoringState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class ShieldRepository(
    private var shieldDao: ShieldDao,
    private var scheduleDao: ScheduleDao,
    private var dailyUsageDao: DailyUsageDao,
    private var hourlyUsageDao: HourlyUsageDao,
    private var websiteUsageDao: WebsiteUsageDao,
    private var database: ZenithDatabase,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    val allowedApps = ConcurrentHashMap<String, Long>()
    val mindfulGatewayStates = ConcurrentHashMap<String, ShieldEntity>()
    fun clearMindfulGatewayStates(packages: Set<String>) {
        packages.forEach { mindfulGatewayStates.remove(it) }
    }
    fun applyMindfulGatewayDefaults(
        maxUsesPerPeriod: Int,
        refreshPeriodMinutes: Int,
        maxEmergencyUses: Int,
        isRemindersEnabled: Boolean,
        isStrictModeEnabled: Boolean,
        isPausePointEnabled: Boolean,
        isEndOverlayEnabled: Boolean,
        isAutoQuitEnabled: Boolean,
    ) {
        mindfulGatewayStates.replaceAll { _, shield ->
            shield.copy(
                maxUsesPerPeriod = maxUsesPerPeriod,
                refreshPeriodMinutes = refreshPeriodMinutes,
                maxEmergencyUses = maxEmergencyUses,
                emergencyUseCount = shield.emergencyUseCount.coerceAtMost(maxEmergencyUses),
                isRemindersEnabled = isRemindersEnabled,
                isStrictModeEnabled = isStrictModeEnabled,
                isPausePointEnabled = isPausePointEnabled,
                isEndOverlayEnabled = isEndOverlayEnabled,
                isAutoQuitEnabled = isAutoQuitEnabled || !isEndOverlayEnabled
            )
        }
    }

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _allShieldsCache = MutableStateFlow<List<ShieldEntity>>(emptyList())
    val allShields: Flow<List<ShieldEntity>> = _allShieldsCache.asStateFlow()

    private val _isShieldsLoaded = MutableStateFlow(false)
    val isShieldsLoaded: Flow<Boolean> = _isShieldsLoaded.asStateFlow()
    val allSchedules: Flow<List<ScheduleEntity>> get() = scheduleDao.getAllSchedules()

    private var collectorJob: kotlinx.coroutines.Job? = null

    init {
        startShieldCollectors()
        repositoryScope.launch {
            kotlinx.coroutines.delay(5000)
            verifyTableHealth()
        }
    }

    private fun startShieldCollectors() {
        collectorJob?.cancel()
        collectorJob = repositoryScope.launch {
            shieldDao.getAllShields().collect {
                _allShieldsCache.value = it
                SharedMonitoringState.replaceAllShields(it)
                _isShieldsLoaded.value = true
                DbLogBuffer.d("ZenithGoalShield", "DB_LOADED: ${it.size} shields from DB [${it.filter { s -> s.type == com.etrisad.zenith.data.local.entity.FocusType.SHIELD }.size} shields, ${it.filter { s -> s.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL }.size} goals]")
            }
        }
    }
    fun rebindDatabase(db: ZenithDatabase) {
        database = db
        shieldDao = db.shieldDao()
        scheduleDao = db.scheduleDao()
        dailyUsageDao = db.dailyUsageDao()
        hourlyUsageDao = db.hourlyUsageDao()
        websiteUsageDao = db.websiteUsageDao()
        startShieldCollectors()
        DbLogBuffer.d("ZenithDB", "DB_REBOUND: repository DAO handles re-pointed at a fresh instance")
    }

    fun isDatabaseOpen(): Boolean = try { database.isOpen } catch (_: Exception) { false }

    private suspend fun verifyTableHealth() {
        try {
            val db = database.openHelper.readableDatabase
            val shieldCount = db.query("SELECT COUNT(*) FROM shields").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            val dailyCount = db.query("SELECT COUNT(*) FROM daily_usage").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            val hourlyCount = db.query("SELECT COUNT(*) FROM hourly_usage").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            val websiteCount = db.query("SELECT COUNT(*) FROM website_usage").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            val scheduleCount = db.query("SELECT COUNT(*) FROM schedules").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            DbLogBuffer.d("ZenithDB", "HEALTH_CHECK: shields=$shieldCount daily=$dailyCount hourly=$hourlyCount website=$websiteCount schedules=$scheduleCount")
            if (shieldCount > 0 && dailyCount == 0) {
                DbLogBuffer.w("ZenithDB", "DATA_INCONSISTENCY: shields=$shieldCount but daily_usage=0 - stats data is MISSING!")
            }
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "HEALTH_CHECK_FAILED: ${e.message}")
        }
    }

    fun getLastNDaysGlobalUsage(days: Int): Flow<List<DailyUsageEntity>> {
        return dailyUsageDao.getLastNDaysGlobalUsage(days)
    }

    fun getLastNDaysUsageForPackage(packageName: String, days: Int): Flow<List<DailyUsageEntity>> {
        return dailyUsageDao.getLastNDaysUsageForPackage(packageName, days)
    }

    fun getAllUsage(limit: Int = 2000): Flow<List<DailyUsageEntity>> {
        return dailyUsageDao.getAllUsage(limit)
    }

    fun getRecentUsage(days: Int): Flow<List<DailyUsageEntity>> {
        val cappedDays = days.coerceAtMost(30)
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -cappedDays)
        val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
        return dailyUsageDao.getRecentUsage(dateStr)
    }

    fun getLongTermUsage(days: Int): Flow<List<DailyUsageEntity>> {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -days)
        val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
        return dailyUsageDao.getRecentUsage(dateStr)
    }

    fun getUsageBetween(startDate: String, endDate: String): Flow<List<DailyUsageEntity>> {
        return dailyUsageDao.getUsageBetween(startDate, endDate)
    }

    suspend fun getEarliestDataDate(): String? {
        return dailyUsageDao.getEarliestDate()
    }

    fun getHourlyUsageForDate(date: String): Flow<List<HourlyUsageEntity>> {
        return hourlyUsageDao.getHourlyUsageForDate(date)
    }

    suspend fun getHourlyUsageForDateSync(date: String): List<HourlyUsageEntity> {
        return hourlyUsageDao.getHourlyUsageForDateSync(date)
    }

    suspend fun getHourlyUsageForDatesSync(dates: List<String>): List<HourlyUsageEntity> {
        return hourlyUsageDao.getHourlyUsageForDatesSync(dates)
    }

    suspend fun getDailyUsagesForDateSync(date: String): List<DailyUsageEntity> {
        return dailyUsageDao.getUsagesForDate(date)
    }

    suspend fun getDailyUsagesSinceSync(sinceDate: String): List<DailyUsageEntity> {
        return dailyUsageDao.getUsagesSince(sinceDate)
    }

    suspend fun getPomodoroTotalCount(): Int {
        return try { database.pomodoroSessionDao().getTotalCount() } catch (_: Exception) { 0 }
    }

    suspend fun getWebsiteDomainCount(): Int {
        return try { websiteUsageDao.getDistinctDomainCount() } catch (_: Exception) { 0 }
    }

    suspend fun getInterceptedNotificationCount(): Int {
        return try { database.interceptedNotificationDao().getTotalCount() } catch (_: Exception) { 0 }
    }

    suspend fun getTrackedDayCount(): Int {
        return try { dailyUsageDao.getDistinctDateCount() } catch (_: Exception) { 0 }
    }

    suspend fun getHourlyActiveDayCount(startHour: Int, endHour: Int): Int {
        return try {
            database.hourlyUsageDao().getActiveDatesInHourRange(startHour, endHour)
        } catch (_: Exception) { 0 }
    }

    suspend fun getAllTrackedDates(): List<String> {
        return try { dailyUsageDao.getDistinctDates() } catch (_: Exception) { emptyList() }
    }

    suspend fun getWebsiteTotalMillis(): Long {
        return try { websiteUsageDao.getTotalMillis() } catch (_: Exception) { 0L }
    }

    fun getPomodoroTotalCountFlow(): Flow<Int> {
        return database.pomodoroSessionDao().getTotalCountFlow()
    }

    suspend fun getPomodoroTotalFocusMillis(): Long {
        return try { database.pomodoroSessionDao().getTotalFocusMillis() } catch (_: Exception) { 0L }
    }

    fun getShieldByPackageNameFlow(packageName: String): Flow<ShieldEntity?> {
        return shieldDao.getShieldByPackageNameFlow(packageName)
    }

    fun getUsageByDateAndPackageFlow(date: String, packageName: String): Flow<DailyUsageEntity?> {
        return dailyUsageDao.getUsageByDateAndPackageFlow(date, packageName)
    }

    suspend fun getUsageByDateAndPackage(date: String, packageName: String): DailyUsageEntity? {
        return dailyUsageDao.getUsageByDateAndPackage(date, packageName)
    }

    fun getDatesWithHourlyUsage(): Flow<List<String>> {
        return hourlyUsageDao.getDatesWithHourlyUsage()
    }

    suspend fun insertHourlyUsage(usages: List<HourlyUsageEntity>) {
        hourlyUsageDao.insertAll(usages)
    }

    suspend fun replaceHourlyUsageForDate(date: String, usages: List<HourlyUsageEntity>) {
        hourlyUsageDao.replaceHourlyUsageForDate(date, usages)
    }

    suspend fun deleteOldHourlyUsage(thresholdDate: String) {
        hourlyUsageDao.deleteOldUsage(thresholdDate)
    }

    suspend fun deleteHourlyUsageForDate(date: String) {
        hourlyUsageDao.deleteHourlyUsageForDate(date)
    }

    suspend fun deleteHourlyUsageForPackage(date: String, packageName: String) {
        hourlyUsageDao.deleteHourlyUsageForPackage(date, packageName)
    }

    suspend fun deleteHourlyUsageAtHour(date: String, hour: Int, packageName: String) {
        hourlyUsageDao.deleteHourlyUsageAtHour(date, hour, packageName)
    }

    suspend fun getUsageSince(packageName: String, date: String, hour: Int): Long {
        return hourlyUsageDao.getUsageSince(packageName, date, hour) ?: 0L
    }

    suspend fun getWeeklyUsageForPackage(packageName: String): Long {
        val cal = java.util.Calendar.getInstance()
        cal.firstDayOfWeek = java.util.Calendar.MONDAY
        cal.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
        val weekStart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        return dailyUsageDao.getTotalUsageSince(packageName, weekStart)
    }

    suspend fun getWeeklyUsageLive(packageName: String, todayLiveUsage: Long): Long {
        val weeklyFromDb = getWeeklyUsageForPackage(packageName)
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val todayFromDb = dailyUsageDao.getUsageTimeByDateAndPackage(todayStr, packageName) ?: 0L
        return weeklyFromDb - todayFromDb + todayLiveUsage
    }

    suspend fun deleteDailyUsageForDate(date: String) {
        dailyUsageDao.deleteUsageForDate(date)
    }

    suspend fun deleteUsageForPackage(date: String, packageName: String) {
        database.deleteUsageForPackageTransaction(date, packageName)
    }

    suspend fun insertDailyUsage(usage: DailyUsageEntity) {
        dailyUsageDao.insertDailyUsage(usage)
    }

    suspend fun insertAllDailyUsage(usages: List<DailyUsageEntity>) {
        dailyUsageDao.insertAll(usages)
    }

    suspend fun replaceDailyUsageForDate(date: String, usages: List<DailyUsageEntity>) {
        dailyUsageDao.replaceUsageForDate(date, usages)
    }

    suspend fun recalculateStoredTotalsForExclusions(excludedPackages: Set<String>) {
        val summaryPackages = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")
        val shields = _allShieldsCache.value
        val shieldPkgs = shields.asSequence().filter { it.type == FocusType.SHIELD }.map { it.packageName }.toSet()
        val goalPkgs = shields.asSequence().filter { it.type == FocusType.GOAL }.map { it.packageName }.toSet()
        val now = System.currentTimeMillis()

        val trackedDates = getAllTrackedDates()
        val updates = ArrayList<DailyUsageEntity>()
        for (date in trackedDates) {
            val rows = dailyUsageDao.getUsagesForDate(date)
            if (rows.isEmpty()) continue
            val appRows = rows.filter { it.packageName !in summaryPackages }
            if (appRows.isEmpty()) continue

            val byPkg = rows.associateBy { it.packageName }
            var total = 0L
            var shieldTotal = 0L
            var goalTotal = 0L
            for (row in appRows) {
                if (row.packageName in excludedPackages) continue
                total += row.usageTimeMillis
                if (row.packageName in shieldPkgs) shieldTotal += row.usageTimeMillis
                else if (row.packageName in goalPkgs) goalTotal += row.usageTimeMillis
            }
            total = total.coerceAtMost(86_400_000L)
            shieldTotal = shieldTotal.coerceAtMost(total)
            goalTotal = goalTotal.coerceAtMost(total)
            val otherTotal = (total - (shieldTotal + goalTotal)).coerceAtLeast(0L)

            val existingTotal = byPkg["TOTAL"]
            if (existingTotal == null || existingTotal.usageTimeMillis != total) {
                updates += DailyUsageEntity(
                    id = existingTotal?.id ?: 0L,
                    date = date,
                    packageName = "TOTAL",
                    usageTimeMillis = total,
                    lastUpdated = now
                )
            }
            val existingShield = byPkg["SHIELD_TOTAL"]
            if (existingShield != null && existingShield.usageTimeMillis != shieldTotal) {
                updates += DailyUsageEntity(
                    id = existingShield.id,
                    date = date,
                    packageName = "SHIELD_TOTAL",
                    usageTimeMillis = shieldTotal,
                    lastUpdated = now
                )
            }
            val existingGoal = byPkg["GOAL_TOTAL"]
            if (existingGoal != null && existingGoal.usageTimeMillis != goalTotal) {
                updates += DailyUsageEntity(
                    id = existingGoal.id,
                    date = date,
                    packageName = "GOAL_TOTAL",
                    usageTimeMillis = goalTotal,
                    lastUpdated = now
                )
            }
            val existingOther = byPkg["OTHER_TOTAL"]
            if (existingOther != null && existingOther.usageTimeMillis != otherTotal) {
                updates += DailyUsageEntity(
                    id = existingOther.id,
                    date = date,
                    packageName = "OTHER_TOTAL",
                    usageTimeMillis = otherTotal,
                    lastUpdated = now
                )
            }
        }
        if (updates.isNotEmpty()) {
            dailyUsageDao.insertAll(updates)
        }
    }

    suspend fun getShieldByPackageName(packageName: String): ShieldEntity? {
        _allShieldsCache.value.find { it.packageName == packageName }?.let { return it }
        return try {
            shieldDao.getShieldByPackageName(packageName)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun insertShield(shield: ShieldEntity) {
        DbLogBuffer.d("ZenithGoalShield", "DB_INSERT: pkg=${shield.packageName} type=${shield.type} appName=${shield.appName} timeLimit=${shield.timeLimitMinutes}m isWebsite=${shield.isWebsite}")
        try {
            shieldDao.insertShield(shield)
            val currentList = _allShieldsCache.value.toMutableList()
            val index = currentList.indexOfFirst { it.packageName == shield.packageName }
            if (index != -1) {
                currentList[index] = shield
            } else {
                currentList.add(shield)
            }
            _allShieldsCache.value = currentList
            SharedMonitoringState.putShield(shield)
            DbLogBuffer.d("ZenithGoalShield", "DB_INSERT_SUCCESS: pkg=${shield.packageName} type=${shield.type}")
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithGoalShield", "DB_INSERT_FAILED: pkg=${shield.packageName} error=${e.message}")
            throw e
        }
    }

    suspend fun updateShield(shield: ShieldEntity) {
        val currentList = _allShieldsCache.value.toMutableList()
        val index = currentList.indexOfFirst { it.packageName == shield.packageName }
        if (index != -1) {
            currentList[index] = shield
        } else {
            currentList.add(shield)
        }
        _allShieldsCache.value = currentList
        SharedMonitoringState.putShield(shield)

        try {
            shieldDao.updateShield(shield)
        } catch (e: Exception) {
        }
    }
    suspend fun purgePrivateAppData(packages: Set<String>) {
        if (packages.isEmpty()) return
        val packageList = packages.toList()
        dailyUsageDao.deleteByPackages(packageList)
        hourlyUsageDao.deleteByPackages(packageList)
        database.interceptedNotificationDao().deleteByPackages(packageList)
        packages.forEach { pkg ->
            shieldDao.getShieldByPackageName(pkg)?.let { shieldDao.deleteShield(it) }
            allowedApps.remove(pkg)
            SharedMonitoringState.lastKnownPackageUsage.remove(pkg)
            SharedMonitoringState.dailyUsageCache.remove(pkg)
            SharedMonitoringState.notifiedGoals.remove(pkg)
            SharedMonitoringState.windDownUsedPackages.remove(pkg)
        }
        _allShieldsCache.value = _allShieldsCache.value.filterNot { it.packageName in packages }
        SharedMonitoringState.allShieldsCache = SharedMonitoringState.allShieldsCache
            .filterKeys { it !in packages }
        SharedMonitoringState.goalShieldsCache =
            SharedMonitoringState.goalShieldsCache.filterNot { it.packageName in packages }
        SharedMonitoringState.updateRestrictedPackages()
        recalculateStoredTotalsForExclusions(
            SharedMonitoringState.excludedFromTrackingPackages + SharedMonitoringState.privatePackages + packages
        )
    }
    suspend fun purgeNotificationData(packages: Set<String>) {
        if (packages.isEmpty()) return
        database.interceptedNotificationDao().deleteByPackages(packages.toList())
    }
    suspend fun scrubInterceptedNotificationContent() {
        database.interceptedNotificationDao().clearStoredContent()
    }

    suspend fun resetAllRemainingTimes() {
        shieldDao.resetAllRemainingTimes()
        scheduleDao.resetDailyEmergencyUses()
    }

    suspend fun resetDailyRemainingTimes() {
        shieldDao.resetDailyRemainingTimes()
        scheduleDao.resetDailyEmergencyUses()
    }

    suspend fun resetWeeklyRemainingTimes() {
        shieldDao.resetWeeklyRemainingTimes()
    }

    suspend fun deleteShield(shield: ShieldEntity) {
        shieldDao.deleteShield(shield)
        _allShieldsCache.value = _allShieldsCache.value.filterNot { it.packageName == shield.packageName }
        SharedMonitoringState.removeShield(shield.packageName)
    }

    fun isAppShielded(packageName: String): Flow<Boolean> {
        return shieldDao.isAppShielded(packageName)
    }

    suspend fun insertSchedule(schedule: ScheduleEntity) {
        scheduleDao.insertSchedule(schedule)
    }

    suspend fun updateSchedule(schedule: ScheduleEntity) {
        scheduleDao.updateSchedule(schedule)
    }

    suspend fun deleteSchedule(schedule: ScheduleEntity) {
        scheduleDao.deleteSchedule(schedule)
    }

    suspend fun getActiveSchedules(): List<ScheduleEntity> {
        return scheduleDao.getActiveSchedules()
    }

    suspend fun getScheduleById(id: Long): ScheduleEntity? {
        return scheduleDao.getScheduleById(id)
    }

    suspend fun getWebsiteUsage(date: String, domain: String): WebsiteUsageEntity? {
        return websiteUsageDao.getUsageByDateAndDomain(date, domain)
    }

    fun getWebsiteUsageFlow(date: String, domain: String): Flow<WebsiteUsageEntity?> {
        return websiteUsageDao.getUsageByDateAndDomainFlow(date, domain)
    }

    fun getWebsiteUsageForDate(date: String): Flow<List<WebsiteUsageEntity>> {
        return websiteUsageDao.getUsageForDate(date)
    }

    suspend fun getWebsiteUsageListForDate(date: String): List<WebsiteUsageEntity> {
        return websiteUsageDao.getUsageForDateSnapshot(date)
    }

    suspend fun getWebsiteDomains(): List<String> {
        return websiteUsageDao.getAllDomains()
    }

    suspend fun deleteWebsiteDomain(domain: String) {
        val packageName = WebsiteRepository.createPackageName(domain)
        deleteAllUsageHistoryForPackage(packageName)
        userPreferencesRepository.setAppCategory(packageName, AppCategory.UNCATEGORIZED)
        userPreferencesRepository.removePackageFromLifetimeSnapshot(packageName)
    }

    suspend fun deleteAllUsageHistoryForPackage(packageName: String) {
        dailyUsageDao.deleteByPackages(listOf(packageName))
        hourlyUsageDao.deleteByPackages(listOf(packageName))
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            websiteUsageDao.deleteByDomain(
                WebsiteRepository.extractDomainFromPackageName(packageName)
            )
        }
    }

    suspend fun getWebsiteTotalUsageSince(domain: String, sinceDate: String): Long {
        return websiteUsageDao.getTotalUsageSince(domain, sinceDate) ?: 0L
    }

    fun getWebsiteUsageForDomain(domain: String): Flow<List<WebsiteUsageEntity>> {
        return websiteUsageDao.getUsageForDomain(domain)
    }

    suspend fun insertWebsiteUsage(usage: WebsiteUsageEntity) {
        websiteUsageDao.insertUsage(usage)
    }

    suspend fun deleteOldWebsiteUsage(thresholdDate: String) {
        websiteUsageDao.deleteOldUsage(thresholdDate)
    }

    suspend fun consumeIncentiveBonusUse(): Boolean {
        val progress = getIncentiveGoalProgress().first()
        val tier = IncentiveTier.fromProgress(progress)
        if (tier.isUnlocked || tier.bonusUses == Int.MAX_VALUE) return true
        val prefs = userPreferencesRepository.userPreferencesFlow.first()
        val used = prefs.incentiveBonusUsesUsed
        if (used >= tier.bonusUses) return false
        userPreferencesRepository.setIncentiveBonusUsesUsed(used + 1)
        return true
    }

    suspend fun getIncentiveBonusUsesLeft(): Int {
        val progress = getIncentiveGoalProgress().first()
        val tier = IncentiveTier.fromProgress(progress)
        if (tier.isUnlocked || tier.bonusUses == Int.MAX_VALUE) return Int.MAX_VALUE
        val prefs = userPreferencesRepository.userPreferencesFlow.first()
        return (tier.bonusUses - prefs.incentiveBonusUsesUsed).coerceAtLeast(0)
    }

    fun getSingleGoalProgress(packageName: String): Flow<Float> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return combine(
            allShields,
            dailyUsageDao.getUsagesForDateFlow(today)
        ) { shields, usages ->
            val goal = shields.find { it.packageName == packageName && it.type == FocusType.GOAL }
            if (goal == null) return@combine 1f
            val usage = usages.find { it.packageName == packageName }?.usageTimeMillis ?: 0L
            val target = goal.timeLimitMinutes * 60000L
            if (target > 0) (usage.toDouble() / target).coerceAtMost(1.0).toFloat() else 1f
        }
    }

    fun getIncentiveGoalProgress(): Flow<Float> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return combine(
            allShields,
            dailyUsageDao.getUsagesForDateFlow(today)
        ) { shields, usages ->
            val goals = shields.filter { it.type == FocusType.GOAL }
            if (goals.isEmpty()) return@combine 1f

            val usageMap = usages.associateBy { it.packageName }
            var totalProgress = 0.0
            goals.forEach { goal ->
                val usage = usageMap[goal.packageName]?.usageTimeMillis ?: 0L
                val target = goal.timeLimitMinutes * 60000L
                if (target > 0) {
                    totalProgress += (usage.toDouble() / target).coerceAtMost(1.0)
                } else {
                    totalProgress += 1.0
                }
            }
            (totalProgress / goals.size).toFloat()
        }
    }

    fun getIncentiveTier(): Flow<IncentiveTier> {
        return getIncentiveGoalProgress().map { IncentiveTier.fromProgress(it) }
    }

    suspend fun recordPomodoroSession(date: String, focusMillis: Long, sessionNumber: Int) {
        database.pomodoroSessionDao().insert(
            com.etrisad.zenith.data.local.entity.PomodoroSessionEntity(
                date = date,
                completedAt = System.currentTimeMillis(),
                focusMillis = focusMillis,
                sessionNumber = sessionNumber
            )
        )
    }

    fun getPomodoroSessionsBetween(startDate: String, endDate: String): Flow<List<com.etrisad.zenith.data.local.entity.PomodoroSessionEntity>> {
        return database.pomodoroSessionDao().getBetween(startDate, endDate)
    }
}
