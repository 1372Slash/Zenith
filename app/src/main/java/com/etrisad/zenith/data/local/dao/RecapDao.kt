package com.etrisad.zenith.data.local.dao

import androidx.room.Dao
import androidx.room.Query

data class RecapPackageRow(
    val packageName: String,
    val totalMillis: Long,
    val daysUsed: Int
)

data class RecapDateRow(
    val date: String,
    val totalMillis: Long
)

data class RecapHourRow(
    val hour: Int,
    val totalMillis: Long
)

@Dao
interface RecapDao {

    @Query(
        """
        SELECT packageName,
               SUM(usageTimeMillis) AS totalMillis,
               COUNT(DISTINCT date) AS daysUsed
        FROM daily_usage
        WHERE date BETWEEN :start AND :end
          AND packageName NOT IN ('TOTAL', 'SHIELD_TOTAL', 'GOAL_TOTAL', 'OTHER_TOTAL')
        GROUP BY packageName
        ORDER BY totalMillis DESC
        LIMIT :limit
        """
    )
    suspend fun topPackages(start: String, end: String, limit: Int): List<RecapPackageRow>

    @Query(
        """
        SELECT date, usageTimeMillis AS totalMillis
        FROM daily_usage
        WHERE packageName = 'TOTAL' AND date BETWEEN :start AND :end
        ORDER BY date
        """
    )
    suspend fun dailyTotals(start: String, end: String): List<RecapDateRow>

    @Query(
        """
        SELECT COALESCE(SUM(usageTimeMillis), 0)
        FROM daily_usage
        WHERE packageName = 'TOTAL' AND date BETWEEN :start AND :end
        """
    )
    suspend fun periodTotal(start: String, end: String): Long

    @Query(
        """
        SELECT COALESCE(SUM(usageTimeMillis), 0)
        FROM daily_usage
        WHERE date BETWEEN :start AND :end
          AND packageName NOT IN ('TOTAL', 'SHIELD_TOTAL', 'GOAL_TOTAL', 'OTHER_TOTAL')
        """
    )
    suspend fun packageSum(start: String, end: String): Long

    @Query(
        """
        SELECT COUNT(DISTINCT date)
        FROM daily_usage
        WHERE packageName = 'TOTAL' AND usageTimeMillis > 0 AND date BETWEEN :start AND :end
        """
    )
    suspend fun activeDays(start: String, end: String): Int

    @Query(
        """
        SELECT COUNT(DISTINCT packageName)
        FROM daily_usage
        WHERE date BETWEEN :start AND :end
          AND packageName NOT IN ('TOTAL', 'SHIELD_TOTAL', 'GOAL_TOTAL', 'OTHER_TOTAL')
          AND usageTimeMillis > 0
        """
    )
    suspend fun appCount(start: String, end: String): Int

    @Query(
        """
        SELECT hour, SUM(usageTimeMillis) AS totalMillis
        FROM hourly_usage
        WHERE date BETWEEN :start AND :end
        GROUP BY hour
        """
    )
    suspend fun hourTotals(start: String, end: String): List<RecapHourRow>

    @Query(
        """
        SELECT COUNT(DISTINCT date)
        FROM hourly_usage
        WHERE date BETWEEN :start AND :end AND usageTimeMillis > 0
        """
    )
    suspend fun hourlyDays(start: String, end: String): Int

    @Query(
        """
        SELECT COALESCE(SUM(usageTimeMillis), 0)
        FROM daily_usage
        WHERE packageName = :packageName AND date BETWEEN :start AND :end
        """
    )
    suspend fun sumFor(packageName: String, start: String, end: String): Long

    @Query("SELECT MIN(date) FROM daily_usage WHERE usageTimeMillis > 0")
    suspend fun firstTrackedDate(): String?

    @Query("SELECT COALESCE(SUM(usageTimeMillis), 0) FROM daily_usage WHERE packageName = 'TOTAL'")
    suspend fun allTimeTotal(): Long
}
