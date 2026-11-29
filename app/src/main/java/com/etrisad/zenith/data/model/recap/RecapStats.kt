package com.etrisad.zenith.data.model.recap

import androidx.compose.runtime.Immutable
import com.etrisad.zenith.data.model.AppCategory
import java.time.LocalDate

@Immutable
data class RecapApp(
    val packageName: String,
    val appName: String,
    val totalMs: Long,
    val daysUsed: Int,
    val category: AppCategory
) {
    var share: Float = 0f
        internal set
}

@Immutable
data class RecapCategoryShare(
    val category: AppCategory,
    val totalMs: Long,
    val fraction: Float,
    val appCount: Int
)

@Immutable
data class RecapStats(
    val range: RecapRange,
    val totalMs: Long,
    val daysActive: Int,
    val appCount: Int,
    val topApps: List<RecapApp>,
    val categories: List<RecapCategoryShare>,
    val weekdayMs: List<Long>,
    val hourMs: List<Long>,
    val bucketMs: List<Long>,
    val hasHourlyDetail: Boolean,
    val firstTrackedDate: LocalDate?,
    val allTimeMs: Long,
    val shieldTimeMs: Long = 0L,
    val goalTimeMs: Long = 0L,
    val busiestDay: LocalDate? = null,
    val busiestDayMs: Long = 0L,
    val longestStreak: Int = 0
) {
    val averageActiveDayMs: Long get() = if (daysActive > 0) totalMs / daysActive else 0L

    val supervisedShare: Float
        get() {
            val supervised = (shieldTimeMs + goalTimeMs).coerceAtMost(totalMs)
            return if (totalMs > 0L) supervised.toFloat() / totalMs else 0f
        }

    val isEmpty: Boolean get() = daysActive == 0 && totalMs <= 0L

    val heroApp: RecapApp? get() = topApps.firstOrNull()

    val heroCategory: RecapCategoryShare? get() = categories.firstOrNull()

    val favouriteWeekday: Int
        get() = weekdayMs.indices.maxByOrNull { weekdayMs[it] } ?: 0

    val favouriteWeekdayMs: Long get() = weekdayMs.getOrElse(favouriteWeekday) { 0L }

    val runnerUpWeekdayMs: Long
        get() = weekdayMs.filterIndexed { index, _ -> index != favouriteWeekday }.maxOrNull() ?: 0L

    val peakHour: Int
        get() = if (hourMs.isEmpty()) -1 else hourMs.indices.maxByOrNull { hourMs[it] } ?: -1

    val peakHourMs: Long get() = if (peakHour >= 0) hourMs[peakHour] else 0L

    companion object {
        const val MaxApps = 20
        const val MaxCategories = 6
    }
}
