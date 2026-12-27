package com.etrisad.zenith.util

import android.content.Context
import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val dateFormatTL = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun getDateFormat(): SimpleDateFormat = dateFormatTL.get()!!

    fun getDayStartTime(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayDayStart = cal.timeInMillis
        return if (now >= todayDayStart) todayDayStart
        else {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            cal.timeInMillis
        }
    }

    fun getNextDayStartTime(
        dayStartMillis: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dayStartMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatNarrowWeekday(
        dateMillis: Long,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dayOfWeek = Instant.ofEpochMilli(dateMillis).atZone(zoneId).dayOfWeek
        val narrow = runCatching {
            dayOfWeek.getDisplayName(TextStyle.NARROW, locale).trim()
        }.getOrDefault("")
        val candidate = narrow.ifEmpty {
            runCatching { dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trim() }.getOrDefault("")
        }
        if (candidate.isEmpty()) return ""
        return when {
            candidate.length > 1 && (
                candidate.startsWith("星期") ||
                    candidate.startsWith("周") ||
                    candidate.startsWith("週") ||
                    candidate.startsWith("禮拜") ||
                    candidate.startsWith("礼拜")
                ) -> candidate.last().toString()
            else -> {
                val cp = candidate.codePointAt(0)
                String(Character.toChars(cp))
            }
        }
    }

    fun getDayStartDateString(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): String {
        val dayStart = getDayStartTime(now, dayStartHour, dayStartMinute)
        return getDateFormat().format(Date(dayStart))
    }

    fun isBeforeDayStart(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Boolean {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return now < cal.timeInMillis
    }

    fun getDayStartForDate(
        dateMillis: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun getOffsetsFromDayStart(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val dayStart = getDayStartTime(now, dayStartHour, dayStartMinute)
        return (now - dayStart).coerceAtLeast(0L)
    }
    fun formatDateRange(
        startMillis: Long,
        endMillis: Long,
        locale: Locale = Locale.ENGLISH
    ): String {
        val startCal = Calendar.getInstance().apply { timeInMillis = startMillis }
        val endCal = Calendar.getInstance().apply { timeInMillis = endMillis }
        val dayFmt = SimpleDateFormat("d", locale)
        val dayMonthFmt = SimpleDateFormat("d MMM", locale)
        val fullFmt = SimpleDateFormat("d MMM yyyy", locale)
        val sameDay = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return fullFmt.format(Date(endMillis))
        val sameMonth = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
        return if (sameMonth) {
            "${dayFmt.format(Date(startMillis))} - ${fullFmt.format(Date(endMillis))}"
        } else {
            "${dayMonthFmt.format(Date(startMillis))} - ${fullFmt.format(Date(endMillis))}"
        }
    }
    fun isPastScheduleEnd(startMinutes: Int, endMinutes: Int, currentTotalMinutes: Int): Boolean = when {
        startMinutes == endMinutes -> false
        startMinutes < endMinutes -> currentTotalMinutes >= endMinutes
        else -> currentTotalMinutes >= endMinutes && currentTotalMinutes < startMinutes
    }

    fun is24HourFormat(context: Context): Boolean = DateFormat.is24HourFormat(context)

    fun formatClockTime(
        hour: Int,
        minute: Int,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        val safeHour = ((hour % 24) + 24) % 24
        val safeMinute = minute.coerceIn(0, 59)
        if (is24Hour) {
            return String.format(locale, "%02d:%02d", safeHour, safeMinute)
        }
        val hour12 = when (val mod = safeHour % 12) {
            0 -> 12
            else -> mod
        }
        val period = if (safeHour < 12) "AM" else "PM"
        return String.format(locale, "%d:%02d %s", hour12, safeMinute, period)
    }

    fun formatClockTimeWithSeconds(
        hour: Int,
        minute: Int,
        second: Int,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        val safeHour = ((hour % 24) + 24) % 24
        val safeMinute = minute.coerceIn(0, 59)
        val safeSecond = second.coerceIn(0, 59)
        if (is24Hour) {
            return String.format(locale, "%02d:%02d:%02d", safeHour, safeMinute, safeSecond)
        }
        val hour12 = when (val mod = safeHour % 12) {
            0 -> 12
            else -> mod
        }
        val period = if (safeHour < 12) "AM" else "PM"
        return String.format(locale, "%d:%02d:%02d %s", hour12, safeMinute, safeSecond, period)
    }

    fun formatClockTimeString(
        raw24Hour: String,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        val parts = raw24Hour.trim().split(":")
        if (parts.size < 2 || parts.size > 3) return raw24Hour
        val hour = parts[0].toIntOrNull() ?: return raw24Hour
        val minute = parts[1].toIntOrNull() ?: return raw24Hour
        if (hour !in 0..23 || minute !in 0..59) return raw24Hour
        return if (parts.size == 3) {
            val second = parts[2].toIntOrNull() ?: return raw24Hour
            if (second !in 0..59) return raw24Hour
            formatClockTimeWithSeconds(hour, minute, second, is24Hour, locale)
        } else {
            formatClockTime(hour, minute, is24Hour, locale)
        }
    }

    fun formatClockTimeMillis(
        millis: Long,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return formatClockTime(
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            is24Hour = is24Hour,
            locale = locale
        )
    }

    fun formatHourLabel(
        hour: Int,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        val safeHour = ((hour % 24) + 24) % 24
        if (is24Hour) {
            return String.format(locale, "%02d:00", safeHour)
        }
        val hour12 = when (val mod = safeHour % 12) {
            0 -> 12
            else -> mod
        }
        val period = if (safeHour < 12) "AM" else "PM"
        return String.format(locale, "%d %s", hour12, period)
    }

    fun formatHourRange(
        startHour: Int,
        endHour: Int,
        is24Hour: Boolean,
        locale: Locale = Locale.getDefault()
    ): String = "${formatHourLabel(startHour, is24Hour, locale)} - ${formatHourLabel(endHour, is24Hour, locale)}"

    fun formatDateTimeMillis(
        millis: Long,
        is24Hour: Boolean,
        pattern24: String = "MMM d, HH:mm",
        pattern12: String = "MMM d, h:mm a",
        locale: Locale = Locale.getDefault()
    ): String = SimpleDateFormat(if (is24Hour) pattern24 else pattern12, locale).format(Date(millis))
}
