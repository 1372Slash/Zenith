package com.etrisad.zenith.ui.screens.pomodoro

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModel
import com.etrisad.zenith.ui.viewmodel.StatsRange
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
@Composable
fun PomodoroStatsSection(
    viewModel: PomodoroViewModel,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp)
) {
    val selectedRange by viewModel.pomodoroStatsRange.collectAsState()
    val offset by viewModel.pomodoroPeriodOffset.collectAsState()
    val prefs by viewModel.userPreferences.collectAsState()
    val strings = LocalAppStrings.current
    val periodDays = remember(selectedRange, offset) {
        viewModel.getPomodoroPeriodDayMillis(selectedRange, offset)
    }
    val dailyStats by remember(selectedRange, offset) {
        viewModel.getPomodoroDailyStats(selectedRange, offset)
    }.collectAsState(initial = emptyList())
    val totalForPeriod by remember(selectedRange, offset) {
        viewModel.getPomodoroPeriodTotal(selectedRange, offset)
    }.collectAsState(initial = 0L)
    val prevTotal by remember(selectedRange, offset) {
        viewModel.getPomodoroPeriodTotal(selectedRange, offset + 1)
    }.collectAsState(initial = 0L)
    val rangeLabel = remember(selectedRange, offset) {
        viewModel.getPomodoroPeriodRangeLabel(selectedRange, offset)
    }

    val keyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH) }
    val dayCountByMillis = remember(dailyStats) { dailyStats.associate { it.dateMillis to it.sessions } }
    val statByKey = remember(dailyStats) {
        dailyStats.associate { keyFmt.format(Date(it.dateMillis)) to it }
    }
    val dailyHistory = remember(dailyStats) {
        dailyStats.map { DailyUsage(date = it.dateMillis, totalTime = it.focusMillis) }
    }
    val countsLine = remember(statByKey, offset, prefs, strings) {
        if (offset != 0) {
            val sessions = dailyStats.sumOf { it.sessions }
            val sessionText = strings.t(
                if (sessions == 1) StringKey.Pomodoro.sessionSingle else StringKey.Pomodoro.sessionPlural,
                sessions
            )
            strings.t(StringKey.Pomodoro.thisPeriodSummary, sessionText)
        } else {
            val todayKey = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                System.currentTimeMillis(), prefs.dayStartHour, prefs.dayStartMinute
            )
            val weekKeys = mondayWeekKeys(keyFmt)
            val today = statByKey[todayKey]
            val weekStats = weekKeys.mapNotNull { statByKey[it] }
            val todaySessions = today?.sessions ?: 0
            val weekSessions = weekStats.sumOf { it.sessions }
            val weekMillis = weekStats.sumOf { it.focusMillis }
            val todayText = strings.t(
                if (todaySessions == 1) StringKey.Pomodoro.sessionSingle else StringKey.Pomodoro.sessionPlural,
                todaySessions
            )
            val weekText = strings.t(
                if (weekSessions == 1) StringKey.Pomodoro.sessionSingle else StringKey.Pomodoro.sessionPlural,
                weekSessions
            )
            "${strings.t(StringKey.Pomodoro.todaySummary, todayText)} • " +
                "${strings.t(StringKey.Pomodoro.thisWeekSummary, weekText)} • " +
                formatPomodoroDuration(weekMillis)
        }
    }

    Column {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            LongTermSection(
                title = strings.t(StringKey.Pomodoro.sessionHistory),
                accentColor = MaterialTheme.colorScheme.tertiary,
                highlightColor = MaterialTheme.colorScheme.primary,
                selectedRange = selectedRange,
                onRangeSelected = viewModel::selectPomodoroStatsRange,
                rangeLabel = rangeLabel,
                canGoNewer = offset > 0,
                onPreviousPeriod = { viewModel.prevPomodoroPeriod() },
                onNextPeriod = { viewModel.nextPomodoroPeriod() },
                totalMillis = totalForPeriod,
                prevTotal = prevTotal,
                dailyHistory = dailyHistory,
                heatmapEmptyText = strings.t(StringKey.Pomodoro.noSessionsYet),
                formatDuration = ::formatPomodoroDuration,
                higherIsBetter = true,
                periodDays = periodDays,
                detailExtraLine = { dayMillis ->
                    val count = dayCountByMillis[dayMillis] ?: 0
                    Text(
                        text = strings.t(
                            if (count == 1) StringKey.Pomodoro.sessionSingle else StringKey.Pomodoro.sessionPlural,
                            count
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            )
            Text(
                text = countsLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}
private fun mondayWeekKeys(keyFmt: SimpleDateFormat): Set<String> {
    val cal = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return buildSet {
        repeat(7) {
            add(keyFmt.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
    }
}

private fun formatPomodoroDuration(millis: Long): String {
    if (millis <= 0L) return "0m"
    val mins = millis / 60000L
    val hrs = mins / 60
    return if (hrs > 0) "${hrs}h ${mins % 60}m" else "${mins}m"
}
