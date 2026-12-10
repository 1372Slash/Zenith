package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class DateTimeUtilsWeekdayTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun weekMillisMondayToSunday(): List<Long> {
        // 2026-04-06 is Monday .. 2026-04-12 is Sunday
        val monday = LocalDate.of(2026, 4, 6)
        return (0L..6L).map { offset ->
            monday.plusDays(offset).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
    }

    @Test
    fun formatNarrowWeekday_simplifiedAndTraditionalChinese_returnsSevenDistinctDayCharacters() {
        val days = weekMillisMondayToSunday()

        val simplified = days.map { DateTimeUtils.formatNarrowWeekday(it, Locale.SIMPLIFIED_CHINESE, zone) }
        assertEquals(listOf("一", "二", "三", "四", "五", "六", "日"), simplified)
        assertFalse(simplified.any { it == "周" || it == "星" })

        val traditional = days.map { DateTimeUtils.formatNarrowWeekday(it, Locale.TRADITIONAL_CHINESE, zone) }
        assertEquals(7, traditional.toSet().size)
        assertFalse(traditional.any { it == "週" || it == "周" || it == "星" || it == "禮" })
    }

    @Test
    fun formatNarrowWeekday_englishJapaneseKoreanIndonesian_neverReturnsEmpty() {
        val days = weekMillisMondayToSunday()
        val locales = listOf(
            Locale.US,
            Locale.JAPANESE,
            Locale.KOREAN,
            Locale.forLanguageTag("id-ID")
        )

        for (locale in locales) {
            val labels = days.map { DateTimeUtils.formatNarrowWeekday(it, locale, zone) }
            assertTrue("Labels for $locale must all be non-empty", labels.all { it.isNotEmpty() })
        }

        val japanese = days.map { DateTimeUtils.formatNarrowWeekday(it, Locale.JAPANESE, zone) }
        assertEquals(7, japanese.toSet().size)
    }

    @Test
    fun customDayStartBoundary_rollsBackBeforeCustomHourAndAdvancesCleanly() {
        val apr10At0230 = LocalDate.of(2026, 4, 10)
            .atTime(2, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val apr09At0400 = LocalDate.of(2026, 4, 9)
            .atTime(4, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val apr10At0400 = LocalDate.of(2026, 4, 10)
            .atTime(4, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        // When custom day starts at 04:00 AM, 02:30 AM on Apr 10 still belongs to Apr 09
        val resolvedStart = DateTimeUtils.getDayStartTime(apr10At0230, dayStartHour = 4, dayStartMinute = 0)
        assertEquals(apr09At0400, resolvedStart)
        assertEquals("2026-04-09", DateTimeUtils.getDayStartDateString(apr10At0230, dayStartHour = 4, dayStartMinute = 0))

        val nextStart = DateTimeUtils.getNextDayStartTime(resolvedStart, dayStartHour = 4, dayStartMinute = 0)
        assertEquals(apr10At0400, nextStart)
    }
}
