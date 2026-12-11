package com.etrisad.zenith.service

import com.etrisad.zenith.service.ForegroundAppTracker.Companion.EVENT_ACTIVITY_PAUSED
import com.etrisad.zenith.service.ForegroundAppTracker.Companion.EVENT_ACTIVITY_RESUMED
import com.etrisad.zenith.service.ForegroundAppTracker.Companion.EVENT_ACTIVITY_STOPPED
import com.etrisad.zenith.service.ForegroundAppTracker.EventRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundAppTrackerTest {

    private fun tracker(ignored: Set<String> = emptySet()) = ForegroundAppTracker(
        isLauncherPackage = { it == LAUNCHER },
        isIgnoredPackage = { it in ignored }
    )

    @Test
    fun `cancelled recents swipe where blocked app stayed resumed recovers blocked app`() {
        val tracker = tracker()

        val initial = tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L)
            )
        )
        assertEquals(CALC, initial)

        // User swipes up briefly into recents and swipes right back down;
        // Quickstep resumes and then pauses/stops launcher without re-resuming Calculator.
        val afterCancelledSwipe = tracker.processEvents(
            listOf(
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_RESUMED, 2_000L),
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_PAUSED, 2_150L),
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_STOPPED, 2_180L)
            )
        )
        assertEquals(CALC, afterCancelledSwipe)
    }

    @Test
    fun `cancelled recents swipe where blocked app paused without stopping recovers blocked app`() {
        val tracker = tracker()

        tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L)
            )
        )

        // Mid-swipe: Calculator paused (not stopped), Launcher briefly resumed
        val midSwipe = tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_PAUSED, 2_000L),
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_RESUMED, 2_010L)
            )
        )
        assertEquals(LAUNCHER, midSwipe)

        // User swipes back down: Launcher pauses/stops, no trailing Calculator RESUMED
        val afterSwipeDown = tracker.processEvents(
            listOf(
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_PAUSED, 2_150L),
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_STOPPED, 2_180L)
            )
        )
        assertEquals(CALC, afterSwipeDown)
    }

    @Test
    fun `genuine home navigation stays on launcher and does not falsely revert to stopped app`() {
        val tracker = tracker()

        tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L),
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_PAUSED, 2_000L),
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_RESUMED, 2_010L),
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_STOPPED, 2_200L)
            )
        )
        assertEquals(LAUNCHER, tracker.currentForeground())

        // Even if launcher later pauses (e.g. notification shade / lock screen),
        // Calculator was stopped so it must NOT be resurrected as foreground.
        val afterLauncherPause = tracker.processEvents(
            listOf(
                EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_PAUSED, 5_000L)
            )
        )
        assertEquals(LAUNCHER, afterLauncherPause)
    }

    @Test
    fun `switching to another user app reports the new app`() {
        val tracker = tracker()

        val result = tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L),
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_PAUSED, 2_000L),
                EventRecord(BROWSER, BROWSER_MAIN, EVENT_ACTIVITY_RESUMED, 2_020L),
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_STOPPED, 2_100L)
            )
        )
        assertEquals(BROWSER, result)
    }

    @Test
    fun `replayed overlap events are deduplicated cleanly`() {
        val tracker = tracker()
        val batch1 = listOf(
            EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L),
            EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_RESUMED, 2_000L)
        )
        assertEquals(LAUNCHER, tracker.processEvents(batch1))

        // Overlap query replays 2_000L launcher resume plus the new 2_150L launcher pause
        val batch2 = listOf(
            EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_RESUMED, 2_000L),
            EventRecord(LAUNCHER, LAUNCHER_MAIN, EVENT_ACTIVITY_PAUSED, 2_150L)
        )
        assertEquals(CALC, tracker.processEvents(batch2))
    }

    @Test
    fun `transient windows and ignored packages do not override foreground`() {
        val tracker = tracker(ignored = setOf(ZENITH))

        val result = tracker.processEvents(
            listOf(
                EventRecord(CALC, CALC_MAIN, EVENT_ACTIVITY_RESUMED, 1_000L),
                EventRecord(ZENITH, "MainActivity", EVENT_ACTIVITY_RESUMED, 1_100L),
                EventRecord(BROWSER, "NotificationPopup", EVENT_ACTIVITY_RESUMED, 1_200L),
                EventRecord(BROWSER, "CustomToast", EVENT_ACTIVITY_RESUMED, 1_300L)
            )
        )
        assertEquals(CALC, result)

        tracker.reset()
        assertNull(tracker.currentForeground())
    }

    companion object {
        private const val CALC = "com.google.android.calculator"
        private const val CALC_MAIN = "com.android.calculator2.Calculator"
        private const val LAUNCHER = "com.google.android.apps.nexuslauncher"
        private const val LAUNCHER_MAIN = "com.google.android.apps.nexuslauncher.NexusLauncherActivity"
        private const val BROWSER = "com.android.chrome"
        private const val BROWSER_MAIN = "org.chromium.chrome.browser.ChromeTabbedActivity"
        private const val ZENITH = "com.etrisad.zenith"
    }
}
