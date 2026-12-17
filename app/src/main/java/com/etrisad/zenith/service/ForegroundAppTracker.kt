package com.etrisad.zenith.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager

/**
 * Tracks the active foreground package from [UsageEvents] across ACTIVITY_RESUMED,
 * ACTIVITY_PAUSED, ACTIVITY_STOPPED, and ACTIVITY_DESTROYED events.
 *
 * Tracking pause/stop lifecycle events prevents getting stuck on the launcher when
 * the user starts a bottom-edge Home/Recents swipe gesture (which briefly resumes
 * the launcher) and immediately swipes back down to cancel back into the blocked app
 * without the OS emitting a trailing ACTIVITY_RESUMED for the underlying app.
 */
class ForegroundAppTracker(
    private val isLauncherPackage: (String) -> Boolean = { false },
    private val isIgnoredPackage: (String) -> Boolean = { false }
) {
    data class EventRecord(
        val packageName: String,
        val className: String,
        val eventType: Int,
        val timeStamp: Long
    )

    companion object {
        const val EVENT_ACTIVITY_RESUMED = 1
        const val EVENT_ACTIVITY_PAUSED = 2
        const val EVENT_ACTIVITY_STOPPED = 23
        const val EVENT_ACTIVITY_DESTROYED = 24

        private const val INITIAL_LOOKBACK_MS = 15_000L
        private const val OVERLAP_WINDOW_MS = 2_000L
        private const val MAX_TRACKED_ACTIVITIES = 16
        private const val MAX_DEDUP_ENTRIES = 256
        internal const val MULTI_WINDOW_VISIBLE_SETTLE_MS = 600L
    }

    private val lock = Any()
    private val reusableEvent = UsageEvents.Event()
    private val resumedActivities = LinkedHashMap<String, String>()
    private val visibleActivities = LinkedHashMap<String, String>()
    private val pausedAtByActivity = HashMap<String, Long>()
    private val recentEventOrder = ArrayDeque<Pair<Long, String>>()
    private val recentEventKeys = HashSet<String>()

    private var lastEventTimestamp: Long = 0L
    private var lastResumedPackage: String? = null
    private var lastEventWasLauncherPause: Boolean = false

    fun reset() {
        synchronized(lock) {
            resumedActivities.clear()
            visibleActivities.clear()
            pausedAtByActivity.clear()
            recentEventOrder.clear()
            recentEventKeys.clear()
            lastEventTimestamp = 0L
            lastResumedPackage = null
            lastEventWasLauncherPause = false
        }
    }

    fun query(
        usageStatsManager: UsageStatsManager,
        now: Long = System.currentTimeMillis()
    ): String? {
        synchronized(lock) {
            consumeUsageEventsLocked(usageStatsManager, now)
            return resolveCurrentLocked()
        }
    }

    /**
     * Queries UsageEvents and returns all distinct currently active packages
     * (multi-resume split-screen panes and floating windows that stayed visible
     * without receiving ACTIVITY_STOPPED), ordered most-recent first.
     */
    fun queryActivePackages(
        usageStatsManager: UsageStatsManager,
        now: Long = System.currentTimeMillis()
    ): List<String> {
        synchronized(lock) {
            consumeUsageEventsLocked(usageStatsManager, now)
            return resolveActivePackagesLocked(now)
        }
    }

    private fun consumeUsageEventsLocked(
        usageStatsManager: UsageStatsManager,
        now: Long
    ) {
        val queryStart = if (lastEventTimestamp == 0L) {
            (now - INITIAL_LOOKBACK_MS).coerceAtLeast(0L)
        } else {
            (lastEventTimestamp - OVERLAP_WINDOW_MS).coerceAtLeast(0L)
        }
        val usageEvents = try {
            usageStatsManager.queryEvents(queryStart, now)
        } catch (_: Exception) {
            null
        }
        if (usageEvents != null) {
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(reusableEvent)
                val pkg = reusableEvent.packageName ?: continue
                val cls = reusableEvent.className ?: ""
                processEventLocked(
                    packageName = pkg,
                    className = cls,
                    eventType = reusableEvent.eventType,
                    timeStamp = reusableEvent.timeStamp
                )
            }
        }
    }

    fun processEvents(events: List<EventRecord>): String? {
        synchronized(lock) {
            for (event in events) {
                processEventLocked(
                    packageName = event.packageName,
                    className = event.className,
                    eventType = event.eventType,
                    timeStamp = event.timeStamp
                )
            }
            return resolveCurrentLocked()
        }
    }

    fun processEventsAll(
        events: List<EventRecord>,
        now: Long = events.maxOfOrNull { it.timeStamp } ?: 0L
    ): List<String> {
        synchronized(lock) {
            for (event in events) {
                processEventLocked(
                    packageName = event.packageName,
                    className = event.className,
                    eventType = event.eventType,
                    timeStamp = event.timeStamp
                )
            }
            return resolveActivePackagesLocked(now)
        }
    }

    fun currentForeground(): String? {
        synchronized(lock) {
            return resolveCurrentLocked()
        }
    }

    fun activePackages(now: Long = System.currentTimeMillis()): List<String> {
        synchronized(lock) {
            return resolveActivePackagesLocked(now)
        }
    }

    private fun processEventLocked(
        packageName: String,
        className: String,
        eventType: Int,
        timeStamp: Long
    ) {
        if (eventType != EVENT_ACTIVITY_RESUMED &&
            eventType != EVENT_ACTIVITY_PAUSED &&
            eventType != EVENT_ACTIVITY_STOPPED &&
            eventType != EVENT_ACTIVITY_DESTROYED
        ) {
            return
        }
        if (isIgnoredPackage(packageName)) return
        if (isTransientWindowClass(className)) return

        val dedupKey = "$timeStamp:$eventType:$packageName:$className"
        if (!recentEventKeys.add(dedupKey)) return
        recentEventOrder.addLast(timeStamp to dedupKey)
        if (timeStamp > lastEventTimestamp) {
            lastEventTimestamp = timeStamp
        }
        pruneDedupLocked()

        val activityKey = "$packageName/$className"
        when (eventType) {
            EVENT_ACTIVITY_RESUMED -> {
                resumedActivities.remove(activityKey)
                resumedActivities[activityKey] = packageName
                visibleActivities.remove(activityKey)
                visibleActivities[activityKey] = packageName
                pausedAtByActivity.remove(activityKey)
                trimMapLocked(resumedActivities)
                trimMapLocked(visibleActivities)
                lastResumedPackage = packageName
                lastEventWasLauncherPause = false
            }

            EVENT_ACTIVITY_PAUSED -> {
                removeActivityLocked(resumedActivities, activityKey, packageName, className)
                if (activityKey in visibleActivities) {
                    pausedAtByActivity[activityKey] = timeStamp
                }
                if (isLauncherPackage(packageName)) {
                    lastEventWasLauncherPause = true
                }
            }

            EVENT_ACTIVITY_STOPPED, EVENT_ACTIVITY_DESTROYED -> {
                removeActivityLocked(resumedActivities, activityKey, packageName, className)
                removeActivityLocked(visibleActivities, activityKey, packageName, className)
                pausedAtByActivity.remove(activityKey)
                if (className.isEmpty()) {
                    val prefix = "$packageName/"
                    pausedAtByActivity.keys.removeAll { it.startsWith(prefix) }
                }
                if (isLauncherPackage(packageName)) {
                    lastEventWasLauncherPause = true
                }
            }
        }
    }

    private fun resolveActivePackagesLocked(now: Long): List<String> {
        val result = LinkedHashSet<String>()
        val resumedList = resumedActivities.values.toList()
        for (i in resumedList.lastIndex downTo 0) {
            result.add(resumedList[i])
        }
        val refTime = maxOf(now, lastEventTimestamp)
        val visibleEntries = visibleActivities.entries.toList()
        for (i in visibleEntries.lastIndex downTo 0) {
            val (key, pkg) = visibleEntries[i]
            if (isLauncherPackage(pkg) || pkg in result) continue
            val pausedAt = pausedAtByActivity[key]
            val settledVisible = pausedAt == null || (refTime - pausedAt >= MULTI_WINDOW_VISIBLE_SETTLE_MS)
            if (resumedActivities.isEmpty() || settledVisible) {
                result.add(pkg)
            }
        }
        if (result.isEmpty()) {
            lastResumedPackage?.let { result.add(it) }
        }
        return result.toList()
    }

    private fun resolveCurrentLocked(): String? {
        if (resumedActivities.isNotEmpty()) {
            return resumedActivities.values.last()
        }
        if (lastEventWasLauncherPause) {
            val nonLauncherVisible = visibleActivities.values.lastOrNull { !isLauncherPackage(it) }
            if (nonLauncherVisible != null) {
                return nonLauncherVisible
            }
        }
        return lastResumedPackage
    }

    private fun removeActivityLocked(
        map: LinkedHashMap<String, String>,
        activityKey: String,
        packageName: String,
        className: String
    ) {
        val removed = map.remove(activityKey)
        if (removed == null && className.isEmpty()) {
            val iter = map.entries.iterator()
            while (iter.hasNext()) {
                if (iter.next().value == packageName) {
                    iter.remove()
                }
            }
        }
    }

    private fun trimMapLocked(map: LinkedHashMap<String, String>) {
        while (map.size > MAX_TRACKED_ACTIVITIES) {
            val oldestKey = map.keys.firstOrNull() ?: break
            map.remove(oldestKey)
        }
    }

    private fun pruneDedupLocked() {
        val cutoff = lastEventTimestamp - (OVERLAP_WINDOW_MS * 3)
        while (recentEventOrder.size > MAX_DEDUP_ENTRIES ||
            (recentEventOrder.isNotEmpty() && recentEventOrder.first().first < cutoff)
        ) {
            val (_, oldKey) = recentEventOrder.removeFirst()
            recentEventKeys.remove(oldKey)
        }
    }

    private fun isTransientWindowClass(className: String): Boolean {
        if (className.isEmpty()) return false
        return className.contains("Notification", ignoreCase = true) ||
            className.contains("Toast", ignoreCase = true) ||
            className.contains("Tooltip", ignoreCase = true)
    }
}
