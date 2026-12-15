package com.etrisad.zenith.ui.screens.recap

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.ui.components.appCategoryIcon
import com.etrisad.zenith.ui.components.renderComposableImage
import com.etrisad.zenith.ui.components.sharePng
import com.etrisad.zenith.ui.screens.profile.AVATAR_BORDERS
import com.etrisad.zenith.ui.screens.profile.PROFILE_SHAPES
import com.etrisad.zenith.ui.screens.profile.avatarRing
import com.etrisad.zenith.ui.screens.profile.resolveShape
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import com.etrisad.zenith.ui.icons.ZenithIcon

internal const val ReportWidthDp = 400f
internal const val ReportWidthPx = 1200
private const val ReportClassicHeightDp = ReportWidthDp * (1290f / 600f)
private const val ReportStoryHeightDp = ReportWidthDp * (16f / 9f)

internal const val ReportStoryContentScale = 0.88f

private const val ReportStoryListFontScale = 1.0f
private val ReportStoryListRowHeight = 44.dp

private const val ReportFooterDp = 88f

internal suspend fun shareRecapCardImage(
    context: Context,
    colors: ColorScheme,
    typography: Typography,
    shapes: Shapes,
    username: String,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    periodLabel: String,
    stats: RecapStats?,
    isInProgress: Boolean,
    showDecorShapes: Boolean = true,
    isYouTubeMusicRatio: Boolean = false
): Boolean {
    val story = isYouTubeMusicRatio
    val heightDp = if (story) ReportStoryHeightDp else ReportClassicHeightDp
    val heightPx = (ReportWidthPx * heightDp / ReportWidthDp).toInt()
    val contentScale = if (story) ReportStoryContentScale else 1f
    val layoutWidthDp = ReportWidthDp / contentScale
    val periodHeatmap = loadRangeHeatmap(context, stats?.range)
    val yearlyHeatmap = loadTrailingYearHeatmap(context)
    val bitmap = renderComposableImage(
        context = context,
        widthPx = ReportWidthPx,
        heightPx = heightPx,
        settleFrames = 20,
        settleMillis = 64L
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
            CompositionLocalProvider(
                LocalDensity provides Density(ReportWidthPx / layoutWidthDp, fontScale = 1f)
            ) {
                val recapColors = rememberRecapColors()
                RecapTheme(recapColors) {
                    if (story) {
                        RecapStoryCard(
                            username = username,
                            avatarUri = avatarUri,
                            bannerUri = bannerUri,
                            profileShapeId = profileShapeId,
                            avatarBorderId = avatarBorderId,
                            periodLabel = periodLabel,
                            stats = stats,
                            periodHeatmap = periodHeatmap,
                            yearlyHeatmap = yearlyHeatmap,
                            isInProgress = isInProgress,
                            showDecorShapes = showDecorShapes
                        )
                    } else {
                        RecapClassicCard(
                            username = username,
                            avatarUri = avatarUri,
                            bannerUri = bannerUri,
                            profileShapeId = profileShapeId,
                            avatarBorderId = avatarBorderId,
                            periodLabel = periodLabel,
                            stats = stats,
                            periodHeatmap = periodHeatmap,
                            yearlyHeatmap = yearlyHeatmap,
                            isInProgress = isInProgress,
                            showDecorShapes = showDecorShapes
                        )
                    }
                }
            }
        }
    }
    val label = stats?.range?.label ?: periodLabel
    val caption = "$label recap, from Zenith"
    return try {
        sharePng(
            context = context,
            bitmap = bitmap,
            fileName = "zenith-recap-${stats?.range?.key ?: "card"}.png",
            caption = caption,
            chooserTitle = "Share recap card"
        )
    } finally {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}

@Composable
internal fun RecapClassicCard(
    username: String,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    periodLabel: String,
    stats: RecapStats?,
    periodHeatmap: List<ShareHeatmapDay>,
    yearlyHeatmap: List<ShareHeatmapDay>,
    isInProgress: Boolean,
    showDecorShapes: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val range = stats?.range
    val period = range?.label ?: periodLabel
    val dates = remember(range) {
        range?.let {
            val format = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
            "${it.start.format(format)} - ${it.endExclusive.minusDays(1).format(format)}"
        }.orEmpty()
    }

    val decorSeed = remember { System.nanoTime() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .clipToBounds()
    ) {
        if (showDecorShapes) {
            ShareDecor(
                layer = ShareDecorLayer.Background,
                seed = decorSeed,
                modifier = Modifier.fillMaxSize()
            )
            ShareDecor(
                layer = ShareDecorLayer.Midground,
                seed = decorSeed,
                modifier = Modifier.fillMaxSize()
            )
        }

        ReportReceipt(
            period = period,
            stats = stats,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-40).dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 22.dp)
                .padding(bottom = ReportFooterDp.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().height(116.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatHoursMinutes(stats?.totalMs ?: 0L),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Black
                        ),
                        color = cs.onSurface,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isInProgress) {
                            "Screen time so far, the period is still going"
                        } else {
                            "Screen time across ${daysLabel(stats?.daysActive ?: 0)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    stats?.let { s ->
                        val persona = resolveFocusPersona(s)
                        val shapes = recapShapeFamily()
                        val personaShape = shapes.getOrElse(persona.shapeIndex) { shapes.first() }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .aspectRatio(1f)
                                    .clip(personaShape)
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                ZenithIcon(
                                    symbol = persona.icon,
                                    contentDescription = null,
                                    tint = cs.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = persona.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = persona.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

            }

            Spacer(Modifier.height(12.dp))
            ReportStatsRow(stats)
            Spacer(Modifier.height(16.dp))
            ReportApps(stats)
            Spacer(Modifier.height(12.dp))
            ReportCategories(stats)
            Spacer(Modifier.height(14.dp))
            val yearlyHasManyMore = yearlyHeatmap.size > periodHeatmap.size * 1.5
            val rightWeight = if (yearlyHasManyMore) 2f else 1f

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = period,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    ShareYearHeatmap(
                        days = periodHeatmap,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
                Column(modifier = Modifier.weight(rightWeight)) {
                    Text(
                        text = "Yearly",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    ShareYearHeatmap(
                        days = yearlyHeatmap,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
        }

        ReportFooter(
            period = period,
            periodDates = dates,
            username = username,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            profileShapeId = profileShapeId,
            avatarBorderId = avatarBorderId,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
internal fun RecapStoryCard(
    username: String,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    periodLabel: String,
    stats: RecapStats?,
    periodHeatmap: List<ShareHeatmapDay>,
    yearlyHeatmap: List<ShareHeatmapDay>,
    isInProgress: Boolean,
    showDecorShapes: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val range = stats?.range
    val period = range?.label ?: periodLabel
    val dates = remember(range) {
        range?.let {
            val format = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
            "${it.start.format(format)} - ${it.endExclusive.minusDays(1).format(format)}"
        }.orEmpty()
    }

    val decorSeed = remember { System.nanoTime() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .clipToBounds()
    ) {
        if (showDecorShapes) {
            ShareDecor(
                layer = ShareDecorLayer.Background,
                seed = decorSeed,
                modifier = Modifier.fillMaxSize()
            )
            ShareDecor(
                layer = ShareDecorLayer.Midground,
                seed = decorSeed,
                modifier = Modifier.fillMaxSize()
            )
        }

        ReportReceipt(
            period = period,
            stats = stats,
            maxHeight = 599.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-40).dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .padding(bottom = ReportFooterDp.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatHoursMinutes(stats?.totalMs ?: 0L),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Black
                        ),
                        color = cs.onSurface,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isInProgress) {
                            "Screen time so far, the period is still going"
                        } else {
                            "Screen time across ${daysLabel(stats?.daysActive ?: 0)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    stats?.let { s ->
                        val persona = resolveFocusPersona(s)
                        val shapes = recapShapeFamily()
                        val personaShape = shapes.getOrElse(persona.shapeIndex) { shapes.first() }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .aspectRatio(1f)
                                    .clip(personaShape)
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                ZenithIcon(
                                    symbol = persona.icon,
                                    contentDescription = null,
                                    tint = cs.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = persona.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = persona.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

            }

            Spacer(Modifier.height(10.dp))
            ReportStatsRow(stats)
            Spacer(Modifier.height(14.dp))

            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = ReportStoryListFontScale)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportApps(
                        stats = stats,
                        limit = 5,
                        rowHeight = ReportStoryListRowHeight,
                        modifier = Modifier.weight(1f)
                    )
                    ReportCategories(
                        stats = stats,
                        limit = 5,
                        rowHeight = ReportStoryListRowHeight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            val yearlyHasManyMore = yearlyHeatmap.size > periodHeatmap.size * 1.5
            val rightWeight = if (yearlyHasManyMore) 2f else 1f

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = period,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    ShareYearHeatmap(
                        days = periodHeatmap,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
                Column(modifier = Modifier.weight(rightWeight)) {
                    Text(
                        text = "Yearly",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    ShareYearHeatmap(
                        days = yearlyHeatmap,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
        }

        ReportFooter(
            period = period,
            periodDates = dates,
            username = username,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            profileShapeId = profileShapeId,
            avatarBorderId = avatarBorderId,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun ReportFooter(
    period: String,
    periodDates: String,
    username: String,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val dim = cs.onSurfaceVariant.copy(alpha = 0.6f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ReportFooterDp.dp)
    ) {
        ReportProfileTile(
            username = username,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            profileShapeId = profileShapeId,
            avatarBorderId = avatarBorderId,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
        Column(
            modifier = Modifier
                                    .align(Alignment.BottomStart)
                    .padding(start = 22.dp, end = 206.dp, bottom = 10.dp)
        ) {
            Text(
                text = period,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = periodDates,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_zenith),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(dim),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Zenith",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = dim,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ReportReceipt(
    period: String,
    stats: RecapStats?,
    maxHeight: Dp = 1000.dp,
    modifier: Modifier = Modifier
) {
    val recap = LocalRecapColors.current
    val density = LocalDensity.current
    val maxWPx = with(density) { 150.dp.roundToPx() }
    val maxHPx = with(density) { maxHeight.roundToPx() }
    SubcomposeLayout(modifier = modifier) { constraints ->
                val placeables = subcompose("receipt") {
            Receipt(
                period = period,
                stats = stats,
                colors = recap,
                fitContent = true,
                modifier = Modifier.graphicsLayer { rotationZ = -25f }
            )
        }.map { it.measure(Constraints()) }
        val placeable = placeables.first()
        val scale = minOf(
            maxWPx.toFloat() / placeable.width.coerceAtLeast(1),
            maxHPx.toFloat() / placeable.height.coerceAtLeast(1)
        ).coerceAtMost(1f)
        val scaledW = (placeable.width * scale).roundToInt().coerceAtLeast(1)
        val scaledH = (placeable.height * scale).roundToInt().coerceAtLeast(1)
        layout(scaledW, scaledH) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@Composable
private fun ReportStatsRow(stats: RecapStats?) {
    val cs = MaterialTheme.colorScheme
    val items = listOf(
        "Average day" to formatHoursMinutes(stats?.averageActiveDayMs ?: 0L),
        "Busiest day" to formatHoursMinutes(stats?.busiestDayMs ?: 0L),
        "Longest streak" to "${stats?.longestStreak ?: 0} days"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { index, (label, value) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(rowGroupShape(index, items.size))
                    .background(cs.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReportApps(
    stats: RecapStats?,
    limit: Int = 5,
    rowHeight: Dp? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val apps = stats?.topApps?.take(limit).orEmpty()
    Column(modifier = modifier) {
        SectionTitle("Most used apps")
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            apps.forEachIndexed { index, app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (rowHeight != null) Modifier.height(rowHeight) else Modifier)
                        .clip(columnGroupShape(index, apps.size))
                        .background(cs.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RecapIcon(
                        pkg = app.packageName,
                        shape = recapShapeOf(app.packageName),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatHoursMinutes(app.totalMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            if (apps.isEmpty()) {
                Text(
                    text = "No app history in this period",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReportCategories(
    stats: RecapStats?,
    limit: Int = 5,
    rowHeight: Dp? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val categories = stats?.categories?.take(limit).orEmpty()
    Column(modifier = modifier) {
        SectionTitle("Categories")
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categories.forEachIndexed { index, share ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (rowHeight != null) Modifier.height(rowHeight) else Modifier)
                        .clip(columnGroupShape(index, categories.size))
                        .background(cs.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(recapShapeOf(share.category.id))
                            .background(recapCategoryColor(share.category)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = appCategoryIcon(share.category),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = share.category.label,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(share.fraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            if (categories.isEmpty()) {
                Text(
                    text = "No categories in this period",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun ReportProfileTile(
    username: String,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val name = username.trim().ifBlank { "You" }
    val equippedShape = remember(profileShapeId) {
        PROFILE_SHAPES.find { it.id == profileShapeId } ?: PROFILE_SHAPES.first()
    }
    val profileShape = equippedShape.resolveShape()
    val avatarBorder = remember(avatarBorderId) { AVATAR_BORDERS.find { it.id == avatarBorderId } }
    val bannerFile = remember(bannerUri) {
        if (bannerUri.isNotBlank()) File(bannerUri) else null
    }

    Box(
        modifier = modifier
            .width(196.dp)
            .height(ReportFooterDp.dp)
            .clip(RoundedCornerShape(topStart = 30.dp))
            .background(cs.surfaceContainerHigh),
        contentAlignment = Alignment.CenterStart
    ) {
        if (bannerFile != null && bannerFile.exists()) {
            AsyncImage(
                model = bannerFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .background(cs.surfaceContainerHigh)
                    .drawWithCache {
                        val horizontal = Brush.horizontalGradient(
                            colors = listOf(
                                cs.background,
                                cs.background.copy(alpha = 0.94f),
                                cs.background.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            startX = 0f,
                            endX = size.width * 0.88f
                        )
                        val vertical = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                cs.background.copy(alpha = 0.45f),
                                cs.background.copy(alpha = 0.85f)
                            ),
                            startY = size.height * 0.35f,
                            endY = size.height
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(horizontal)
                            drawRect(vertical)
                        }
                    }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .then(
                        if (avatarBorder != null) {
                            Modifier
                                .avatarRing(
                                    border = avatarBorder,
                                    width = 3.dp,
                                    fallback = SolidColor(cs.primary.copy(alpha = 0.3f)),
                                    animate = false,
                                    shape = profileShape
                                )
                                .padding(3.dp)
                        } else {
                            Modifier
                        }
                    )
                    .clip(profileShape)
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val avatarFile = remember(avatarUri) {
                    if (avatarUri.isNotBlank()) File(avatarUri) else null
                }
                if (avatarFile != null && avatarFile.exists()) {
                    AsyncImage(
                        model = avatarFile,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = name.firstOrNull()?.uppercase() ?: "Z",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun columnGroupShape(index: Int, count: Int): Shape {
    val outer = 18.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer
        )
        else -> RoundedCornerShape(inner)
    }
}

private fun rowGroupShape(index: Int, count: Int): Shape {
    val outer = 18.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer
        )
        else -> RoundedCornerShape(inner)
    }
}
