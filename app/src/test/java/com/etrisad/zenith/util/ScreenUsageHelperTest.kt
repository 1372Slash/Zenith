package com.etrisad.zenith.util

import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_ACTIVITY_DESTROYED
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_ACTIVITY_PAUSED
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_ACTIVITY_RESUMED
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_ACTIVITY_STOPPED
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_DEVICE_SHUTDOWN
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_DEVICE_STARTUP
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_KEYGUARD_HIDDEN
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_KEYGUARD_SHOWN
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_SCREEN_INTERACTIVE
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_SCREEN_NON_INTERACTIVE
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_USER_STOPPED
import com.etrisad.zenith.util.ScreenUsageHelper.EVENT_USER_UNLOCKED
import com.etrisad.zenith.util.ScreenUsageHelper.RawUsageEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScreenUsageHelperTest {

    private val zone: ZoneId = ZoneId.of("Asia/Dhaka") // UTC+6 (matches Issue #6 OP timezone)
    private val day0Start: Long = LocalDate.of(2026, 4, 10)
        .atStartOfDay(zone).toInstant().toEpochMilli()
    private val day1Start: Long = LocalDate.of(2026, 4, 11)
        .atStartOfDay(zone).toInstant().toEpochMilli()
    private val day2Start: Long = LocalDate.of(2026, 4, 12)
        .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun min(minutes: Long): Long = minutes * 60_000L

    @Test
    fun crossMidnightSession_splitsAccuratelyBetweenYesterdayAndToday() {
        val youtube = "com.google.android.youtube"
        // Opened YouTube at 11:45 PM on Day 0, watched continuously until 12:30 AM on Day 1
        val openAt = day1Start - min(15)
        val closeAt = day1Start + min(30)
        val events = listOf(
            RawUsageEvent("android", null, openAt - 1_000L, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(youtube, "WatchActivity", openAt, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(youtube, "WatchActivity", closeAt, EVENT_ACTIVITY_PAUSED),
            RawUsageEvent("android", null, closeAt + 1_000L, EVENT_SCREEN_NON_INTERACTIVE)
        )

        val yesterday = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day0Start,
            windowEnd = day1Start,
            zoneId = zone,
            includeHourly = true,
            isLiveWindow = false
        )
        assertEquals(min(15), yesterday.appUsageMap[youtube])
        assertEquals(min(15), yesterday.hourlyUsageMap[23]?.get(youtube))

        val today = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = day1Start + min(120),
            zoneId = zone,
            includeHourly = true,
            isLiveWindow = true,
            isInteractiveAtEnd = false
        )
        assertEquals(min(30), today.appUsageMap[youtube])
        assertEquals(min(30), today.hourlyUsageMap[0]?.get(youtube))
        assertEquals(min(30), today.totalGlobalUsage)
    }

    @Test
    fun overnightIdleSleep_withBackgroundWakeups_countsOnlyMorningAlarm() {
        val socialApp = "com.instagram.android"
        val clockApp = "com.google.android.deskclock"

        // User turns screen off at 10:00 PM on Day 0, sleeps 9 hours until 7:00 AM on Day 1.
        // At 03:00 AM a background activity event fires while screen is OFF.
        // At 07:00 AM screen turns ON for 1 minute to dismiss alarm, then turns OFF.
        val sleepAt = day1Start - min(120)
        val phantomBgResume = day1Start + min(180)
        val alarmWake = day1Start + min(420)
        val alarmDone = alarmWake + min(1)

        val events = listOf(
            RawUsageEvent(socialApp, "MainActivity", sleepAt - min(10), EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, sleepAt, EVENT_SCREEN_NON_INTERACTIVE),
            RawUsageEvent(socialApp, "BgActivity", phantomBgResume, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, alarmWake, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(clockApp, "AlarmActivity", alarmWake, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(clockApp, "AlarmActivity", alarmDone, EVENT_ACTIVITY_PAUSED),
            RawUsageEvent("android", null, alarmDone, EVENT_SCREEN_NON_INTERACTIVE)
        )

        val morning = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = day1Start + min(480),
            zoneId = zone,
            includeHourly = true,
            isLiveWindow = true,
            isInteractiveAtEnd = false
        )

        assertNull(morning.appUsageMap[socialApp])
        assertEquals(min(1), morning.appUsageMap[clockApp])
        assertEquals(min(1), morning.totalGlobalUsage)
    }

    @Test
    fun activityResumedSlightlyBeforeScreenInteractiveAndKeyguardHidden_tracksUnlockedTimeOnly() {
        val whatsapp = "com.whatsapp"
        val wakeTime = day1Start + min(60)
        val unlockTime = wakeTime + 3_000L // 3s on lockscreen before fingerprint unlock
        val leaveTime = unlockTime + min(10)

        val events = listOf(
            // System resumes top activity 45ms before SCREEN_INTERACTIVE while keyguard is shown
            RawUsageEvent("android", null, wakeTime - 100L, EVENT_KEYGUARD_SHOWN),
            RawUsageEvent(whatsapp, "Conversation", wakeTime - 45L, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, wakeTime, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent("android", null, unlockTime, EVENT_KEYGUARD_HIDDEN),
            RawUsageEvent("android", null, leaveTime, EVENT_SCREEN_NON_INTERACTIVE)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = leaveTime + min(5),
            zoneId = zone,
            includeHourly = false,
            isLiveWindow = false
        )

        assertEquals(min(10), res.appUsageMap[whatsapp])
    }

    @Test
    fun intraAppTrampolineActivityStop_doesNotCancelActiveMainActivitySession() {
        val app = "com.bilibili.app.in"
        val t0 = day1Start + min(120)
        val events = listOf(
            RawUsageEvent("android", null, t0, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(app, "SplashActivity", t0, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(app, "MainActivity", t0 + 400L, EVENT_ACTIVITY_RESUMED),
            // SplashActivity pauses and stops AFTER MainActivity is already resumed
            RawUsageEvent(app, "SplashActivity", t0 + 450L, EVENT_ACTIVITY_PAUSED),
            RawUsageEvent(app, "SplashActivity", t0 + 900L, EVENT_ACTIVITY_STOPPED),
            // User watches video for 25 minutes continuously without touching activities
            RawUsageEvent(app, "MainActivity", t0 + 400L + min(25), EVENT_ACTIVITY_PAUSED),
            RawUsageEvent("android", null, t0 + 400L + min(25), EVENT_SCREEN_NON_INTERACTIVE)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = day2Start,
            zoneId = zone,
            includeHourly = true,
            isLiveWindow = false
        )

        assertEquals(400L + min(25), res.appUsageMap[app])
    }

    @Test
    fun suddenBatteryDeathAndMorningStartup_doesNotBridgeAcrossPoweredOffHours() {
        val game = "com.supercell.clashofclans"
        val playStart = day0Start + min(22 * 60) // 10:00 PM
        val lastEventBeforeCrash = playStart + min(20) // 10:20 PM battery dies abruptly (no shutdown event)
        val morningBoot = day1Start + min(8 * 60) // 08:00 AM boot

        val events = listOf(
            RawUsageEvent("android", null, playStart, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(game, "GameApp", playStart, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(game, "BattleActivity", lastEventBeforeCrash, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, morningBoot, EVENT_DEVICE_STARTUP),
            RawUsageEvent("android", null, morningBoot + 5_000L, EVENT_SCREEN_INTERACTIVE)
        )

        val day0 = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day0Start,
            windowEnd = day1Start,
            zoneId = zone,
            isLiveWindow = false
        )
        val day1 = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = morningBoot + min(30),
            zoneId = zone,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )

        assertEquals(min(20), day0.appUsageMap[game])
        assertNull(day1.appUsageMap[game])
        assertEquals(0L, day1.totalGlobalUsage)
    }

    @Test
    fun oemWithoutKeyguardHiddenEvents_stillCountsUnlockedSession() {
        // Some ROMs report KEYGUARD_SHOWN but never KEYGUARD_HIDDEN; a stale "locked" flag must not
        // swallow the session that resumed just before SCREEN_INTERACTIVE.
        val telegram = "org.telegram.messenger"
        val wake = day1Start + min(300)
        val leave = wake + min(12)
        val events = listOf(
            RawUsageEvent("android", null, wake - min(60), EVENT_KEYGUARD_SHOWN),
            RawUsageEvent("android", null, wake - min(60), EVENT_SCREEN_NON_INTERACTIVE),
            RawUsageEvent(telegram, "Chat", wake - 40L, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, wake, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent("android", null, leave, EVENT_SCREEN_NON_INTERACTIVE)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = day2Start,
            zoneId = zone
        )

        assertEquals(min(12), res.appUsageMap[telegram])
    }

    @Test
    fun liveWindow_appStillInForeground_countsUpToNowNotLastEvent() {
        val youtube = "com.google.android.youtube"
        val start = day1Start + min(600)
        val now = start + min(45)
        val events = listOf(
            RawUsageEvent("android", null, start - 1_000L, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(youtube, "WatchActivity", start, EVENT_ACTIVITY_RESUMED)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = now,
            zoneId = zone,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )

        // A long uninterrupted video must not be truncated (old SESSION_TIMEOUT_MS bug)
        assertEquals(min(45), res.appUsageMap[youtube])
    }

    @Test
    fun excludedAndPrivatePackages_areOmittedFromGlobalTotalsAndDynamicRecalculation() {
        val visibleApp = "org.mozilla.firefox"
        val hiddenApp = "com.spotify.music"
        val privateApp = "com.private.vault"

        val t0 = day1Start + min(60)
        val events = listOf(
            RawUsageEvent("android", null, t0, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(visibleApp, "App", t0, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(visibleApp, "App", t0 + min(20), EVENT_ACTIVITY_PAUSED),
            RawUsageEvent(hiddenApp, "Music", t0 + min(20), EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(hiddenApp, "Music", t0 + min(50), EVENT_ACTIVITY_PAUSED),
            RawUsageEvent(privateApp, "Vault", t0 + min(50), EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(privateApp, "Vault", t0 + min(65), EVENT_ACTIVITY_PAUSED),
            RawUsageEvent("android", null, t0 + min(65), EVENT_SCREEN_NON_INTERACTIVE)
        )

        val result = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = day2Start,
            zoneId = zone,
            isPrivatePackage = { it == privateApp },
            isExcludedFromGlobalTotal = { it == hiddenApp }
        )

        assertNull(result.appUsageMap[privateApp])
        assertEquals(min(20), result.appUsageMap[visibleApp])
        assertEquals(min(30), result.appUsageMap[hiddenApp])
        // Global total must exclude hiddenApp (only visibleApp = 20m)
        assertEquals(min(20), result.totalGlobalUsage)

        // Stored DB entities recorded before user excluded hiddenApp:
        val storedEntities = listOf(
            DailyUsageEntity(date = "2026-04-11", packageName = visibleApp, usageTimeMillis = min(20), lastUpdated = t0),
            DailyUsageEntity(date = "2026-04-11", packageName = hiddenApp, usageTimeMillis = min(30), lastUpdated = t0),
            DailyUsageEntity(date = "2026-04-11", packageName = "TOTAL", usageTimeMillis = min(50), lastUpdated = t0)
        )
        val recomputed = ScreenUsageHelper.computeFilteredDailyTotal(
            entities = storedEntities,
            excludedPackages = setOf(hiddenApp)
        )
        assertEquals(min(20), recomputed)
    }

    @Test
    fun lockingPrivateSpaceFor8Hours_doesNotCreditLockedHoursAsScreenTime() {
        val privateApp = "com.example.privateapp"
        val start = day1Start + min(60) // 1:00 AM
        val lockAt = start + min(5) // 1:05 AM user locks Private Space without swiping app away
        val unlockAt = lockAt + min(8 * 60) // 9:05 AM user unlocks Private Space

        val events = listOf(
            RawUsageEvent("android", null, start - 1_000L, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(privateApp, "MainActivity", start, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, lockAt, EVENT_USER_STOPPED),
            RawUsageEvent("android", null, unlockAt, EVENT_USER_UNLOCKED)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = unlockAt + min(1),
            zoneId = zone,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )

        assertEquals(min(5), res.appUsageMap[privateApp])
        assertEquals(min(5), res.totalGlobalUsage)
    }

    @Test
    fun privateSpaceUnlockAfterMissedStopEvent_doesNotBridgeLockedGap() {
        val privateApp = "com.example.privateapp"
        val start = day1Start + min(60)
        val lastActive = start + min(3)
        val unlockAt = lastActive + min(8 * 60)

        val events = listOf(
            RawUsageEvent("android", null, start - 1_000L, EVENT_SCREEN_INTERACTIVE),
            RawUsageEvent(privateApp, "MainActivity", start, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent(privateApp, "DetailActivity", lastActive, EVENT_ACTIVITY_RESUMED),
            RawUsageEvent("android", null, unlockAt, EVENT_USER_UNLOCKED)
        )

        val res = ScreenUsageHelper.calculateUsageFromEvents(
            events = events,
            windowStart = day1Start,
            windowEnd = unlockAt + min(1),
            zoneId = zone,
            isLiveWindow = true,
            isInteractiveAtEnd = true
        )

        assertEquals(min(3), res.appUsageMap[privateApp])
        assertEquals(min(3), res.totalGlobalUsage)
    }
}
