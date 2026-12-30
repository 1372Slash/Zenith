package com.etrisad.zenith.util

import com.etrisad.zenith.data.preferences.PomodoroPrefs
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroCountUpTest {

    @Test
    fun isPomodoroRunningSupportsBothModes() {
        val now = 1_000_000L
        val countdownActive = UserPreferences(
            pomodoro = PomodoroPrefs(
                enabled = true,
                timerMode = PomodoroTimerMode.COUNTDOWN,
                sessionEndTimestamp = now + 60_000L
            )
        )
        assertTrue(countdownActive.isPomodoroRunning(now))
        assertFalse(
            countdownActive.copy(
                pomodoro = countdownActive.pomodoro.copy(sessionEndTimestamp = now - 1L)
            ).isPomodoroRunning(now)
        )

        val countUpActive = UserPreferences(
            pomodoro = PomodoroPrefs(
                enabled = true,
                timerMode = PomodoroTimerMode.COUNT_UP,
                sessionStartTimestamp = now - 10_000L,
                sessionEndTimestamp = 0L
            )
        )
        assertTrue(countUpActive.isPomodoroRunning(now))
        assertFalse(
            countUpActive.copy(
                pomodoro = countUpActive.pomodoro.copy(sessionStartTimestamp = 0L)
            ).isPomodoroRunning(now)
        )
        assertFalse(
            countUpActive.copy(
                pomodoro = countUpActive.pomodoro.copy(enabled = false)
            ).isPomodoroRunning(now)
        )
    }

    @Test
    fun persistedPausedDetectionIgnoresTemporaryUnlock() {
        val now = 1_000_000L
        val running = UserPreferences(
            pomodoro = PomodoroPrefs(
                enabled = true,
                timerMode = PomodoroTimerMode.COUNT_UP,
                sessionStartTimestamp = now - 30_000L,
                pausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE,
                breakEndTimestamp = 0L
            )
        )
        assertFalse(running.isPomodoroCountUpPersistedPaused())

        val paused = running.copy(
            pomodoro = running.pomodoro.copy(pausedElapsedMillis = 30_000L)
        )
        assertTrue(paused.isPomodoroCountUpPersistedPaused())

        val tempUnlock = paused.copy(
            pomodoro = paused.pomodoro.copy(breakEndTimestamp = now + 300_000L)
        )
        assertFalse(tempUnlock.isPomodoroCountUpPersistedPaused())
    }

    @Test
    fun computeElapsedHandlesPauseResumeAndTemporaryUnlock() {
        val start = 10_000L
        val unlockAt = 130_000L
        val elapsedBeforeUnlock = unlockAt - start
        val unlockDuration = PomodoroCountUp.PUZZLE_UNLOCK_MILLIS
        val breakEnd = unlockAt + unlockDuration
        val shiftedStart = breakEnd - elapsedBeforeUnlock

        assertEquals(
            elapsedBeforeUnlock,
            PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = shiftedStart,
                pausedElapsedMillis = elapsedBeforeUnlock,
                breakEndTimestamp = breakEnd,
                now = unlockAt + 60_000L,
                isPaused = false
            )
        )

        assertEquals(
            elapsedBeforeUnlock,
            PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = shiftedStart,
                pausedElapsedMillis = elapsedBeforeUnlock,
                breakEndTimestamp = breakEnd,
                now = breakEnd,
                isPaused = false
            )
        )

        assertEquals(
            elapsedBeforeUnlock + 45_000L,
            PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = shiftedStart,
                pausedElapsedMillis = elapsedBeforeUnlock,
                breakEndTimestamp = breakEnd,
                now = breakEnd + 45_000L,
                isPaused = false
            )
        )

        assertEquals(
            90_000L,
            PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = start,
                pausedElapsedMillis = 90_000L,
                breakEndTimestamp = 0L,
                now = start + 500_000L,
                isPaused = true
            )
        )
    }

    @Test
    fun saveThresholdAndEightHourCapEnforced() {
        assertFalse(PomodoroCountUp.shouldSave(0L))
        assertFalse(PomodoroCountUp.shouldSave(59_999L))
        assertTrue(PomodoroCountUp.shouldSave(60_000L))
        assertTrue(PomodoroCountUp.shouldSave(300_000L))

        val nineHours = 9L * 60L * 60L * 1000L
        assertTrue(PomodoroCountUp.isAtOrOverCap(nineHours))
        assertEquals(PomodoroCountUp.MAX_SESSION_DURATION_MILLIS, PomodoroCountUp.cappedDurationMillis(nineHours))
        assertFalse(PomodoroCountUp.isAtOrOverCap(PomodoroCountUp.MAX_SESSION_DURATION_MILLIS - 1L))
    }

    @Test
    fun ringProgressCyclesEverySixtyMinutes() {
        assertEquals(0f, PomodoroCountUp.ringProgress(0L), 0.0001f)
        assertEquals(0.5f, PomodoroCountUp.ringProgress(30L * 60L * 1000L), 0.0001f)
        assertEquals(1f, PomodoroCountUp.ringProgress(60L * 60L * 1000L), 0.0001f)
        assertEquals(0.5f, PomodoroCountUp.ringProgress(90L * 60L * 1000L), 0.0001f)
    }

    @Test
    fun formattingSwitchesCleanlyAtOneHour() {
        assertEquals("0m 0s", PomodoroCountUp.formatDuration(0L))
        assertEquals("12m 34s", PomodoroCountUp.formatDuration((12 * 60 + 34) * 1000L))
        assertEquals("1h 2m 5s", PomodoroCountUp.formatDuration((3600 + 2 * 60 + 5) * 1000L))

        assertEquals("00:00", PomodoroCountUp.formatClock(0L))
        assertEquals("12:34", PomodoroCountUp.formatClock((12 * 60 + 34) * 1000L))
        assertEquals("01:02:05", PomodoroCountUp.formatClock((3600 + 2 * 60 + 5) * 1000L))
    }
}
