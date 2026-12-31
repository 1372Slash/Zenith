package com.etrisad.zenith.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.etrisad.zenith.data.local.entity.RawUsageEventEntity

@Dao
interface RawUsageEventDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertAllSync(events: List<RawUsageEventEntity>)

    @Query("SELECT MAX(timeStamp) FROM raw_usage_events")
    fun getMaxTimestampSync(): Long?

    @Query("SELECT * FROM raw_usage_events WHERE timeStamp >= :startTime AND timeStamp <= :endTime ORDER BY timeStamp ASC")
    fun getEventsInRangeSync(startTime: Long, endTime: Long): List<RawUsageEventEntity>

    @Query("SELECT COUNT(*) FROM raw_usage_events")
    suspend fun getEventCount(): Int

    @Query("DELETE FROM raw_usage_events WHERE timeStamp < :cutoffTime")
    fun deleteOlderThanSync(cutoffTime: Long)

    @Query("DELETE FROM raw_usage_events")
    suspend fun clearAll()
}
