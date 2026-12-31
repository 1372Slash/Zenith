package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class ExperimentalScreenUsageEngineTest {

    private val base = 1_700_000_000_000L
    private val windowStart = base
    private val windowEnd = base + 6 * 3_600_000L

    private fun ev(pkg: String, type: Int, offsetMs: Long, cls: String? = "MainActivity") =
        ScreenUsageHelper.RawUsageEvent(
            packageName = pkg,
            className = cls,
            timeStamp = base + offsetMs,
            eventType = type
        )

    @Test
    fun wellbeingStyle_pairsResumedToStopped_acrossTransparentDialogPause() {
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 25_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 28_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 70_000L)
        )

        val result = ExperimentalScreenUsageEngine.calculateWellbeingStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(60_000L, result.appUsageMap["com.app.a"])
        assertEquals(60_000L, result.totalGlobalUsage)
    }

    @Test
    fun wellbeingStyle_capsRunawaySessionOver3HoursTo30Seconds() {
        val fourHours = 4 * 3_600_000L
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 10_000L + fourHours)
        )

        val result = ExperimentalScreenUsageEngine.calculateWellbeingStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(60_000L, result.appUsageMap["com.app.a"])
    }

    @Test
    fun wellbeingStyle_filtersSpuriousEventsBetweenShutdownAndStartup() {
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("android", ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN, 100_000L, cls = null),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 200_000L),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 300_000L),
            ev("android", ScreenUsageHelper.EVENT_DEVICE_STARTUP, 400_000L, cls = null),
            ev("com.app.c", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 500_000L),
            ev("com.app.c", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 550_000L)
        )

        val result = ExperimentalScreenUsageEngine.calculateWellbeingStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(30_000L, result.appUsageMap["com.app.a"])
        assertEquals(null, result.appUsageMap["com.app.b"])
        assertEquals(50_000L, result.appUsageMap["com.app.c"])
        assertEquals(80_000L, result.totalGlobalUsage)
    }

    @Test
    fun wellbeingStyle_mergesOverlappingSplitScreenForGlobalTotal() {
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 40_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 70_000L),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 100_000L)
        )

        val result = ExperimentalScreenUsageEngine.calculateWellbeingStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(60_000L, result.appUsageMap["com.app.a"])
        assertEquals(60_000L, result.appUsageMap["com.app.b"])
        assertEquals(90_000L, result.totalGlobalUsage)
    }

    @Test
    fun stayFreeStyle_bridges3SecondMicroGapWithinSamePackage() {
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 40_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 42_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 70_000L)
        )

        val result = ExperimentalScreenUsageEngine.calculateStayFreeStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(60_000L, result.appUsageMap["com.app.a"])
        assertEquals(1, result.sessionCounts["com.app.a"])
    }

    @Test
    fun stayFreeStyle_splitsGapOver3Seconds_andFiltersSub1SecondNoise() {
        val events = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 10_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 30_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 35_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 55_000L),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 60_000L),
            ev("com.app.b", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 60_500L)
        )

        val result = ExperimentalScreenUsageEngine.calculateStayFreeStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(40_000L, result.appUsageMap["com.app.a"])
        assertEquals(2, result.sessionCounts["com.app.a"])
        assertEquals(null, result.appUsageMap["com.app.b"])
    }

    @Test
    fun stayFreeStyle_respects2HourLiveSessionCap() {
        val liveEnd = base + 3 * 3_600_000L
        val recentEvents = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, liveEnd - base - 1_800_000L)
        )
        val recentResult = ExperimentalScreenUsageEngine.calculateStayFreeStyle(
            events = recentEvents,
            windowStart = windowStart,
            windowEnd = liveEnd,
            zoneId = ZoneOffset.UTC,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )
        assertEquals(1_800_000L, recentResult.appUsageMap["com.app.a"])

        val staleEvents = listOf(
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, liveEnd - base - 9_000_000L)
        )
        val staleResult = ExperimentalScreenUsageEngine.calculateStayFreeStyle(
            events = staleEvents,
            windowStart = windowStart,
            windowEnd = liveEnd,
            zoneId = ZoneOffset.UTC,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )
        assertEquals(null, staleResult.appUsageMap["com.app.a"])
    }

    @Test
    fun bothExperimentalEngines_ignoreMissingScreenInteractiveEventOnOemRoms() {
        val events = listOf(
            ev("android", ScreenUsageHelper.EVENT_SCREEN_NON_INTERACTIVE, 1_000L, cls = null),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_RESUMED, 60_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_PAUSED, 120_000L),
            ev("com.app.a", ScreenUsageHelper.EVENT_ACTIVITY_STOPPED, 120_000L)
        )

        val dwb = ExperimentalScreenUsageEngine.calculateWellbeingStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )
        val sf = ExperimentalScreenUsageEngine.calculateStayFreeStyle(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(60_000L, dwb.appUsageMap["com.app.a"])
        assertEquals(60_000L, sf.appUsageMap["com.app.a"])
    }
}
