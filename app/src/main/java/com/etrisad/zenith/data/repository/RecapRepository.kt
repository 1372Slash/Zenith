package com.etrisad.zenith.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.etrisad.zenith.data.local.dao.RecapDao
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.data.model.recap.RecapApp
import com.etrisad.zenith.data.model.recap.RecapAvailability
import com.etrisad.zenith.data.model.recap.RecapAvailability.Ready
import com.etrisad.zenith.data.model.recap.RecapCategoryShare
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

const val RecapMinDays = 7

const val RecapMinApps = 3

const val RecapFirstDay = 3

internal fun recapBusiestDay(days: List<Pair<LocalDate, Long>>): Pair<LocalDate, Long>? =
    days.maxByOrNull { it.second }?.takeIf { it.second > 0L }

internal fun recapLongestStreak(days: List<Pair<LocalDate, Long>>): Int {
    var streak = 0
    var best = 0
    var previous: LocalDate? = null
    days.sortedBy { it.first }.forEach { (date, ms) ->
        if (ms <= 0L) {
            previous = null
            return@forEach
        }
        streak = if (previous != null && date == previous!!.plusDays(1)) streak + 1 else 1
        previous = date
        if (streak > best) best = streak
    }
    return best
}

internal fun recapUnlocked(daysActive: Int, appCount: Int): Boolean =
    daysActive >= RecapMinDays && appCount >= RecapMinApps

internal fun recapProgressOf(range: RecapRange, today: LocalDate): Int = when {
    range.kind == RecapRange.Kind.Year && range.year == today.year ->
        (today.dayOfYear * 100f / today.lengthOfYear()).roundToInt().coerceIn(1, 100)

    range.kind == RecapRange.Kind.Month && range.year == today.year && range.month == today.monthValue ->
        (today.dayOfMonth * 100f / today.lengthOfMonth()).roundToInt().coerceIn(1, 100)

    else -> 100
}

data class RecapArchiveEntry(
    val range: RecapRange,
    val totalMs: Long,
    val daysActive: Int,
    val playable: Boolean
)

class RecapRepository(
    context: Context,
    private val recapDao: RecapDao,
    private val userPreferencesRepository: UserPreferencesRepository
) {

    private companion object {
        const val ALL_PACKAGES_LIMIT = 5_000
    }

    private val appContext = context.applicationContext
    private val appNames = ConcurrentHashMap<String, String>()

    suspend fun load(range: RecapRange): RecapStats = withContext(Dispatchers.IO) {
        val start = range.startStamp
        val end = range.endStamp

        val prefs = runCatching { userPreferencesRepository.userPreferencesFlow.first() }.getOrNull()
        val excludedPackages = UsagePackageFilter.buildExcludedPackages(
            context = appContext,
            excludedFromTracking = prefs?.excludedFromTrackingPackages.orEmpty(),
            privatePackages = prefs?.privatePackages.orEmpty()
        )

        val visibleRows = recapDao.topPackages(start, end, ALL_PACKAGES_LIMIT)
            .filter { it.packageName !in excludedPackages && it.totalMillis > 0L }
        val topRows = visibleRows.take(RecapStats.MaxApps)
        val dailyRows = recapDao.dailyTotals(start, end)
        val periodTotal = recapDao.periodTotal(start, end)
        val packageSum = visibleRows.sumOf { it.totalMillis }
        val activeDays = recapDao.activeDays(start, end)
        val appCount = visibleRows.size
        val hourRows = recapDao.hourTotals(start, end)
        val hourlyDays = recapDao.hourlyDays(start, end)
        val firstTracked = recapDao.firstTrackedDate()
        val allTime = recapDao.allTimeTotal()
        val shieldTime = recapDao.sumFor("SHIELD_TOTAL", start, end)
        val goalTime = recapDao.sumFor("GOAL_TOTAL", start, end)

        val resolvedPeriodTotal = if (periodTotal > 0L) periodTotal else packageSum

        withContext(Dispatchers.Default) {
            aggregate(
                range = range,
                prefs = prefs,
                topRows = topRows,
                dailyRows = dailyRows,
                periodTotal = resolvedPeriodTotal,
                activeDays = activeDays,
                appCount = appCount,
                hourRows = hourRows,
                hourlyDays = hourlyDays,
                firstTracked = firstTracked,
                allTime = allTime,
                shieldTime = shieldTime,
                goalTime = goalTime
            )
        }
    }

    suspend fun recapFor(today: LocalDate, force: Boolean = false): RecapAvailability {
        val normal = byTheRules(today)
        if (!force || normal is Ready) return normal
        val candidates = listOf(
            RecapRange.monthOf(today),
            RecapRange.monthOf(today.minusMonths(1)),
            RecapRange.yearOf(today)
        )
        for (range in candidates) {
            val stats = load(range)
            if (!stats.isEmpty) return Ready(stats, progressOf(range, today))
        }
        return RecapAvailability.NotYet("once you've used a tracked app")
    }

    suspend fun archive(today: LocalDate, months: Int = 12): List<RecapArchiveEntry> = withContext(Dispatchers.IO) {
        val firstMonth = today.withDayOfMonth(1).minusMonths((months - 1).toLong())
        val rows = recapDao.dailyTotals(firstMonth.toString(), today.toString())
        val byMonth = rows.groupBy { row -> row.date.take(7) }

        (months - 1 downTo 0).mapNotNull { back ->
            val monthStart = today.withDayOfMonth(1).minusMonths(back.toLong())
            val range = RecapRange.monthOf(monthStart)
            val days = byMonth[range.key] ?: emptyList()
            val total = days.sumOf { it.totalMillis }
            val activeDays = days.count { it.totalMillis > 0 }
            val playable = activeDays >= RecapMinDays && (back > 0 || today.dayOfMonth >= RecapFirstDay)
            if (total <= 0L && activeDays == 0) {
                null
            } else {
                RecapArchiveEntry(range, total, activeDays, playable)
            }
        }
    }

    suspend fun trailingDailyTotals(
        days: Int = 365,
        today: LocalDate = LocalDate.now()
    ): List<Pair<LocalDate, Long>> = withContext(Dispatchers.IO) {
        val start = today.minusDays((days - 1).toLong())
        val rows = recapDao.dailyTotals(start.toString(), today.toString())
        val byDate = rows.mapNotNull { row ->
            runCatching { LocalDate.parse(row.date) }.getOrNull()?.let { it to row.totalMillis }
        }.toMap()
        (0 until days).map { offset ->
            val date = start.plusDays(offset.toLong())
            date to (byDate[date] ?: 0L)
        }
    }

    suspend fun rangeDailyTotals(range: RecapRange): List<Pair<LocalDate, Long>> = withContext(Dispatchers.IO) {
        val start = range.start.toString()
        val end = range.endExclusive.minusDays(1).toString()
        val rows = recapDao.dailyTotals(start, end)
        val byDate = rows.mapNotNull { row ->
            runCatching { LocalDate.parse(row.date) }.getOrNull()?.let { it to row.totalMillis }
        }.toMap()
        val daysCount = java.time.temporal.ChronoUnit.DAYS.between(range.start, range.endExclusive).toInt()
        (0 until daysCount).map { offset ->
            val date = range.start.plusDays(offset.toLong())
            date to (byDate[date] ?: 0L)
        }
    }

    private suspend fun byTheRules(today: LocalDate): RecapAvailability {
        if (today.dayOfMonth < RecapFirstDay) {
            val previous = RecapRange.monthOf(today.minusMonths(1))
            val stats = load(previous)
            if (unlocked(stats)) return Ready(stats, 100)
            val unlock = today.withDayOfMonth(RecapFirstDay)
            return RecapAvailability.NotYet(
                "on ${unlock.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} $RecapFirstDay, " +
                    "once you've tracked $RecapMinDays days"
            )
        }
        val current = RecapRange.monthOf(today)
        val stats = load(current)
        if (unlocked(stats)) return Ready(stats, progressOf(current, today))

        val missingDays = (RecapMinDays - stats.daysActive).coerceAtLeast(0)
        if (missingDays > 0) {
            return RecapAvailability.NotYet(
                "when you've tracked $missingDays more ${if (missingDays == 1) "day" else "days"} this month"
            )
        }
        val missingApps = (RecapMinApps - stats.appCount).coerceAtLeast(1)
        return RecapAvailability.NotYet(
            "when you've used $missingApps more ${if (missingApps == 1) "app" else "apps"} this month"
        )
    }

    private fun unlocked(stats: RecapStats): Boolean =
        recapUnlocked(stats.daysActive, stats.appCount)

    fun progressOf(range: RecapRange, today: LocalDate): Int = recapProgressOf(range, today)

    private fun aggregate(
        range: RecapRange,
        prefs: com.etrisad.zenith.data.preferences.UserPreferences?,
        topRows: List<com.etrisad.zenith.data.local.dao.RecapPackageRow>,
        dailyRows: List<com.etrisad.zenith.data.local.dao.RecapDateRow>,
        periodTotal: Long,
        activeDays: Int,
        appCount: Int,
        hourRows: List<com.etrisad.zenith.data.local.dao.RecapHourRow>,
        hourlyDays: Int,
        firstTracked: String?,
        allTime: Long,
        shieldTime: Long,
        goalTime: Long
    ): RecapStats {
        val catalog = prefs?.let { CategoryCatalog(it) }

        val total = periodTotal.coerceAtLeast(0L)

        val apps = topRows.map { row ->
            val name = label(row.packageName)
            RecapApp(
                packageName = row.packageName,
                appName = name,
                totalMs = row.totalMillis,
                daysUsed = row.daysUsed,
                category = catalog?.resolve(row.packageName, name) ?: AppCategory.UNCATEGORIZED
            ).also { app ->
                app.share = if (total > 0L) (row.totalMillis.toFloat() / total).coerceIn(0f, 1f) else 0f
            }
        }

        val perCategory = LinkedHashMap<String, Pair<AppCategory, LongArray>>()
        apps.forEach { app ->
            val entry = perCategory[app.category.id]
            if (entry == null) {
                perCategory[app.category.id] = app.category to longArrayOf(app.totalMs, 1L)
            } else {
                entry.second[0] += app.totalMs
                entry.second[1] += 1L
            }
        }
        val categoryTotal = perCategory.values.sumOf { it.second[0] }.takeIf { it > 0L } ?: total
        val categories = perCategory.values
            .sortedByDescending { it.second[0] }
            .take(RecapStats.MaxCategories)
            .map { (category, values) ->
                RecapCategoryShare(
                    category = category,
                    totalMs = values[0],
                    fraction = if (categoryTotal > 0L) (values[0].toFloat() / categoryTotal) else 0f,
                    appCount = values[1].toInt()
                )
            }

        val weekday = LongArray(7)
        val buckets = LongArray(range.bucketCount)
        dailyRows.forEach { row ->
            val date = runCatching { LocalDate.parse(row.date) }.getOrNull() ?: return@forEach
            val ms = row.totalMillis.coerceAtLeast(0L)
            weekday[date.dayOfWeek.value - 1] += ms
            val bucket = if (range.kind == RecapRange.Kind.Month) date.dayOfMonth - 1 else date.monthValue - 1
            if (bucket in buckets.indices) buckets[bucket] += ms
        }

        val hours = LongArray(24)
        hourRows.forEach { row ->
            if (row.hour in hours.indices) hours[row.hour] += row.totalMillis.coerceAtLeast(0L)
        }

        val dated = dailyRows
            .mapNotNull { row ->
                runCatching { LocalDate.parse(row.date) }.getOrNull()?.let { it to row.totalMillis.coerceAtLeast(0L) }
            }
            .sortedBy { it.first }
        val busiest = recapBusiestDay(dated)
        val longestStreak = recapLongestStreak(dated)

        return RecapStats(
            range = range,
            totalMs = total,
            daysActive = activeDays,
            appCount = appCount,
            topApps = apps,
            categories = categories,
            weekdayMs = weekday.toList(),
            hourMs = if (hourlyDays > 0) hours.toList() else emptyList(),
            bucketMs = buckets.toList(),
            hasHourlyDetail = hourlyDays > 0,
            firstTrackedDate = firstTracked?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            allTimeMs = allTime.coerceAtLeast(0L),
            shieldTimeMs = shieldTime.coerceAtLeast(0L),
            goalTimeMs = goalTime.coerceAtLeast(0L),
            busiestDay = busiest?.first,
            busiestDayMs = busiest?.second ?: 0L,
            longestStreak = longestStreak
        )
    }

    private fun label(packageName: String): String {
        appNames[packageName]?.let { return it }
        val resolved = try {
            val pm = appContext.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        appNames[packageName] = resolved
        return resolved
    }
}
