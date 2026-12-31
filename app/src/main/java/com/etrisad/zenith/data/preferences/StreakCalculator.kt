package com.etrisad.zenith.data.preferences

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

private object StreakKeys {
    val GLOBAL_CURRENT_STREAK = intPreferencesKey("global_current_streak")
    val GLOBAL_BEST_STREAK = intPreferencesKey("global_best_streak")
    val GLOBAL_LAST_STREAK_UPDATE_TIMESTAMP = longPreferencesKey("global_last_streak_update_timestamp")
}

class StreakCalculator(
    private val context: Context,
    private val userPreferencesFlow: Flow<UserPreferences>
) {

    companion object {
        private const val DEV_STREAK_PREFS = "zenith_dev_streak_overrides"

        fun setDevAppStreakOverride(context: Context, packageName: String, streak: Int, dateStr: String) {
            val prefs = context.getSharedPreferences(DEV_STREAK_PREFS, Context.MODE_PRIVATE)
            if (streak <= 0) {
                prefs.edit().remove("streak_$packageName").remove("date_$packageName").apply()
            } else {
                prefs.edit()
                    .putInt("streak_$packageName", streak)
                    .putString("date_$packageName", dateStr)
                    .apply()
            }
        }

        fun clearDevAppStreakOverride(context: Context, packageName: String) {
            context.getSharedPreferences(DEV_STREAK_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove("streak_$packageName")
                .remove("date_$packageName")
                .apply()
        }

        fun getDevAppStreakOverride(context: Context, packageName: String): Pair<Int, String>? {
            val prefs = context.getSharedPreferences(DEV_STREAK_PREFS, Context.MODE_PRIVATE)
            val streak = prefs.getInt("streak_$packageName", -1)
            val date = prefs.getString("date_$packageName", null)
            return if (streak > 0 && date != null) streak to date else null
        }
    }

    private var lastSavedGlobalStreak: Triple<Int, Int, Long>? = null

    private suspend fun updateGlobalStreak(current: Int, best: Int, timestamp: Long) {
        if (lastSavedGlobalStreak == Triple(current, best, timestamp)) return
        context.runtimeDataStore.edit { preferences ->
            preferences[StreakKeys.GLOBAL_CURRENT_STREAK] = current
            preferences[StreakKeys.GLOBAL_BEST_STREAK] = best
            preferences[StreakKeys.GLOBAL_LAST_STREAK_UPDATE_TIMESTAMP] = timestamp
        }
        lastSavedGlobalStreak = Triple(current, best, timestamp)
    }
    private fun fetchSystemTotalUsageForDate(
        usm: UsageStatsManager,
        startTime: Long,
        dayStartHour: Int,
        dayStartMinute: Int,
        snapshot: UsagePackageFilter.PackageSnapshot,
        excludePackages: Set<String>
    ): Long? {
        val endTime = DateTimeUtils.getNextDayStartTime(startTime, dayStartHour, dayStartMinute)
        val maxDay = (endTime - startTime).coerceIn(0L, 86_400_000L)
        val detailed = ScreenUsageHelper.fetchUsageForWindow(
            usageStatsManager = usm,
            windowStart = startTime,
            windowEnd = endTime,
            includeHourly = false,
            isLiveWindow = false
        )
        val sourceMap = if (detailed.hadRawEvents) {
            detailed.appUsageMap
        } else {
            ScreenUsageHelper.fetchHistoricalBucketFallback(usm, startTime, endTime)
        }
        if (sourceMap.isEmpty() && !detailed.hadRawEvents) return null

        var total = 0L
        sourceMap.forEach { (pkg, time) ->
            if (time > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, snapshot)) {
                total += time
            }
        }
        return total.coerceAtMost(maxDay)
    }

    private fun fetchSystemAppUsageForDate(
        usm: UsageStatsManager,
        packageName: String,
        startTime: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long? {
        val endTime = DateTimeUtils.getNextDayStartTime(startTime, dayStartHour, dayStartMinute)
        val maxDay = (endTime - startTime).coerceIn(0L, 86_400_000L)
        val detailed = ScreenUsageHelper.fetchUsageForWindow(
            usageStatsManager = usm,
            windowStart = startTime,
            windowEnd = endTime,
            includeHourly = false,
            isLiveWindow = false
        )
        if (detailed.hadRawEvents) {
            return (detailed.appUsageMap[packageName] ?: 0L).coerceAtMost(maxDay)
        }
        val bucketMap = ScreenUsageHelper.fetchHistoricalBucketFallback(usm, startTime, endTime)
        if (bucketMap.isEmpty()) return null
        return (bucketMap[packageName] ?: 0L).coerceAtMost(maxDay)
    }
    private fun creationDateStr(
        timeAdded: Long,
        lastStreakUpdateTimestamp: Long,
        dateFormat: SimpleDateFormat,
        todayStr: String
    ): String {
        val anchor = when {
            timeAdded > 0L -> timeAdded
            lastStreakUpdateTimestamp > 0L -> lastStreakUpdateTimestamp
            else -> return todayStr
        }
        val s = try {
            dateFormat.format(Date(anchor))
        } catch (_: Exception) {
            return todayStr
        }
        return if (s > todayStr) todayStr else s
    }
    private suspend fun resolvePastDayUsage(
        pkg: String,
        dStr: String,
        history: Map<String, Long>,
        totalCoveredDates: Set<String>,
        webHistory: Map<String, Long>?,
        usm: UsageStatsManager,
        dayStartMillis: Long,
        allowSystemFallback: Boolean,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long? {
        history[dStr]?.let { return it }
        webHistory?.get(dStr)?.let { return it }
        if (dStr in totalCoveredDates) return 0L
        if (!allowSystemFallback) return null
        return withContext(Dispatchers.IO) {
            fetchSystemAppUsageForDate(usm, pkg, dayStartMillis, dayStartHour, dayStartMinute)
        }
    }
    private suspend fun resolvePastWeekUsage(
        pkg: String,
        weekStartMillis: Long,
        dateFormat: SimpleDateFormat,
        history: Map<String, Long>,
        totalCoveredDates: Set<String>,
        webHistory: Map<String, Long>?,
        usm: UsageStatsManager,
        allowSystemFallback: Boolean,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long? {
        var total = 0L
        val cal = Calendar.getInstance()
        for (d in 0 until 7) {
            cal.timeInMillis = weekStartMillis
            cal.add(Calendar.DAY_OF_YEAR, d)
            val dayStart = DateTimeUtils.getDayStartForDate(cal.timeInMillis, dayStartHour, dayStartMinute)
            val dStr = dateFormat.format(Date(dayStart))
            val dayUsage = resolvePastDayUsage(
                pkg, dStr, history, totalCoveredDates, webHistory,
                usm, dayStart, allowSystemFallback, dayStartHour, dayStartMinute
            ) ?: return null
            total += dayUsage
        }
        return total
    }
    private fun maxPossibleDailyStreak(
        creationStr: String,
        todayStr: String,
        activeDays: Set<Int>,
        dateFormat: SimpleDateFormat
    ): Int {
        return try {
            var count = 0
            val cal = Calendar.getInstance()
            cal.time = dateFormat.parse(creationStr) ?: return 0
            val end = dateFormat.parse(todayStr) ?: return 0
            var guard = 0
            while (!cal.time.after(end) && guard++ < 3700) {
                if (cal.get(Calendar.DAY_OF_WEEK) in activeDays) count++
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            count
        } catch (_: Exception) {
            0
        }
    }
    private fun maxPossibleWeeklyStreak(
        creationStr: String,
        todayStr: String,
        dateFormat: SimpleDateFormat
    ): Int {
        return try {
            val start = dateFormat.parse(creationStr) ?: return 0
            val end = dateFormat.parse(todayStr) ?: return 0
            val cal = Calendar.getInstance().apply {
                time = start
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            var count = 0
            var guard = 0
            while (!cal.time.after(end) && guard++ < 600) {
                count++
                cal.add(Calendar.DAY_OF_YEAR, 7)
            }
            count.coerceAtLeast(1)
        } catch (_: Exception) {
            1
        }
    }

    suspend fun refreshGlobalStreak(shieldRepository: ShieldRepository): Pair<Int, Int> {
        val prefs = userPreferencesFlow.first()
        val targetMillis = prefs.screenTimeTargetMinutes * 60 * 1000L
        if (targetMillis <= 0) {
            updateGlobalStreak(0, prefs.globalBestStreak, System.currentTimeMillis())
            return Pair(0, prefs.globalBestStreak)
        }

        shieldRepository.isShieldsLoaded.first { it }
        val dbUsage = shieldRepository.getAllUsage(10000).first()
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val snapshot = withContext(Dispatchers.IO) {
            UsagePackageFilter.getSnapshot(context)
        }
        val excludePackages = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages,
            snapshot = snapshot
        )

        val todayStart = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val elapsedToday = (now - todayStart).coerceAtLeast(0L)

        val totalToday = withContext(Dispatchers.IO) {
            val stats = ScreenUsageHelper.fetchDetailedUsageToday(
                usageStatsManager,
                dayStartHour = prefs.dayStartHour,
                dayStartMinute = prefs.dayStartMinute
            ).appUsageMap
            var total = 0L
            stats.forEach { (pkg, time) ->
                if (time > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, snapshot)) {
                    total += time
                }
            }
            total.coerceAtMost(elapsedToday)
        }

        val dbByDate = dbUsage.groupBy { it.date }
        val oldestHistoryDate = dbByDate.keys.minOrNull()
        val todayStr = dateFormat.format(Date(todayStart))
        var pastStreak = 0
        val c = Calendar.getInstance()
        val globalStreakLoopLimit = 730
        for (i in 1..globalStreakLoopLimit) {
            c.timeInMillis = todayStart; c.add(Calendar.DAY_OF_YEAR, -i)
            val dayStartMillis = DateTimeUtils.getDayStartForDate(c.timeInMillis, prefs.dayStartHour, prefs.dayStartMinute)
            val dStr = dateFormat.format(Date(dayStartMillis))
            var usage = ScreenUsageHelper.computeFilteredDailyTotal(dbByDate[dStr].orEmpty(), excludePackages)

            if (usage == null && prefs.preferSystemUsageHistory && i <= 14) {
                usage = withContext(Dispatchers.IO) {
                    fetchSystemTotalUsageForDate(
                        usageStatsManager,
                        dayStartMillis,
                        prefs.dayStartHour,
                        prefs.dayStartMinute,
                        snapshot,
                        excludePackages
                    )
                }
            }

            if (usage != null) {
                if (usage <= targetMillis) pastStreak++
                else break
            } else break
        }

        val isSuccessToday = totalToday <= targetMillis
        val liveStreak = if (isSuccessToday) pastStreak + 1 else 0
        var bestStreak = 0
        var tempStreak = 0
        val startDateStr = oldestHistoryDate ?: todayStr
        try {
            val days = ArrayDeque<Pair<String, Long>>()
            val back = Calendar.getInstance()
            back.timeInMillis = todayStart
            var guard = 0
            while (guard++ < 3700) {
                val dayStartMillis = DateTimeUtils.getDayStartForDate(back.timeInMillis, prefs.dayStartHour, prefs.dayStartMinute)
                val dStr = dateFormat.format(Date(dayStartMillis))
                days.addFirst(dStr to dayStartMillis)
                if (dStr <= startDateStr) break
                back.add(Calendar.DAY_OF_YEAR, -1)
            }
            for ((dStr, dayStartMillis) in days) {
                val usage: Long? = if (dStr == todayStr) {
                    totalToday
                } else {
                    ScreenUsageHelper.computeFilteredDailyTotal(dbByDate[dStr].orEmpty(), excludePackages)
                        ?: if (prefs.preferSystemUsageHistory && dayStartMillis >= todayStart - 14L * 86_400_000L) {
                            withContext(Dispatchers.IO) {
                                fetchSystemTotalUsageForDate(
                                    usageStatsManager,
                                    dayStartMillis,
                                    prefs.dayStartHour,
                                    prefs.dayStartMinute,
                                    snapshot,
                                    excludePackages
                                )
                            }
                        } else null
                }

                if (usage != null) {
                    if (usage <= targetMillis) {
                        tempStreak++
                        bestStreak = maxOf(bestStreak, tempStreak)
                    } else {
                        tempStreak = 0
                    }
                } else {
                    tempStreak = 0
                }
            }
        } catch (_: Exception) {}

        bestStreak = maxOf(bestStreak, liveStreak)
        updateGlobalStreak(liveStreak, bestStreak, now)
        return Pair(liveStreak, bestStreak)
    }

    suspend fun refreshAppStreaks(shieldRepository: ShieldRepository) {
        val prefs = userPreferencesFlow.first()
        shieldRepository.isShieldsLoaded.first { it }
        val shields = shieldRepository.allShields.first().filter { !it.isWebsite }
        val allUsage = shieldRepository.getAllUsage(10000).first()
        val usageByPackage = allUsage.groupBy { it.packageName }
            .mapValues { (_, rows) -> rows.associate { it.date to it.usageTimeMillis } }
        val totalCoveredDates = allUsage
            .filter { it.packageName == "TOTAL" }
            .map { it.date }.toSet()
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStart = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val todayStr = dateFormat.format(Date(todayStart))

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val todayUsageMap = withContext(Dispatchers.IO) {
            com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = prefs.dayStartHour, dayStartMinute = prefs.dayStartMinute).appUsageMap
        }

        shields.forEach { shield ->
            val pkg = shield.packageName
            val history = usageByPackage[pkg] ?: emptyMap()
            val creationStr = creationDateStr(shield.timeAdded, shield.lastStreakUpdateTimestamp, dateFormat, todayStr)
            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
            val isWeekly = shield.limitPeriod == LimitPeriod.WEEKLY

            if (limitMillis <= 0 && shield.type == FocusType.SHIELD) {
                updateSessionPromptShieldStreak(shield, todayStart, now, shieldRepository)
                return@forEach
            }

            val dailyTodayUsage = todayUsageMap[pkg] ?: 0L
            val todayUsage = if (isWeekly) {
                shieldRepository.getWeeklyUsageLive(pkg, dailyTodayUsage)
            } else {
                dailyTodayUsage
            }
            var pastStreak = 0
            val todayCal = Calendar.getInstance()
            todayCal.timeInMillis = todayStart
            val isTodayActive = todayCal.get(Calendar.DAY_OF_WEEK) in shield.activeDays

            if (isWeekly) {
                val weekCal = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                for (i in 1..105) {
                    weekCal.add(Calendar.DAY_OF_YEAR, -7)
                    val weekStartStr = dateFormat.format(weekCal.time)
                    if (weekStartStr < creationStr) break
                    val weekTotal = resolvePastWeekUsage(
                        pkg, weekCal.timeInMillis, dateFormat, history,
                        totalCoveredDates, null, usageStatsManager,
                        prefs.preferSystemUsageHistory && i <= 2,
                        prefs.dayStartHour, prefs.dayStartMinute
                    )

                    if (weekTotal != null) {
                        val success = if (shield.type == FocusType.GOAL) weekTotal >= limitMillis else weekTotal <= limitMillis
                        if (success) pastStreak++ else break
                    } else break
                }
            } else {
                val c = Calendar.getInstance()
                for (i in 1..730) {
                    c.timeInMillis = todayStart; c.add(Calendar.DAY_OF_YEAR, -i)
                    val dayOfWeek = c.get(Calendar.DAY_OF_WEEK)
                    if (dayOfWeek !in shield.activeDays) continue
                    val dayStartMillis = DateTimeUtils.getDayStartForDate(c.timeInMillis, prefs.dayStartHour, prefs.dayStartMinute)
                    val dStr = dateFormat.format(Date(dayStartMillis))
                    if (dStr < creationStr) break
                    val usage = resolvePastDayUsage(
                        pkg, dStr, history, totalCoveredDates, null,
                        usageStatsManager, dayStartMillis,
                        prefs.preferSystemUsageHistory && i <= 14,
                        prefs.dayStartHour, prefs.dayStartMinute
                    )

                    if (usage != null) {
                        val success = if (shield.type == FocusType.GOAL) usage >= limitMillis else usage <= limitMillis
                        if (success) pastStreak++ else break
                    } else break
                }
            }

            val isSuccessToday = if (!isTodayActive) {
                false
            } else if (shield.type == FocusType.GOAL) todayUsage >= limitMillis else todayUsage <= limitMillis

            if (isWeekly) {
                val thisMonday = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val rawCurrent = if (!isTodayActive) {
                    pastStreak
                } else if (shield.type == FocusType.GOAL) {
                    if (isSuccessToday) pastStreak + 1 else pastStreak
                } else {
                    if (isSuccessToday) pastStreak + 1 else 0
                }
                val currentStreak = rawCurrent.coerceAtMost(
                    maxPossibleWeeklyStreak(creationStr, todayStr, dateFormat)
                )
                var bestStreak = 0
                var tempStreak = 0
                try {
                    val startD = dateFormat.parse(creationStr) ?: Date()
                    val todayDate = dateFormat.parse(todayStr) ?: Date()

                    val bestWeekCal = Calendar.getInstance().apply {
                        time = startD
                        firstDayOfWeek = Calendar.MONDAY
                        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    }

                    var bestGuard = 0
                    while (!bestWeekCal.time.after(todayDate) && bestGuard++ < 160) {
                        val weekStartStr = dateFormat.format(bestWeekCal.time)

                        val weekTotal: Long? = if (weekStartStr == dateFormat.format(thisMonday)) {
                            todayUsage
                        } else {
                            resolvePastWeekUsage(
                                pkg, bestWeekCal.timeInMillis, dateFormat, history,
                                totalCoveredDates, null, usageStatsManager, false
                            )
                        }

                        if (weekTotal != null) {
                            val success = if (shield.type == FocusType.GOAL) weekTotal >= limitMillis else weekTotal <= limitMillis
                            if (success) {
                                tempStreak++
                                bestStreak = maxOf(bestStreak, tempStreak)
                            } else {
                                tempStreak = 0
                            }
                        } else {
                            tempStreak = 0
                        }
                        bestWeekCal.add(Calendar.DAY_OF_YEAR, 7)
                    }
                } catch (_: Exception) {}

                shieldRepository.updateShield(shield.copy(
                    currentStreak = currentStreak,
                    bestStreak = maxOf(bestStreak, shield.bestStreak, currentStreak),
                    remainingTimeMillis = (limitMillis - todayUsage).coerceAtLeast(0L),
                    lastStreakUpdateTimestamp = if (isTodayActive && isSuccessToday) now else shield.lastStreakUpdateTimestamp
                ))
            } else {
                val rawCurrent = if (!isTodayActive) {
                    pastStreak
                } else if (shield.type == FocusType.GOAL) {
                    if (isSuccessToday) pastStreak + 1 else pastStreak
                } else {
                    if (isSuccessToday) pastStreak + 1 else 0
                }
                var currentStreak = rawCurrent.coerceAtMost(
                    maxPossibleDailyStreak(creationStr, todayStr, shield.activeDays, dateFormat)
                )
                val devOverride = getDevAppStreakOverride(context, pkg)
                if (devOverride != null) {
                    val (baseStreak, setDateStr) = devOverride
                    if (shield.type != FocusType.GOAL && isTodayActive && !isSuccessToday) {
                        clearDevAppStreakOverride(context, pkg)
                    } else if (todayStr <= setDateStr) {
                        currentStreak = maxOf(currentStreak, baseStreak)
                    } else if (pastStreak > 0) {
                        val daysAfterSet = (maxPossibleDailyStreak(setDateStr, todayStr, shield.activeDays, dateFormat) - 1).coerceAtLeast(0)
                        val adjustedDays = if (shield.type == FocusType.GOAL && isTodayActive && !isSuccessToday) {
                            (daysAfterSet - 1).coerceAtLeast(0)
                        } else {
                            daysAfterSet
                        }
                        currentStreak = maxOf(currentStreak, baseStreak + adjustedDays)
                    } else {
                        clearDevAppStreakOverride(context, pkg)
                    }
                }
                var bestStreak = 0
                var tempStreak = 0
                val calendarForBest = Calendar.getInstance()
                try {
                    val startD = dateFormat.parse(creationStr) ?: Date()
                    calendarForBest.time = startD
                    val todayDate = dateFormat.parse(todayStr) ?: Date()

                    var bestGuard = 0
                    while (!calendarForBest.time.after(todayDate) && bestGuard++ < 3700) {
                        val dayOfWeek = calendarForBest.get(Calendar.DAY_OF_WEEK)
                        if (dayOfWeek !in shield.activeDays) {
                            calendarForBest.add(Calendar.DAY_OF_YEAR, 1)
                            continue
                        }
                        val dayStartMillis = DateTimeUtils.getDayStartForDate(calendarForBest.timeInMillis, prefs.dayStartHour, prefs.dayStartMinute)
                        val dStr = dateFormat.format(Date(dayStartMillis))
                        val effectiveUsage: Long? = if (dStr == todayStr) todayUsage else resolvePastDayUsage(
                            pkg, dStr, history, totalCoveredDates, null,
                            usageStatsManager, dayStartMillis,
                            prefs.preferSystemUsageHistory && (todayStart - dayStartMillis) <= 14L * 86400000L,
                            prefs.dayStartHour, prefs.dayStartMinute
                        )
                        if (effectiveUsage != null) {
                            val success = if (shield.type == FocusType.GOAL) effectiveUsage >= limitMillis else effectiveUsage <= limitMillis
                            if (success) {
                                tempStreak++
                                bestStreak = maxOf(bestStreak, tempStreak)
                            } else {
                                tempStreak = 0
                            }
                        } else {
                            tempStreak = 0
                        }
                        calendarForBest.add(Calendar.DAY_OF_YEAR, 1)
                    }
                } catch (_: Exception) {}

                shieldRepository.updateShield(shield.copy(
                    currentStreak = currentStreak,
                    bestStreak = maxOf(bestStreak, shield.bestStreak, currentStreak),
                    remainingTimeMillis = (limitMillis - todayUsage).coerceAtLeast(0L),
                    lastStreakUpdateTimestamp = if (isTodayActive && isSuccessToday) now else shield.lastStreakUpdateTimestamp
                ))
            }
        }
    }

    suspend fun refreshWebStreaks(shieldRepository: ShieldRepository) {
        val prefs = userPreferencesFlow.first()
        shieldRepository.isShieldsLoaded.first { it }
        val shields = shieldRepository.allShields.first().filter { it.isWebsite }
        val allUsage = shieldRepository.getAllUsage(10000).first()
        val usageByPackage = allUsage.groupBy { it.packageName }
            .mapValues { (_, rows) -> rows.associate { it.date to it.usageTimeMillis } }
        val totalCoveredDates = allUsage
            .filter { it.packageName == "TOTAL" }
            .map { it.date }.toSet()
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStart = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val todayStr = dateFormat.format(Date(todayStart))

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        shields.forEach { shield ->
            val pkg = shield.packageName
            val history = usageByPackage[pkg] ?: emptyMap()
            val creationStr = creationDateStr(shield.timeAdded, shield.lastStreakUpdateTimestamp, dateFormat, todayStr)
            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
            val isWeekly = shield.limitPeriod == LimitPeriod.WEEKLY

            if (limitMillis <= 0 && shield.type == FocusType.SHIELD) {
                updateSessionPromptShieldStreak(shield, todayStart, now, shieldRepository)
                return@forEach
            }
            val domain = WebsiteRepository.extractDomainFromPackageName(pkg)
            val webHistory = try {
                shieldRepository.getWebsiteUsageForDomain(domain).first()
                    .associate { it.date to it.usageTimeMillis }
            } catch (_: Exception) {
                emptyMap()
            }
            val wallClockTodayStr = dateFormat.format(Date(now))
            val dailyTodayUsage = webHistory[todayStr]
                ?: webHistory[wallClockTodayStr]
                ?: 0L
            val todayUsage = if (isWeekly) {
                shieldRepository.getWeeklyUsageLive(pkg, dailyTodayUsage)
            } else {
                dailyTodayUsage
            }

            var pastStreak = 0

            val todayCal = Calendar.getInstance()
            todayCal.timeInMillis = todayStart
            val isTodayActive = todayCal.get(Calendar.DAY_OF_WEEK) in shield.activeDays

            if (isWeekly) {
                val weekCal = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                for (i in 1..105) {
                    weekCal.add(Calendar.DAY_OF_YEAR, -7)
                    val weekStartStr = dateFormat.format(weekCal.time)
                    if (weekStartStr < creationStr) break
                    val weekTotal = resolvePastWeekUsage(
                        pkg, weekCal.timeInMillis, dateFormat, history,
                        totalCoveredDates, webHistory, usageStatsManager, false
                    )

                    if (weekTotal != null) {
                        val success = if (shield.type == FocusType.GOAL) weekTotal >= limitMillis else weekTotal <= limitMillis
                        if (success) pastStreak++ else break
                    } else break
                }
            } else {
                val c = Calendar.getInstance()
                for (i in 1..730) {
                    c.timeInMillis = todayStart; c.add(Calendar.DAY_OF_YEAR, -i)
                    val dayOfWeek = c.get(Calendar.DAY_OF_WEEK)
                    if (dayOfWeek !in shield.activeDays) continue
                    val dStr = dateFormat.format(c.time)
                    if (dStr < creationStr) break
                    val usage = resolvePastDayUsage(
                        pkg, dStr, history, totalCoveredDates, webHistory,
                        usageStatsManager, c.timeInMillis, false
                    )

                    if (usage != null) {
                        val success = if (shield.type == FocusType.GOAL) usage >= limitMillis else usage <= limitMillis
                        if (success) pastStreak++ else break
                    } else break
                }
            }

            val isSuccessToday = if (!isTodayActive) {
                false
            } else if (creationStr == todayStr && todayUsage == 0L) {
                false
            } else if (shield.type == FocusType.GOAL) todayUsage >= limitMillis else todayUsage <= limitMillis

            if (isWeekly) {
                val thisMonday = Calendar.getInstance().apply {
                    timeInMillis = todayStart
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val rawCurrent = if (!isTodayActive) {
                    pastStreak
                } else if (shield.type == FocusType.GOAL) {
                    if (isSuccessToday) pastStreak + 1 else pastStreak
                } else {
                    if (isSuccessToday) pastStreak + 1 else 0
                }
                val currentStreak = rawCurrent.coerceAtMost(
                    maxPossibleWeeklyStreak(creationStr, todayStr, dateFormat)
                )
                var bestStreak = 0
                var tempStreak = 0
                try {
                    val startD = dateFormat.parse(creationStr) ?: Date()
                    val todayDate = dateFormat.parse(todayStr) ?: Date()

                    val bestWeekCal = Calendar.getInstance().apply {
                        time = startD
                        firstDayOfWeek = Calendar.MONDAY
                        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    }

                    var bestGuard = 0
                    while (!bestWeekCal.time.after(todayDate) && bestGuard++ < 160) {
                        val weekStartStr = dateFormat.format(bestWeekCal.time)

                        val weekTotal: Long? = if (weekStartStr == dateFormat.format(thisMonday)) {
                            todayUsage
                        } else {
                            resolvePastWeekUsage(
                                pkg, bestWeekCal.timeInMillis, dateFormat, history,
                                totalCoveredDates, webHistory, usageStatsManager, false
                            )
                        }

                        if (weekTotal != null) {
                            val success = if (shield.type == FocusType.GOAL) weekTotal >= limitMillis else weekTotal <= limitMillis
                            if (success) {
                                tempStreak++
                                bestStreak = maxOf(bestStreak, tempStreak)
                            } else {
                                tempStreak = 0
                            }
                        } else {
                            tempStreak = 0
                        }
                        bestWeekCal.add(Calendar.DAY_OF_YEAR, 7)
                    }
                } catch (_: Exception) {}

                shieldRepository.updateShield(shield.copy(
                    currentStreak = currentStreak,
                    bestStreak = maxOf(bestStreak, shield.bestStreak, currentStreak),
                    remainingTimeMillis = (limitMillis - todayUsage).coerceAtLeast(0L),
                    lastStreakUpdateTimestamp = if (isTodayActive && isSuccessToday) now else shield.lastStreakUpdateTimestamp
                ))
            } else {
                val rawCurrent = if (!isTodayActive) {
                    pastStreak
                } else if (shield.type == FocusType.GOAL) {
                    if (isSuccessToday) pastStreak + 1 else pastStreak
                } else {
                    if (isSuccessToday) pastStreak + 1 else 0
                }
                val currentStreak = rawCurrent.coerceAtMost(
                    maxPossibleDailyStreak(creationStr, todayStr, shield.activeDays, dateFormat)
                )

                var bestStreak = 0
                var tempStreak = 0
                val calendarForBest = Calendar.getInstance()
                try {
                    val startD = dateFormat.parse(creationStr) ?: Date()
                    calendarForBest.time = startD
                    val todayDate = dateFormat.parse(todayStr) ?: Date()

                    var bestGuard = 0
                    while (!calendarForBest.time.after(todayDate) && bestGuard++ < 3700) {
                        val dayOfWeek = calendarForBest.get(Calendar.DAY_OF_WEEK)
                        if (dayOfWeek !in shield.activeDays) {
                            calendarForBest.add(Calendar.DAY_OF_YEAR, 1)
                            continue
                        }
                        val dStr = dateFormat.format(calendarForBest.time)
                        val effectiveUsage: Long? = if (dStr == todayStr) todayUsage else resolvePastDayUsage(
                            pkg, dStr, history, totalCoveredDates, webHistory,
                            usageStatsManager, calendarForBest.timeInMillis, false
                        )
                        if (effectiveUsage != null) {
                            val success = if (shield.type == FocusType.GOAL) effectiveUsage >= limitMillis else effectiveUsage <= limitMillis
                            if (success) {
                                tempStreak++
                                bestStreak = maxOf(bestStreak, tempStreak)
                            } else {
                                tempStreak = 0
                            }
                        } else {
                            tempStreak = 0
                        }
                        calendarForBest.add(Calendar.DAY_OF_YEAR, 1)
                    }
                } catch (_: Exception) {}

                shieldRepository.updateShield(shield.copy(
                    currentStreak = currentStreak,
                    bestStreak = maxOf(bestStreak, shield.bestStreak, currentStreak),
                    remainingTimeMillis = (limitMillis - todayUsage).coerceAtLeast(0L),
                    lastStreakUpdateTimestamp = if (isTodayActive && isSuccessToday) now else shield.lastStreakUpdateTimestamp
                ))
            }
        }
    }

    private suspend fun updateSessionPromptShieldStreak(
        shield: ShieldEntity,
        todayStart: Long,
        now: Long,
        shieldRepository: ShieldRepository
    ) {
        val todayCal = Calendar.getInstance().apply { timeInMillis = todayStart }
        val isTodayActive = todayCal.get(Calendar.DAY_OF_WEEK) in shield.activeDays
        if (!isTodayActive) return

        val usedEmergencyToday = shield.lastEmergencyUseTimestamp >= todayStart
        if (usedEmergencyToday) {
            if (shield.currentStreak != 0 || shield.lastStreakUpdateTimestamp < todayStart || shield.remainingTimeMillis != 0L) {
                shieldRepository.updateShield(
                    shield.copy(
                        currentStreak = 0,
                        remainingTimeMillis = 0L,
                        lastStreakUpdateTimestamp = now
                    )
                )
            }
        } else if (shield.lastStreakUpdateTimestamp < todayStart) {
            val newStreak = shield.currentStreak + 1
            shieldRepository.updateShield(
                shield.copy(
                    currentStreak = newStreak,
                    bestStreak = maxOf(shield.bestStreak, newStreak),
                    remainingTimeMillis = 0L,
                    lastStreakUpdateTimestamp = now
                )
            )
        }
    }

    suspend fun refreshAllAppStreaks(shieldRepository: ShieldRepository) {
        refreshAppStreaks(shieldRepository)
        refreshWebStreaks(shieldRepository)
    }
    suspend fun runManualStreakRecovery(shieldRepository: ShieldRepository) {
        refreshGlobalStreak(shieldRepository)
        refreshAllAppStreaks(shieldRepository)
    }
}
