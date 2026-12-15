package com.etrisad.zenith.util

import com.etrisad.zenith.data.model.AlarmItem
import java.time.Duration
import java.time.LocalTime
import java.util.Locale

data class ClockTimeSuggestion(
    val hour: Int,
    val minute: Int,
    val label: String,
    val reason: String
)

data class CountdownDurationSuggestion(
    val hours: Int,
    val minutes: Int,
    val seconds: Int = 0,
    val label: String,
    val reason: String
) {
    val totalSeconds: Int get() = hours * 3600 + minutes * 60 + seconds
}

object AlarmSuggestionHelper {

    fun parseHourMinute(time: String?): Pair<Int, Int>? {
        if (time.isNullOrBlank()) return null
        val parts = time.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h to m
    }

    fun computeClockSuggestions(
        existingAlarms: List<AlarmItem>,
        bedtimeEnabled: Boolean,
        bedtimeEndTime: String?,
        now: LocalTime = LocalTime.now(),
        maxItems: Int = 6
    ): List<ClockTimeSuggestion> {
        val result = mutableListOf<ClockTimeSuggestion>()
        val seen = mutableSetOf<Pair<Int, Int>>()

        fun addIfNew(hour: Int, minute: Int, reason: String) {
            if (result.size >= maxItems) return
            val h = ((hour % 24) + 24) % 24
            val m = ((minute % 60) + 60) % 60
            if (seen.add(h to m)) {
                result.add(
                    ClockTimeSuggestion(
                        hour = h,
                        minute = m,
                        label = String.format(Locale.US, "%02d:%02d", h, m),
                        reason = reason
                    )
                )
            }
        }

        // 1. User's Bedtime wake time
        if (bedtimeEnabled) {
            parseHourMinute(bedtimeEndTime)?.let { (h, m) ->
                addIfNew(h, m, "Bedtime wake")
            }
        }

        // 2. Most frequent existing alarm times
        val frequentTimes = existingAlarms
            .groupingBy { it.hour to it.minute }
            .eachCount()
            .entries
            .sortedByDescending { it.value }

        frequentTimes.take(3).forEach { (hm, count) ->
            val reason = if (count > 1) "Frequent" else "From alarms"
            addIfNew(hm.first, hm.second, reason)
        }

        // 3. Smart +15m backup from top user alarm
        frequentTimes.firstOrNull()?.key?.let { (h, m) ->
            val totalMins = (h * 60 + m + 15) % (24 * 60)
            addIfNew(totalMins / 60, totalMins % 60, "+15m backup")
        }

        // 4. Contextual next half-hour from now
        val nextHalfHourMins = ((now.hour * 60 + now.minute) / 30 + 1) * 30
        addIfNew((nextHalfHourMins / 60) % 24, nextHalfHourMins % 60, "Upcoming")

        // 5. Fallback defaults if user has very little data
        val fallbacks = listOf(
            Triple(6, 30, "Early"),
            Triple(7, 0, "Morning"),
            Triple(8, 0, "Morning")
        )
        for ((h, m, reason) in fallbacks) {
            addIfNew(h, m, reason)
        }

        return result
    }

    fun computeDurationSuggestions(
        existingAlarms: List<AlarmItem>,
        bedtimeEnabled: Boolean,
        bedtimeStartTime: String?,
        bedtimeEndTime: String?,
        now: LocalTime = LocalTime.now(),
        maxItems: Int = 6
    ): List<CountdownDurationSuggestion> {
        val result = mutableListOf<CountdownDurationSuggestion>()
        val seenSeconds = mutableSetOf<Int>()

        fun formatDurationLabel(h: Int, m: Int, s: Int): String = buildString {
            if (h > 0) append("${h}h")
            if (m > 0) {
                if (isNotEmpty()) append(" ")
                append("${m}m")
            }
            if (s > 0) {
                if (isNotEmpty()) append(" ")
                append("${s}s")
            }
            if (isEmpty()) append("0s")
        }

        fun addIfNew(hours: Int, minutes: Int, seconds: Int = 0, reason: String) {
            if (result.size >= maxItems) return
            val total = hours * 3600 + minutes * 60 + seconds
            if (total <= 0) return
            if (seenSeconds.add(total)) {
                val h = (total / 3600).coerceAtMost(23)
                val m = (total % 3600) / 60
                val s = total % 60
                result.add(
                    CountdownDurationSuggestion(
                        hours = h,
                        minutes = m,
                        seconds = s,
                        label = formatDurationLabel(h, m, s),
                        reason = reason
                    )
                )
            }
        }

        // 1. User's Bedtime sleep duration if configured
        if (bedtimeEnabled) {
            val start = parseHourMinute(bedtimeStartTime)
            val end = parseHourMinute(bedtimeEndTime)
            if (start != null && end != null) {
                val startMins = start.first * 60 + start.second
                val endMins = end.first * 60 + end.second
                val diffMins = if (endMins > startMins) {
                    endMins - startMins
                } else {
                    (24 * 60 - startMins) + endMins
                }
                if (diffMins in 60..(14 * 60)) {
                    addIfNew(diffMins / 60, diffMins % 60, 0, "Sleep goal")
                }
            }
        }

        // 2. User's preferred snooze duration from existing alarms
        val topSnooze = existingAlarms
            .groupingBy { it.snoozeDurationMinutes }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        if (topSnooze != null && topSnooze in 1..60) {
            addIfNew(0, topSnooze, 0, "Snooze habit")
        }

        // 3. Time until user's nearest upcoming enabled alarm (if between 10m and 10h)
        val nearestUpcomingMinutes = existingAlarms
            .filter { it.enabled }
            .map { alarm ->
                val target = LocalTime.of(alarm.hour, alarm.minute)
                val diff = Duration.between(now, target).toMinutes()
                if (diff <= 0) diff + 24 * 60 else diff
            }
            .filter { it in 10..600 }
            .minOrNull()
        if (nearestUpcomingMinutes != null) {
            val rounded = ((nearestUpcomingMinutes + 2) / 5 * 5).toInt()
            if (rounded > 0) {
                addIfNew(rounded / 60, rounded % 60, 0, "Next alarm")
            }
        }

        // 4. Practical quick durations
        val defaults = listOf(
            Triple(0, 5, "Quick"),
            Triple(0, 15, "Power nap"),
            Triple(0, 30, "Short"),
            Triple(1, 0, "1 hour"),
            Triple(1, 30, "Full cycle")
        )
        for ((h, m, reason) in defaults) {
            addIfNew(h, m, 0, reason)
        }

        return result
    }

    /**
     * Resolves a countdown offset `(hours, minutes, seconds)` relative to [now] into
     * `(targetHour, targetMinute, targetSecond)`.
     */
    fun resolveCountdownTarget(
        hours: Int,
        minutes: Int,
        seconds: Int,
        now: LocalTime = LocalTime.now()
    ): Triple<Int, Int, Int> {
        val totalSeconds = (hours.coerceIn(0, 23) * 3600L) +
            (minutes.coerceIn(0, 59) * 60L) +
            seconds.coerceIn(0, 59)
        val target = now.plusSeconds(totalSeconds.coerceAtLeast(1L))
        return Triple(target.hour, target.minute, target.second)
    }
}
