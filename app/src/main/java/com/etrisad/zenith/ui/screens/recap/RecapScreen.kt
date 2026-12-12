package com.etrisad.zenith.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import java.time.LocalDate
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.recap.RecapAvailability
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appCategoryIcon
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.recapEntryContainerSharedKey
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.RecapArchiveEntry
import com.etrisad.zenith.ui.viewmodel.RecapViewModel
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class CardStage { Idle, Story, Locked }

@Composable
fun RecapScreen(
    viewModel: RecapViewModel,
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null
) {
    val state by viewModel.uiState.collectAsState()
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(
        initial = UserPreferences()
    )
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val time = rememberRecapTime()
    val statusBarsTop = WindowInsets.statusBars.getTop(density).toFloat()
    val topInset = if (statusBarsTop > 0f) statusBarsTop else with(density) { innerPadding.calculateTopPadding().toPx() }

    val ready = state.availability as? RecapAvailability.Ready
    val stats: RecapStats? = ready?.stats
    val today = remember { LocalDate.now() }
    val range = stats?.range
    val displayRange = range ?: RecapRange.monthOf(today)
    val lastDayOfMonth = today.lengthOfMonth()
    val isInLastWeekOfMonth = today.dayOfMonth > (lastDayOfMonth - 7)
    val isCurrentMonth = range?.kind == RecapRange.Kind.Month && range.year == today.year && range.month == today.monthValue
    val isInProgress = isCurrentMonth && !isInLastWeekOfMonth && !preferences.recapDebugForce

    var stage by remember { mutableStateOf(CardStage.Idle) }
    var story by remember { mutableStateOf<Pair<RecapStoryData, RecapAnchors>?>(null) }
    var covering by remember { mutableStateOf(false) }
    var cardRect by remember { mutableStateOf(Rect.Zero) }
    var sharingCard by remember { mutableStateOf(false) }
    var showExportRatioSheet by remember { mutableStateOf(false) }
    var periodHeatmap by remember { mutableStateOf(emptyList<ShareHeatmapDay>()) }
    var yearlyHeatmap by remember { mutableStateOf(emptyList<ShareHeatmapDay>()) }
    val scope = rememberCoroutineScope()
    val shareColors = MaterialTheme.colorScheme
    val shareTypography = MaterialTheme.typography
    val shareShapes = MaterialTheme.shapes

    LaunchedEffect(preferences.recapDebugForce) {
        viewModel.setDebugForce(preferences.recapDebugForce)
    }

    LaunchedEffect(preferences.recapDurationUseDaysHours) {
        recapDurationUseDaysHours = preferences.recapDurationUseDaysHours
    }

    LaunchedEffect(range?.key) {
        stage = CardStage.Idle
    }

    LaunchedEffect(range?.key) {
        periodHeatmap = loadRangeHeatmap(context, range)
        yearlyHeatmap = loadTrailingYearHeatmap(context)
    }

    fun startStory() {
        val data = stats ?: return
        if (cardRect == Rect.Zero) return
        stage = CardStage.Story
        story = RecapStoryData(
            stats = data,
            periodProgress = ready?.periodProgress ?: 100,
            username = preferences.userName,
            avatarUri = preferences.userAvatarUri,
            bannerUri = preferences.userBannerUri,
            profileShapeId = preferences.userProfileShape,
            avatarBorderId = preferences.userAvatarBorder,
            expressiveColors = preferences.expressiveColors
        ) to RecapAnchors(
            card = cardRect,
            topInset = topInset
        )
    }

    fun openStory() {
        if (isInProgress) {
            stage = CardStage.Locked
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            Toast.makeText(context, "This month is still in progress, keep going", Toast.LENGTH_SHORT).show()
            return
        }
        if (stats == null || stats.isEmpty) {
            stage = CardStage.Locked
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        if (stage == CardStage.Story) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        startStory()
    }

    LaunchedEffect(story) {
        if (story != null && stats != null) {
            preferencesRepository.setRecapLastOpened(stats.range.key)
        }
    }
    DisposableEffect(Unit) {
        onDispose { }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 40.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "intro") {
                Column {
                    Text(
                        text = if (range?.kind == RecapRange.Kind.Year) "Your year,\nin focus." else "Your month,\nin focus.",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Explore your screen time, app habits, and focus highlights.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "card") {
                val canPlay = stats != null && !stats.isEmpty
                val recapCardKey = remember(sharedOrigin) {
                    recapEntryContainerSharedKey(sharedOrigin)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .appSharedBounds(
                            key = recapCardKey,
                            zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                            clipShape = RoundedCornerShape(24.dp)
                        )
                        .graphicsLayer { alpha = if (covering) 0f else 1f }
                        .onGloballyPositioned { cardRect = it.boundsInWindow() }
                        .semantics {
                            contentDescription = if (canPlay) {
                                "Focus recap capsule for ${range?.label ?: displayRange.label}. Tap to unveil your story."
                            } else {
                                "Focus recap capsule for ${range?.label ?: displayRange.label}. Not enough data yet."
                            }
                        }
                        .clickable(enabled = !covering) { openStory() }
                ) {
                    AnimatedContent(
                        targetState = range?.key ?: displayRange.key,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(320)) + slideInVertically(animationSpec = tween(320), initialOffsetY = { it / 10 }))
                                .togetherWith(fadeOut(animationSpec = tween(240)) + slideOutVertically(animationSpec = tween(240), targetOffsetY = { -it / 10 }))
                        },
                        label = "RecapCardPeriodAnimation"
                    ) {
                        RecapCard(
                            username = preferences.userName,
                            avatarUri = preferences.userAvatarUri,
                            bannerUri = preferences.userBannerUri,
                            profileShapeId = preferences.userProfileShape,
                            avatarBorderId = preferences.userAvatarBorder,
                            periodLabel = if (stats == null) "${displayRange.monthName} have no recap yet" else (range?.label ?: displayRange.label),
                            stats = stats,
                            time = time,
                            isInProgress = isInProgress
                        )
                    }
                }
            }

            if (stats != null && !stats.isEmpty) {
                item(key = "summary") {
                    Box(Modifier.animateItem()) {
                        AnimatedContent(
                            targetState = range?.key ?: displayRange.key,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(280)) + slideInVertically(animationSpec = tween(280), initialOffsetY = { it / 12 }))
                                    .togetherWith(fadeOut(animationSpec = tween(200)) + slideOutVertically(animationSpec = tween(200), targetOffsetY = { -it / 12 }))
                            },
                            label = "RecapSummaryPeriodAnimation"
                        ) {
                            RecapSummary(stats = stats, progress = ready?.periodProgress ?: 100)
                        }
                    }
                }
            }

            if (stage == CardStage.Locked) {
                item(key = "locked") {
                    InfoCard(
                        title = if (isInProgress) "Month in progress" else "Not unlocked yet",
                        body = if (isInProgress) "This month is still in progress, keep going." else ((state.availability as? RecapAvailability.NotYet)?.reason ?: "There isn't enough tracked usage for this period yet.")
                    )
                }
            }

            item(key = "period") {
                val notYet = state.availability as? RecapAvailability.NotYet
                Column(Modifier.animateItem()) {
                    if (notYet != null) {
                        InfoCard(
                            title = "The next recap opens",
                            body = notYet.reason
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    AnimatedContent(
                        targetState = (stats != null && !stats.isEmpty) to (range?.key ?: displayRange.key),
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(280)) + slideInVertically(animationSpec = tween(280), initialOffsetY = { it / 12 }))
                                .togetherWith(fadeOut(animationSpec = tween(200)) + slideOutVertically(animationSpec = tween(200), targetOffsetY = { -it / 12 }))
                        },
                        label = "RecapPeriodBodyAnimation"
                    ) { (hasStats, _) ->
                        if (hasStats && stats != null) {
                            Column {
                                PeriodFacts(stats, ready?.periodProgress ?: 100)
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RecapPill)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable { openStory() }
                                        .padding(horizontal = 24.dp, vertical = 14.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Play the recap",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    RecapAction("Copy summary", Icons.Outlined.ContentCopy) {
                                        copyRecap(context, stats)
                                    }
                                    RecapAction(
                                        label = if (sharingCard) "Rendering..." else "Share",
                                        icon = Icons.Outlined.Share
                                    ) {
                                        if (!sharingCard) {
                                            showExportRatioSheet = true
                                        }
                                    }
                                }
                            }
                        } else if (!state.isLoading) {
                            Text(
                                "Once a period has usage in it, its card, its pages and its numbers all appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (state.archive.isNotEmpty()) {
                item(key = "archive") {
                    Column {
                        Text(
                            "Earlier periods",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.archive.forEachIndexed { index, entry ->
                                key(entry.range.key) {
                                    val selected = entry.range.key == range?.key
                                    ArchiveRow(
                                        entry = entry,
                                        selected = selected,
                                        shape = archiveRowShape(selected, index, state.archive.size),
                                        onClick = { viewModel.openPeriod(entry.range) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "yearly") {
                Column {
                    Text(
                        "Yearly recap",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                    val yearSelected = RecapRange.yearOf(today).key == range?.key
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(if (yearSelected) recapCardShape() else recapCardShape())
                            .background(
                                if (yearSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable { viewModel.openPeriod(RecapRange.yearOf(today)) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                RecapRange.yearOf(today).label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (yearSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Full year overview",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (yearSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (yearSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        story?.let { (data, anchors) ->
            RecapStoryHost(
                data = data,
                anchors = anchors,
                onCovered = { covering = true },
                onReturned = { covering = false },
                onClosed = {
                    story = null
                    covering = false
                    stage = CardStage.Idle
                    viewModel.refresh()
                }
            )
        }

        if (showExportRatioSheet) {
            ExportRatioBottomSheet(
                title = "Share Recap",
                onDismiss = { showExportRatioSheet = false },
                hasBanner = preferences.userBannerUri.isNotBlank(),
                cardWidthDp = ReportWidthDp,
                preview = { isYt, showBg, showDecor, useBanner ->
                    val screenDensity = LocalDensity.current
                    var colors by remember(useBanner) { mutableStateOf(shareColors) }
                    LaunchedEffect(useBanner) {
                        colors = exportColorScheme(
                            bannerUri = preferences.userBannerUri,
                            isDark = shareColors.background.luminance() < 0.5f,
                            useBannerColors = useBanner && preferences.userBannerUri.isNotBlank(),
                            fallback = shareColors
                        )
                    }
                    val contentScale = if (isYt) ReportStoryContentScale else 1f
                    val layoutWidthDp = ReportWidthDp / contentScale
                    val canvasHeightPx = if (isYt) (ReportWidthPx * 16f / 9f).toInt() else (ReportWidthPx * 1290f / 600f).toInt()
                    val canvasHeightDp = layoutWidthDp * (canvasHeightPx.toFloat() / ReportWidthPx)
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val scale = minOf(
                            with(screenDensity) { maxWidth.toPx() } / ReportWidthPx,
                            with(screenDensity) { maxHeight.toPx() } / canvasHeightPx
                        )
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CompositionLocalProvider(
                                LocalDensity provides Density(ReportWidthPx / layoutWidthDp, fontScale = 1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .requiredSize(layoutWidthDp.dp, canvasHeightDp.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin.Center
                                        }
                                ) {
                                    MaterialTheme(colorScheme = colors, typography = shareTypography, shapes = shareShapes) {
                                        val recapColors = rememberRecapColors()
                                        RecapTheme(recapColors) {
                                            if (isYt) {
                                                RecapStoryCard(
                                                    username = preferences.userName,
                                                    avatarUri = preferences.userAvatarUri,
                                                    bannerUri = preferences.userBannerUri,
                                                    profileShapeId = preferences.userProfileShape,
                                                    avatarBorderId = preferences.userAvatarBorder,
                                                    periodLabel = range?.label ?: "recap",
                                                    stats = stats,
                                                    periodHeatmap = periodHeatmap,
                                                    yearlyHeatmap = yearlyHeatmap,
                                                    isInProgress = isInProgress,
                                                    showDecorShapes = showDecor
                                                )
                                            } else {
                                                RecapClassicCard(
                                                    username = preferences.userName,
                                                    avatarUri = preferences.userAvatarUri,
                                                    bannerUri = preferences.userBannerUri,
                                                    profileShapeId = preferences.userProfileShape,
                                                    avatarBorderId = preferences.userAvatarBorder,
                                                    periodLabel = range?.label ?: "recap",
                                                    stats = stats,
                                                    periodHeatmap = periodHeatmap,
                                                    yearlyHeatmap = yearlyHeatmap,
                                                    isInProgress = isInProgress,
                                                    showDecorShapes = showDecor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                onExport = { options ->
                    showExportRatioSheet = false
                    sharingCard = true
                    scope.launch {
                        val exportColors = exportColorScheme(
                            bannerUri = preferences.userBannerUri,
                            isDark = shareColors.background.luminance() < 0.5f,
                            useBannerColors = options.useBannerColors,
                            fallback = shareColors
                        )
                        val ok = shareRecapCardImage(
                            context = context,
                            colors = exportColors,
                            typography = shareTypography,
                            shapes = shareShapes,
                            username = preferences.userName,
                            avatarUri = preferences.userAvatarUri,
                            bannerUri = preferences.userBannerUri,
                            profileShapeId = preferences.userProfileShape,
                            avatarBorderId = preferences.userAvatarBorder,
                            periodLabel = range?.label ?: "recap",
                            stats = stats,
                            isInProgress = isInProgress,
                            showDecorShapes = options.showDecorShapes,
                            isYouTubeMusicRatio = options.isYouTubeMusicRatio
                        )
                        sharingCard = false
                        if (!ok) {
                            Toast.makeText(
                                context,
                                "Could not share recap",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }
    }
}

private data class SummaryCard(
    val caption: String,
    val value: String,
    val detail: String? = null,
    val appPackageName: String? = null,
    val icon: ImageVector? = null,
    val category: AppCategory? = null
)

private data class SummaryPage(val title: String, val cards: List<SummaryCard>)

private fun summaryPages(stats: RecapStats, progress: Int): List<SummaryPage> {
    val hero = stats.heroApp
    val runnerUp = stats.topApps.getOrNull(1)
    val heroCategory = stats.categories.firstOrNull()
    val runnerUpCategory = stats.categories.getOrNull(1)
    val busiest = stats.busiestDay?.format(DateTimeFormatter.ofPattern("d MMM"))
    val share = { value: Float -> "${(value * 100).roundToInt()}%" }

    return listOf(
        SummaryPage(
            title = "Time",
            cards = listOf(
                SummaryCard("Total screen time", formatHoursMinutes(stats.totalMs), icon = Icons.Outlined.Schedule),
                SummaryCard("Daily average", formatHoursMinutes(stats.averageActiveDayMs), icon = Icons.AutoMirrored.Outlined.TrendingUp),
                SummaryCard("Days tracked", daysLabel(stats.daysActive), "${stats.range.label} is $progress% over", icon = Icons.Outlined.CalendarMonth),
                SummaryCard("Busiest day", busiest ?: "—", formatHoursMinutes(stats.busiestDayMs), icon = Icons.Outlined.Today)
            )
        ),
        SummaryPage(
            title = "Apps",
            cards = listOf(
                SummaryCard("Top app", hero?.appName ?: "—", hero?.let { formatHoursMinutes(it.totalMs) }, appPackageName = hero?.packageName, icon = Icons.Outlined.Star),
                SummaryCard("Runner-up", runnerUp?.appName ?: "—", runnerUp?.let { formatHoursMinutes(it.totalMs) }, appPackageName = runnerUp?.packageName, icon = Icons.Outlined.WorkspacePremium),
                SummaryCard("Apps used", appsLabel(stats.appCount), icon = Icons.Outlined.Apps),
                SummaryCard("Top app share", hero?.let { share(it.share) } ?: "—", hero?.let { "of your ${formatHoursMinutes(stats.totalMs)}" }, icon = Icons.Outlined.PieChart)
            )
        ),
        SummaryPage(
            title = "Categories",
            cards = listOf(
                SummaryCard("Top category", heroCategory?.category?.label ?: "—", heroCategory?.let { formatHoursMinutes(it.totalMs) }, category = heroCategory?.category, icon = Icons.Outlined.Category),
                SummaryCard("Runner-up", runnerUpCategory?.category?.label ?: "—", runnerUpCategory?.let { formatHoursMinutes(it.totalMs) }, category = runnerUpCategory?.category, icon = Icons.Outlined.Category),
                SummaryCard("Categories used", "${stats.categories.size}", icon = Icons.Outlined.GridView),
                SummaryCard("Top category share", heroCategory?.let { share(it.fraction) } ?: "—", "of your screen time", icon = Icons.Outlined.DonutLarge)
            )
        ),
        SummaryPage(
            title = "Habits",
            cards = listOf(
                SummaryCard("Favourite day", weekdayName(stats.favouriteWeekday), formatHoursMinutes(stats.favouriteWeekdayMs), icon = Icons.Outlined.EventRepeat),
                SummaryCard(
                    "Peak hour",
                    if (stats.peakHour >= 0) hourLabel(stats.peakHour) else "—",
                    if (stats.peakHour >= 0) formatHoursMinutes(stats.peakHourMs) else "no hourly history",
                    icon = Icons.Outlined.AccessTime
                ),
                SummaryCard("Longest streak", "${stats.longestStreak} days", icon = Icons.Outlined.LocalFireDepartment),
                SummaryCard("Shielded time", formatHoursMinutes(stats.shieldTimeMs), "${formatHoursMinutes(stats.goalTimeMs)} in goal apps", icon = Icons.Outlined.Shield)
            )
        )
    )
}

@Composable
private fun RecapSummary(stats: RecapStats, progress: Int) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val pages = remember(stats, progress) { summaryPages(stats, progress) }

    Column {
        TabRow(
            selectedTabIndex = selected.coerceIn(0, pages.lastIndex),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {},
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
        ) {
            pages.forEachIndexed { index, item ->
                Tab(
                    selected = selected == index,
                    onClick = { selected = index },
                    text = {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = selected.coerceIn(0, pages.lastIndex),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { direction * it / 4 })
                    .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutHorizontally(animationSpec = tween(300)) { -direction * it / 4 })
            },
            label = "RecapSummaryTabAnimation"
        ) { pageIndex ->
            val page = pages.getOrElse(pageIndex) { pages.first() }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                page.cards.chunked(2).forEachIndexed { rowIndex, rowCards ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowCards.forEachIndexed { columnIndex, card ->
                            SummaryCardTile(
                                card = card,
                                shape = summaryCardShape(rowIndex * 2 + columnIndex),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun summaryCardShape(index: Int): Shape = when (index) {
    0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    2 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 8.dp)
    3 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(8.dp)
}

@Composable
private fun SummaryCardTile(card: SummaryCard, shape: Shape, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(112.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                card.caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (card.appPackageName != null) {
                RecapIcon(
                    pkg = card.appPackageName,
                    modifier = Modifier.size(20.dp)
                )
            } else if (card.category != null) {
                Icon(
                    imageVector = appCategoryIcon(card.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            } else if (card.icon != null) {
                Icon(
                    imageVector = card.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column {
            Text(
                card.value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            card.detail?.let { detail ->
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PeriodFacts(stats: RecapStats, progress: Int) {
    val days = stats.bucketMs
    Column {
        Text(
            "${stats.range.label} is $progress% over.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Sparkline(values = days)
    }
}

@Composable
private fun Sparkline(values: List<Long>) {
    val max = remember(values) { values.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    val bar = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        if (values.isEmpty()) return@Canvas
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (values.size - 1)) / values.size
        values.forEachIndexed { index, value ->
            val f = (value.toFloat() / max).coerceIn(0f, 1f)
            val h = maxOf(2.dp.toPx(), size.height * f)
            drawRoundRect(
                color = bar.copy(alpha = 0.18f + 0.7f * f),
                topLeft = androidx.compose.ui.geometry.Offset(index * (w + gap), size.height - h),
                size = androidx.compose.ui.geometry.Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w / 2f)
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(recapCardShape())
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun archiveRowShape(selected: Boolean, index: Int, count: Int): Shape {
    val (tlTarget, trTarget, blTarget, brTarget) = when {
        selected || count <= 1 -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
        index == 0 -> listOf(24.dp, 24.dp, 8.dp, 8.dp)
        index == count - 1 -> listOf(8.dp, 8.dp, 24.dp, 24.dp)
        else -> listOf(8.dp, 8.dp, 8.dp, 8.dp)
    }
    val tl by animateDpAsState(tlTarget, animationSpec = tween(260), label = "archiveTl")
    val tr by animateDpAsState(trTarget, animationSpec = tween(260), label = "archiveTr")
    val bl by animateDpAsState(blTarget, animationSpec = tween(260), label = "archiveBl")
    val br by animateDpAsState(brTarget, animationSpec = tween(260), label = "archiveBr")
    return RoundedCornerShape(topStart = tl, topEnd = tr, bottomStart = bl, bottomEnd = br)
}

@Composable
private fun ArchiveRow(
    entry: RecapArchiveEntry,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .clickable(enabled = entry.playable, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.range.label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                if (entry.playable) {
                    "${formatHoursMinutes(entry.totalMs)} · ${daysLabel(entry.daysActive)}"
                } else {
                    "Not enough tracked days for a recap"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                                    if (entry.playable) formatShort(entry.totalMs) else "—",

                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecapAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RecapPill)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
