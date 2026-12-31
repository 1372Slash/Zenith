package com.etrisad.zenith.util

import android.app.usage.UsageEvents
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.os.Build
import java.time.Instant
import java.time.ZoneId

object ExperimentalScreenUsageEngine {

    private const val DEFAULT_CHUNK_MS = 6 * 60 * 60 * 1000L
    private const val SESSION_COUNT_MIN_DURATION_MS = 4_000L

    internal const val WELLBEING_MAX_SESSION_GAP_MS = 3 * 60 * 60 * 1000L
    internal const val WELLBEING_FALLBACK_SESSION_MS = 30_000L

    internal const val STAYFREE_MICRO_GAP_BRIDGE_MS = 3_000L
    internal const val STAYFREE_LIVE_SESSION_CAP_MS = 2 * 60 * 60 * 1000L
    internal const val STAYFREE_MIN_SESSION_MS = 1_000L

    internal val EXPERIMENTAL_QUERY_EVENT_TYPES = intArrayOf(
        ScreenUsageHelper.EVENT_ACTIVITY_RESUMED,
        ScreenUsageHelper.EVENT_ACTIVITY_PAUSED,
        ScreenUsageHelper.EVENT_KEYGUARD_SHOWN,
        ScreenUsageHelper.EVENT_KEYGUARD_HIDDEN,
        ScreenUsageHelper.EVENT_ACTIVITY_STOPPED,
        ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN,
        ScreenUsageHelper.EVENT_DEVICE_STARTUP
    )

    private data class Interval(val start: Long, val end: Long)

    fun queryEventsChunked(
        usageStatsManager: UsageStatsManager,
        queryStart: Long,
        windowEnd: Long,
        chunkMs: Long = DEFAULT_CHUNK_MS,
        eventTypes: IntArray = EXPERIMENTAL_QUERY_EVENT_TYPES
    ): List<ScreenUsageHelper.RawUsageEvent> {
        if (windowEnd <= queryStart) return emptyList()
        val result = ArrayList<ScreenUsageHelper.RawUsageEvent>(1024)
        val reusable = UsageEvents.Event()
        var cursor = queryStart
        while (cursor < windowEnd) {
            val next = (cursor + chunkMs).coerceAtMost(windowEnd)
            try {
                val usageEvents = if (Build.VERSION.SDK_INT >= 35) {
                    val query = UsageEventsQuery.Builder(cursor, next)
                        .setEventTypes(*eventTypes)
                        .build()
                    usageStatsManager.queryEvents(query)
                } else {
                    usageStatsManager.queryEvents(cursor, next)
                }
                while (usageEvents != null && usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(reusable)
                    result.add(
                        ScreenUsageHelper.RawUsageEvent(
                            packageName = reusable.packageName,
                            className = reusable.className,
                            timeStamp = reusable.timeStamp,
                            eventType = reusable.eventType
                        )
                    )
                }
            } catch (_: Exception) {
            }
            cursor = next
        }
        if (result.size > 1) {
            result.sortBy { it.timeStamp }
        }
        return result
    }

    fun calculateWellbeingStyle(
        events: List<ScreenUsageHelper.RawUsageEvent>,
        windowStart: Long,
        windowEnd: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        includeHourly: Boolean = true,
        isLiveWindow: Boolean = false,
        isInteractiveAtEnd: Boolean? = null,
        isPrivatePackage: (String) -> Boolean = { false },
        isExcludedFromGlobalTotal: (String) -> Boolean = { false }
    ): ScreenUsageHelper.UsageResult {
        if (windowEnd <= windowStart || events.isEmpty()) {
            return ScreenUsageHelper.UsageResult(emptyMap(), emptyMap(), emptyMap(), emptyMap(), 0L, hadRawEvents = false)
        }

        val sorted = events.sortedBy { it.timeStamp }
        val sawEventInWindow = sorted.any { it.timeStamp in windowStart..windowEnd }
        val lastEventTs = sorted.lastOrNull()?.timeStamp?.coerceAtMost(windowEnd) ?: windowEnd

        val filtered = filterShutdownIntervals(sorted)

        val hasActivityStopped = filtered.any { it.eventType == ScreenUsageHelper.EVENT_ACTIVITY_STOPPED }
        val stopEventType = if (hasActivityStopped) {
            ScreenUsageHelper.EVENT_ACTIVITY_STOPPED
        } else {
            ScreenUsageHelper.EVENT_ACTIVITY_PAUSED
        }

        val shutdownEvents = ArrayList<ScreenUsageHelper.RawUsageEvent>()
        val perActivityEvents = LinkedHashMap<Pair<String, String>, ArrayList<ScreenUsageHelper.RawUsageEvent>>()

        for (ev in filtered) {
            when (ev.eventType) {
                ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN -> shutdownEvents.add(ev)
                ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, stopEventType -> {
                    val pkg = ev.packageName ?: continue
                    if (isPrivatePackage(pkg)) continue
                    val cls = ev.className ?: ""
                    perActivityEvents.getOrPut(pkg to cls) { ArrayList() }.add(ev)
                }
            }
        }

        val perPackageIntervals = LinkedHashMap<String, ArrayList<Interval>>()
        val lastUsedMap = HashMap<String, Long>()

        val effectiveTailEnd = if (isLiveWindow && isInteractiveAtEnd == false) {
            lastEventTs.coerceAtMost(windowEnd)
        } else {
            windowEnd
        }

        for ((key, actEvents) in perActivityEvents) {
            val pkg = key.first
            val combined = if (shutdownEvents.isEmpty()) {
                actEvents
            } else {
                ArrayList<ScreenUsageHelper.RawUsageEvent>(actEvents.size + shutdownEvents.size).apply {
                    addAll(actEvents)
                    addAll(shutdownEvents)
                    sortBy { it.timeStamp }
                }
            }

            val intervals = perPackageIntervals.getOrPut(pkg) { ArrayList() }
            var openStart: Long? = null

            fun addClamped(rawStart: Long, rawEnd: Long) {
                val s = maxOf(rawStart, windowStart)
                val e = minOf(rawEnd, windowEnd)
                if (e > s) {
                    intervals.add(Interval(s, e))
                    lastUsedMap[pkg] = maxOf(lastUsedMap[pkg] ?: 0L, e)
                }
            }

            for (ev in combined) {
                val t = ev.timeStamp.coerceAtMost(windowEnd)
                when (ev.eventType) {
                    ScreenUsageHelper.EVENT_ACTIVITY_RESUMED -> {
                        if (openStart == null) {
                            openStart = t
                        } else if (t - openStart > WELLBEING_MAX_SESSION_GAP_MS) {
                            addClamped(openStart, openStart + WELLBEING_FALLBACK_SESSION_MS)
                            openStart = t
                        }
                    }

                    stopEventType -> {
                        val s = openStart
                        if (s == null) {
                            addClamped(t - WELLBEING_FALLBACK_SESSION_MS, t)
                        } else if (t - s > WELLBEING_MAX_SESSION_GAP_MS) {
                            addClamped(s, s + WELLBEING_FALLBACK_SESSION_MS)
                            addClamped(t - WELLBEING_FALLBACK_SESSION_MS, t)
                            openStart = null
                        } else {
                            addClamped(s, t)
                            openStart = null
                        }
                    }

                    ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN -> {
                        val s = openStart
                        if (s != null) {
                            val end = minOf(s + WELLBEING_FALLBACK_SESSION_MS, t)
                            addClamped(s, end)
                            openStart = null
                        }
                    }
                }
            }

            val tailStart = openStart
            if (tailStart != null && effectiveTailEnd > tailStart) {
                val tailEnd = if (effectiveTailEnd - tailStart > WELLBEING_MAX_SESSION_GAP_MS) {
                    tailStart + WELLBEING_FALLBACK_SESSION_MS
                } else {
                    effectiveTailEnd
                }
                addClamped(tailStart, tailEnd)
            }
        }

        return aggregateIntervals(
            perPackageIntervals = perPackageIntervals,
            lastUsedMap = lastUsedMap,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = zoneId,
            includeHourly = includeHourly,
            minSessionDurationMs = 1L,
            hadRawEvents = sawEventInWindow,
            isExcludedFromGlobalTotal = isExcludedFromGlobalTotal
        )
    }

    fun calculateStayFreeStyle(
        events: List<ScreenUsageHelper.RawUsageEvent>,
        windowStart: Long,
        windowEnd: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        includeHourly: Boolean = true,
        isLiveWindow: Boolean = false,
        isInteractiveAtEnd: Boolean? = null,
        isPrivatePackage: (String) -> Boolean = { false },
        isExcludedFromGlobalTotal: (String) -> Boolean = { false }
    ): ScreenUsageHelper.UsageResult {
        if (windowEnd <= windowStart || events.isEmpty()) {
            return ScreenUsageHelper.UsageResult(emptyMap(), emptyMap(), emptyMap(), emptyMap(), 0L, hadRawEvents = false)
        }

        val sorted = events.sortedBy { it.timeStamp }
        val sawEventInWindow = sorted.any { it.timeStamp in windowStart..windowEnd }

        val perPackageEvents = LinkedHashMap<String, ArrayList<ScreenUsageHelper.RawUsageEvent>>()
        var lastFgBgEvent: ScreenUsageHelper.RawUsageEvent? = null

        for (ev in sorted) {
            if (ev.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED ||
                ev.eventType == ScreenUsageHelper.EVENT_ACTIVITY_PAUSED
            ) {
                val pkg = ev.packageName ?: continue
                if (isPrivatePackage(pkg)) continue
                perPackageEvents.getOrPut(pkg) { ArrayList() }.add(ev)
                lastFgBgEvent = ev
            }
        }

        if (isLiveWindow &&
            isInteractiveAtEnd != false &&
            lastFgBgEvent != null &&
            lastFgBgEvent.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED
        ) {
            val elapsed = windowEnd - lastFgBgEvent.timeStamp
            if (elapsed in 1 until STAYFREE_LIVE_SESSION_CAP_MS) {
                val pkg = lastFgBgEvent.packageName
                if (pkg != null) {
                    perPackageEvents[pkg]?.add(
                        ScreenUsageHelper.RawUsageEvent(
                            packageName = pkg,
                            className = lastFgBgEvent.className,
                            timeStamp = windowEnd,
                            eventType = ScreenUsageHelper.EVENT_ACTIVITY_PAUSED
                        )
                    )
                }
            }
        }

        val perPackageIntervals = LinkedHashMap<String, ArrayList<Interval>>()
        val lastUsedMap = HashMap<String, Long>()

        for ((pkg, pkgEvents) in perPackageEvents) {
            val intervals = ArrayList<Interval>()
            var openEvent: ScreenUsageHelper.RawUsageEvent? = null
            val size = pkgEvents.size
            var i = 0
            while (i < size) {
                val cur = pkgEvents[i]
                if (openEvent != null) {
                    if (cur.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED) {
                        if (i > 0 && pkgEvents[i - 1].eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED) {
                            openEvent = cur
                        }
                    } else if (cur.eventType == ScreenUsageHelper.EVENT_ACTIVITY_PAUSED) {
                        var bridge = false
                        if (i + 1 < size) {
                            val next = pkgEvents[i + 1]
                            val nextNextIsAlsoResumed = (i + 2 < size) &&
                                next.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED &&
                                pkgEvents[i + 2].eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED
                            if (!nextNextIsAlsoResumed &&
                                next.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED &&
                                next.timeStamp - cur.timeStamp <= STAYFREE_MICRO_GAP_BRIDGE_MS
                            ) {
                                bridge = true
                            }
                        }
                        if (!bridge) {
                            val s = maxOf(openEvent.timeStamp, windowStart)
                            val e = minOf(cur.timeStamp, windowEnd)
                            if (e > s) {
                                intervals.add(Interval(s, e))
                                lastUsedMap[pkg] = maxOf(lastUsedMap[pkg] ?: 0L, e)
                            }
                            openEvent = null
                        }
                    }
                } else if (cur.eventType == ScreenUsageHelper.EVENT_ACTIVITY_RESUMED) {
                    openEvent = cur
                }
                i++
            }
            if (intervals.isNotEmpty()) {
                perPackageIntervals[pkg] = intervals
            }
        }

        return aggregateIntervals(
            perPackageIntervals = perPackageIntervals,
            lastUsedMap = lastUsedMap,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = zoneId,
            includeHourly = includeHourly,
            minSessionDurationMs = STAYFREE_MIN_SESSION_MS,
            hadRawEvents = sawEventInWindow,
            isExcludedFromGlobalTotal = isExcludedFromGlobalTotal
        )
    }

    private fun filterShutdownIntervals(
        sorted: List<ScreenUsageHelper.RawUsageEvent>
    ): List<ScreenUsageHelper.RawUsageEvent> {
        val firstPowerEvent = sorted.firstOrNull {
            it.eventType == ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN ||
                it.eventType == ScreenUsageHelper.EVENT_DEVICE_STARTUP
        } ?: return sorted

        val out = ArrayList<ScreenUsageHelper.RawUsageEvent>(sorted.size)
        var deviceIsUp = firstPowerEvent.eventType == ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN
        for (ev in sorted) {
            when (ev.eventType) {
                ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN -> {
                    out.add(ev)
                    deviceIsUp = false
                }
                ScreenUsageHelper.EVENT_DEVICE_STARTUP -> {
                    out.add(ev)
                    deviceIsUp = true
                }
                else -> {
                    if (deviceIsUp) out.add(ev)
                }
            }
        }
        return out
    }

    private fun mergeIntervals(intervals: List<Interval>): List<Interval> {
        if (intervals.size <= 1) return intervals
        val sorted = intervals.sortedBy { it.start }
        val merged = ArrayList<Interval>(sorted.size)
        var cur = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.start <= cur.end) {
                cur = Interval(cur.start, maxOf(cur.end, next.end))
            } else {
                merged.add(cur)
                cur = next
            }
        }
        merged.add(cur)
        return merged
    }

    private fun aggregateIntervals(
        perPackageIntervals: Map<String, List<Interval>>,
        lastUsedMap: Map<String, Long>,
        windowStart: Long,
        windowEnd: Long,
        zoneId: ZoneId,
        includeHourly: Boolean,
        minSessionDurationMs: Long,
        hadRawEvents: Boolean,
        isExcludedFromGlobalTotal: (String) -> Boolean
    ): ScreenUsageHelper.UsageResult {
        val usageMap = HashMap<String, Long>()
        val hourlyMap = HashMap<Int, HashMap<String, Long>>()
        val sessionCounts = HashMap<String, Int>()
        val globalIntervals = ArrayList<Interval>()

        for ((pkg, rawIntervals) in perPackageIntervals) {
            val merged = mergeIntervals(rawIntervals)
            val excluded = isExcludedFromGlobalTotal(pkg)
            for (interval in merged) {
                val duration = interval.end - interval.start
                if (duration < minSessionDurationMs) continue

                usageMap[pkg] = (usageMap[pkg] ?: 0L) + duration
                if (duration > SESSION_COUNT_MIN_DURATION_MS) {
                    sessionCounts[pkg] = (sessionCounts[pkg] ?: 0) + 1
                }
                if (!excluded) {
                    globalIntervals.add(interval)
                }

                if (includeHourly) {
                    var currentMillis = interval.start
                    var currentZdt = Instant.ofEpochMilli(currentMillis).atZone(zoneId)
                    var nextHourZdt = currentZdt.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                    var nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                    while (currentMillis < interval.end) {
                        val hour = currentZdt.hour
                        val chunkEnd = minOf(nextHourMillis, interval.end)
                        val chunkDuration = chunkEnd - currentMillis
                        if (chunkDuration > 0L) {
                            val pkgMap = hourlyMap.getOrPut(hour) { HashMap() }
                            pkgMap[pkg] = (pkgMap[pkg] ?: 0L) + chunkDuration
                        }
                        currentMillis = chunkEnd
                        if (currentMillis < interval.end) {
                            currentZdt = nextHourZdt
                            nextHourZdt = currentZdt.plusHours(1)
                            nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                        }
                    }
                }
            }
        }

        val mergedGlobal = mergeIntervals(globalIntervals)
        val windowDuration = (windowEnd - windowStart).coerceAtLeast(0L)
        val globalTotal = mergedGlobal.sumOf { it.end - it.start }.coerceAtMost(windowDuration)

        return ScreenUsageHelper.UsageResult(
            appUsageMap = usageMap,
            hourlyUsageMap = hourlyMap,
            sessionCounts = sessionCounts,
            lastUsedMap = lastUsedMap,
            totalGlobalUsage = globalTotal,
            hadRawEvents = hadRawEvents || usageMap.isNotEmpty()
        )
    }
}
