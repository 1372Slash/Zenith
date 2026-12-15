package com.etrisad.zenith.ui.screens.recap

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Volatile
var recapDurationUseDaysHours: Boolean = false

internal fun formatHoursMinutes(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = minutes / 60
    if (recapDurationUseDaysHours && hours >= 24) {
        val days = hours / 24
        val remHours = hours % 24
        return "${days}d ${remHours.toString().padStart(2, '0')}h"
    }
    return "${hours}h ${(minutes % 60).toString().padStart(2, '0')}m"
}

internal fun formatHoursDecimal(ms: Long): String {
    val tenths = (ms / 360_000L).coerceAtLeast(0L)
    return "${tenths / 10}.${tenths % 10}"
}

internal fun formatShort(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = minutes / 60
    return when {
        recapDurationUseDaysHours && hours >= 24 -> "${hours / 24}d ${(hours % 24).toString().padStart(2, '0')}h"
        minutes >= 60 -> "${hours}h ${(minutes % 60).toString().padStart(2, '0')}m"
        else -> "${minutes}m"
    }
}

internal fun timeOfDayName(hour: Int): String = when (hour) {
    in 5..11 -> "mornings"
    in 12..16 -> "afternoons"
    in 17..21 -> "evenings"
    else -> "nights"
}

internal fun hourLabel(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    val suffix = if (h < 12) "AM" else "PM"
    val display = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "$display $suffix"
}

internal fun weekdayName(index: Int): String =
    DayOfWeek.of(((index % 7) + 7) % 7 + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())

internal fun weekdayShort(index: Int): String =
    DayOfWeek.of(((index % 7) + 7) % 7 + 1).getDisplayName(TextStyle.NARROW, Locale.getDefault())

internal fun percentMore(a: Long, b: Long): Int =
    if (b <= 0L || a <= 0L) -1 else ((a - b) * 100f / b).roundToInt()

internal fun daysLabel(days: Int): String = "$days ${if (days == 1) "day" else "days"}"

internal fun appsLabel(apps: Int): String = "$apps ${if (apps == 1) "app" else "apps"}"
