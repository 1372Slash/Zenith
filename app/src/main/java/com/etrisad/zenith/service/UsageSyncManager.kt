package com.etrisad.zenith.service

import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import androidx.glance.appwidget.updateAll
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.widget.PhoneFreeTimeWidget
import com.etrisad.zenith.ui.widget.RemainingTargetWidget
import com.etrisad.zenith.ui.widget.TotalScreenTimeWidget
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import com.etrisad.zenith.util.hasUsageStatsPermission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import java.util.Date

class UsageSyncManager(
    private val context: Context,
    private val repository: ShieldRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    companion object {
        private val syncMutex = Mutex()
        private const val MIN_SYNC_INTERVAL_MS = 20_000L
        private const val MAX_BACKFILL_DAYS = 7
        private const val HOUR_LIMIT_MS = 3_600_000L
        private const val SUSPICIOUSLY_TINY_PAST_TOTAL_MS = 60_000L
        private const val REBUILD_PREFS = "zenith_usage_sync_state"
        private const val KEY_HISTORY_REBUILT_V2 = "history_rebuilt_v2"
        private val SUMMARY_PACKAGES = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")

        @Volatile
        private var cachedLastSyncTimestamp = 0L

        @Volatile
        private var cachedSelfInstallTime: Long = -1L

        fun getCachedSelfInstallTime(context: Context): Long {
            val existing = cachedSelfInstallTime
            if (existing >= 0L) return existing
            val resolved = try {
                context.applicationContext.packageManager
                    .getPackageInfo(context.packageName, 0).firstInstallTime
            } catch (_: Exception) {
                0L
            }
            cachedSelfInstallTime = resolved
            return resolved
        }

        fun invalidateSyncCache() {
            cachedLastSyncTimestamp = 0L
        }
    }

    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    suspend fun syncUsageData(force: Boolean = false) = syncMutex.withLock {
        if (!hasUsageStatsPermission(context)) return@withLock

        val currentTime = System.currentTimeMillis()
        val prefs = preferencesRepository.userPreferencesFlow.first()
        val persistedLastSync = prefs.lastSyncTimestamp
        if (cachedLastSyncTimestamp == 0L || persistedLastSync < cachedLastSyncTimestamp) {
            cachedLastSyncTimestamp = persistedLastSync
        }
        val lastSyncTime = cachedLastSyncTimestamp

        if (!force && lastSyncTime > 0L && currentTime - lastSyncTime < MIN_SYNC_INTERVAL_MS) {
            return@withLock
        }

        val packageSnapshot = UsagePackageFilter.getSnapshot(context)
        if (!packageSnapshot.isReady) {
            DbLogBuffer.w("ZenithDB", "USAGE_SYNC_DEFERRED: PackageManager launcher list not ready; skipping without advancing sync timestamp")
            return@withLock
        }

        val dayStartHour = prefs.dayStartHour
        val dayStartMinute = prefs.dayStartMinute
        val excludePackages = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages,
            snapshot = packageSnapshot
        )

        repository.isShieldsLoaded.first { it }
        val allShields = repository.allShields.first()

        val todayStart = DateTimeUtils.getDayStartTime(currentTime, dayStartHour, dayStartMinute)
        val dateFormat = DateTimeUtils.getDateFormat()
        val todayStr = dateFormat.format(Date(todayStart))

        val installTime = getCachedSelfInstallTime(context)
        val installDayStart = if (installTime > 0L) {
            DateTimeUtils.getDayStartTime(installTime, dayStartHour, dayStartMinute)
        } else {
            todayStart
        }
        val earliestDbDateStr = repository.getEarliestDataDate()
        val earliestDbDayStart = earliestDbDateStr?.let { raw ->
            try {
                dateFormat.parse(raw)?.time?.let { parsed ->
                    DateTimeUtils.getDayStartForDate(parsed, dayStartHour, dayStartMinute)
                }
            } catch (_: Exception) {
                null
            }
        }

        val sevenDaysAgoStart = getDayStartDaysAgo(todayStart, MAX_BACKFILL_DAYS, dayStartHour, dayStartMinute)
        val trackingOriginDayStart = if (prefs.preferSystemUsageHistory) {
            sevenDaysAgoStart
        } else {
            val freshOrigin = if (earliestDbDayStart != null) {
                minOf(installDayStart, earliestDbDayStart)
            } else {
                installDayStart
            }
            maxOf(sevenDaysAgoStart, freshOrigin)
        }

        val syncedDates = HashSet<String>()
        val isInteractiveNow = powerManager?.isInteractive ?: AppStateHolder.isScreenOn.value

        val rebuildStore = context.getSharedPreferences(REBUILD_PREFS, Context.MODE_PRIVATE)
        val needsHistoryRebuild = !rebuildStore.getBoolean(KEY_HISTORY_REBUILT_V2, false)

        for (daysAgo in MAX_BACKFILL_DAYS downTo 0) {
            val dayStart = getDayStartDaysAgo(todayStart, daysAgo, dayStartHour, dayStartMinute)
            val isToday = daysAgo == 0
            if (!isToday && dayStart < trackingOriginDayStart) continue

            val dayEnd = if (isToday) {
                currentTime
            } else {
                DateTimeUtils.getNextDayStartTime(dayStart, dayStartHour, dayStartMinute)
            }
            if (dayEnd <= dayStart) continue

            val dateStr = dateFormat.format(Date(dayStart))
            val existingDaily = repository.getDailyUsagesForDateSync(dateStr)
            val existingTotal = existingDaily.find { it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L
            val dayWasIncompleteAtLastSync = lastSyncTime < dayEnd

            val shouldSyncDay = when {
                isToday -> true
                needsHistoryRebuild -> true
                dayWasIncompleteAtLastSync -> true
                existingTotal == 0L && prefs.preferSystemUsageHistory -> true
                daysAgo <= 2 && existingTotal in 1 until SUSPICIOUSLY_TINY_PAST_TOTAL_MS -> true
                else -> false
            }

            if (!shouldSyncDay) continue

            val synced = syncSingleDay(
                dateStr = dateStr,
                dayStart = dayStart,
                dayEnd = dayEnd,
                isToday = isToday,
                isInteractiveNow = isInteractiveNow,
                excludePackages = excludePackages,
                packageSnapshot = packageSnapshot,
                existingDaily = existingDaily,
                allShields = allShields
            )
            if (synced) {
                syncedDates += dateStr
            }
        }

        if (prefs.incentiveLockEnabled && !prefs.incentiveLockGoalsMetToday && todayStr in syncedDates) {
            val goals = allShields.filter { it.type == FocusType.GOAL }
            if (goals.isNotEmpty()) {
                val currentUsages = repository.getDailyUsagesForDateSync(todayStr).associateBy { it.packageName }
                val allMet = goals.all { goal ->
                    val usage = currentUsages[goal.packageName]?.usageTimeMillis ?: 0L
                    usage >= goal.timeLimitMinutes * 60_000L
                }
                if (allMet) {
                    preferencesRepository.setIncentiveLockGoalsMetToday(true)
                    preferencesRepository.setIncentiveLockGoalsMetDate(todayStr)
                }
            }
        }

        if (needsHistoryRebuild) {
            rebuildStore.edit().putBoolean(KEY_HISTORY_REBUILT_V2, true).apply()
            DbLogBuffer.d("ZenithDB", "USAGE_SYNC_REBUILD_V2: rebuilt ${syncedDates.size} day(s) from raw events")
        }

        val syncCompletedAt = System.currentTimeMillis()
        cachedLastSyncTimestamp = syncCompletedAt
        preferencesRepository.setLastSyncTimestamp(syncCompletedAt)

        if (todayStr in syncedDates) {
            try {
                TotalScreenTimeWidget().updateAll(context)
                RemainingTargetWidget().updateAll(context)
                PhoneFreeTimeWidget().updateAll(context)
            } catch (_: Exception) {
            }
        }
    }

    private fun getDayStartDaysAgo(
        todayStart: Long,
        daysAgo: Int,
        dayStartHour: Int,
        dayStartMinute: Int
    ): Long {
        if (daysAgo <= 0) return todayStart
        val cal = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return DateTimeUtils.getDayStartForDate(cal.timeInMillis, dayStartHour, dayStartMinute)
    }

    private suspend fun syncSingleDay(
        dateStr: String,
        dayStart: Long,
        dayEnd: Long,
        isToday: Boolean,
        isInteractiveNow: Boolean,
        excludePackages: Set<String>,
        packageSnapshot: UsagePackageFilter.PackageSnapshot,
        existingDaily: List<DailyUsageEntity>,
        allShields: List<ShieldEntity>
    ): Boolean {
        val maxDayDuration = (dayEnd - dayStart).coerceIn(0L, 86_400_000L)
        val windowResult = ScreenUsageHelper.fetchUsageForWindow(
            usageStatsManager = usageStatsManager,
            windowStart = dayStart,
            windowEnd = dayEnd,
            includeHourly = true,
            isLiveWindow = isToday,
            isInteractiveAtEnd = if (isToday) isInteractiveNow else null,
            isExcludedFromGlobalTotal = { pkg ->
                !UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, packageSnapshot)
            }
        )

        val hasDevOverride = isToday && com.etrisad.zenith.util.DevUsageOverrideStore.hasAnyAppOverride(dateStr)
        val filteredAppUsages = HashMap<String, Long>()
        for ((pkg, duration) in windowResult.appUsageMap) {
            if (duration > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, packageSnapshot)) {
                val cap = if (isToday && com.etrisad.zenith.util.DevUsageOverrideStore.hasAppOverride(pkg, dateStr)) {
                    86_400_000L
                } else {
                    maxDayDuration
                }
                filteredAppUsages[pkg] = duration.coerceAtMost(cap)
            }
        }

        val existingTotal = existingDaily.find { it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L
        val totalCap = if (hasDevOverride) 86_400_000L else maxDayDuration
        val newSum = filteredAppUsages.values.sum().coerceAtMost(totalCap)

        if (!isToday) {
            if (!windowResult.hadRawEvents && existingDaily.isNotEmpty()) {
                return false
            }
            if (newSum == 0L && existingTotal > 0L) {
                return false
            }
        }

        val now = System.currentTimeMillis()
        val existingHourly = repository.getHourlyUsageForDateSync(dateStr)
        val preservedWebsiteHourly = existingHourly.filter {
            WebsiteRepository.isWebsitePackageName(it.packageName) && it.packageName !in excludePackages
        }

        val hourlyEntities = ArrayList<HourlyUsageEntity>()
        hourlyEntities.addAll(preservedWebsiteHourly)

        for (hour in 0..23) {
            val rawHourMap = windowResult.hourlyUsageMap[hour].orEmpty()
            val filteredHourApps = HashMap<String, Long>()
            for ((pkg, dur) in rawHourMap) {
                if (dur > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excludePackages, packageSnapshot)) {
                    filteredHourApps[pkg] = dur.coerceAtMost(HOUR_LIMIT_MS)
                }
            }
            if (filteredHourApps.isEmpty()) continue

            var hourTotal = filteredHourApps.values.sum()
            if (hourTotal > HOUR_LIMIT_MS) {
                var excess = hourTotal - HOUR_LIMIT_MS
                for (entry in filteredHourApps.entries.sortedByDescending { it.value }) {
                    if (excess <= 0L) break
                    val trim = minOf(entry.value, excess)
                    filteredHourApps[entry.key] = entry.value - trim
                    excess -= trim
                }
                hourTotal = HOUR_LIMIT_MS
            }

            for ((pkg, dur) in filteredHourApps) {
                if (dur > 0L) {
                    hourlyEntities += HourlyUsageEntity(
                        date = dateStr,
                        hour = hour,
                        packageName = pkg,
                        usageTimeMillis = dur,
                        lastUpdated = now
                    )
                }
            }
            if (hourTotal > 0L) {
                hourlyEntities += HourlyUsageEntity(
                    date = dateStr,
                    hour = hour,
                    packageName = "TOTAL",
                    usageTimeMillis = hourTotal.coerceAtMost(HOUR_LIMIT_MS),
                    lastUpdated = now
                )
            }
        }

        repository.replaceHourlyUsageForDate(dateStr, hourlyEntities)

        val shieldPkgs = allShields.asSequence().filter { it.type == FocusType.SHIELD }.map { it.packageName }.toSet()
        val goalPkgs = allShields.asSequence().filter { it.type == FocusType.GOAL }.map { it.packageName }.toSet()

        val finalTotal = filteredAppUsages.values.sum().coerceAtMost(totalCap)
        var shieldTime = 0L
        var goalTime = 0L
        val dailyEntities = ArrayList<DailyUsageEntity>(filteredAppUsages.size + 4)

        for ((pkg, duration) in filteredAppUsages) {
            if (duration <= 0L) continue
            dailyEntities += DailyUsageEntity(
                date = dateStr,
                packageName = pkg,
                usageTimeMillis = duration,
                lastUpdated = now
            )
            if (pkg in shieldPkgs) shieldTime += duration
            else if (pkg in goalPkgs) goalTime += duration
        }

        val finalShieldTotal = shieldTime.coerceAtMost(finalTotal)
        val finalGoalTotal = goalTime.coerceAtMost(finalTotal)
        val finalOtherTotal = (finalTotal - (finalShieldTotal + finalGoalTotal)).coerceAtLeast(0L)

        if (finalTotal > 0L || isToday) {
            dailyEntities += DailyUsageEntity(
                date = dateStr,
                packageName = "TOTAL",
                usageTimeMillis = finalTotal,
                lastUpdated = now
            )
            dailyEntities += DailyUsageEntity(
                date = dateStr,
                packageName = "SHIELD_TOTAL",
                usageTimeMillis = finalShieldTotal,
                lastUpdated = now
            )
            dailyEntities += DailyUsageEntity(
                date = dateStr,
                packageName = "GOAL_TOTAL",
                usageTimeMillis = finalGoalTotal,
                lastUpdated = now
            )
            dailyEntities += DailyUsageEntity(
                date = dateStr,
                packageName = "OTHER_TOTAL",
                usageTimeMillis = finalOtherTotal,
                lastUpdated = now
            )
        }

        repository.replaceDailyUsageForDate(dateStr, dailyEntities)
        DbLogBuffer.d(
            "ZenithDB",
            "USAGE_SYNC_DAY: date=$dateStr isToday=$isToday apps=${filteredAppUsages.size} total=${finalTotal}ms prevTotal=${existingTotal}ms"
        )
        return true
    }
}
