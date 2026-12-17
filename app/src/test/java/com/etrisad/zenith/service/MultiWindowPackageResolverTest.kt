package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MultiWindowPackageResolverTest {

    private val launcher = "com.miui.home"
    private val blockedApp = "org.mozilla.fenix"
    private val allowedApp = "com.notes.app"

    @Test
    fun `split screen selects unfocused blocked pane over focused unblocked pane`() {
        val selected = MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = allowedApp,
            visiblePackages = listOf(allowedApp, blockedApp),
            isBlockingCandidate = { it == blockedApp }
        )
        assertEquals(blockedApp, selected)
    }

    @Test
    fun `floating window selects blocked app sitting above focused launcher`() {
        val selected = MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = launcher,
            visiblePackages = listOf(launcher, blockedApp),
            isBlockingCandidate = { it == blockedApp }
        )
        assertEquals(blockedApp, selected)
    }

    @Test
    fun `when no visible window is blocked returns focused package`() {
        val selected = MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = allowedApp,
            visiblePackages = listOf(allowedApp, blockedApp),
            isBlockingCandidate = { false }
        )
        assertEquals(allowedApp, selected)
    }

    @Test
    fun `target still visible recognizes direct and website packages`() {
        assertTrue(
            MultiWindowPackageResolver.isTargetStillVisible(
                targetPackage = blockedApp,
                visiblePackages = listOf(allowedApp, blockedApp)
            )
        )
        assertFalse(
            MultiWindowPackageResolver.isTargetStillVisible(
                targetPackage = blockedApp,
                visiblePackages = listOf(allowedApp)
            )
        )
        assertTrue(
            MultiWindowPackageResolver.isTargetStillVisible(
                targetPackage = "zenith-web:github.com",
                visiblePackages = listOf(allowedApp, blockedApp),
                lastBrowserPackage = blockedApp
            )
        )
    }

    @Test
    fun `parsed schedule active window handles daytime and overnight block or allow modes`() {
        val daytimeBlock = ParsedSchedule(
            id = 1L,
            startMinutes = 9 * 60,
            endMinutes = 17 * 60,
            mode = ScheduleMode.BLOCK,
            packageNames = setOf(blockedApp),
            activeDays = setOf(Calendar.MONDAY)
        )
        val overnightAllow = ParsedSchedule(
            id = 2L,
            startMinutes = 22 * 60,
            endMinutes = 6 * 60,
            mode = ScheduleMode.ALLOW,
            packageNames = setOf(allowedApp),
            activeDays = setOf(Calendar.MONDAY)
        )

        assertTrue(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = blockedApp,
                schedules = listOf(daytimeBlock),
                dayOfWeek = Calendar.MONDAY,
                minuteOfDay = 10 * 60
            )
        )
        assertFalse(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = blockedApp,
                schedules = listOf(daytimeBlock),
                dayOfWeek = Calendar.MONDAY,
                minuteOfDay = 18 * 60
            )
        )
        // Tuesday 02:00 falls inside Monday's 22:00-06:00 overnight ALLOW schedule
        assertTrue(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = blockedApp,
                schedules = listOf(overnightAllow),
                dayOfWeek = Calendar.TUESDAY,
                minuteOfDay = 2 * 60
            )
        )
        assertFalse(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = allowedApp,
                schedules = listOf(overnightAllow),
                dayOfWeek = Calendar.TUESDAY,
                minuteOfDay = 2 * 60
            )
        )
    }

    @Test
    fun `foreground tracker exposes both apps in multi-resume split screen`() {
        val tracker = ForegroundAppTracker(isLauncherPackage = { it == launcher })
        val active = tracker.processEventsAll(
            events = listOf(
                ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_000L),
                ForegroundAppTracker.EventRecord(allowedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_100L)
            ),
            now = 1_100L
        )
        assertEquals(listOf(allowedApp, blockedApp), active)
    }

    @Test
    fun `foreground tracker detects floating window left visible over launcher without stop`() {
        val tracker = ForegroundAppTracker(isLauncherPackage = { it == launcher })
        val events = listOf(
            ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_000L),
            ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_PAUSED, 1_200L),
            ForegroundAppTracker.EventRecord(launcher, "Home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_250L)
        )
        // Immediately during transition (< 600ms), paused app is not falsely treated as multi-window yet
        assertEquals(listOf(launcher), tracker.processEventsAll(events, now = 1_300L))
        // Once settled without ACTIVITY_STOPPED, the floating window is still reported as active
        assertEquals(
            listOf(launcher, blockedApp),
            tracker.activePackages(now = 1_200L + ForegroundAppTracker.MULTI_WINDOW_VISIBLE_SETTLE_MS)
        )
    }

    @Test
    fun `foreground tracker drops app once stopped on normal home transition`() {
        val tracker = ForegroundAppTracker(isLauncherPackage = { it == launcher })
        val active = tracker.processEventsAll(
            events = listOf(
                ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_000L),
                ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_PAUSED, 1_200L),
                ForegroundAppTracker.EventRecord(launcher, "Home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED, 1_250L),
                ForegroundAppTracker.EventRecord(blockedApp, "Main", ForegroundAppTracker.EVENT_ACTIVITY_STOPPED, 1_400L)
            ),
            now = 3_000L
        )
        assertEquals(listOf(launcher), active)
    }
}
