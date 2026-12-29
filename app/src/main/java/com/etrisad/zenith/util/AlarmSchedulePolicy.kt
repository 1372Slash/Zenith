package com.etrisad.zenith.util

import com.etrisad.zenith.data.model.AlarmItem
import java.util.Calendar
import java.util.TimeZone

object AlarmSchedulePolicy {

    enum class FireDecision {
        FIRE,
        SKIP_AND_CANCEL,
        SKIP_OFF_DAY_AND_RESCHEDULE,
    }

    /**
     * Returns true if an alarm with [days] (using [Calendar.DAY_OF_WEEK], 1=Sun..7=Sat)
     * is allowed to fire on [dayOfWeek]. An empty set denotes a one-time ("Once") alarm.
     */
    fun isScheduledForDay(days: Set<Int>, dayOfWeek: Int): Boolean {
        if (days.isEmpty()) return true
        return dayOfWeek in days
    }

    /**
     * Parses "HH:mm" into (hour, minute) or returns null when malformed.
     */
    fun parseHourMinute(alarmTime: String): Pair<Int, Int>? {
        val parts = alarmTime.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    /**
     * Computes the next exact trigger timestamp strictly after [nowMillis] for [alarmTime],
     * respecting recurring [days] (Calendar.SUNDAY..Calendar.SATURDAY). Returns null if
     * [alarmTime] is malformed or [days] contains no valid Calendar day values.
     */
    fun calculateNextTriggerMillis(
        alarmTime: String,
        days: Set<Int> = emptySet(),
        second: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val (hour, minute) = parseHourMinute(alarmTime) ?: return null
        val safeSecond = second.coerceIn(0, 59)

        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, safeSecond)
            set(Calendar.MILLISECOND, 0)
        }

        if (candidate.timeInMillis <= nowMillis) {
            candidate.add(Calendar.DATE, 1)
        }

        if (days.isNotEmpty()) {
            val validDays = days.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
            if (validDays.isEmpty()) return null
            var attempts = 0
            while (attempts < 7) {
                val currentDow = candidate.get(Calendar.DAY_OF_WEEK)
                if (currentDow in validDays) break
                candidate.add(Calendar.DATE, 1)
                attempts++
            }
        }

        return candidate.timeInMillis
    }

    /**
     * Evaluates whether [AlarmWatchdogWorker] should raise a missed-alarm alert at [nowMillis].
     *
     * Guards against:
     * 1. Disabled alarms.
     * 2. Recurring alarms on off days ([alarm.days] does not contain today's DAY_OF_WEEK).
     * 3. Alarms scheduled for a future time (e.g. a "Once Tomorrow" alarm created shortly after
     *    today's clock time, or a recurring alarm already rescheduled to a later day).
     * 4. Alarms that already fired or were dismissed for today's occurrence.
     */
    fun shouldWatchdogTriggerMissedAlarm(
        alarm: AlarmItem,
        nowMillis: Long,
        lastHandledAtMs: Long,
        scheduledTriggerAtMs: Long = 0L,
        windowMs: Long = 15 * 60 * 1000L,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!alarm.enabled) return false

        val todayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
        }
        val todayDow = todayCal.get(Calendar.DAY_OF_WEEK)
        if (!isScheduledForDay(alarm.days, todayDow)) {
            return false
        }

        val todayTriggerCal = (todayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, alarm.second.coerceIn(0, 59))
            set(Calendar.MILLISECOND, 0)
        }
        val todayTriggerMs = todayTriggerCal.timeInMillis
        if (nowMillis <= todayTriggerMs || nowMillis >= todayTriggerMs + windowMs) {
            return false
        }

        if (scheduledTriggerAtMs > nowMillis) {
            return false
        }

        if (lastHandledAtMs > 0L && (lastHandledAtMs >= todayTriggerMs || nowMillis - lastHandledAtMs < windowMs)) {
            return false
        }

        return true
    }

    /**
     * Validates an incoming ACTION_FIRE_ALARM broadcast against live persisted alarm state.
     * Accounts for sub-minute early delivery right before midnight for a 00:00 alarm.
     */
    fun evaluateFireAlarm(
        masterEnabled: Boolean,
        alarm: AlarmItem?,
        intentAlarmTime: String,
        intentAlarmId: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): FireDecision {
        if (!masterEnabled) return FireDecision.SKIP_AND_CANCEL
        if (alarm == null || !alarm.enabled) return FireDecision.SKIP_AND_CANCEL
        if (intentAlarmId > 0L && alarm.timeString != intentAlarmTime) {
            return FireDecision.SKIP_AND_CANCEL
        }

        val checkCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            // Handle AlarmManager delivering a 00:00 alarm a few seconds early at 23:59.
            if (alarm.hour == 0 && alarm.minute == 0 &&
                get(Calendar.HOUR_OF_DAY) == 23 && get(Calendar.MINUTE) == 59
            ) {
                add(Calendar.MINUTE, 1)
            }
        }
        val effectiveDow = checkCal.get(Calendar.DAY_OF_WEEK)
        if (!isScheduledForDay(alarm.days, effectiveDow)) {
            return FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE
        }
        return FireDecision.FIRE
    }

    /**
     * Validates an incoming ACTION_PRE_WAKE_PRIMER broadcast against live persisted alarm state.
     * Shifts evaluation forward by [alarm.neuroWakeConfig.preWakePrimerMinutes] so a late-night
     * primer (e.g. Sunday 23:55 for a Monday 00:05 alarm) checks the target alarm's day of week.
     */
    fun evaluatePreWakePrimer(
        masterEnabled: Boolean,
        alarm: AlarmItem?,
        intentAlarmTime: String,
        intentAlarmId: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): FireDecision {
        if (!masterEnabled) return FireDecision.SKIP_AND_CANCEL
        if (alarm == null || !alarm.enabled) return FireDecision.SKIP_AND_CANCEL
        if (!alarm.neuroWakeConfig.enabled || alarm.neuroWakeConfig.preWakePrimerMinutes <= 0) {
            return FireDecision.SKIP_AND_CANCEL
        }
        if (intentAlarmId > 0L && alarm.timeString != intentAlarmTime) {
            return FireDecision.SKIP_AND_CANCEL
        }

        val primerMs = alarm.neuroWakeConfig.preWakePrimerMinutes.coerceIn(1, 15) * 60_000L
        val targetCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis + primerMs + 30_000L
        }
        val targetDow = targetCal.get(Calendar.DAY_OF_WEEK)
        if (!isScheduledForDay(alarm.days, targetDow)) {
            return FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE
        }
        return FireDecision.FIRE
    }
}
