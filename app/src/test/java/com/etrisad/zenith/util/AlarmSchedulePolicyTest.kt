package com.etrisad.zenith.util

import com.etrisad.zenith.data.model.AlarmItem
import com.etrisad.zenith.data.model.NeuroWakeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AlarmSchedulePolicyTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val weekdays = setOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY
    )

    private fun calMs(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        return Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun weekdayAlarm(hour: Int = 7, minute: Int = 0, id: Long = 101L) =
        AlarmItem(
            id = id,
            hour = hour,
            minute = minute,
            enabled = true,
            days = weekdays
        )

    @Test
    fun weekdayAlarmDoesNotTriggerWatchdogOnSaturdayOrSunday() {
        val alarm = weekdayAlarm(7, 0)
        // 2026-12-19 is Saturday, 2026-12-20 is Sunday (exact weekend from Issue #145)
        val saturdayMorning = calMs(2026, Calendar.DECEMBER, 19, 7, 5)
        val sundayMorning = calMs(2026, Calendar.DECEMBER, 20, 7, 5)

        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm,
                nowMillis = saturdayMorning,
                lastHandledAtMs = 0L,
                timeZone = utc
            )
        )
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm,
                nowMillis = sundayMorning,
                lastHandledAtMs = 0L,
                timeZone = utc
            )
        )
    }

    @Test
    fun weekdayAlarmTriggersWatchdogOnMondayWithinWindowWhenUnhandled() {
        val alarm = weekdayAlarm(7, 0)
        // 2026-12-21 is Monday
        val mondayWithinWindow = calMs(2026, Calendar.DECEMBER, 21, 7, 6)

        assertTrue(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm,
                nowMillis = mondayWithinWindow,
                lastHandledAtMs = 0L,
                timeZone = utc
            )
        )
    }

    @Test
    fun watchdogRespectsTimeWindowAndHandledAndFutureScheduleGuards() {
        val alarm = weekdayAlarm(7, 0)
        val mondayBefore = calMs(2026, Calendar.DECEMBER, 21, 6, 59)
        val mondayAfterWindow = calMs(2026, Calendar.DECEMBER, 21, 7, 16)
        val mondayWithinWindow = calMs(2026, Calendar.DECEMBER, 21, 7, 6)
        val mondayFiredAtSeven = calMs(2026, Calendar.DECEMBER, 21, 7, 0, 2)
        val tuesdaySeven = calMs(2026, Calendar.DECEMBER, 22, 7, 0)

        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm, nowMillis = mondayBefore, lastHandledAtMs = 0L, timeZone = utc
            )
        )
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm, nowMillis = mondayAfterWindow, lastHandledAtMs = 0L, timeZone = utc
            )
        )
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm, nowMillis = mondayWithinWindow, lastHandledAtMs = mondayFiredAtSeven, timeZone = utc
            )
        )
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm,
                nowMillis = mondayWithinWindow,
                lastHandledAtMs = 0L,
                scheduledTriggerAtMs = tuesdaySeven,
                timeZone = utc
            )
        )
    }

    @Test
    fun watchdogDoesNotFireOnceTomorrowAlarmCreatedAfterClockTime() {
        val onceAlarm = AlarmItem(id = 202L, hour = 7, minute = 0, enabled = true, days = emptySet())
        val mondayAt705 = calMs(2026, Calendar.DECEMBER, 21, 7, 5)
        val tuesdayAt700 = calMs(2026, Calendar.DECEMBER, 22, 7, 0)

        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = onceAlarm,
                nowMillis = mondayAt705,
                lastHandledAtMs = 0L,
                scheduledTriggerAtMs = tuesdayAt700,
                timeZone = utc
            )
        )
    }

    @Test
    fun calculateNextTriggerSkipsWeekendForWeekdayAlarm() {
        // Friday 2026-12-18 at 07:05 -> next weekday is Monday 2026-12-21 07:00
        val fridayAfter = calMs(2026, Calendar.DECEMBER, 18, 7, 5)
        val expectedMonday = calMs(2026, Calendar.DECEMBER, 21, 7, 0)
        assertEquals(
            expectedMonday,
            AlarmSchedulePolicy.calculateNextTriggerMillis("07:00", weekdays, 0, fridayAfter, utc)
        )

        // Saturday 2026-12-19 at 06:00 (before alarm clock time!) -> still Monday 2026-12-21 07:00
        val saturdayBefore = calMs(2026, Calendar.DECEMBER, 19, 6, 0)
        assertEquals(
            expectedMonday,
            AlarmSchedulePolicy.calculateNextTriggerMillis("07:00", weekdays, 0, saturdayBefore, utc)
        )
    }

    @Test
    fun calculateNextTriggerHandlesSameDayAndOneTimeAndInvalidInputs() {
        val mondayBefore = calMs(2026, Calendar.DECEMBER, 21, 6, 30)
        assertEquals(
            calMs(2026, Calendar.DECEMBER, 21, 7, 0),
            AlarmSchedulePolicy.calculateNextTriggerMillis("07:00", weekdays, 0, mondayBefore, utc)
        )

        val mondayAfter = calMs(2026, Calendar.DECEMBER, 21, 7, 1)
        assertEquals(
            calMs(2026, Calendar.DECEMBER, 22, 7, 0),
            AlarmSchedulePolicy.calculateNextTriggerMillis("07:00", emptySet(), 0, mondayAfter, utc)
        )

        assertNull(AlarmSchedulePolicy.calculateNextTriggerMillis("bad", weekdays, 0, mondayBefore, utc))
        assertNull(AlarmSchedulePolicy.calculateNextTriggerMillis("07:00", setOf(99), 0, mondayBefore, utc))
        assertNotNull(AlarmSchedulePolicy.calculateNextTriggerMillis("23:59", emptySet(), 45, mondayBefore, utc))
    }

    @Test
    fun evaluateFireAlarmBlocksOffDaysAndDisabledAndStaleIntents() {
        val alarm = weekdayAlarm(7, 0, id = 101L)
        val saturdaySeven = calMs(2026, Calendar.DECEMBER, 19, 7, 0)
        val mondaySeven = calMs(2026, Calendar.DECEMBER, 21, 7, 0)

        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE,
            AlarmSchedulePolicy.evaluateFireAlarm(true, alarm, "07:00", 101L, saturdaySeven, utc)
        )
        assertEquals(
            AlarmSchedulePolicy.FireDecision.FIRE,
            AlarmSchedulePolicy.evaluateFireAlarm(true, alarm, "07:00", 101L, mondaySeven, utc)
        )
        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateFireAlarm(false, alarm, "07:00", 101L, mondaySeven, utc)
        )
        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateFireAlarm(true, alarm.copy(enabled = false), "07:00", 101L, mondaySeven, utc)
        )
        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateFireAlarm(true, null, "07:00", 101L, mondaySeven, utc)
        )
        // Alarm was edited to 07:30, stale 07:00 PendingIntent with same ID fires
        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateFireAlarm(true, alarm.copy(minute = 30), "07:00", 101L, mondaySeven, utc)
        )
    }

    @Test
    fun evaluateFireAlarmAllowsEarlyMidnightDeliveryForActiveDay() {
        val mondayMidnight = weekdayAlarm(0, 0, id = 102L)
        // Sunday 2026-12-20 23:59:58 delivering a Monday 00:00 alarm 2s early
        val sundayJustBeforeMidnight = calMs(2026, Calendar.DECEMBER, 20, 23, 59, 58)
        assertEquals(
            AlarmSchedulePolicy.FireDecision.FIRE,
            AlarmSchedulePolicy.evaluateFireAlarm(true, mondayMidnight, "00:00", 102L, sundayJustBeforeMidnight, utc)
        )
    }

    @Test
    fun evaluatePreWakePrimerRespectsTargetAlarmDayAcrossMidnight() {
        val mondayEarlyWithPrimer = weekdayAlarm(0, 5, id = 103L).copy(
            neuroWakeConfig = NeuroWakeConfig(enabled = true, preWakePrimerMinutes = 10)
        )
        // Sunday 2026-12-20 23:55 -> 10 min later is Monday 00:05 (active!)
        val sunday2355 = calMs(2026, Calendar.DECEMBER, 20, 23, 55)
        assertEquals(
            AlarmSchedulePolicy.FireDecision.FIRE,
            AlarmSchedulePolicy.evaluatePreWakePrimer(true, mondayEarlyWithPrimer, "00:05", 103L, sunday2355, utc)
        )

        // Friday 2026-12-18 23:55 -> 10 min later is Saturday 00:05 (off day!)
        val friday2355 = calMs(2026, Calendar.DECEMBER, 18, 23, 55)
        assertEquals(
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE,
            AlarmSchedulePolicy.evaluatePreWakePrimer(true, mondayEarlyWithPrimer, "00:05", 103L, friday2355, utc)
        )
    }
}
