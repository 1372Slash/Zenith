package com.etrisad.zenith.data.model.recap

import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

data class RecapRange(
    val kind: Kind,
    val year: Int,
    val month: Int = 1
) {
    enum class Kind { Month, Year }

    val start: LocalDate
        get() = if (kind == Kind.Month) LocalDate.of(year, month, 1) else LocalDate.of(year, 1, 1)

    val endExclusive: LocalDate
        get() = if (kind == Kind.Month) start.plusMonths(1) else start.plusYears(1)

    val startStamp: String get() = start.toString()

    val endStamp: String get() = endExclusive.minusDays(1).toString()

    val monthName: String get() = Month.of(month).getDisplayName(TextStyle.FULL, Locale.getDefault())

    val label: String get() = if (kind == Kind.Month) monthName else "$year"

    val bucketCount: Int get() = if (kind == Kind.Month) start.lengthOfMonth() else 12

    val key: String get() = if (kind == Kind.Month) "$year-${month.toString().padStart(2, '0')}" else "$year"

    companion object {
        fun monthOf(date: LocalDate) = RecapRange(Kind.Month, date.year, date.monthValue)
        fun yearOf(date: LocalDate) = RecapRange(Kind.Year, date.year)
    }
}
