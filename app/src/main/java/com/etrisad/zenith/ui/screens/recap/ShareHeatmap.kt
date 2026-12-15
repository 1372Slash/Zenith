package com.etrisad.zenith.ui.screens.recap

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.model.recap.RecapRange
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

internal data class ShareHeatmapDay(val date: LocalDate, val totalMs: Long)

internal suspend fun loadTrailingYearHeatmap(context: Context): List<ShareHeatmapDay> {
    val app = context.applicationContext as? ZenithApplication ?: return emptyList()
    val rows = runCatching { app.recapRepository.trailingDailyTotals() }.getOrNull() ?: return emptyList()
    return rows.map { (date, totalMs) -> ShareHeatmapDay(date, totalMs) }
}

internal suspend fun loadRangeHeatmap(context: Context, range: RecapRange?): List<ShareHeatmapDay> {
    if (range == null) return emptyList()
    val app = context.applicationContext as? ZenithApplication ?: return emptyList()
    val rows = runCatching { app.recapRepository.rangeDailyTotals(range) }.getOrNull() ?: return emptyList()
    return rows.map { (date, totalMs) -> ShareHeatmapDay(date, totalMs) }
}

internal fun trimHeatmapDays(days: List<ShareHeatmapDay>): List<ShareHeatmapDay> {
    if (days.isEmpty()) return emptyList()
    val firstNonZero = days.indexOfFirst { it.totalMs > 0L }
    val lastNonZero = days.indexOfLast { it.totalMs > 0L }
    if (firstNonZero == -1 || lastNonZero == -1) return emptyList()
    return days.subList(firstNonZero, lastNonZero + 1)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun heatmapShapes(): List<Shape> = listOf(
    MaterialShapes.Arch.toShape(),
    MaterialShapes.Arrow.toShape(),
    MaterialShapes.Boom.toShape(),
    MaterialShapes.Bun.toShape(),
    MaterialShapes.Burst.toShape(),
    MaterialShapes.Circle.toShape(),
    MaterialShapes.ClamShell.toShape(),
    MaterialShapes.Clover4Leaf.toShape(),
    MaterialShapes.Clover8Leaf.toShape(),
    MaterialShapes.Cookie12Sided.toShape(),
    MaterialShapes.Cookie4Sided.toShape(),
    MaterialShapes.Cookie6Sided.toShape(),
    MaterialShapes.Cookie7Sided.toShape(),
    MaterialShapes.Cookie9Sided.toShape(),
    MaterialShapes.Diamond.toShape(),
    MaterialShapes.Fan.toShape(),
    MaterialShapes.Flower.toShape(),
    MaterialShapes.Gem.toShape(),
    MaterialShapes.Ghostish.toShape(),
    MaterialShapes.Heart.toShape(),
    MaterialShapes.Oval.toShape(),
    MaterialShapes.Pentagon.toShape(),
    MaterialShapes.Pill.toShape(),
    MaterialShapes.PixelCircle.toShape(),
    MaterialShapes.PixelTriangle.toShape(),
    MaterialShapes.Puffy.toShape(),
    MaterialShapes.PuffyDiamond.toShape(),
    MaterialShapes.SemiCircle.toShape(),
    MaterialShapes.Slanted.toShape(),
    MaterialShapes.SoftBoom.toShape(),
    MaterialShapes.SoftBurst.toShape(),
    MaterialShapes.Square.toShape(),
    MaterialShapes.Sunny.toShape(),
    MaterialShapes.Triangle.toShape(),
    MaterialShapes.VerySunny.toShape()
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ShareYearHeatmap(
    days: List<ShareHeatmapDay>,
    modifier: Modifier = Modifier,
    cellMax: Dp = 26.dp
) {
    val trimmed = remember(days) { trimHeatmapDays(days) }
    if (trimmed.isEmpty()) return

    val cs = MaterialTheme.colorScheme
    val peak = remember(trimmed) { trimmed.maxOfOrNull { it.totalMs } ?: 0L }
    val shapes = heatmapShapes()
    val totalCount = trimmed.size

    BoxWithConstraints(modifier = modifier) {
        val maxW = maxWidth
        val maxH = if (maxHeight.value.isFinite()) maxHeight else 160.dp
        val gap = if (maxH < 120.dp) 1.dp else 2.dp

        val bestCols = remember(totalCount, maxW, maxH, gap) {
            var bestC = if (totalCount <= 14) totalCount else 7
            var bestCell = -1f
            val minC = if (totalCount <= 14) totalCount else 4

            for (c in minC..maxOf(minC, totalCount)) {
                val r = (totalCount + c - 1) / c
                val cw = (maxW.value - (c - 1) * gap.value) / c
                val ch = (maxH.value - (r - 1) * gap.value) / r
                val curCell = minOf(cw, ch)
                if (curCell > bestCell) {
                    bestCell = curCell
                    bestC = c
                }
            }
            bestC
        }

        val rows = remember(trimmed, bestCols) { trimmed.chunked(bestCols) }
        val pitchByWidth = maxW / bestCols
        val pitchByHeight = maxH / rows.size
        val pitch = minOf(pitchByWidth, pitchByHeight, cellMax + gap)
        val cell = (pitch - gap).coerceAtLeast(1.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier,
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEach { day ->
                        val shape = if (day.totalMs > 0L) {
                            remember(day.date) { shapes.random() }
                        } else {
                            RoundedCornerShape(4.dp)
                        }
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .clip(shape)
                                .background(heatColor(day.totalMs, peak, cs))
                        )
                    }
                    repeat(bestCols - rowItems.size) {
                        Spacer(Modifier.size(cell))
                    }
                }
            }
        }
    }
}

private fun heatColor(totalMs: Long, peakMs: Long, cs: ColorScheme): Color {
    if (totalMs <= 0L) return cs.onSurface.copy(alpha = 0.07f)
    val fraction = if (peakMs <= 0L) 1f else (totalMs.toFloat() / peakMs).coerceIn(0f, 1f)
    val alpha = when {
        fraction < 0.2f -> 0.28f
        fraction < 0.45f -> 0.48f
        fraction < 0.7f -> 0.68f
        fraction < 0.9f -> 0.86f
        else -> 1f
    }
    return cs.primary.copy(alpha = alpha)
}
