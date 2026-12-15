package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeDiagnosticCollectorTest {

    private fun sampleSnapshot(): ScreenTimeDiagnosticSnapshot = ScreenTimeDiagnosticSnapshot(
        capturedAtMillis = 1_700_000_000_000L,
        capturedAtFormatted = "2026-04-11 08:30:00",
        appVersion = "1.6.6 (20)",
        buildFlavor = "full",
        ownPackageName = "com.etrisad.zenith",
        androidVersion = "Android 15 (SDK 35)",
        deviceInfo = "Xiaomi 23049PCD8G [HyperOS]",
        timezoneId = "Asia/Shanghai",
        utcOffset = "+08:00",
        localeTag = "zh-CN",
        narrowWeekdays = listOf("一", "二", "三", "四", "五", "六", "日"),
        hasUsagePermission = true,
        powerManagerInteractive = true,
        appStateScreenOn = true,
        accessibilityRunning = true,
        powerSaveMode = false,
        ignoringBatteryOptimizations = true,
        canScheduleExactAlarms = true,
        activeForegroundPkg = "com.google.android.youtube",
        dayStartLabel = "00:00",
        preferSystemHistory = true,
        smartRepairOnRefresh = false,
        performanceLevel = "BALANCED",
        cacheDurationMs = 60_000L,
        firstInstallFormatted = "2026-03-01 10:00:00",
        trackingOriginDate = "2026-04-04",
        lastSyncFormatted = "2026-04-11 08:25:00",
        lastSyncAgeMs = 300_000L,
        historyRebuiltV2 = true,
        workerStates = listOf("UsageSyncWorker=ENQUEUED(tries=0)"),
        launcherAppsCount = 85,
        defaultLauncherPkg = "com.miui.home",
        homePackagesCount = 1,
        imePackagesCount = 2,
        excludedCount = 1,
        privateCount = 2,
        activeShieldsCount = 3,
        activeGoalsCount = 1,
        activeSchedulesCount = 2,
        screenTimeTargetMinutes = 180,
        globalCurrentStreak = 5,
        globalBestStreak = 12,
        bedtimeSummary = "ON (22:30-06:30)",
        websiteTodayTotalMs = 5 * 60_000L,
        websiteTodayCount = 2,
        todayDate = "2026-04-11",
        elapsedTodayMs = 8 * 3_600_000L + 30 * 60_000L,
        liveGlobalMs = 45 * 60_000L,
        widgetComputedGlobalMs = 45 * 60_000L,
        dbTodayTotalMs = 44 * 60_000L,
        dbTodayAppSumFilteredMs = 44 * 60_000L,
        dbTodayHourlySumMs = 44 * 60_000L,
        excludedAppsLiveTotalMs = 10 * 60_000L,
        untrackableAppsLiveTotalMs = 2 * 60_000L,
        lastRawEventAgeMs = 15_000L,
        rawEventCounts = mapOf("RESUMED" to 12, "SCR_ON" to 4, "SCR_OFF" to 3),
        keyguardTracked = false,
        firstScreenEventType = "SCR_ON@07:00:01.000",
        hadRawEventsToday = true,
        systemBucketSummary = "todayBuckets=14 | yestBucketFallback=3h 0m 0s",
        hourlyBreakdownToday = listOf(
            HourlyComparisonRow(hour = 8, eventsMs = 30 * 60_000L, dbTotalMs = 30 * 60_000L, dbAppSumMs = 30 * 60_000L)
        ),
        topAppsToday = listOf(
            ScreenTimeAppComparison("com.google.android.youtube", 30 * 60_000L, 30 * 60_000L, 2, isTrackable = true, isExcluded = false),
            ScreenTimeAppComparison("com.spotify.music", 10 * 60_000L, 0L, 1, isTrackable = false, isExcluded = true)
        ),
        sevenDayHistory = listOf(
            ScreenTimeDayComparison("2026-04-11", true, 44 * 60_000L, 44 * 60_000L, 45 * 60_000L, 44 * 60_000L, true),
            ScreenTimeDayComparison("2026-04-10", false, 3 * 3_600_000L, 3 * 3_600_000L, 3 * 3_600_000L, 3 * 3_600_000L, true)
        ),
        midnightBoundaryEvents = listOf(
            RawEventPreview("23:58:10.000", "RESUMED", "com.google.android.youtube", "WatchActivity")
        ),
        recentRawEvents = listOf(
            RawEventPreview("08:29:50.123", "SCR_ON", "android", ""),
            RawEventPreview("08:29:50.200", "RESUMED", "<private>", ""),
            RawEventPreview("08:29:55.000", "RESUMED", "com.google.android.youtube", "WatchActivity")
        ),
        recentSyncLogs = listOf("08:25:00.000 D ZenithDB: USAGE_SYNC_DAY: date=2026-04-11"),
        recentGraphLogs = listOf("08:25:01.000 D GRAPH_APP_DETAIL: HISTORY: pkg=com.google.android.youtube"),
        warnings = listOf("ROM emitted KEYGUARD_SHOWN without KEYGUARD_HIDDEN (fallback guard active)")
    )

    @Test
    fun formatMs_formatsHoursMinutesAndSecondsCleanly() {
        assertEquals("0s", ScreenTimeDiagnosticCollector.formatMs(0L))
        assertEquals("45s", ScreenTimeDiagnosticCollector.formatMs(45_000L))
        assertEquals("12m 5s", ScreenTimeDiagnosticCollector.formatMs(12 * 60_000L + 5_000L))
        assertEquals("2h 3m 4s", ScreenTimeDiagnosticCollector.formatMs(2 * 3_600_000L + 3 * 60_000L + 4_000L))
    }

    @Test
    fun formatReport_unredactedIncludesAllSectionsAndPackageNames() {
        val report = sampleSnapshot().toCopyableReport(redactAppNames = false)
        assertTrue(report.contains("=== ZENITH USAGE DIAGNOSTICS ==="))
        assertTrue(report.contains("Weekdays(M-S): 一 二 三 四 五 六 日"))
        assertTrue(report.contains("08:00 | events=30m 0s | dbTotal=30m 0s"))
        assertTrue(report.contains("*2026-04-11 | events=45m 0s | db=44m 0s"))
        assertTrue(report.contains("com.google.android.youtube | live=30m 0s | db=30m 0s"))
        assertTrue(report.contains("WatchActivity"))
        assertTrue(report.contains("<private>"))
        assertTrue(report.contains("=== END DIAGNOSTICS ==="))
    }

    @Test
    fun formatReport_redactedMasksAllUserPackagesConsistentlyAcrossSections() {
        val report = sampleSnapshot().toCopyableReport(redactAppNames = true)
        assertTrue(report.contains("redactAppNames=true"))
        assertFalse("YouTube package must be redacted", report.contains("com.google.android.youtube"))
        assertFalse("Spotify package must be redacted", report.contains("com.spotify.music"))
        assertFalse("Activity class name must be redacted", report.contains("WatchActivity"))
        assertFalse("Launcher package must be redacted", report.contains("com.miui.home"))

        assertTrue(report.contains("App #1 | live=30m 0s | db=30m 0s"))
        assertTrue(report.contains("App #2 | live=10m 0s | db=0s"))
        assertTrue(report.contains("ForegroundApp=App #1"))
        assertTrue(report.contains("defaultHome=<launcher>"))
        assertTrue(report.contains("23:58:10.000 RESUMED App #1/Activity"))
        assertTrue(report.contains("pkg=App #1"))
        assertTrue(report.contains("<private>"))
    }
}
