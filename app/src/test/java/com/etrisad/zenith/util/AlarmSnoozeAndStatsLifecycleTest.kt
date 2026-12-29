package com.etrisad.zenith.util

import com.etrisad.zenith.data.model.AlarmItem
import com.etrisad.zenith.data.model.AlarmWakeStatsCalculator
import com.etrisad.zenith.data.model.NeuroWakeHistoryEntry
import com.etrisad.zenith.data.model.NeuroWakeInsightsCalculator
import com.etrisad.zenith.util.AlarmSchedulePolicy.AlarmRequestKind
import com.etrisad.zenith.util.AlarmSchedulePolicy.FireDecision
import com.etrisad.zenith.util.AlarmSchedulePolicy.PendingSnoozeDecision
import com.etrisad.zenith.util.AlarmSchedulePolicy.PendingSnoozeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AlarmSnoozeAndStatsLifecycleTest {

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

    @Test
    fun requestCodesNeverCollideAcrossKindsAdjacentIdsAndTimes() {
        val seen = HashSet<Int>()
        val ids = listOf(0L, 1L, 2L, 3L, 1000L, 1001L, 1002L, 1_798_500_000_001L, 1_798_500_000_002L)
        val times = listOf("00:00", "00:30", "07:00", "08:25", "08:35", "20:30", "23:59")

        for (kind in AlarmRequestKind.entries) {
            for (id in ids) {
                for (time in times) {
                    val code = AlarmSchedulePolicy.requestCode(kind, time, id)
                    assertTrue("Request code must be positive: $code", code > 0)
                    assertTrue(
                        "Request code must stay above legacy range (<301M): $code",
                        code >= 400_000_000
                    )
                    assertTrue(
                        "Collision detected for kind=$kind id=$id time=$time code=$code",
                        seen.add(code)
                    )
                }
            }
        }
    }

    @Test
    fun snoozeAndReTriggerCodesForAdjacentAlarmIdsAreDistinct() {
        val reTriggerCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.RE_TRIGGER, "00:30", 1000L)
        val snoozeCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.SNOOZE, "20:30", 1001L)
        assertNotEquals(reTriggerCode, snoozeCode)
    }

    @Test
    fun resolveSnoozePlanEnforcesLimitsUnlimitedAndMinimumDuration() {
        val now = 1_798_500_000_000L

        val first = AlarmSchedulePolicy.resolveSnoozePlan(
            currentSnoozeCount = 0,
            snoozeDurationMinutes = 5,
            snoozeMaxCount = 3,
            nowMillis = now
        )
        assertNotNull(first)
        assertEquals(1, first!!.nextSnoozeCount)
        assertEquals(5, first.effectiveDurationMinutes)
        assertEquals(now + 5 * 60_000L, first.triggerAtMillis)

        val third = AlarmSchedulePolicy.resolveSnoozePlan(
            currentSnoozeCount = 2,
            snoozeDurationMinutes = 10,
            snoozeMaxCount = 3,
            nowMillis = now
        )
        assertNotNull(third)
        assertEquals(3, third!!.nextSnoozeCount)
        assertEquals(now + 10 * 60_000L, third.triggerAtMillis)

        assertNull(
            AlarmSchedulePolicy.resolveSnoozePlan(
                currentSnoozeCount = 3,
                snoozeDurationMinutes = 5,
                snoozeMaxCount = 3,
                nowMillis = now
            )
        )

        assertNull(
            AlarmSchedulePolicy.resolveSnoozePlan(
                currentSnoozeCount = 0,
                snoozeDurationMinutes = 5,
                snoozeMaxCount = 0,
                nowMillis = now
            )
        )

        val unlimited = AlarmSchedulePolicy.resolveSnoozePlan(
            currentSnoozeCount = 50,
            snoozeDurationMinutes = 0,
            snoozeMaxCount = Int.MAX_VALUE,
            nowMillis = now
        )
        assertNotNull(unlimited)
        assertEquals(51, unlimited!!.nextSnoozeCount)
        assertEquals(1, unlimited.effectiveDurationMinutes)
        assertEquals(now + 60_000L, unlimited.triggerAtMillis)
    }

    @Test
    fun evaluatePendingSnoozePreservesFutureReArmsOverdueAndDiscardsStaleOrEdited() {
        val alarm = AlarmItem(id = 501L, hour = 8, minute = 25, enabled = true, days = weekdays)
        val now = calMs(2026, Calendar.DECEMBER, 29, 8, 27)
        val futurePending = PendingSnoozeState(
            alarmTime = "08:25",
            alarmId = 501L,
            triggerAtMillis = calMs(2026, Calendar.DECEMBER, 29, 8, 30),
            snoozeCount = 1
        )

        assertEquals(
            PendingSnoozeDecision.RE_ARM,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm, masterEnabled = true, nowMillis = now)
        )

        val overdueNow = calMs(2026, Calendar.DECEMBER, 29, 8, 32)
        assertEquals(
            PendingSnoozeDecision.FIRE_IMMEDIATELY,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm, masterEnabled = true, nowMillis = overdueNow)
        )

        val staleNow = calMs(2026, Calendar.DECEMBER, 29, 8, 50)
        assertEquals(
            PendingSnoozeDecision.DISCARD,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm, masterEnabled = true, nowMillis = staleNow)
        )

        assertEquals(
            PendingSnoozeDecision.DISCARD,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm, masterEnabled = false, nowMillis = now)
        )
        assertEquals(
            PendingSnoozeDecision.DISCARD,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm.copy(enabled = false), masterEnabled = true, nowMillis = now)
        )
        assertEquals(
            PendingSnoozeDecision.DISCARD,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, null, masterEnabled = true, nowMillis = now)
        )
        assertEquals(
            PendingSnoozeDecision.DISCARD,
            AlarmSchedulePolicy.evaluatePendingSnooze(futurePending, alarm.copy(minute = 30), masterEnabled = true, nowMillis = now)
        )
    }

    @Test
    fun evaluateSnoozeFireAllowsMidnightRolloverIntoOffDayAndBlocksDisabledOrEdited() {
        val weekdayLateAlarm = AlarmItem(id = 601L, hour = 23, minute = 55, enabled = true, days = weekdays)

        assertEquals(
            FireDecision.FIRE,
            AlarmSchedulePolicy.evaluateSnoozeFire(
                masterEnabled = true,
                alarm = weekdayLateAlarm,
                intentAlarmTime = "23:55",
                intentAlarmId = 601L
            )
        )

        assertEquals(
            FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateSnoozeFire(false, weekdayLateAlarm, "23:55", 601L)
        )
        assertEquals(
            FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateSnoozeFire(true, weekdayLateAlarm.copy(enabled = false), "23:55", 601L)
        )
        assertEquals(
            FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateSnoozeFire(true, null, "23:55", 601L)
        )
        assertEquals(
            FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.evaluateSnoozeFire(true, weekdayLateAlarm.copy(hour = 7, minute = 0), "23:55", 601L)
        )
    }

    @Test
    fun calculateNextRecurringTriggerAfterFireHandlesOnTimeEarlyAndMidnightDelivery() {
        val morningAlarm = AlarmItem(id = 701L, hour = 8, minute = 25, enabled = true, days = weekdays)
        val expectedTuesday = calMs(2026, Calendar.DECEMBER, 29, 8, 25)

        assertEquals(
            expectedTuesday,
            AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(
                alarm = morningAlarm,
                nowMillis = calMs(2026, Calendar.DECEMBER, 28, 8, 25, 1),
                timeZone = utc
            )
        )

        assertEquals(
            expectedTuesday,
            AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(
                alarm = morningAlarm,
                nowMillis = calMs(2026, Calendar.DECEMBER, 28, 8, 24, 57),
                timeZone = utc
            )
        )

        val midnightAlarm = AlarmItem(id = 702L, hour = 0, minute = 0, enabled = true, days = weekdays)
        assertEquals(
            calMs(2026, Calendar.DECEMBER, 29, 0, 0),
            AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(
                alarm = midnightAlarm,
                nowMillis = calMs(2026, Calendar.DECEMBER, 27, 23, 59, 58),
                timeZone = utc
            )
        )

        val onceAlarm = AlarmItem(id = 703L, hour = 8, minute = 25, enabled = true, days = emptySet())
        assertNull(
            AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(
                alarm = onceAlarm,
                nowMillis = calMs(2026, Calendar.DECEMBER, 28, 8, 25, 1),
                timeZone = utc
            )
        )
    }

    @Test
    fun watchdogDetectsOverdueSnoozeAndSuppressesFalseAlertWhileSnoozePending() {
        val alarm = AlarmItem(id = 801L, hour = 8, minute = 25, enabled = true, days = weekdays)
        val snoozeSetAt = calMs(2026, Calendar.DECEMBER, 29, 8, 25, 10)
        val snoozeTriggerAt = calMs(2026, Calendar.DECEMBER, 29, 8, 30, 10)
        val pending = PendingSnoozeState("08:25", 801L, snoozeTriggerAt, snoozeCount = 1)

        val duringSnooze = calMs(2026, Calendar.DECEMBER, 29, 8, 28)
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                alarm = alarm,
                nowMillis = duringSnooze,
                lastHandledAtMs = 0L,
                timeZone = utc,
                pendingSnoozeTriggerAtMs = pending.triggerAtMillis
            )
        )
        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedSnooze(
                alarm = alarm,
                pendingSnooze = pending,
                nowMillis = duringSnooze,
                lastHandledAtMs = snoozeSetAt
            )
        )

        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedSnooze(
                alarm = alarm,
                pendingSnooze = pending,
                nowMillis = calMs(2026, Calendar.DECEMBER, 29, 8, 30, 40),
                lastHandledAtMs = snoozeSetAt
            )
        )

        assertTrue(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedSnooze(
                alarm = alarm,
                pendingSnooze = pending,
                nowMillis = calMs(2026, Calendar.DECEMBER, 29, 8, 33),
                lastHandledAtMs = snoozeSetAt
            )
        )

        assertFalse(
            AlarmSchedulePolicy.shouldWatchdogTriggerMissedSnooze(
                alarm = alarm,
                pendingSnooze = pending,
                nowMillis = calMs(2026, Calendar.DECEMBER, 29, 8, 33),
                lastHandledAtMs = snoozeTriggerAt
            )
        )
    }

    @Test
    fun snoozedAlarmDismissalStatsUpdateRecentAlarmsAndAvgSnoozesAccurately() {
        val t1 = calMs(2026, Calendar.DECEMBER, 28, 8, 25)
        val t2 = calMs(2026, Calendar.DECEMBER, 29, 8, 30)

        val noSnoozeEntry = NeuroWakeHistoryEntry(
            timestampMs = t1 + 35_000L,
            alarmTime = "08:25",
            alarmName = "Alarm #1",
            alarmFiredAtMs = t1,
            dismissedAtMs = t1 + 35_000L,
            snoozeCount = 0,
            usedSentinel = true,
            readinessScore = 92,
            medianReactionMs = 420,
            lapseCount = 1
        )
        val snoozedSentinelEntry = NeuroWakeHistoryEntry(
            timestampMs = t2 + 45_000L,
            alarmTime = "08:25",
            alarmName = "Alarm #1",
            alarmFiredAtMs = t2,
            dismissedAtMs = t2 + 45_000L,
            snoozeCount = 2,
            usedSentinel = true,
            readinessScore = 88,
            medianReactionMs = 460,
            lapseCount = 2
        )

        var history = emptyList<NeuroWakeHistoryEntry>()
        history = NeuroWakeInsightsCalculator.appendAndTrim(history, noSnoozeEntry)
        history = NeuroWakeInsightsCalculator.appendAndTrim(history, snoozedSentinelEntry)

        assertEquals(2, history.size)
        val overview = AlarmWakeStatsCalculator.summarizeAllAlarms(history)!!
        assertEquals(2, overview.totalWakes)
        assertEquals(1.0f, overview.avgSnoozes, 0.001f)
        assertEquals(40, overview.avgTimeToDismissSeconds)
        assertEquals(2, overview.sentinelWakesCount)
        assertEquals(90, overview.avgReadinessScore)
        assertEquals(440, overview.avgMedianReactionMs)
        assertEquals(3, overview.totalLapses)
    }
}
