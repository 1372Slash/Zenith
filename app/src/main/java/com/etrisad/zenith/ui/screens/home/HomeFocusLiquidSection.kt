package com.etrisad.zenith.ui.screens.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ExpressiveLiquidShapeTile
import com.etrisad.zenith.ui.components.ExpressiveLiquidTone
import com.etrisad.zenith.ui.components.ShieldSortHeader
import com.etrisad.zenith.ui.components.UninstalledAppCard
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.expressiveLiquidPaletteFor
import com.etrisad.zenith.ui.components.expressiveShapeCount
import com.etrisad.zenith.ui.components.focus.EmptyFocusMessage
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.focus.appIconShape
import com.etrisad.zenith.ui.components.focus.isWebsiteType
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.viewmodel.ShieldSortType
import kotlin.math.abs

internal data class HomeFocusBadgeMetrics(
    val fillFraction: Float,
    val totalLimitMillis: Long,
    val remainingMillis: Long,
    val elapsedMillis: Long,
    val remainingUses: Int,
    val maxUsesPerPeriod: Int,
    val isSessionPromptOnly: Boolean,
    val isEffectivelyPaused: Boolean,
    val usesExhausted: Boolean,
    val remainingResetMillis: Long,
    val isLocked: Boolean,
    val isCritical: Boolean,
    val isGoalComplete: Boolean
)

internal data class HoneycombCell<T>(
    val item: T,
    val rowIndex: Int,
    val colIndex: Int,
    val xCenter: Double,
    val shapeIndex: Int,
    val toneIndex: Int
)

internal data class HoneycombRow<T>(
    val rowIndex: Int,
    val cells: List<HoneycombCell<T>>
)

internal enum class HomeFocusFilterMode {
    ALL,
    APPS,
    WEBSITES
}

internal fun resolveEffectiveHomeFocusFilter(
    requested: HomeFocusFilterMode,
    hasAnyWebsite: Boolean
): HomeFocusFilterMode = if (hasAnyWebsite) requested else HomeFocusFilterMode.ALL

@Composable
internal fun CompactWebsiteAccessibilityBanner(
    message: String,
    actionLabel: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        },
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.AccessibilityNew,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = colorScheme.primary,
                shape = CircleShape
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
internal fun HomeFocusFilterChip(
    selected: HomeFocusFilterMode,
    onSelect: (HomeFocusFilterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val options = listOf(
        strings.t(StringKey.Home.filterAll) to HomeFocusFilterMode.ALL,
        strings.t(StringKey.Home.filterApps) to HomeFocusFilterMode.APPS,
        strings.t(StringKey.Home.filterWebsites) to HomeFocusFilterMode.WEBSITES
    )
    val activeFilter = selected != HomeFocusFilterMode.ALL
    ZenithDropdown(
        options = options,
        selectedOption = selected,
        onOptionSelected = onSelect,
        modifier = modifier,
        width = 128.dp,
        height = 40.dp,
        shape = CircleShape,
        containerColor = if (activeFilter) {
            colorScheme.secondaryContainer
        } else {
            colorScheme.surfaceContainerLow
        }
    )
}

internal fun sortHomeFocusItems(
    items: List<ShieldEntity>,
    sortType: ShieldSortType
): List<ShieldEntity> = when (sortType) {
    ShieldSortType.ALPHABETICAL -> items.sortedBy { it.appName.lowercase() }
    ShieldSortType.REMAINING_TIME -> items.sortedBy { shield ->
        if (shield.timeLimitMinutes > 0) {
            shield.remainingTimeMillis.toDouble() / (shield.timeLimitMinutes * 60_000L)
        } else {
            0.0
        }
    }
}

internal fun buildCircularHoneycombRowSizes(
    total: Int,
    wideRowCount: Int
): List<Int> {
    if (total <= 0) return emptyList()
    val wide = wideRowCount.coerceAtLeast(3)
    val narrow = wide - 1

    if (wide == 3) {
        when (total) {
            1 -> return listOf(1)
            2 -> return listOf(2)
            3 -> return listOf(3)
            4 -> return listOf(1, 2, 1)
            5 -> return listOf(2, 3)
            6 -> return listOf(2, 3, 1)
            7 -> return listOf(2, 3, 2)
            8 -> return listOf(3, 2, 3)
            9 -> return listOf(3, 2, 3, 1)
            10 -> return listOf(3, 2, 3, 2)
            11 -> return listOf(3, 2, 3, 2, 1)
        }
    } else if (total <= wide) {
        return listOf(total)
    }

    val cycle = wide + narrow
    val startNarrow = total > wide && (total % cycle == narrow)
    val sizes = mutableListOf<Int>()
    var remaining = total
    var useNarrow = startNarrow
    while (remaining > 0) {
        val capacity = if (useNarrow) narrow else wide
        val take = remaining.coerceAtMost(capacity)
        sizes.add(take)
        remaining -= take
        useNarrow = !useNarrow
    }
    return sizes
}

internal fun <T> buildHoneycombRows(
    items: List<T>,
    wideRowCount: Int,
    idOf: (T) -> String,
    toneStartOffset: Int = 0
): List<HoneycombRow<T>> {
    if (items.isEmpty()) return emptyList()
    val rowSizes = buildCircularHoneycombRowSizes(items.size, wideRowCount)
    val shapeCount = expressiveShapeCount().coerceAtLeast(1)

    val rows = mutableListOf<HoneycombRow<T>>()
    var cursor = 0
    rowSizes.forEachIndexed { rowIndex, rowSize ->
        val prevCells = rows.lastOrNull()?.cells
        val rowCells = ArrayList<HoneycombCell<T>>(rowSize)

        for (col in 0 until rowSize) {
            val item = items[cursor + col]
            val id = idOf(item)
            val xCenter = col - (rowSize - 1) / 2.0

            val forbiddenShapes = mutableSetOf<Int>()
            val forbiddenTones = mutableSetOf<Int>()

            rowCells.lastOrNull()?.let { left ->
                forbiddenShapes.add(left.shapeIndex)
                forbiddenTones.add(left.toneIndex)
            }
            prevCells?.forEach { prev ->
                if (abs(prev.xCenter - xCenter) <= 0.75) {
                    forbiddenShapes.add(prev.shapeIndex)
                    forbiddenTones.add(prev.toneIndex)
                }
            }

            var shapeIndex = (id.hashCode() and 0x7fffffff) % shapeCount
            var shapeGuard = 0
            while (shapeIndex in forbiddenShapes && shapeGuard < shapeCount) {
                shapeIndex = (shapeIndex + 1) % shapeCount
                shapeGuard++
            }

            val latticeTone = if (rowSize % 2 == 1) {
                (((kotlin.math.round(xCenter).toInt() + 1 + toneStartOffset) % 3) + 3) % 3
            } else {
                (((kotlin.math.floor(xCenter).toInt() + 3 + toneStartOffset) % 3) + 3) % 3
            }
            var toneIndex = latticeTone
            var toneGuard = 0
            while (toneIndex in forbiddenTones && toneGuard < 3) {
                toneIndex = (toneIndex + 1) % 3
                toneGuard++
            }

            rowCells.add(
                HoneycombCell(
                    item = item,
                    rowIndex = rowIndex,
                    colIndex = col,
                    xCenter = xCenter,
                    shapeIndex = shapeIndex,
                    toneIndex = toneIndex
                )
            )
        }

        rows.add(HoneycombRow(rowIndex = rowIndex, cells = rowCells))
        cursor += rowSize
    }
    return rows
}

internal fun computeHomeFocusBadgeMetrics(
    shield: ShieldEntity,
    nowMillis: Long
): HomeFocusBadgeMetrics {
    val isEffectivelyPaused = shield.isPaused &&
        (shield.pauseEndTimestamp == 0L || nowMillis < shield.pauseEndTimestamp)
    val nextResetTimestamp = shield.lastPeriodResetTimestamp + (shield.refreshPeriodMinutes * 60_000L)
    val remainingResetMillis = (nextResetTimestamp - nowMillis).coerceAtLeast(0L)
    val periodExpired = shield.lastPeriodResetTimestamp > 0L && remainingResetMillis <= 0L
    val effectivePeriodUses = if (periodExpired) 0 else shield.currentPeriodUses
    val remainingUses = (shield.maxUsesPerPeriod - effectivePeriodUses).coerceAtLeast(0)
    val isSessionPromptOnly = shield.type == FocusType.SHIELD && !shield.hasTimeLimit
    val usesExhausted = effectivePeriodUses >= shield.maxUsesPerPeriod && shield.maxUsesPerPeriod > 0
    val isLocked = isEffectivelyPaused || (usesExhausted && remainingResetMillis > 0L)

    val totalLimitMillis = (shield.timeLimitMinutes.toLong() * 60_000L).coerceAtLeast(0L)
    val remainingMillis = shield.remainingTimeMillis.coerceIn(0L, totalLimitMillis)
    val elapsedMillis = (totalLimitMillis - remainingMillis).coerceAtLeast(0L)

    val fillFraction = when {
        shield.type == FocusType.GOAL -> {
            if (totalLimitMillis > 0L) {
                (elapsedMillis.toFloat() / totalLimitMillis.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
        }
        isSessionPromptOnly -> {
            if (shield.maxUsesPerPeriod > 0) {
                (remainingUses.toFloat() / shield.maxUsesPerPeriod.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
        else -> {
            if (totalLimitMillis > 0L) {
                (remainingMillis.toFloat() / totalLimitMillis.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    val isCritical = shield.type == FocusType.SHIELD &&
        !isEffectivelyPaused &&
        ((usesExhausted && remainingResetMillis > 0L) || fillFraction < 0.2f)
    val isGoalComplete = shield.type == FocusType.GOAL &&
        totalLimitMillis > 0L &&
        remainingMillis <= 0L

    return HomeFocusBadgeMetrics(
        fillFraction = fillFraction,
        totalLimitMillis = totalLimitMillis,
        remainingMillis = remainingMillis,
        elapsedMillis = elapsedMillis,
        remainingUses = remainingUses,
        maxUsesPerPeriod = shield.maxUsesPerPeriod,
        isSessionPromptOnly = isSessionPromptOnly,
        isEffectivelyPaused = isEffectivelyPaused,
        usesExhausted = usesExhausted,
        remainingResetMillis = remainingResetMillis,
        isLocked = isLocked,
        isCritical = isCritical,
        isGoalComplete = isGoalComplete
    )
}

internal fun formatCompactHomeDuration(millis: Long): String {
    if (millis <= 0L) return "0m"
    val totalSeconds = millis / 1_000L
    if (totalSeconds < 60L) return "${totalSeconds}s"
    val totalMinutes = millis / 60_000L
    if (totalMinutes < 60L) return "${totalMinutes}m"
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return if (mins == 0L) "${hours}h" else "${hours}h ${mins}m"
}

fun LazyListScope.homeFocusLiquidSection(
    key: String,
    title: String,
    shields: List<ShieldEntity>,
    sortType: ShieldSortType,
    onSortTypeChange: (ShieldSortType) -> Unit,
    includeApps: Boolean,
    includeWebsites: Boolean,
    onClick: (AppClickTarget) -> Unit,
    sharedOrigin: String? = null,
    nowMillis: Long = System.currentTimeMillis(),
    uninstalledPackages: Set<String> = emptySet(),
    onDeleteShield: (ShieldEntity) -> Unit = {},
    onDismissUninstalled: (String) -> Unit = {},
    showHeader: Boolean = true,
    showTypeBadge: Boolean = true,
    toneStartOffset: Int = 0
) {
    if (showHeader) {
        item(key = "${key}_header") {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                ShieldSortHeader(
                    title = title,
                    currentSortType = sortType,
                    onSortTypeChange = onSortTypeChange
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    item(key = "${key}_expressive_honeycomb") {
        val currentItems = remember(shields, includeApps, includeWebsites, sortType) {
            sortHomeFocusItems(
                items = shields.filter { shield ->
                    if (shield.isWebsiteType()) includeWebsites else includeApps
                },
                sortType = sortType
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(
                visible = currentItems.isEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    val strings = LocalAppStrings.current
                    EmptyFocusMessage(message = strings.t(StringKey.Home.noActiveFocus))
                }
            }

            if (currentItems.isNotEmpty()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    val wideRowCount = when {
                        maxWidth >= 620.dp -> 5
                        maxWidth >= 460.dp -> 4
                        else -> 3
                    }
                    val horizontalGap = 8.dp
                    val verticalGap = 8.dp
                    val cellWidth = ((maxWidth - horizontalGap * (wideRowCount - 1)) / wideRowCount)
                        .coerceIn(88.dp, 118.dp)
                    val shapeSize = (cellWidth - 2.dp).coerceIn(86.dp, 112.dp)

                    val honeycombRows = remember(currentItems, wideRowCount, toneStartOffset) {
                        buildHoneycombRows(
                            items = currentItems,
                            wideRowCount = wideRowCount,
                            idOf = { "${it.type.name}_${it.packageName}" },
                            toneStartOffset = toneStartOffset
                        )
                    }

                    AnimatedHoneycombLayout(
                        rows = honeycombRows,
                        cellIdOf = { "${it.type.name}_${it.packageName}" },
                        cellWidth = cellWidth,
                        horizontalGap = horizontalGap,
                        verticalGap = verticalGap,
                        modifier = Modifier.fillMaxWidth()
                    ) { cell ->
                        HomeFocusExpressiveBadge(
                            shield = cell.item,
                            toneIndex = cell.toneIndex,
                            shapeIndex = cell.shapeIndex,
                            shapeSize = shapeSize,
                            showTypeBadge = showTypeBadge,
                            nowMillis = nowMillis,
                            sharedOrigin = sharedOrigin,
                            onClick = onClick,
                            modifier = Modifier.width(cellWidth)
                        )
                    }
                }
            }

            val uninstalledItems = remember(currentItems, uninstalledPackages) {
                currentItems.filter { it.packageName in uninstalledPackages }
            }
            if (uninstalledItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uninstalledItems.forEach { shield ->
                        UninstalledAppCard(
                            appName = shield.appName,
                            onDelete = { onDeleteShield(shield) },
                            onDismissToday = { onDismissUninstalled(shield.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> AnimatedHoneycombLayout(
    rows: List<HoneycombRow<T>>,
    cellIdOf: (T) -> String,
    cellWidth: Dp,
    horizontalGap: Dp,
    verticalGap: Dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (HoneycombCell<T>) -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val cellWidthPx = with(density) { cellWidth.roundToPx() }
    val horizontalGapPx = with(density) { horizontalGap.roundToPx() }
    val verticalGapPx = with(density) { verticalGap.roundToPx() }

    val allCells = remember(rows) { rows.flatMap { it.cells } }
    val activeIds = remember(allCells) { allCells.map { cellIdOf(it.item) }.toSet() }
    val offsetMap = remember { mutableMapOf<String, Animatable<IntOffset, AnimationVector2D>>() }
    val lastTargetMap = remember { mutableMapOf<String, IntOffset>() }
    var targetTotalHeight by remember { mutableIntStateOf(0) }
    var hasInitializedHeight by remember { mutableStateOf(false) }

    LaunchedEffect(activeIds) {
        offsetMap.keys.retainAll(activeIds)
        lastTargetMap.keys.retainAll(activeIds)
    }

    val animatedHeight by animateIntAsState(
        targetValue = targetTotalHeight,
        animationSpec = ZenithMotion.defaultSpatial(durationScale = durationScale),
        label = "HoneycombHeight"
    )

    Layout(
        modifier = modifier,
        content = {
            allCells.forEach { cell ->
                val id = cellIdOf(cell.item)
                key(id) {
                    var entered by remember { mutableStateOf(reduceMotion) }
                    LaunchedEffect(Unit) { entered = true }
                    val enterScale by animateFloatAsState(
                        targetValue = if (entered || reduceMotion) 1f else 0.78f,
                        animationSpec = ZenithMotion.defaultSpatial(durationScale = durationScale),
                        label = "HoneycombCellEnterScale"
                    )
                    val enterAlpha by animateFloatAsState(
                        targetValue = if (entered || reduceMotion) 1f else 0f,
                        animationSpec = ZenithMotion.fastEffects(durationScale = durationScale),
                        label = "HoneycombCellEnterAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .layoutId(id)
                            .graphicsLayer {
                                scaleX = enterScale
                                scaleY = enterScale
                                alpha = enterAlpha
                            }
                    ) {
                        itemContent(cell)
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val layoutWidth = constraints.maxWidth
        val childConstraints = Constraints(
            minWidth = cellWidthPx,
            maxWidth = cellWidthPx,
            minHeight = 0,
            maxHeight = Constraints.Infinity
        )
        val placeablesById = measurables.associate { measurable ->
            val id = measurable.layoutId as String
            id to measurable.measure(childConstraints)
        }

        val targetOffsets = LinkedHashMap<String, IntOffset>(allCells.size)
        var currentY = 0
        rows.forEachIndexed { rowIdx, row ->
            val count = row.cells.size
            val rowWidth = count * cellWidthPx + (count - 1).coerceAtLeast(0) * horizontalGapPx
            val startX = ((layoutWidth - rowWidth) / 2).coerceAtLeast(0)
            var rowHeight = 0
            row.cells.forEachIndexed { colIdx, cell ->
                val id = cellIdOf(cell.item)
                val placeable = placeablesById[id]
                if (placeable != null) {
                    if (placeable.height > rowHeight) rowHeight = placeable.height
                    val x = startX + colIdx * (cellWidthPx + horizontalGapPx)
                    targetOffsets[id] = IntOffset(x, currentY)
                }
            }
            currentY += rowHeight
            if (rowIdx < rows.lastIndex) {
                currentY += verticalGapPx
            }
        }

        val desiredHeight = currentY.coerceAtLeast(0)
        if (!isLookingAhead) {
            if (!hasInitializedHeight && desiredHeight > 0) {
                targetTotalHeight = desiredHeight
                hasInitializedHeight = true
            } else if (targetTotalHeight != desiredHeight) {
                targetTotalHeight = desiredHeight
            }
        }

        val finalHeight = if (reduceMotion || isLookingAhead || !hasInitializedHeight || animatedHeight == 0) {
            desiredHeight
        } else {
            animatedHeight.coerceAtLeast(0)
        }

        layout(layoutWidth, finalHeight) {
            targetOffsets.forEach { (id, targetOffset) ->
                val placeable = placeablesById[id] ?: return@forEach
                if (isLookingAhead) {
                    placeable.placeRelative(targetOffset.x, targetOffset.y)
                } else {
                    val anim = offsetMap.getOrPut(id) {
                        lastTargetMap[id] = targetOffset
                        Animatable(targetOffset, IntOffset.VectorConverter)
                    }
                    if (lastTargetMap[id] != targetOffset) {
                        lastTargetMap[id] = targetOffset
                        scope.launch {
                            if (reduceMotion) {
                                anim.snapTo(targetOffset)
                            } else {
                                anim.animateTo(
                                    targetValue = targetOffset,
                                    animationSpec = ZenithMotion.defaultSpatial(durationScale = durationScale)
                                )
                            }
                        }
                    }
                    val currentPos = if (reduceMotion) targetOffset else anim.value
                    placeable.placeRelative(currentPos.x, currentPos.y)
                }
            }
        }
    }
}

@Composable
private fun HomeFocusExpressiveBadge(
    shield: ShieldEntity,
    toneIndex: Int,
    shapeIndex: Int,
    shapeSize: Dp,
    showTypeBadge: Boolean,
    nowMillis: Long,
    sharedOrigin: String?,
    onClick: (AppClickTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val metrics = remember(
        shield.type,
        shield.isPaused,
        shield.pauseEndTimestamp,
        shield.lastPeriodResetTimestamp,
        shield.refreshPeriodMinutes,
        shield.currentPeriodUses,
        shield.maxUsesPerPeriod,
        shield.hasTimeLimit,
        shield.timeLimitMinutes,
        shield.remainingTimeMillis,
        nowMillis
    ) {
        computeHomeFocusBadgeMetrics(shield, nowMillis)
    }

    val palette = expressiveLiquidPaletteFor(
        index = toneIndex,
        colorScheme = colorScheme,
        toneOverride = if (metrics.isCritical) ExpressiveLiquidTone.ERROR else null
    )

    val isWebsite = shield.isWebsiteType()
    val iconShape = appIconShape(isWebsite)
    val saturation by animateFloatAsState(
        targetValue = if (metrics.isLocked) 0f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "HomeBadgeSaturation"
    )
    val iconAlpha by animateFloatAsState(
        targetValue = if (metrics.isLocked) 0.6f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "HomeBadgeAlpha"
    )
    val colorFilter = remember(saturation) {
        val matrix = ColorMatrix().apply { setToSaturation(saturation) }
        ColorFilter.colorMatrix(matrix)
    }

    val containerSharedKey = remember(shield.packageName, sharedOrigin) {
        appContainerSharedKey(shield.packageName, sharedOrigin)
    }
    val iconSharedKey = remember(shield.packageName, sharedOrigin) {
        appIconSharedKey(shield.packageName, sharedOrigin)
    }
    val titleSharedKey = remember(shield.packageName, sharedOrigin) {
        appTitleSharedKey(shield.packageName, sharedOrigin)
    }

    val primaryText = when {
        shield.type == FocusType.GOAL -> formatCompactHomeDuration(metrics.elapsedMillis)
        metrics.usesExhausted && metrics.remainingResetMillis > 0L ->
            "0/${metrics.maxUsesPerPeriod}"
        metrics.isSessionPromptOnly ->
            "${metrics.remainingUses}/${metrics.maxUsesPerPeriod}"
        else -> formatCompactHomeDuration(metrics.remainingMillis)
    }
    val secondaryText = when {
        shield.type == FocusType.GOAL && metrics.isGoalComplete ->
            strings.t(StringKey.Home.focusGoalDone)
        shield.type == FocusType.GOAL ->
            strings.t(
                StringKey.Home.focusGoalToTarget,
                formatCompactHomeDuration(metrics.totalLimitMillis)
            )
        metrics.isEffectivelyPaused ->
            strings.t(StringKey.Home.focusShieldPaused)
        metrics.usesExhausted && metrics.remainingResetMillis > 0L ->
            strings.t(
                StringKey.Home.focusShieldReset,
                formatCompactHomeDuration(metrics.remainingResetMillis)
            )
        metrics.isSessionPromptOnly ->
            strings.t(StringKey.Home.focusShieldUses)
        else -> strings.t(StringKey.Home.left)
    }

    val isFull = metrics.fillFraction >= 0.995f
    val hasFill = metrics.fillFraction > 0.001f
    val isCompactShape = shapeSize < 96.dp
    val iconBoxSize = if (isCompactShape) 28.dp else 34.dp
    val iconImageSize = if (isCompactShape) 26.dp else 32.dp
    val innerGap = if (isCompactShape) 2.dp else 3.dp
    val primaryStyle = if (isCompactShape) {
        MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, lineHeight = 13.sp)
    } else {
        MaterialTheme.typography.titleSmall.copy(
            lineHeight = MaterialTheme.typography.titleSmall.fontSize * 1.08f
        )
    }
    val secondaryStyle = if (isCompactShape) {
        MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 10.5.sp)
    } else {
        MaterialTheme.typography.labelSmall.copy(
            lineHeight = MaterialTheme.typography.labelSmall.fontSize * 1.08f
        )
    }

    ExpressiveLiquidShapeTile(
        itemKey = "${shield.type.name}_${shield.packageName}",
        progress = metrics.fillFraction,
        index = toneIndex,
        shapeIndex = shapeIndex,
        palette = palette,
        modifier = modifier,
        shapeModifier = Modifier.appSharedBounds(
            key = containerSharedKey,
            zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
            animatePlaceholderSize = false,
            enter = AppSharedTransition.containerEnter,
            exit = AppSharedTransition.containerExit
        ),
        shapeSize = shapeSize,
        shapeInnerHorizontalPadding = if (isCompactShape) 8.dp else 10.dp,
        shapeInnerVerticalPadding = if (isCompactShape) 5.dp else 8.dp,
        animateOnEnter = false,
        onClick = {
            onClick(
                AppClickTarget(
                    packageName = shield.packageName,
                    appName = shield.appName,
                    sharedOrigin = sharedOrigin,
                    streak = shield.currentStreak
                )
            )
        },
        shapeContent = { displayProgress ->
            val valueColor = when {
                metrics.isCritical -> palette.accentColor
                isFull || displayProgress >= 0.78f -> palette.onLiquidColor
                hasFill -> colorScheme.onSurface
                else -> colorScheme.onSurface.copy(alpha = 0.72f)
            }
            val subtextColor = when {
                metrics.isCritical -> palette.accentColor.copy(alpha = 0.85f)
                isFull || displayProgress >= 0.58f -> palette.onLiquidColor.copy(alpha = 0.82f)
                hasFill -> colorScheme.onSurfaceVariant
                else -> colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .size(iconBoxSize)
                        .appSharedBounds(
                            key = iconSharedKey,
                            scaleToBounds = true,
                            zIndexInOverlay = AppSharedTransition.Z_ICON
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data("app-icon://${shield.packageName}")
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(iconImageSize)
                            .then(
                                if (isWebsite) {
                                    Modifier.background(colorScheme.surfaceVariant, iconShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clip(iconShape),
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        alpha = iconAlpha,
                        error = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(iconShape)
                                    .background(colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                ZenithIcon(
                                    symbol = if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = iconAlpha),
                                    modifier = Modifier.size(if (isCompactShape) 16.dp else 20.dp)
                                )
                            }
                        }
                    )

                    if (metrics.isLocked) {
                        val badgeIcon = if (metrics.isEffectivelyPaused) {
                            ZenithIcons.Pause
                        } else {
                            ZenithIcons.History
                        }
                        val badgeTint = if (metrics.isEffectivelyPaused) {
                            colorScheme.secondary
                        } else {
                            colorScheme.error
                        }
                        Surface(
                            color = colorScheme.surface,
                            shape = CircleShape,
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                                .size(if (isCompactShape) 13.dp else 15.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ZenithIcon(
                                    symbol = badgeIcon,
                                    contentDescription = null,
                                    tint = badgeTint,
                                    modifier = Modifier.size(if (isCompactShape) 8.dp else 9.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(innerGap))
                Text(
                    text = primaryText,
                    style = primaryStyle,
                    fontWeight = FontWeight.Black,
                    color = valueColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = secondaryText,
                    style = secondaryStyle,
                    fontWeight = FontWeight.Medium,
                    color = subtextColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        belowContent = {
            val hasStreak = shield.currentStreak > 0
            if (showTypeBadge || hasStreak) {
                Spacer(modifier = Modifier.height(4.dp))
                val isGoal = shield.type == FocusType.GOAL
                val badgeBg = when {
                    metrics.isCritical -> colorScheme.errorContainer
                    isGoal -> colorScheme.tertiaryContainer
                    else -> colorScheme.secondaryContainer
                }
                val badgeFg = when {
                    metrics.isCritical -> colorScheme.onErrorContainer
                    isGoal -> colorScheme.onTertiaryContainer
                    else -> colorScheme.onSecondaryContainer
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        if (isCompactShape) 2.dp else 3.dp,
                        Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (showTypeBadge) {
                        Surface(
                            shape = CircleShape,
                            color = badgeBg,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = if (isCompactShape) 5.dp else 6.dp,
                                    vertical = 2.dp
                                )
                            ) {
                                ZenithIcon(
                                    symbol = if (isGoal) ZenithIcons.Flag else ZenithIcons.Shield,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(10.dp),
                                    filled = true
                                )
                                Text(
                                    text = if (isGoal) {
                                        strings.t(StringKey.Home.badgeGoal)
                                    } else {
                                        strings.t(StringKey.Home.badgeShield)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeFg,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 3.dp)
                                )
                            }
                        }
                    }
                    if (hasStreak) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = if (isCompactShape) 4.dp else 5.dp,
                                    vertical = 2.dp
                                )
                            ) {
                                ZenithIcon(
                                    symbol = ZenithIcons.LocalFireDepartment,
                                    contentDescription = strings.t(StringKey.Home.streak),
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(10.dp),
                                    filled = true
                                )
                                Text(
                                    text = "${shield.currentStreak}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(start = 1.5.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = shield.appName,
                style = MaterialTheme.typography.labelMedium.copy(
                    lineHeight = MaterialTheme.typography.labelMedium.fontSize * 1.15f
                ),
                fontWeight = FontWeight.SemiBold,
                color = if (metrics.isLocked) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                textAlign = TextAlign.Center,
                minLines = 1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .appSharedBounds(
                        key = titleSharedKey,
                        scaleToBounds = true,
                        zIndexInOverlay = AppSharedTransition.Z_TITLE
                    )
            )
        }
    )
}
