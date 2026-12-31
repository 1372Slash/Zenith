package com.etrisad.zenith.util

import android.app.usage.UsageStatsManager
import android.content.Context
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.RawUsageEventEntity

object RawUsageEventCache {

    private const val INITIAL_SEED_DAYS_MS = 7L * 24 * 60 * 60 * 1000L
    private const val LOOKBACK_OVERLAP_MS = 15L * 60 * 1000L
    private const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000L
    private const val MIN_SYNC_GAP_MS = 5_000L
    private const val PRUNE_INTERVAL_MS = 24L * 60 * 60 * 1000L

    private val syncLock = Any()

    @Volatile
    private var lastSyncMillis = 0L

    @Volatile
    private var lastPruneMillis = 0L

    private val persistedEventTypes = setOf(
        ScreenUsageHelper.EVENT_ACTIVITY_RESUMED,
        ScreenUsageHelper.EVENT_ACTIVITY_PAUSED,
        ScreenUsageHelper.EVENT_KEYGUARD_SHOWN,
        ScreenUsageHelper.EVENT_KEYGUARD_HIDDEN,
        ScreenUsageHelper.EVENT_ACTIVITY_STOPPED,
        ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN,
        ScreenUsageHelper.EVENT_DEVICE_STARTUP
    )

    fun syncIncremental(
        context: Context,
        usageStatsManager: UsageStatsManager,
        force: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSyncMillis < MIN_SYNC_GAP_MS) return

        synchronized(syncLock) {
            val reNow = System.currentTimeMillis()
            if (!force && reNow - lastSyncMillis < MIN_SYNC_GAP_MS) return

            try {
                val dao = ZenithDatabase.getDatabase(context).rawUsageEventDao()
                val maxTs = dao.getMaxTimestampSync()
                val queryStart = if (maxTs != null && maxTs > 0L) {
                    (maxTs - LOOKBACK_OVERLAP_MS).coerceAtLeast(0L)
                } else {
                    (reNow - INITIAL_SEED_DAYS_MS).coerceAtLeast(0L)
                }

                val fetched = ExperimentalScreenUsageEngine.queryEventsChunked(
                    usageStatsManager = usageStatsManager,
                    queryStart = queryStart,
                    windowEnd = reNow
                )

                val toInsert = fetched.mapNotNull { ev ->
                    val pkg = ev.packageName ?: return@mapNotNull null
                    if (ev.eventType !in persistedEventTypes) return@mapNotNull null
                    RawUsageEventEntity(
                        packageName = pkg,
                        className = ev.className,
                        timeStamp = ev.timeStamp,
                        eventType = ev.eventType
                    )
                }

                if (toInsert.isNotEmpty()) {
                    toInsert.chunked(500).forEach { batch ->
                        dao.insertAllSync(batch)
                    }
                }

                if (reNow - lastPruneMillis >= PRUNE_INTERVAL_MS) {
                    dao.deleteOlderThanSync((reNow - RETENTION_MS).coerceAtLeast(0L))
                    lastPruneMillis = reNow
                }

                lastSyncMillis = reNow
            } catch (_: Exception) {
            }
        }
    }

    fun getEventsForRange(
        context: Context,
        usageStatsManager: UsageStatsManager,
        queryStart: Long,
        windowEnd: Long
    ): List<ScreenUsageHelper.RawUsageEvent> {
        syncIncremental(context, usageStatsManager, force = false)
        return try {
            val dao = ZenithDatabase.getDatabase(context).rawUsageEventDao()
            dao.getEventsInRangeSync(queryStart, windowEnd).map { entity ->
                ScreenUsageHelper.RawUsageEvent(
                    packageName = entity.packageName,
                    className = entity.className,
                    timeStamp = entity.timeStamp,
                    eventType = entity.eventType
                )
            }
        } catch (_: Exception) {
            ExperimentalScreenUsageEngine.queryEventsChunked(usageStatsManager, queryStart, windowEnd)
        }
    }

    suspend fun getCachedEventCount(context: Context): Int {
        return try {
            ZenithDatabase.getDatabase(context).rawUsageEventDao().getEventCount()
        } catch (_: Exception) {
            0
        }
    }

    suspend fun clearCache(context: Context) {
        synchronized(syncLock) {
            lastSyncMillis = 0L
        }
        try {
            ZenithDatabase.getDatabase(context).rawUsageEventDao().clearAll()
        } catch (_: Exception) {
        }
    }
}
