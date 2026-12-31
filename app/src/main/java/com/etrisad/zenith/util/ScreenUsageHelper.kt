package com.etrisad.zenith.util

import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.preferences.ScreenTimeEngineMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.AppStateHolder
import com.etrisad.zenith.service.SharedMonitoringState
import java.time.Instant
import java.time.ZoneId

object ScreenUsageHelper {

    data class UsageResult(
        val appUsageMap: Map<String, Long>,
        val hourlyUsageMap: Map<Int, Map<String, Long>>,
        val sessionCounts: Map<String, Int>,
        val lastUsedMap: Map<String, Long> = emptyMap(),
        val totalGlobalUsage: Long = 0L,
        val hadRawEvents: Boolean = false
    )

    data class RawUsageEvent(
        val packageName: String?,
        val className: String?,
        val timeStamp: Long,
        val eventType: Int
    )

    private const val CROSS_DAY_LOOKBACK_MS = 12 * 60 * 60 * 1000L
    private const val SESSION_MIN_DURATION_MS = 4_000L
    private const val MIN_SEGMENT_DURATION_MS = 100L
    private const val PENDING_RESUME_MAX_AGE_MS = 30_000L
    private val TOTAL_SUMMARY_PACKAGES = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")

    internal const val EVENT_ACTIVITY_RESUMED = UsageEvents.Event.ACTIVITY_RESUMED
    internal const val EVENT_ACTIVITY_PAUSED = UsageEvents.Event.ACTIVITY_PAUSED
    internal const val EVENT_SCREEN_INTERACTIVE = UsageEvents.Event.SCREEN_INTERACTIVE
    internal const val EVENT_SCREEN_NON_INTERACTIVE = UsageEvents.Event.SCREEN_NON_INTERACTIVE
    internal const val EVENT_KEYGUARD_SHOWN = UsageEvents.Event.KEYGUARD_SHOWN
    internal const val EVENT_KEYGUARD_HIDDEN = UsageEvents.Event.KEYGUARD_HIDDEN
    internal const val EVENT_ACTIVITY_STOPPED = UsageEvents.Event.ACTIVITY_STOPPED
    internal const val EVENT_ACTIVITY_DESTROYED = 24 // UsageEvents.Event.ACTIVITY_DESTROYED
    internal const val EVENT_DEVICE_SHUTDOWN = UsageEvents.Event.DEVICE_SHUTDOWN
    internal const val EVENT_DEVICE_STARTUP = UsageEvents.Event.DEVICE_STARTUP
    internal const val EVENT_USER_UNLOCKED = 28 // UsageEvents.Event.USER_UNLOCKED (profile/Private Space unlocked)
    internal const val EVENT_USER_STOPPED = 29 // UsageEvents.Event.USER_STOPPED (profile/Private Space locked/stopped)

    @Volatile
    private var lastResult: UsageResult? = null
    @Volatile
    private var lastQueryTime = 0L
    @Volatile
    private var lastParsedDate: String? = null
    @Volatile
    private var lastExclusionSignature: Int = 0
    @Volatile
    var cacheDuration = 60_000L
        private set

    private val refreshLock = Any()

    fun updateCacheDuration(durationMs: Long) {
        cacheDuration = durationMs
    }

    fun clearCache() {
        synchronized(refreshLock) {
            lastResult = null
            lastQueryTime = 0L
            lastParsedDate = null
        }
    }

    private fun currentExclusionSignature(): Int {
        var result = SharedMonitoringState.privatePackages.hashCode()
        result = 31 * result + SharedMonitoringState.excludedFromTrackingPackages.hashCode()
        result = 31 * result + (SharedMonitoringState.defaultLauncherPackage?.hashCode() ?: 0)
        result = 31 * result + SharedMonitoringState.screenTimeEngineMode.ordinal
        result = 31 * result + if (SharedMonitoringState.experimentalRawEventCacheEnabled) 1 else 0
        return result
    }

    fun fetchDetailedUsageToday(
        usageStatsManager: UsageStatsManager,
        includeHourly: Boolean = false,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0,
        applyDevOverrides: Boolean = true
    ): UsageResult {
        val currentTime = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val todayStart = DateTimeUtils.getDayStartTime(currentTime, dayStartHour, dayStartMinute)
        val todayDateStr = DateTimeUtils.getDayStartDateString(currentTime, dayStartHour, dayStartMinute)
        val exclusionSig = currentExclusionSignature()

        if (!applyDevOverrides) {
            val isInteractiveNow = AppStateHolder.isScreenOn.value
            val rawComputed = fetchUsageForWindow(
                usageStatsManager = usageStatsManager,
                windowStart = todayStart,
                windowEnd = currentTime,
                includeHourly = includeHourly,
                isLiveWindow = true,
                isInteractiveAtEnd = isInteractiveNow,
                zoneId = zoneId,
                applyDevOverrides = false
            )
            return if (includeHourly) rawComputed else rawComputed.copy(hourlyUsageMap = emptyMap())
        }

        val cached = lastResult
        if (cached != null &&
            currentTime - lastQueryTime < cacheDuration &&
            (!includeHourly || cached.hourlyUsageMap.isNotEmpty() || cached.appUsageMap.isEmpty()) &&
            lastParsedDate == todayDateStr &&
            lastExclusionSignature == exclusionSig
        ) {
            return cached
        }

        synchronized(refreshLock) {
            val reCached = lastResult
            if (reCached != null &&
                currentTime - lastQueryTime < cacheDuration &&
                (!includeHourly || reCached.hourlyUsageMap.isNotEmpty() || reCached.appUsageMap.isEmpty()) &&
                lastParsedDate == todayDateStr &&
                lastExclusionSignature == exclusionSig
            ) {
                return reCached
            }

            val isInteractiveNow = AppStateHolder.isScreenOn.value
            val computed = fetchUsageForWindow(
                usageStatsManager = usageStatsManager,
                windowStart = todayStart,
                windowEnd = currentTime,
                includeHourly = true,
                isLiveWindow = true,
                isInteractiveAtEnd = isInteractiveNow,
                zoneId = zoneId,
                applyDevOverrides = true
            )

            lastResult = computed
            lastQueryTime = currentTime
            lastParsedDate = todayDateStr
            lastExclusionSignature = exclusionSig

            return if (includeHourly) computed else computed.copy(hourlyUsageMap = emptyMap())
        }
    }

    fun fetchUsageForWindow(
        usageStatsManager: UsageStatsManager,
        windowStart: Long,
        windowEnd: Long,
        includeHourly: Boolean = false,
        isLiveWindow: Boolean = false,
        isInteractiveAtEnd: Boolean? = null,
        lookbackMs: Long = CROSS_DAY_LOOKBACK_MS,
        zoneId: ZoneId = ZoneId.systemDefault(),
        isExcludedFromGlobalTotal: ((String) -> Boolean)? = null,
        applyDevOverrides: Boolean = true
    ): UsageResult {
        if (windowEnd <= windowStart) {
            return UsageResult(emptyMap(), emptyMap(), emptyMap())
        }

        val queryStart = (windowStart - lookbackMs).coerceAtLeast(0L)
        val engineMode = SharedMonitoringState.screenTimeEngineMode
        val useLocalCache = SharedMonitoringState.experimentalRawEventCacheEnabled &&
            SharedMonitoringState.appContext != null

        val rawEvents: List<RawUsageEvent> = when {
            engineMode != ScreenTimeEngineMode.STANDARD && useLocalCache -> {
                RawUsageEventCache.getEventsForRange(
                    context = SharedMonitoringState.appContext!!,
                    usageStatsManager = usageStatsManager,
                    queryStart = queryStart,
                    windowEnd = windowEnd
                )
            }
            engineMode != ScreenTimeEngineMode.STANDARD -> {
                ExperimentalScreenUsageEngine.queryEventsChunked(
                    usageStatsManager = usageStatsManager,
                    queryStart = queryStart,
                    windowEnd = windowEnd
                )
            }
            else -> {
                val list = ArrayList<RawUsageEvent>(1024)
                try {
                    val usageEvents = usageStatsManager.queryEvents(queryStart, windowEnd)
                    val reusable = UsageEvents.Event()
                    while (usageEvents != null && usageEvents.hasNextEvent()) {
                        usageEvents.getNextEvent(reusable)
                        list.add(
                            RawUsageEvent(
                                packageName = reusable.packageName,
                                className = reusable.className,
                                timeStamp = reusable.timeStamp,
                                eventType = reusable.eventType
                            )
                        )
                    }
                } catch (_: Exception) {
                }
                list
            }
        }

        val defaultGlobalExclude: (String) -> Boolean = isExcludedFromGlobalTotal ?: { pkg ->
            pkg == com.etrisad.zenith.BuildConfig.APPLICATION_ID ||
                SharedMonitoringState.isPrivatePackage(pkg) ||
                pkg in SharedMonitoringState.excludedFromTrackingPackages ||
                pkg == SharedMonitoringState.defaultLauncherPackage ||
                pkg in SharedMonitoringState.launcherPackages ||
                UsagePackageFilter.isCoreInfrastructurePackage(pkg) ||
                (SharedMonitoringState.launcherAppsCache.isNotEmpty() && pkg !in SharedMonitoringState.launcherAppsCache)
        }

        val calculated = when (engineMode) {
            ScreenTimeEngineMode.WELLBEING_STYLE -> ExperimentalScreenUsageEngine.calculateWellbeingStyle(
                events = rawEvents,
                windowStart = windowStart,
                windowEnd = windowEnd,
                zoneId = zoneId,
                includeHourly = includeHourly,
                isLiveWindow = isLiveWindow,
                isInteractiveAtEnd = isInteractiveAtEnd,
                isPrivatePackage = { SharedMonitoringState.isPrivatePackage(it) },
                isExcludedFromGlobalTotal = defaultGlobalExclude
            )
            ScreenTimeEngineMode.STAYFREE_STYLE -> ExperimentalScreenUsageEngine.calculateStayFreeStyle(
                events = rawEvents,
                windowStart = windowStart,
                windowEnd = windowEnd,
                zoneId = zoneId,
                includeHourly = includeHourly,
                isLiveWindow = isLiveWindow,
                isInteractiveAtEnd = isInteractiveAtEnd,
                isPrivatePackage = { SharedMonitoringState.isPrivatePackage(it) },
                isExcludedFromGlobalTotal = defaultGlobalExclude
            )
            ScreenTimeEngineMode.STANDARD -> calculateUsageFromEvents(
                events = rawEvents,
                windowStart = windowStart,
                windowEnd = windowEnd,
                zoneId = zoneId,
                includeHourly = includeHourly,
                isLiveWindow = isLiveWindow,
                isInteractiveAtEnd = isInteractiveAtEnd,
                isPrivatePackage = { SharedMonitoringState.isPrivatePackage(it) },
                isExcludedFromGlobalTotal = defaultGlobalExclude
            )
        }

        val rawAppUsageMap = calculated.appUsageMap.mapValues { (it.value / 1000L) * 1000L }
            .filterValues { it > 0L }
        val windowDateStr = if (isLiveWindow && applyDevOverrides) {
            Instant.ofEpochMilli(windowStart).atZone(zoneId).toLocalDate().toString()
        } else {
            null
        }
        val hasOverrides = windowDateStr != null && DevUsageOverrideStore.hasAnyAppOverride(windowDateStr)
        val finalAppUsageMap = if (hasOverrides) {
            DevUsageOverrideStore.applyAppOverrides(rawAppUsageMap, windowDateStr!!)
        } else {
            rawAppUsageMap
        }
        val finalGlobalTotal = if (hasOverrides) {
            finalAppUsageMap.entries
                .filter { (pkg, dur) -> dur > 0L && !defaultGlobalExclude(pkg) }
                .sumOf { it.value }
                .coerceAtMost(86_400_000L)
        } else {
            (calculated.totalGlobalUsage / 1000L) * 1000L
        }

        return UsageResult(
            appUsageMap = finalAppUsageMap,
            hourlyUsageMap = if (includeHourly) {
                calculated.hourlyUsageMap.mapValues { (_, pkgMap) ->
                    pkgMap.mapValues { (it.value / 1000L) * 1000L }.filterValues { it > 0L }
                }.filterValues { it.isNotEmpty() }
            } else {
                emptyMap()
            },
            sessionCounts = calculated.sessionCounts,
            lastUsedMap = calculated.lastUsedMap,
            totalGlobalUsage = finalGlobalTotal,
            hadRawEvents = calculated.hadRawEvents || hasOverrides
        )
    }

    internal fun calculateUsageFromEvents(
        events: List<RawUsageEvent>,
        windowStart: Long,
        windowEnd: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        includeHourly: Boolean = true,
        isLiveWindow: Boolean = false,
        isInteractiveAtEnd: Boolean? = null,
        isPrivatePackage: (String) -> Boolean = { false },
        isExcludedFromGlobalTotal: (String) -> Boolean = { false }
    ): UsageResult {
        if (windowEnd <= windowStart || events.isEmpty()) {
            return UsageResult(emptyMap(), emptyMap(), emptyMap(), emptyMap(), 0L, hadRawEvents = false)
        }

        val firstScreenEvent = events.firstOrNull {
            it.eventType == EVENT_SCREEN_INTERACTIVE ||
                it.eventType == EVENT_SCREEN_NON_INTERACTIVE ||
                it.eventType == EVENT_DEVICE_SHUTDOWN ||
                it.eventType == EVENT_DEVICE_STARTUP ||
                it.eventType == EVENT_USER_STOPPED ||
                it.eventType == EVENT_USER_UNLOCKED
        }
        var isScreenOn: Boolean = when (firstScreenEvent?.eventType) {
            EVENT_SCREEN_INTERACTIVE -> false
            EVENT_SCREEN_NON_INTERACTIVE -> true
            EVENT_DEVICE_STARTUP -> false
            EVENT_DEVICE_SHUTDOWN -> true
            EVENT_USER_UNLOCKED -> false
            EVENT_USER_STOPPED -> true
            else -> isInteractiveAtEnd ?: true
        }

        val keyguardTracked = events.any { it.eventType == EVENT_KEYGUARD_HIDDEN }
        var isKeyguardLocked = false
        var activePkg: String? = null
        var activeClass: String? = null
        var activeStartTime = 0L

        var pendingResumePkg: String? = null
        var pendingResumeClass: String? = null
        var pendingResumeTime = 0L
        var lastEventTimestamp = 0L
        var sawEventInWindow = false

        val usageMap = HashMap<String, Long>()
        val hourlyMap = HashMap<Int, HashMap<String, Long>>()
        val sessionCounts = HashMap<String, Int>()
        val lastUsedMap = HashMap<String, Long>()

        fun commitSegment(pkg: String, rawStart: Long, rawEnd: Long) {
            if (isPrivatePackage(pkg)) return
            val segStart = maxOf(rawStart, windowStart)
            val segEnd = minOf(rawEnd, windowEnd)
            if (segStart >= segEnd) return
            val duration = segEnd - segStart
            if (duration <= MIN_SEGMENT_DURATION_MS) return

            usageMap[pkg] = (usageMap[pkg] ?: 0L) + duration
            lastUsedMap[pkg] = maxOf(lastUsedMap[pkg] ?: 0L, segEnd)
            if (duration > SESSION_MIN_DURATION_MS) {
                sessionCounts[pkg] = (sessionCounts[pkg] ?: 0) + 1
            }

            if (includeHourly) {
                var currentMillis = segStart
                var currentZdt = Instant.ofEpochMilli(currentMillis).atZone(zoneId)
                var nextHourZdt = currentZdt.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                var nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                while (currentMillis < segEnd) {
                    val hour = currentZdt.hour
                    val chunkEnd = minOf(nextHourMillis, segEnd)
                    val chunkDuration = chunkEnd - currentMillis
                    if (chunkDuration > 0L) {
                        val pkgMap = hourlyMap.getOrPut(hour) { HashMap() }
                        pkgMap[pkg] = (pkgMap[pkg] ?: 0L) + chunkDuration
                    }
                    currentMillis = chunkEnd
                    if (currentMillis < segEnd) {
                        currentZdt = nextHourZdt
                        nextHourZdt = currentZdt.plusHours(1)
                        nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                    }
                }
            }
        }

        fun closeActive(atTime: Long) {
            val current = activePkg
            if (current != null) {
                commitSegment(current, activeStartTime, atTime)
            }
            activePkg = null
            activeClass = null
            activeStartTime = 0L
        }

        for (event in events) {
            val time = event.timeStamp.coerceAtMost(windowEnd)
            if (time >= windowStart) {
                sawEventInWindow = true
            }
            val pkg = event.packageName
            val cls = event.className

            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    isScreenOn = true
                    if (!(keyguardTracked && isKeyguardLocked) && activePkg == null && pendingResumePkg != null) {
                        val resumed = pendingResumePkg!!
                        if (!isPrivatePackage(resumed) && (time - pendingResumeTime) <= PENDING_RESUME_MAX_AGE_MS) {
                            activePkg = resumed
                            activeClass = pendingResumeClass
                            activeStartTime = time
                        }
                        pendingResumePkg = null
                        pendingResumeClass = null
                        pendingResumeTime = 0L
                    }
                }

                EVENT_SCREEN_NON_INTERACTIVE -> {
                    isScreenOn = false
                    closeActive(time)
                    pendingResumePkg = null
                    pendingResumeClass = null
                    pendingResumeTime = 0L
                }

                EVENT_KEYGUARD_SHOWN -> {
                    isKeyguardLocked = true
                    closeActive(time)
                }

                EVENT_KEYGUARD_HIDDEN -> {
                    isKeyguardLocked = false
                    if (isScreenOn && activePkg == null && pendingResumePkg != null) {
                        val resumed = pendingResumePkg!!
                        if (!isPrivatePackage(resumed) && (time - pendingResumeTime) <= PENDING_RESUME_MAX_AGE_MS) {
                            activePkg = resumed
                            activeClass = pendingResumeClass
                            activeStartTime = time
                        }
                        pendingResumePkg = null
                        pendingResumeClass = null
                        pendingResumeTime = 0L
                    }
                }

                EVENT_DEVICE_SHUTDOWN -> {
                    closeActive(time)
                    isScreenOn = false
                    isKeyguardLocked = false
                    pendingResumePkg = null
                    pendingResumeClass = null
                    pendingResumeTime = 0L
                }

                EVENT_DEVICE_STARTUP, EVENT_USER_UNLOCKED -> {
                    if (activePkg != null) {
                        val safeCloseTime = if (lastEventTimestamp > activeStartTime) {
                            lastEventTimestamp
                        } else {
                            activeStartTime
                        }
                        closeActive(safeCloseTime)
                    }
                    isScreenOn = true
                    isKeyguardLocked = false
                    pendingResumePkg = null
                    pendingResumeClass = null
                    pendingResumeTime = 0L
                }

                EVENT_USER_STOPPED -> {
                    closeActive(time)
                    isScreenOn = false
                    isKeyguardLocked = false
                    pendingResumePkg = null
                    pendingResumeClass = null
                    pendingResumeTime = 0L
                }

                EVENT_ACTIVITY_RESUMED -> {
                    if (pkg != null && !isNoiseWindowClass(cls)) {
                        if (isPrivatePackage(pkg)) {
                            closeActive(time)
                            pendingResumePkg = null
                            pendingResumeClass = null
                            pendingResumeTime = 0L
                        } else {
                            lastUsedMap[pkg] = maxOf(lastUsedMap[pkg] ?: 0L, time)
                            if (isScreenOn) {
                                closeActive(time)
                                activePkg = pkg
                                activeClass = cls
                                activeStartTime = time
                                pendingResumePkg = null
                                pendingResumeClass = null
                                pendingResumeTime = 0L
                            } else {
                                pendingResumePkg = pkg
                                pendingResumeClass = cls
                                pendingResumeTime = time
                            }
                        }
                    }
                }

                EVENT_ACTIVITY_PAUSED -> {
                    if (pkg != null) {
                        if (pendingResumePkg == pkg &&
                            (pendingResumeClass == null || cls == null || pendingResumeClass == cls)
                        ) {
                            pendingResumePkg = null
                            pendingResumeClass = null
                            pendingResumeTime = 0L
                        }
                        if (activePkg == pkg &&
                            (activeClass == null || cls == null || activeClass == cls)
                        ) {
                            closeActive(time)
                        }
                    }
                }

                EVENT_ACTIVITY_STOPPED, EVENT_ACTIVITY_DESTROYED -> {
                    if (pkg != null) {
                        if (pendingResumePkg == pkg &&
                            (pendingResumeClass == null || cls == null || cls == pendingResumeClass)
                        ) {
                            pendingResumePkg = null
                            pendingResumeClass = null
                            pendingResumeTime = 0L
                        }
                        if (activePkg == pkg &&
                            (activeClass == null || cls == null || cls == activeClass)
                        ) {
                            closeActive(time)
                        }
                    }
                }
            }

            if (time > lastEventTimestamp) {
                lastEventTimestamp = time
            }
        }

        if (isScreenOn && activePkg != null) {
            val tailEnd = if (isLiveWindow && isInteractiveAtEnd == false) {
                maxOf(activeStartTime, lastEventTimestamp)
            } else {
                windowEnd
            }
            closeActive(tailEnd)
        }

        var globalTotal = 0L
        for ((pkg, dur) in usageMap) {
            if (!isExcludedFromGlobalTotal(pkg)) {
                globalTotal += dur
            }
        }
        val windowDuration = (windowEnd - windowStart).coerceAtLeast(0L)
        globalTotal = globalTotal.coerceAtMost(windowDuration)

        return UsageResult(
            appUsageMap = usageMap,
            hourlyUsageMap = hourlyMap,
            sessionCounts = sessionCounts,
            lastUsedMap = lastUsedMap,
            totalGlobalUsage = globalTotal,
            hadRawEvents = sawEventInWindow || usageMap.isNotEmpty()
        )
    }

    private fun isNoiseWindowClass(className: String?): Boolean {
        if (className.isNullOrEmpty()) return false
        return className.contains("Notification", ignoreCase = true) ||
            className.contains("Toast", ignoreCase = true) ||
            className.contains("Tooltip", ignoreCase = true)
    }

    fun fetchAppUsageTodayTillNow(
        usageStatsManager: UsageStatsManager,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Map<String, Long> {
        return fetchDetailedUsageToday(
            usageStatsManager,
            dayStartHour = dayStartHour,
            dayStartMinute = dayStartMinute
        ).appUsageMap
    }

    fun fetchAppUsageSince(
        usageStatsManager: UsageStatsManager,
        startTime: Long
    ): Map<String, Long> {
        val currentTime = System.currentTimeMillis()
        if (startTime >= currentTime) return emptyMap()
        return fetchUsageForWindow(
            usageStatsManager = usageStatsManager,
            windowStart = startTime,
            windowEnd = currentTime,
            includeHourly = false,
            isLiveWindow = true,
            isInteractiveAtEnd = AppStateHolder.isScreenOn.value,
            applyDevOverrides = false
        ).appUsageMap
    }

    fun fetchHistoricalBucketFallback(
        usageStatsManager: UsageStatsManager,
        dayStart: Long,
        dayEnd: Long
    ): Map<String, Long> {
        if (dayEnd <= dayStart) return emptyMap()
        val buckets: List<UsageStats> = try {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart, dayEnd)
        } catch (_: Exception) {
            null
        } ?: return emptyMap()

        val maxDayDuration = (dayEnd - dayStart).coerceAtMost(86_400_000L)
        val result = HashMap<String, Long>()
        for (stat in buckets) {
            val pkg = stat.packageName ?: continue
            if (SharedMonitoringState.isPrivatePackage(pkg)) continue
            val firstTs = stat.firstTimeStamp
            val lastTs = stat.lastTimeStamp
            val bucketSpan = (lastTs - firstTs).coerceAtLeast(1L)
            val overlapStart = maxOf(firstTs, dayStart)
            val overlapEnd = minOf(lastTs, dayEnd)
            val overlap = (overlapEnd - overlapStart).coerceAtLeast(0L)
            if (firstTs < dayStart - 6 * 3600_000L && overlap * 2 < bucketSpan) continue
            if (firstTs >= dayEnd) continue

            val fg = stat.totalTimeInForeground
            if (fg > 0L) {
                result[pkg] = ((result[pkg] ?: 0L) + fg).coerceAtMost(maxDayDuration)
            }
        }
        return result
    }

    fun computeFilteredDailyTotal(
        entities: List<DailyUsageEntity>,
        excludedPackages: Set<String>,
        maxDurationMs: Long = 86_400_000L
    ): Long? {
        if (entities.isEmpty()) return null
        val appRows = entities.filter { it.packageName !in TOTAL_SUMMARY_PACKAGES }
        val storedTotal = entities.find { it.packageName == "TOTAL" }?.usageTimeMillis
        if (appRows.isNotEmpty()) {
            val hasExcludedRow = appRows.any { it.packageName in excludedPackages }
            if (hasExcludedRow || storedTotal == null) {
                return appRows
                    .filter { it.packageName !in excludedPackages }
                    .sumOf { it.usageTimeMillis }
                    .coerceIn(0L, maxDurationMs)
            }
        }
        return storedTotal?.coerceIn(0L, maxDurationMs)
    }

    suspend fun computeTodayGlobalScreenTime(
        context: Context,
        repository: ShieldRepository,
        prefs: UserPreferences
    ): Long {
        val now = System.currentTimeMillis()
        val todayStart = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val elapsedToday = (now - todayStart).coerceAtLeast(0L)
        val todayStr = DateTimeUtils.getDayStartDateString(now, prefs.dayStartHour, prefs.dayStartMinute)
        val snapshot = UsagePackageFilter.getSnapshot(context)
        val excluded = UsagePackageFilter.buildExcludedPackages(
            context = context,
            excludedFromTracking = prefs.excludedFromTrackingPackages,
            privatePackages = prefs.privatePackages,
            snapshot = snapshot
        )

        if (hasUsageStatsPermission(context) && snapshot.isReady) {
            try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val detailed = fetchUsageForWindow(
                    usageStatsManager = usm,
                    windowStart = todayStart,
                    windowEnd = now,
                    includeHourly = false,
                    isLiveWindow = true,
                    isInteractiveAtEnd = powerManager?.isInteractive ?: AppStateHolder.isScreenOn.value
                )
                var sum = 0L
                for ((pkg, time) in detailed.appUsageMap) {
                    if (time > 0L && UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)) {
                        sum += time
                    }
                }
                val maxTotal = if (DevUsageOverrideStore.hasAnyAppOverride(todayStr)) 86_400_000L else elapsedToday
                return sum.coerceAtMost(maxTotal)
            } catch (_: Exception) {
            }
        }

        return try {
            val daily = repository.getDailyUsagesForDateSync(todayStr)
            val maxTotal = if (DevUsageOverrideStore.hasAnyAppOverride(todayStr)) 86_400_000L else elapsedToday
            (computeFilteredDailyTotal(daily, excluded, maxTotal) ?: 0L).coerceAtMost(maxTotal)
        } catch (_: Exception) {
            0L
        }
    }
}
