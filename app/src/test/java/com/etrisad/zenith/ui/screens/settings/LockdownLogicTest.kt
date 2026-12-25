package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.isLockdownWindowActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Calendar

class LockdownLogicTest {

    private val allDays = setOf(1, 2, 3, 4, 5, 6, 7)

    private fun calendarAt(dayOfWeek: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.WEEK_OF_YEAR, 10)
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun equalStartAndEndTimesNeverActivateLockdown() {
        val prefs = UserPreferences(
            lockdownEnabled = true,
            lockdownStartTime = "07:00",
            lockdownEndTime = "07:00",
            lockdownDays = allDays
        )
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 0, 0)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 6, 59)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 7, 0)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 10, 37)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 23, 59)))
    }

    @Test
    fun disabledLockdownIsNeverActive() {
        val prefs = UserPreferences(
            lockdownEnabled = false,
            lockdownStartTime = "09:00",
            lockdownEndTime = "17:00",
            lockdownDays = allDays
        )
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.WEDNESDAY, 12, 0)))
    }

    @Test
    fun emptyRepeatDaysNeverActivatesLockdown() {
        val prefs = UserPreferences(
            lockdownEnabled = true,
            lockdownStartTime = "09:00",
            lockdownEndTime = "17:00",
            lockdownDays = emptySet()
        )
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.WEDNESDAY, 12, 0)))
    }

    @Test
    fun sameDayWindowRespectsBoundariesAndDays() {
        val prefs = UserPreferences(
            lockdownEnabled = true,
            lockdownStartTime = "09:00",
            lockdownEndTime = "17:00",
            lockdownDays = setOf(Calendar.MONDAY)
        )
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 8, 59)))
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 9, 0)))
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 16, 59)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 17, 0)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 12, 0)))
    }

    @Test
    fun overnightWindowChecksTodayBeforeMidnightAndYesterdayAfterMidnight() {
        val prefs = UserPreferences(
            lockdownEnabled = true,
            lockdownStartTime = "22:00",
            lockdownEndTime = "07:00",
            lockdownDays = setOf(Calendar.MONDAY)
        )
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 21, 59)))
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 22, 0)))
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.MONDAY, 23, 59)))
        // Early Tuesday morning belongs to Monday's overnight window
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 0, 0)))
        assertTrue(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 6, 59)))
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 7, 0)))
        // Tuesday night is not selected
        assertFalse(prefs.isInLockdownAt(calendarAt(Calendar.TUESDAY, 22, 30)))
    }

    @Test
    fun statusForEqualStartAndEndTimesIsInactiveWithPrompt() {
        val status = computeLockdownStatus(
            startTime = LocalTime.of(7, 0),
            endTime = LocalTime.of(7, 0),
            currentTime = LocalTime.of(10, 37),
            todayCalDay = Calendar.TUESDAY,
            yesterdayCalDay = Calendar.MONDAY,
            selectedDays = allDays
        )
        assertFalse(status.isLockdown)
        assertEquals("Set different times", status.label)
        assertEquals("--", status.remainingText)
        assertEquals(0f, status.progress, 0.0001f)
    }

    @Test
    fun statusForEmptyDaysIsInactiveWithPrompt() {
        val status = computeLockdownStatus(
            startTime = LocalTime.of(22, 0),
            endTime = LocalTime.of(7, 0),
            currentTime = LocalTime.of(23, 0),
            todayCalDay = Calendar.TUESDAY,
            yesterdayCalDay = Calendar.MONDAY,
            selectedDays = emptySet()
        )
        assertFalse(status.isLockdown)
        assertEquals("No repeat days set", status.label)
        assertEquals("--", status.remainingText)
        assertEquals(0f, status.progress, 0.0001f)
    }

    @Test
    fun statusAtExactStartMinuteMatchesActiveWindow() {
        val status = computeLockdownStatus(
            startTime = LocalTime.of(22, 0),
            endTime = LocalTime.of(7, 0),
            currentTime = LocalTime.of(22, 0),
            todayCalDay = Calendar.MONDAY,
            yesterdayCalDay = Calendar.SUNDAY,
            selectedDays = allDays
        )
        assertTrue(status.isLockdown)
        assertEquals("Lockdown ends in", status.label)
        assertEquals("9h 0m", status.remainingText)
        assertEquals(0f, status.progress, 0.0001f)
    }

    @Test
    fun statusDuringOvernightAfterMidnightCalculatesRemainingCorrectly() {
        val status = computeLockdownStatus(
            startTime = LocalTime.of(22, 0),
            endTime = LocalTime.of(7, 0),
            currentTime = LocalTime.of(1, 0),
            todayCalDay = Calendar.TUESDAY,
            yesterdayCalDay = Calendar.MONDAY,
            selectedDays = setOf(Calendar.MONDAY)
        )
        assertTrue(status.isLockdown)
        assertEquals("Lockdown ends in", status.label)
        assertEquals("6h 0m", status.remainingText)
        assertEquals(180f / 540f, status.progress, 0.001f)
    }

    @Test
    fun statusWhenNextWindowIsMultipleDaysAwayShowsDaysAndHours() {
        val status = computeLockdownStatus(
            startTime = LocalTime.of(22, 0),
            endTime = LocalTime.of(7, 0),
            currentTime = LocalTime.of(10, 0),
            todayCalDay = Calendar.TUESDAY,
            yesterdayCalDay = Calendar.MONDAY,
            selectedDays = setOf(Calendar.FRIDAY)
        )
        assertFalse(status.isLockdown)
        assertEquals("Lockdown starts in", status.label)
        assertEquals("3d 12h", status.remainingText)
        assertEquals(0f, status.progress, 0.0001f)
    }

    @Test
    fun isLockdownWindowActiveRejectsZeroLengthDirectly() {
        assertFalse(
            isLockdownWindowActive(
                startMinutes = 420,
                endMinutes = 420,
                nowMinutes = 420,
                dayOfWeek = Calendar.WEDNESDAY,
                yesterdayDayOfWeek = Calendar.TUESDAY,
                lockdownDays = allDays
            )
        )
    }
}
