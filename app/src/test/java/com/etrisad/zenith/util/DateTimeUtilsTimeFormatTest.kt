package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class DateTimeUtilsTimeFormatTest {

    @Test
    fun formatClockTime_24Hour_padsHoursAndMinutes() {
        assertEquals("00:00", DateTimeUtils.formatClockTime(0, 0, is24Hour = true, locale = Locale.US))
        assertEquals("09:05", DateTimeUtils.formatClockTime(9, 5, is24Hour = true, locale = Locale.US))
        assertEquals("12:00", DateTimeUtils.formatClockTime(12, 0, is24Hour = true, locale = Locale.US))
        assertEquals("17:30", DateTimeUtils.formatClockTime(17, 30, is24Hour = true, locale = Locale.US))
        assertEquals("23:59", DateTimeUtils.formatClockTime(23, 59, is24Hour = true, locale = Locale.US))
    }

    @Test
    fun formatClockTime_12Hour_handlesMidnightNoonAndAmPm() {
        assertEquals("12:00 AM", DateTimeUtils.formatClockTime(0, 0, is24Hour = false, locale = Locale.US))
        assertEquals("12:05 AM", DateTimeUtils.formatClockTime(0, 5, is24Hour = false, locale = Locale.US))
        assertEquals("9:05 AM", DateTimeUtils.formatClockTime(9, 5, is24Hour = false, locale = Locale.US))
        assertEquals("12:00 PM", DateTimeUtils.formatClockTime(12, 0, is24Hour = false, locale = Locale.US))
        assertEquals("5:30 PM", DateTimeUtils.formatClockTime(17, 30, is24Hour = false, locale = Locale.US))
        assertEquals("11:59 PM", DateTimeUtils.formatClockTime(23, 59, is24Hour = false, locale = Locale.US))
    }

    @Test
    fun formatClockTimeWithSeconds_formatsBothModes() {
        assertEquals("07:05:09", DateTimeUtils.formatClockTimeWithSeconds(7, 5, 9, is24Hour = true, locale = Locale.US))
        assertEquals("7:05:09 AM", DateTimeUtils.formatClockTimeWithSeconds(7, 5, 9, is24Hour = false, locale = Locale.US))
        assertEquals("12:00:30 PM", DateTimeUtils.formatClockTimeWithSeconds(12, 0, 30, is24Hour = false, locale = Locale.US))
    }

    @Test
    fun formatClockTimeString_parses24HourStringsAndPreservesInvalid() {
        assertEquals("10:00 PM", DateTimeUtils.formatClockTimeString("22:00", is24Hour = false, locale = Locale.US))
        assertEquals("7:00 AM", DateTimeUtils.formatClockTimeString("07:00", is24Hour = false, locale = Locale.US))
        assertEquals("22:00", DateTimeUtils.formatClockTimeString("22:00", is24Hour = true, locale = Locale.US))
        assertEquals("12:30:15 PM", DateTimeUtils.formatClockTimeString("12:30:15", is24Hour = false, locale = Locale.US))
        assertEquals("--:--", DateTimeUtils.formatClockTimeString("--:--", is24Hour = false, locale = Locale.US))
    }

    @Test
    fun formatHourLabelAndRange_handlesWraparound() {
        assertEquals("12 AM", DateTimeUtils.formatHourLabel(0, is24Hour = false, locale = Locale.US))
        assertEquals("12 PM", DateTimeUtils.formatHourLabel(12, is24Hour = false, locale = Locale.US))
        assertEquals("11 PM - 12 AM", DateTimeUtils.formatHourRange(23, 24, is24Hour = false, locale = Locale.US))
        assertEquals("23:00 - 00:00", DateTimeUtils.formatHourRange(23, 24, is24Hour = true, locale = Locale.US))
    }
}
