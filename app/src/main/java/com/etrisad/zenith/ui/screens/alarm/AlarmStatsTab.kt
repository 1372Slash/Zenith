package com.etrisad.zenith.ui.screens.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.model.AlarmWakeStatsCalculator
import com.etrisad.zenith.data.model.NeuroWakeHistoryEntry
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.StatsRange
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AlarmStatsTabContent(
    entries: List<NeuroWakeHistoryEntry>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val overview = remember(entries) { AlarmWakeStatsCalculator.summarizeAllAlarms(entries) }

    if (overview == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Insights,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No wake stats yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Wake times and alarm durations appear here after you dismiss an alarm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
    val singleShape = RoundedCornerShape(28.dp)
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow

    // Build 7-day daily wake duration history for UsageHistoryCard
    val entriesByDay = remember(entries) {
        entries.groupBy { entry ->
            val ts = if (entry.dismissedAtMs > 0L) entry.dismissedAtMs else entry.timestampMs
            AlarmWakeStatsCalculator.dayStartMillis(ts)
        }
    }

    val last7DaysHistory = remember(entriesByDay) {
        val days = buildLast7DaysMillis()
        days.map { dayMs ->
            val dayEntries = entriesByDay[dayMs].orEmpty()
            val avgWakeMs = if (dayEntries.isNotEmpty()) {
                val secs = dayEntries.map { it.wakeDurationSeconds.coerceAtLeast(1) }.average()
                (secs * 1000.0).toLong()
            } else 0L
            DailyUsage(
                date = dayMs,
                totalTime = avgWakeMs,
                hasDatabaseRecord = dayEntries.isNotEmpty()
            )
        }
    }

    // LongTermSection state (Monthly / Yearly)
    var selectedRange by remember { mutableStateOf(StatsRange.MONTHLY) }
    var periodOffset by remember { mutableIntStateOf(0) }

    val periodDays = remember(selectedRange, periodOffset) {
        buildPeriodDayMillis(selectedRange, periodOffset)
    }
    val prevPeriodDays = remember(selectedRange, periodOffset) {
        buildPeriodDayMillis(selectedRange, periodOffset + 1)
    }
    val rangeLabel = remember(selectedRange, periodOffset) {
        buildPeriodRangeLabel(selectedRange, periodOffset)
    }

    val periodDailyHistory = remember(periodDays, entriesByDay) {
        periodDays.map { dayMs ->
            val dayEntries = entriesByDay[dayMs].orEmpty()
            val totalWakeMs = dayEntries.sumOf { it.wakeDurationSeconds.coerceAtLeast(1) * 1000L }
            DailyUsage(
                date = dayMs,
                totalTime = totalWakeMs,
                hasDatabaseRecord = dayEntries.isNotEmpty()
            )
        }
    }
    val periodAvgWakeMs = remember(periodDays, entriesByDay) {
        val all = periodDays.flatMap { entriesByDay[it].orEmpty() }
        if (all.isEmpty()) 0L
        else (all.map { it.wakeDurationSeconds.coerceAtLeast(1) }.average() * 1000.0).toLong()
    }
    val prevPeriodAvgWakeMs = remember(prevPeriodDays, entriesByDay) {
        val all = prevPeriodDays.flatMap { entriesByDay[it].orEmpty() }
        if (all.isEmpty()) null
        else (all.map { it.wakeDurationSeconds.coerceAtLeast(1) }.average() * 1000.0).toLong()
    }

    val recentEntries = remember(entries) {
        entries.sortedByDescending { it.dismissedAtMs.takeIf { ts -> ts > 0L } ?: it.timestampMs }.take(7)
    }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding
    ) {
        // 1. Overview CardGroup Stack (Timing + Optional Sentinel + 7-Day Bar Graph)
        item(key = "wake_overview_timing") {
            CardGroup(shape = topShape, containerColor = containerColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Avg Alarm Start",
                            value = overview.avgAlarmStartFormatted,
                            emphasized = false
                        )
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Avg Wake-Up",
                            value = overview.avgWakeUpFormatted,
                            emphasized = true
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Avg Time to Off",
                            value = overview.avgTimeToDismissFormatted,
                            emphasized = false
                        )
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Avg Snoozes",
                            value = String.format(Locale.US, "%.1f", overview.avgSnoozes),
                            emphasized = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (overview.sentinelWakesCount > 0) {
            item(key = "wake_overview_sentinel") {
                CardGroup(shape = middleShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Readiness",
                            value = "${overview.avgReadinessScore}%",
                            emphasized = true
                        )
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Reaction",
                            value = if (overview.avgMedianReactionMs > 0) "${overview.avgMedianReactionMs} ms" else "--",
                            emphasized = false
                        )
                        StatCell(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            label = "Lapses",
                            value = "${overview.totalLapses}",
                            emphasized = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "wake_7day_graph") {
            UsageHistoryCard(
                history = last7DaysHistory,
                targetMillis = 0L,
                formatDuration = ::formatWakeMillis,
                axisLabelFormatter = ::formatWakeMillis,
                showGoalMarkers = false,
                shape = bottomShape,
                containerColor = containerColor,
                title = "Time to Turn Off"
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 2. Long-Term Calendar Heatmap & Range Switcher (Zenith's native LongTermSection)
        item(key = "wake_long_term") {
            CardGroup(shape = singleShape, containerColor = containerColor) {
                LongTermSection(
                    title = "Wake History",
                    accentColor = MaterialTheme.colorScheme.primary,
                    highlightColor = MaterialTheme.colorScheme.tertiary,
                    selectedRange = selectedRange,
                    onRangeSelected = { range ->
                        selectedRange = range
                        periodOffset = 0
                    },
                    rangeLabel = rangeLabel,
                    canGoNewer = periodOffset > 0,
                    onPreviousPeriod = { periodOffset += 1 },
                    onNextPeriod = { if (periodOffset > 0) periodOffset -= 1 },
                    totalMillis = periodAvgWakeMs,
                    prevTotal = prevPeriodAvgWakeMs,
                    dailyHistory = periodDailyHistory,
                    heatmapEmptyText = "No alarms recorded in this period",
                    formatDuration = ::formatWakeMillis,
                    higherIsBetter = false,
                    periodDays = periodDays,
                    detailExtraLine = { dayMillis ->
                        val dayEntries = entriesByDay[dayMillis].orEmpty()
                        if (dayEntries.isNotEmpty()) {
                            val latest = dayEntries.last()
                            val wakeClock = AlarmWakeStatsCalculator.formatMinutesOfDay(
                                AlarmWakeStatsCalculator.millisToMinutesOfDay(
                                    latest.dismissedAtMs.takeIf { it > 0L } ?: latest.timestampMs
                                )
                            )
                            val detail = buildString {
                                append("${latest.alarmTime} -> $wakeClock")
                                if (latest.usedSentinel && latest.readinessScore > 0) {
                                    append(" · ${latest.readinessScore}%")
                                }
                                if (latest.snoozeCount > 0) {
                                    append(" · ${latest.snoozeCount} snooze")
                                }
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 3. Recent Alarm Sessions (Segmented CardGroup list)
        item(key = "recent_wakes_header") {
            Text(
                text = "Recent Alarms",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
            )
        }

        items(
            count = recentEntries.size,
            key = { idx -> "wake_session_${recentEntries[idx].timestampMs}_$idx" }
        ) { idx ->
            val entry = recentEntries[idx]
            val shape = when {
                recentEntries.size == 1 -> singleShape
                idx == 0 -> topShape
                idx == recentEntries.lastIndex -> bottomShape
                else -> middleShape
            }
            val wakeClock = AlarmWakeStatsCalculator.formatMinutesOfDay(
                AlarmWakeStatsCalculator.millisToMinutesOfDay(
                    entry.dismissedAtMs.takeIf { it > 0L } ?: entry.timestampMs
                )
            )
            val durationStr = AlarmWakeStatsCalculator.formatWakeLatency(entry.wakeDurationSeconds)
            val dayLabel = dateFmt.format(Date(entry.dismissedAtMs.takeIf { it > 0L } ?: entry.timestampMs))

            CardGroup(shape = shape, containerColor = containerColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (entry.usedSentinel) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = if (entry.usedSentinel) ZenithIcons.Psychology else ZenithIcons.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (entry.usedSentinel) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.alarmName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$dayLabel · ${entry.alarmTime} -> $wakeClock",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = durationStr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (entry.usedSentinel && entry.readinessScore > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${entry.readinessScore}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (entry.snoozeCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${entry.snoozeCount} snooze",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (idx < recentEntries.lastIndex) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatWakeMillis(millis: Long): String =
    AlarmWakeStatsCalculator.formatWakeLatency((millis / 1000L).toInt())

private fun buildLast7DaysMillis(): List<Long> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -6)
    }
    return List(7) {
        val day = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        day
    }
}

private fun buildPeriodDayMillis(range: StatsRange, offset: Int): List<Long> {
    val safeOffset = offset.coerceAtLeast(0)
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return when (range) {
        StatsRange.MONTHLY -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, -safeOffset)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            List(daysInMonth) {
                val day = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, 1)
                day
            }
        }
        StatsRange.YEARLY -> {
            cal.set(Calendar.MONTH, Calendar.JANUARY)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.YEAR, -safeOffset)
            val daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR)
            List(daysInYear) {
                val day = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, 1)
                day
            }
        }
    }
}

private fun buildPeriodRangeLabel(range: StatsRange, offset: Int): String {
    val days = buildPeriodDayMillis(range, offset)
    if (days.isEmpty()) return ""
    return when (range) {
        StatsRange.MONTHLY -> {
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(days.first()))
        }
        StatsRange.YEARLY -> {
            SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(days.first()))
        }
    }
}
