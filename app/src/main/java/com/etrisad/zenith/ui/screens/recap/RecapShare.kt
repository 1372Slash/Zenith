package com.etrisad.zenith.ui.screens.recap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.etrisad.zenith.data.model.recap.RecapStats
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal fun recapShareText(stats: RecapStats): String = buildString {
    appendLine("My ${stats.range.label} recap, from Zenith")
    appendLine()
    appendLine("screen time: ${formatHoursMinutes(stats.totalMs)}")
    appendLine("tracked: ${daysLabel(stats.daysActive)}, ${appsLabel(stats.appCount)}")
    appendLine("usual day: ${formatHoursMinutes(stats.averageActiveDayMs)}")
    stats.heroApp?.let { app ->
        appendLine("top app: ${app.appName}, ${formatHoursMinutes(app.totalMs)}")
    }
    stats.heroCategory?.let { share ->
        appendLine("top category: ${share.category.label}, ${(share.fraction * 100).roundToInt()}%")
    }
    if (stats.longestStreak > 0) {
        appendLine("longest streak: ${stats.longestStreak} days in a row")
    }
    stats.busiestDay?.let { day ->
        val label = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        appendLine("busiest day: $label, ${formatHoursMinutes(stats.busiestDayMs)}")
    }
    if (stats.peakHour >= 0) {
        appendLine("peak hour: ${hourLabel(stats.peakHour)}")
    }
    if (stats.goalTimeMs > 0L) {
        appendLine("in goal apps: ${formatHoursMinutes(stats.goalTimeMs)}")
    }
    if (stats.shieldTimeMs > 0L) {
        appendLine("behind a shield: ${formatHoursMinutes(stats.shieldTimeMs)}")
    }
    stats.firstTrackedDate?.let { first ->
        appendLine("tracking since ${first.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))}")
    }
    appendLine()
    append("counted on this device, nothing leaves it")
}

internal fun shareRecap(context: Context, stats: RecapStats) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${stats.range.label} recap")
        putExtra(Intent.EXTRA_TEXT, recapShareText(stats))
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(send, "Share recap")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

internal fun copyRecap(context: Context, stats: RecapStats) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("${stats.range.label} recap", recapShareText(stats)))
    Toast.makeText(context, "Recap copied", Toast.LENGTH_SHORT).show()
}
