package com.etrisad.zenith.util

import com.etrisad.zenith.data.model.AlarmItem
import java.util.Calendar
import java.util.TimeZone

object AlarmSchedulePolicy {

    private const val REQUEST_CODE_NAMESPACE_START = 400_000_000
    private const val REQUEST_CODE_SLOT_STRIDE = 200_000_000
    private const val REQUEST_CODE_ID_OFFSET = 10_000
    private const val REQUEST_CODE_ID_MASK = 0x1FFFFL
    private const val MINUTES_PER_DAY = 24 * 60
    const val EARLY_DELIVERY_GUARD_MS = 120_000L
    const val DEFAULT_SNOOZE_OVERDUE_WINDOW_MS = 15 * 60 * 1000L
    const val DEFAULT_SNOOZE_WATCHDOG_GRACE_MS = 60_000L

    enum class AlarmRequestKind(val slot: Int) {
        FIRE(0),
        SNOOZE(1),
        USAGE_CHECK(2),
        RE_TRIGGER(3),
        PRE_WAKE_PRIMER(4),
        RELAPSE_CHECK(5),
        RELAPSE_TIMEOUT(6),
    }

    enum class FireDecision {
        FIRE,
        SKIP_AND_CANCEL,
        SKIP_OFF_DAY_AND_RESCHEDULE,
    }

    data class SnoozePlan(
        val triggerAtMillis: Long,
        val nextSnoozeCount: Int,
        val effectiveDurationMinutes: Int,
    )

    data class PendingSnoozeState(
        val alarmTime: String,
        val alarmId: Long,
        val triggerAtMillis: Long,
        val snoozeCount: Int,
    )

    enum class PendingSnoozeDecision {
        RE_ARM,
        FIRE_IMMEDIATELY,
        DISCARD,
    }

    fun requestCode(kind: AlarmRequestKind, alarmTime: String, alarmId: Long): Int {
        val slotBase = REQUEST_CODE_NAMESPACE_START + kind.slot * REQUEST_CODE_SLOT_STRIDE
        val parsed = parseHourMinute(alarmTime)
        if (alarmId <= 0L) {
            val timeOffset = if (parsed != null) {
                parsed.first * 100 + parsed.second
            } else {
                2400 + ((alarmTime.hashCode() and 0x7fffffff) % 1000)
            }
            return slotBase + timeOffset
        }
        val lowBits = alarmId and REQUEST_CODE_ID_MASK
        val highMix = ((alarmId ushr 17) * 2654435761L) and REQUEST_CODE_ID_MASK
        val idBucket = (lowBits xor highMix).toInt()
        val minuteBucket = if (parsed != null) {
            parsed.first * 60 + parsed.second
        } else {
            (alarmTime.hashCode() and 0x7fffffff) % MINUTES_PER_DAY
        }
        return slotBase + REQUEST_CODE_ID_OFFSET + idBucket * MINUTES_PER_DAY + minuteBucket
    }

    fun resolveSnoozePlan(
        currentSnoozeCount: Int,
        snoozeDurationMinutes: Int,
        snoozeMaxCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): SnoozePlan? {
        val safeCurrent = currentSnoozeCount.coerceAtLeast(0)
        val canSnooze = snoozeMaxCount == Int.MAX_VALUE || (snoozeMaxCount > 0 && safeCurrent < snoozeMaxCount)
        if (!canSnooze) return null
        val effectiveDuration = snoozeDurationMinutes.coerceAtLeast(1)
        return SnoozePlan(
            triggerAtMillis = nowMillis + effectiveDuration * 60_000L,
            nextSnoozeCount = safeCurrent + 1,
            effectiveDurationMinutes = effectiveDuration
        )
    }

    fun calculateNextRecurringTriggerAfterFire(
        alarm: AlarmItem,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (alarm.days.isEmpty()) return null
        val first = calculateNextTriggerMillis(
            alarmTime = alarm.timeString,
            days = alarm.days,
            second = alarm.second,
            nowMillis = nowMillis,
            timeZone = timeZone
        ) ?: return null
        return if (first - nowMillis <= EARLY_DELIVERY_GUARD_MS) {
            calculateNextTriggerMillis(
                alarmTime = alarm.timeString,
                days = alarm.days,
                second = alarm.second,
                nowMillis = first + 1_000L,
                timeZone = timeZone
            )
        } else {
            first
        }
    }

    fun evaluatePendingSnooze(
        pending: PendingSnoozeState?,
        alarm: AlarmItem?,
        masterEnabled: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        maxOverdueWindowMs: Long = DEFAULT_SNOOZE_OVERDUE_WINDOW_MS
    ): PendingSnoozeDecision {
        if (!masterEnabled || pending == null || alarm == null || !alarm.enabled) {
            return PendingSnoozeDecision.DISCARD
        }
        if (pending.triggerAtMillis <= 0L || pending.snoozeCount <= 0) {
            return PendingSnoozeDecision.DISCARD
        }
        if (pending.alarmId > 0L && (alarm.id != pending.alarmId || alarm.timeString != pending.alarmTime)) {
            return PendingSnoozeDecision.DISCARD
        }
        if (pending.alarmId <= 0L && alarm.timeString != pending.alarmTime) {
            return PendingSnoozeDecision.DISCARD
        }
        if (pending.triggerAtMillis > nowMillis) {
            return PendingSnoozeDecision.RE_ARM
        }
        return if (nowMillis - pending.triggerAtMillis <= maxOverdueWindowMs) {
            PendingSnoozeDecision.FIRE_IMMEDIATELY
        } else {
            PendingSnoozeDecision.DISCARD
        }
    }

    fun evaluateSnoozeFire(
        masterEnabled: Boolean,
        alarm: AlarmItem?,
        intentAlarmTime: String,
        intentAlarmId: Long
    ): FireDecision {
        if (!masterEnabled) return FireDecision.SKIP_AND_CANCEL
        if (alarm == null || !alarm.enabled) return FireDecision.SKIP_AND_CANCEL
        if (intentAlarmId > 0L && alarm.timeString != intentAlarmTime) {
            return FireDecision.SKIP_AND_CANCEL
        }
        return FireDecision.FIRE
    }

    fun shouldWatchdogTriggerMissedSnooze(
        alarm: AlarmItem,
        pendingSnooze: PendingSnoozeState?,
        nowMillis: Long,
        lastHandledAtMs: Long,
        graceMs: Long = DEFAULT_SNOOZE_WATCHDOG_GRACE_MS,
        windowMs: Long = DEFAULT_SNOOZE_OVERDUE_WINDOW_MS
    ): Boolean {
        if (!alarm.enabled || pendingSnooze == null) return false
        if (pendingSnooze.triggerAtMillis <= 0L || pendingSnooze.snoozeCount <= 0) return false
        if (pendingSnooze.alarmId > 0L && (pendingSnooze.alarmId != alarm.id || pendingSnooze.alarmTime != alarm.timeString)) {
            return false
        }
        if (pendingSnooze.alarmId <= 0L && pendingSnooze.alarmTime != alarm.timeString) {
            return false
        }
        if (nowMillis < pendingSnooze.triggerAtMillis + graceMs || nowMillis >= pendingSnooze.triggerAtMillis + windowMs) {
            return false
        }
        if (lastHandledAtMs >= pendingSnooze.triggerAtMillis) {
            return false
        }
        return true
    }

    fun isScheduledForDay(days: Set<Int>, dayOfWeek: Int): Boolean {
        if (days.isEmpty()) return true
        return dayOfWeek in days
    }

    fun parseHourMinute(alarmTime: String): Pair<Int, Int>? {
        val parts = alarmTime.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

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

    fun shouldWatchdogTriggerMissedAlarm(
        alarm: AlarmItem,
        nowMillis: Long,
        lastHandledAtMs: Long,
        scheduledTriggerAtMs: Long = 0L,
        windowMs: Long = 15 * 60 * 1000L,
        timeZone: TimeZone = TimeZone.getDefault(),
        pendingSnoozeTriggerAtMs: Long = 0L
    ): Boolean {
        if (!alarm.enabled) return false
        if (pendingSnoozeTriggerAtMs > nowMillis) return false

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
