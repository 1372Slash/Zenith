package com.etrisad.zenith.ui.screens.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.Shape
import java.util.Locale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.onboarding.LocalOnboardingScroll
import com.etrisad.zenith.ui.onboarding.LocalOnboardingTargets
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.components.focus.appIconShape
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedKey
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.WeekStepperIndicator
import com.etrisad.zenith.ui.components.CategoryDonutChart
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.categoryContainerSharedKey
import com.etrisad.zenith.ui.components.categoryIconSharedKey
import com.etrisad.zenith.ui.components.categoryTitleSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.components.usageStatsContainerSharedKey
import com.etrisad.zenith.ui.components.appCategoryColor
import com.etrisad.zenith.ui.components.appCategoryIcon
import com.etrisad.zenith.ui.components.SnapshotSection
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.components.focus.ShieldSettingsBottomSheet
import com.etrisad.zenith.ui.components.focus.GoalSettingsBottomSheet
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.HourlySortType
import com.etrisad.zenith.ui.viewmodel.HourlyUsageInfo
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

import androidx.compose.runtime.saveable.rememberSaveable
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UsageStatsScreen(
    viewModel: HomeViewModel,
    focusViewModel: FocusViewModel,
    userPreferencesRepository: com.etrisad.zenith.data.preferences.UserPreferencesRepository,
    innerPadding: PaddingValues,
    showDatabaseIndicator: Boolean,
    sharedOrigin: String? = null,
    onAppClick: (AppClickTarget) -> Unit,
    onCategoryClick: (AppCategory, String?) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences by userPreferencesRepository.userPreferencesFlow.collectAsState(
        initial = com.etrisad.zenith.data.preferences.UserPreferences()
    )
    val categoryCatalog = remember(preferences) { CategoryCatalog(preferences) }
    val dashboardCategoryUsage = remember(
        uiState.allAppsUsage,
        uiState.websiteUsage,
        categoryCatalog
    ) {
        (uiState.allAppsUsage + uiState.websiteUsage)
            .filter { it.totalTimeVisible > 0 }
            .groupBy { categoryCatalog.resolve(it.packageName, it.appName) }
            .map { (category, apps) -> category to apps.sumOf { it.totalTimeVisible } }
            .sortedByDescending { it.second }
    }
    val pullToRefreshState = rememberPullToRefreshState()
    var isManualRefreshing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (preferences.refreshOnOpenUsageStats) {
            viewModel.resetCarryover()
        }
    }

    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading && isManualRefreshing) {
            isManualRefreshing = false
            val message = if (preferences.smartRepairOnRefresh) {
                "Smart Repair complete: Hourly stats recalculated from system logs."
            } else {
                "Stats synchronized with system usage."
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        } else if (!uiState.isLoading) {
            isManualRefreshing = false
        }
    }
    
    var selectedHour by rememberSaveable { mutableStateOf<Int?>(null) }
    var highlightedCategory by remember { mutableStateOf<String?>(null) } 
    
    var isOtherAppsExpanded by rememberSaveable { mutableStateOf(false) }
    var isMoreInsightsExpanded by rememberSaveable { mutableStateOf(false) }
    var isOtherHourAppsExpanded by rememberSaveable(selectedHour) { mutableStateOf(false) }
    var isWebsiteExpanded by rememberSaveable { mutableStateOf(false) }
    var isHourlyWebsiteExpanded by rememberSaveable(selectedHour) { mutableStateOf(false) }

    val (regularApps, lowUsageApps, totalLowUsageTime) = remember(uiState.allAppsUsage, uiState.activeShields, uiState.activeGoals, uiState.websiteUsage) {
        val shieldedOrGoaledPkgs = (uiState.activeShields + uiState.activeGoals).map { it.packageName }.toSet()
        val filtered = uiState.allAppsUsage.filterNot {
            WebsiteRepository.isWebsitePackageName(it.packageName) && it.packageName !in shieldedOrGoaledPkgs
        }
        val (reg, low) = filtered.partition { it.totalTimeVisible >= 60000L }
        Triple(reg, low, low.sumOf { it.totalTimeVisible })
    }

    val lowWebsiteUsage = remember(uiState.websiteUsage, uiState.activeShields, uiState.activeGoals) {
        val shieldedOrGoaledPkgs = (uiState.activeShields + uiState.activeGoals).map { it.packageName }.toSet()
        uiState.websiteUsage.filterNot { it.packageName in shieldedOrGoaledPkgs }
    }

    val totalAppsCount = remember(regularApps.size, lowUsageApps.size, totalLowUsageTime,
            isOtherAppsExpanded, lowWebsiteUsage.size, isWebsiteExpanded) {
        val otherWebSize = if (lowWebsiteUsage.isNotEmpty()) 1 + (if (isWebsiteExpanded) lowWebsiteUsage.size else 0) else 0
        val otherAppSize = if (totalLowUsageTime > 0) (if (isOtherAppsExpanded) 1 + lowUsageApps.size else 1) else 0
        regularApps.size + otherWebSize + otherAppSize
    }

    val hourlyAppsData = remember(uiState.hourlyUsage, selectedHour, uiState.activeShields, uiState.activeGoals) {
        val hourData = uiState.hourlyUsage.find { it.hour == selectedHour }
        if (hourData != null && hourData.apps.isNotEmpty()) {
            val shieldedOrGoaledPkgs = (uiState.activeShields + uiState.activeGoals).map { it.packageName }.toSet()
            val nonWebsiteApps = hourData.apps.filterNot {
                WebsiteRepository.isWebsitePackageName(it.packageName) && it.packageName !in shieldedOrGoaledPkgs
            }
            val (regular, low) = nonWebsiteApps.partition { it.totalTimeVisible >= 60000L }
            val totalLowTime = low.sumOf { it.totalTimeVisible }
            Triple(hourData, regular, Triple(low, totalLowTime, hourData.hour))
        } else null
    }

    val hourlyWebsiteUsage = remember(uiState.hourlyUsage, selectedHour, uiState.activeShields, uiState.activeGoals) {
        val hourData = uiState.hourlyUsage.find { it.hour == selectedHour }
        if (hourData != null && hourData.apps.isNotEmpty()) {
            val shieldedOrGoaledPkgs = (uiState.activeShields + uiState.activeGoals).map { it.packageName }.toSet()
            hourData.apps.filter {
                WebsiteRepository.isWebsitePackageName(it.packageName) && it.packageName !in shieldedOrGoaledPkgs
            }
        } else emptyList()
    }

    val hourlyGroupTotal = remember(hourlyAppsData, isOtherHourAppsExpanded, hourlyWebsiteUsage.size, isHourlyWebsiteExpanded) {
        val appsCount = if (hourlyAppsData != null) {
            val (_, regular, lowData) = hourlyAppsData
            val (low, totalLowTime, _) = lowData
            val appsListSize = regular.size + (if (totalLowTime > 0) (if (isOtherHourAppsExpanded) 1 + low.size else 1) else 0)
            1 + appsListSize
        } else 0
        val webSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isHourlyWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
        2 + appsCount + webSize
    }

    val appTypes = remember(uiState.activeShields, uiState.activeGoals) {
        val types = mutableMapOf<String, String>()
        uiState.activeShields.forEach { types[it.packageName] = "SHIELD" }
        uiState.activeGoals.forEach { types[it.packageName] = "GOAL" }
        types
    }

    val streaksByPackage = remember(uiState.activeShields, uiState.activeGoals) {
        buildMap<String, Int> {
            uiState.activeShields.forEach { put(it.packageName, it.currentStreak) }
            uiState.activeGoals.forEach { put(it.packageName, it.currentStreak) }
        }
    }

    @Composable
    fun getGroupShape(index: Int, total: Int): RoundedCornerShape {
        val (tlT, trT, blT, brT) = when {
            total <= 1 -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
            index == 0 -> listOf(24.dp, 24.dp, 8.dp, 8.dp)
            index == total - 1 -> listOf(8.dp, 8.dp, 24.dp, 24.dp)
            else -> listOf(8.dp, 8.dp, 8.dp, 8.dp)
        }
        val tl by animateDpAsState(tlT, animationSpec = tween(260), label = "usageTl")
        val tr by animateDpAsState(trT, animationSpec = tween(260), label = "usageTr")
        val bl by animateDpAsState(blT, animationSpec = tween(260), label = "usageBl")
        val br by animateDpAsState(brT, animationSpec = tween(260), label = "usageBr")
        return RoundedCornerShape(topStart = tl, topEnd = tr, bottomStart = bl, bottomEnd = br)
    }

    val shieldUsage = uiState.shieldUsage
    val goalUsage = uiState.goalUsage
    val otherUsage = uiState.otherUsage

    val isBedtimeHour = remember(uiState.selectedDateMillis, uiState.bedtimeEnabled, uiState.bedtimeStartTime, uiState.bedtimeEndTime, uiState.bedtimeDays) {
        val zoneId = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(uiState.selectedDateMillis).atZone(zoneId).toLocalDate()

        val todayDay = if (date.dayOfWeek.value == 7) 1 else date.dayOfWeek.value + 1
        val yesterdayDay = if (date.minusDays(1).dayOfWeek.value == 7) 1 else date.minusDays(1).dayOfWeek.value + 1
        
        val startH = uiState.bedtimeStartTime.substringBefore(':').toIntOrNull() ?: 22
        val endH = uiState.bedtimeEndTime.substringBefore(':').toIntOrNull() ?: 7
        
        val todayActive = uiState.bedtimeEnabled && todayDay in uiState.bedtimeDays
        val yesterdayActive = uiState.bedtimeEnabled && yesterdayDay in uiState.bedtimeDays
        
        { hour: Int ->
            if (startH <= endH) {
                todayActive && hour in startH until endH
            } else {
                (todayActive && hour >= startH) || (yesterdayActive && hour < endH)
            }
        }
    }

    val hourlyAccentColor by animateColorAsState(
        targetValue = if (selectedHour != null && isBedtimeHour(selectedHour!!)) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "HourlyAccentColor"
    )
    
    val hourlyAccentContainerColor by animateColorAsState(
        targetValue = if (selectedHour != null && isBedtimeHour(selectedHour!!)) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "HourlyAccentContainerColor"
    )

    val usageStatsSharedKey = remember(sharedOrigin) {
        usageStatsContainerSharedKey(sharedOrigin)
    }

    SharedScreenContainer(key = usageStatsSharedKey) { isExiting ->
    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = {
            isManualRefreshing = true
            viewModel.onRefresh()
        },
        state = pullToRefreshState,
        indicator = {
            val isRefreshing = uiState.isLoading
            val scale by animateFloatAsState(
                targetValue = if (isRefreshing) 1f else pullToRefreshState.distanceFraction.coerceIn(0f, 1f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "LoadingIndicatorScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = innerPadding.calculateTopPadding() + 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                ZenithContainedLoadingIndicator(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = scale.coerceIn(0f, 1f)
                    }
                )
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { clip = false }
    ) {
        val guideListState = rememberLazyListState()
        val guideScrollHub = LocalOnboardingScroll.current
        val guideTargets = LocalOnboardingTargets.current
        val guideTopOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
            (innerPadding.calculateTopPadding() + 24.dp).roundToPx()
        }
        androidx.compose.runtime.DisposableEffect(guideScrollHub) {
            guideScrollHub.register("usage_stats.donut") { guideListState.animateScrollToItem(0) }
            guideScrollHub.register("usage_stats.heatmap") {
                if (guideTargets.bounds("usage_stats.heatmap") == null) {
                    var frames = 0
                    while (guideListState.layoutInfo.totalItemsCount == 0 && frames < 8) {
                        withFrameNanos { }
                        frames++
                    }
                    var index = 0
                    val last = guideListState.layoutInfo.totalItemsCount - 1
                    while (index <= last && guideTargets.bounds("usage_stats.heatmap") == null) {
                        guideListState.scrollToItem(index, scrollOffset = -guideTopOffsetPx)
                        withFrameNanos { }
                        withFrameNanos { }
                        index += 2
                    }
                }
            }
            onDispose {
                guideScrollHub.unregister("usage_stats.donut")
                guideScrollHub.unregister("usage_stats.heatmap")
            }
        }
        LazyColumn(
            state = guideListState,
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .padding(horizontal = 16.dp),
            userScrollEnabled = !isExiting,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            )
        ) {
        item(key = "zenith_dashboard") {
            Column(
                modifier = Modifier
                    .animateItem()
                    .onboardingAnchor("usage_stats.donut")
            ) {
                val selectedDayTotal = uiState.totalScreenTime
                UsageBreakdownDashboard(
                    totalTime = selectedDayTotal,
                    targetTime = uiState.targetMillis,
                    yesterdayTime = uiState.yesterdayScreenTime,
                    shieldUsage = shieldUsage,
                    goalUsage = goalUsage,
                    otherUsage = otherUsage,
                    topApp = uiState.topApps.firstOrNull(),
                    activeGoalsCount = uiState.activeGoals.size,
                    activeShieldsCount = uiState.activeShields.size,
                    formatDuration = viewModel::formatDuration,
                    highlightedCategory = highlightedCategory,
                    onCategoryClick = { highlightedCategory = if (highlightedCategory == it) null else it },
                    categoryUsage = dashboardCategoryUsage,
                    onOpenCategory = { cat ->
                        onCategoryClick(cat, AppSharedTransition.ORIGIN_USAGE_STATS_DASHBOARD)
                    },
                    showCategories = preferences.usageStatsShowCategories,
                    onShowCategoriesChange = { viewModel.setUsageStatsShowCategories(it) }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }



        item(key = "hourly_stats_header") {
            Column(modifier = Modifier.animateItem()) {
                GroupedCard(
                    index = 0, 
                    total = hourlyGroupTotal,
                    containerColor = hourlyAccentContainerColor
                ) {
                    HourlyStatsContent(
                        hourlyUsage = uiState.hourlyUsage,
                        selectedHour = selectedHour,
                        onHourClick = { selectedHour = if (selectedHour == it) null else it },
                        formatDuration = viewModel::formatDuration,
                        bedtimeEnabled = uiState.bedtimeEnabled,
                        bedtimeStartTime = uiState.bedtimeStartTime,
                        bedtimeEndTime = uiState.bedtimeEndTime,
                        bedtimeDays = uiState.bedtimeDays,
                        dateMillis = uiState.selectedDateMillis,
                        accentColor = hourlyAccentColor,
                        showDatabaseIndicator = showDatabaseIndicator
                    )
                }
            }
        }

        if (hourlyAppsData != null) {
            val (hourData, regularHourApps, lowData) = hourlyAppsData
            val (lowUsageHourApps, totalLowUsageHourTime, currentTargetHour) = lowData

            item(key = "hourly_apps_label_$currentTargetHour") {
                Column(modifier = Modifier.animateItem()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    GroupedCard(
                        index = 1,
                        total = hourlyGroupTotal,
                        containerColor = hourlyAccentContainerColor
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = hourlyAccentColor
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                            Text(
                                text = "Apps used at ${com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(currentTargetHour, is24Hour)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = hourlyAccentColor,
                                modifier = Modifier.weight(1f)
                            )
                            ZenithToggleButtonGroup(
                                options = listOf(
                                    ZenithToggleOption(text = "Usage", icon = ZenithIcons.Sort),
                                    ZenithToggleOption(text = "Recent", icon = ZenithIcons.Schedule)
                                ),
                                selectedIndices = setOf(if (uiState.hourlySortType == HourlySortType.USAGE_TIME) 0 else 1),
                                onToggle = { index ->
                                    val newType = if (index == 0) HourlySortType.USAGE_TIME else HourlySortType.RECENTLY_USED
                                    viewModel.onHourlySortTypeChange(newType)
                                },
                                modifier = Modifier.width(200.dp),
                                size = ZenithButtonSize.Small,
                                isScalingEnabled = false,
                                isShowingCheck = false,
                                showTextSelected = true
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = regularHourApps,
                key = { _, app -> "hourly-$currentTargetHour-${app.packageName}" }
            ) { index, app ->
                val groupIndex = 2 + index
                Column(modifier = Modifier.animateItem()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    UsageItem(
                        app = app,
                        type = appTypes[app.packageName] ?: "OTHER",
                        category = categoryCatalog.resolve(app.packageName, app.appName),
                        formatDuration = viewModel::formatDuration,
                        index = groupIndex,
                        total = hourlyGroupTotal,
                        onClick = {
                            onAppClick(
                                AppClickTarget(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS_HOURLY
                                )
                            )
                        },
                        containerColor = hourlyAccentContainerColor,
                        accentColor = hourlyAccentColor,
                        sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS_HOURLY
                    )
                }
            }

            if (hourlyWebsiteUsage.isNotEmpty()) {
                val otherWebIndex = 2 + regularHourApps.size
                item(key = "hourly_other_web_header_$currentTargetHour") {
                    Column(modifier = Modifier.animateItem()) {
                        GroupedCard(
                            index = otherWebIndex,
                            total = hourlyGroupTotal,
                            onClick = { isHourlyWebsiteExpanded = !isHourlyWebsiteExpanded },
                            containerColor = hourlyAccentContainerColor
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = "Other Websites",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = "${hourlyWebsiteUsage.size} domains visited",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = hourlyAccentColor
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = viewModel.formatDuration(hourlyWebsiteUsage.sumOf { it.totalTimeVisible }),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = hourlyAccentColor
                                        )
                                        ZenithIcon(
                                            symbol = if (isHourlyWebsiteExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                            tint = hourlyAccentColor
                                        )
                                    }
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(hourlyAccentColor.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = ZenithIcons.Language,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                            tint = hourlyAccentColor
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = Color.Transparent
                                )
                            )
                        }
                        if (isHourlyWebsiteExpanded) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }

                if (isHourlyWebsiteExpanded) {
                    itemsIndexed(
                        items = hourlyWebsiteUsage,
                        key = { _, site -> "hourly-web-$currentTargetHour-${site.packageName}" }
                    ) { index, site ->
                        Column(modifier = Modifier.animateItem()) {
                            UsageItem(
                                app = site,
                                type = "WEBSITE",
                                formatDuration = viewModel::formatDuration,
                                index = otherWebIndex + 1 + index,
                                total = hourlyGroupTotal,
                                onClick = {},
                                containerColor = hourlyAccentContainerColor,
                                accentColor = hourlyAccentColor
                            )
                            if (index < hourlyWebsiteUsage.size - 1) {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }

            if (totalLowUsageHourTime > 0) {
                val otherWebSectionSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isHourlyWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
                val otherIndexInGroup = 2 + regularHourApps.size + otherWebSectionSize
                item(key = "hourly_other_header_$currentTargetHour") {
                    Column(modifier = Modifier.animateItem()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    GroupedCard(
                            index = otherIndexInGroup,
                            total = hourlyGroupTotal,
                            onClick = { isOtherHourAppsExpanded = !isOtherHourAppsExpanded },
                            containerColor = hourlyAccentContainerColor
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = "Other Apps",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = "${lowUsageHourApps.size} apps with minimal usage",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = hourlyAccentColor
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = viewModel.formatDuration(totalLowUsageHourTime),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = hourlyAccentColor
                                        )
                                        ZenithIcon(
                                            symbol = if (isOtherHourAppsExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                            tint = hourlyAccentColor
                                        )
                                    }
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(hourlyAccentColor.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = ZenithIcons.Android,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                            tint = hourlyAccentColor
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = Color.Transparent
                                )
                            )
                        }
                    }
                }

                if (isOtherHourAppsExpanded) {
                    itemsIndexed(
                        items = lowUsageHourApps,
                        key = { _, app -> "hourly-low-$currentTargetHour-${app.packageName}" }
                    ) { index, app ->
                        val otherWebSectionSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isHourlyWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
                        val groupIndex = 2 + regularHourApps.size + otherWebSectionSize + 1 + index
                        Column(modifier = Modifier.animateItem()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            UsageItem(
                                app = app,
                                type = appTypes[app.packageName] ?: "OTHER",
                        category = categoryCatalog.resolve(app.packageName, app.appName),
                                formatDuration = viewModel::formatDuration,
                                index = groupIndex,
                                total = hourlyGroupTotal,
                                onClick = {
                                    onAppClick(
                                        AppClickTarget(
                                            packageName = app.packageName,
                                            appName = app.appName,
                                            sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS_HOURLY
                                        )
                                    )
                                },
                                containerColor = hourlyAccentContainerColor,
                                accentColor = hourlyAccentColor,
                                sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS_HOURLY
                            )
                        }
                    }
                }
            }
        }

        item(key = "usage_trends_group_item") {
            Column(modifier = Modifier.animateItem()) {
                Spacer(modifier = Modifier.height(4.dp))
                UsageHistoryCard(
                    history = uiState.dailyUsageHistory,
                    targetMillis = uiState.targetMillis,
                    selectedDateMillis = uiState.selectedDateMillis,
                    formatDuration = viewModel::formatDuration,
                    onDaySelected = { usage ->
                        viewModel.selectDate(usage?.date)
                    },
                    onChunkSelected = viewModel::onVisibleWeekChanged,
                    olderWeekLoader = viewModel::getGlobalWeekHistory,
                    loaderKey = "global",
                    title = "Usage Trends",
                    showDatabaseIndicator = showDatabaseIndicator,
                    shape = getGroupShape(hourlyGroupTotal - 1, hourlyGroupTotal),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            }
        }

        item(key = "highlight_header") {
            Column(modifier = Modifier.animateItem()) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Highlight",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }

        item(key = "snapshot_stamps") {
            Column(modifier = Modifier.animateItem()) {
                SnapshotSection(
                    stamps = uiState.snapshotStamps,
                    selectedDateMillis = uiState.selectedDateMillis,
                    getAppType = { pkg ->
                        uiState.activeGoals.find { it.packageName == pkg }?.type
                            ?: uiState.activeShields.find { it.packageName == pkg }?.type
                    },
                    onDaySelected = { viewModel.selectDate(it) },
                    formatDuration = viewModel::formatDuration,
                    showDatabaseIndicator = showDatabaseIndicator,
                    startIndex = 0,
                    totalCount = 5,
                    olderStampLoader = viewModel::getSnapshotWeekStamps,
                    loaderKey = "global",
                    onAddShield = { packageName, appName ->
                        focusViewModel.selectAppForFocus(
                            AppInfo(packageName = packageName, appName = appName),
                            FocusType.SHIELD
                        )
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "weekly_double_card") {
            Column(modifier = Modifier.animateItem()) {
                WeeklyStatsDoubleCard(
                    avgTime = uiState.weeklyAvgTime,
                    topApps = uiState.weeklyTopApps,
                    formatDuration = viewModel::formatDuration,
                    index = 1,
                    total = 5
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "long_term_stats") {
            LongTermStatsSection(
                viewModel = viewModel,
                onAppClick = { pkg ->
                    onAppClick(
                        AppClickTarget(
                            packageName = pkg,
                            appName = pkg,
                            sharedOrigin = AppSharedTransition.ORIGIN_HEATMAP
                        )
                    )
                },
                getAppType = { pkg ->
                    when {
                        pkg.startsWith("zenith-web:") -> "WEBSITE"
                        else -> appTypes[pkg]
                    }
                }
            )
        }

        item(key = "insight_efficiency") {
            val efficiency = remember(shieldUsage, goalUsage) {
                val total = (shieldUsage + goalUsage).toFloat()
                if (total > 0) (goalUsage.toFloat() / total) * 100 else 0f
            }
            Column(modifier = Modifier.animateItem()) {
                EfficiencyScoreItem(
                    efficiency = efficiency,
                    goalUsage = goalUsage,
                    shieldUsage = shieldUsage,
                    formatDuration = viewModel::formatDuration,
                    index = 3,
                    total = 5,
                    onClick = {
                        highlightedCategory = if (highlightedCategory == "GOAL") "SHIELD" else "GOAL"
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_heatmap") {
            Column(
                modifier = Modifier
                    .animateItem()
                    .onboardingAnchor("usage_stats.heatmap")
            ) {
                GoalHeatmapItem(
                    history = uiState.dailyUsageHistory,
                    targetMillis = uiState.targetMillis,
                    index = 4,
                    total = 5,
                    selectedDateMillis = uiState.selectedDateMillis,
                    onDayClick = { viewModel.selectDate(it) }
                )
            }
        }

        item(key = "about_you_header") {
            Column(modifier = Modifier.animateItem()) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "About You",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }

        val aboutYouTotal = if (isMoreInsightsExpanded) 8 else 6

        item(key = "insight_time_profile") {
            val profile = remember(uiState.hourlyUsage) {
                val morningUsage = uiState.hourlyUsage.filter { it.hour in 5..11 }.sumOf { it.usageTimeMillis }
                val afternoonUsage = uiState.hourlyUsage.filter { it.hour in 12..17 }.sumOf { it.usageTimeMillis }
                val eveningUsage = uiState.hourlyUsage.filter { it.hour in 18..22 }.sumOf { it.usageTimeMillis }
                val nightUsage = uiState.hourlyUsage.filter { it.hour >= 23 || it.hour <= 4 }.sumOf { it.usageTimeMillis }

                val max = listOf(morningUsage, afternoonUsage, eveningUsage, nightUsage).maxOrNull() ?: 0L
                when {
                    max == 0L -> "No usage yet"
                    max == morningUsage -> "Early Bird"
                    max == afternoonUsage -> "Day Runner"
                    max == eveningUsage -> "Evening Active"
                    else -> "Night Owl"
                }
            }
            Column(modifier = Modifier.animateItem()) {
                TimeProfileItem(
                    profile = profile, 
                    index = 0, 
                    total = aboutYouTotal,
                    onClick = {
                        val peakHour = when(profile) {
                            "Early Bird" -> 8
                            "Day Runner" -> 14
                            "Evening Active" -> 20
                            "Night Owl" -> 0
                            else -> null
                        }
                        if (peakHour != null) selectedHour = peakHour
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_top_category") {
            Column(modifier = Modifier.animateItem()) {
                CategoryInsightItem(
                    categoryUsage = dashboardCategoryUsage,
                    formatDuration = viewModel::formatDuration,
                    index = 1,
                    total = aboutYouTotal,
                    onCategoryClick = { cat ->
                        onCategoryClick(cat, AppSharedTransition.ORIGIN_USAGE_STATS_INSIGHT)
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_peak_hour") {
            Column(modifier = Modifier.animateItem()) {
                PeakHourInsightItem(
                    hourlyUsage = uiState.hourlyUsage,
                    formatDuration = viewModel::formatDuration,
                    index = 2,
                    total = aboutYouTotal,
                    onHourClick = { hour -> selectedHour = hour }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_app_diversity") {
            Column(modifier = Modifier.animateItem()) {
                AppDiversityInsightItem(
                    totalAppsCount = regularApps.size,
                    totalWebsitesCount = lowWebsiteUsage.size,
                    index = 3,
                    total = aboutYouTotal,
                    onClick = { isOtherAppsExpanded = !isOtherAppsExpanded }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_usage_pattern") {
            val totalSessions = remember(uiState.allAppsUsage) { uiState.allAppsUsage.sumOf { it.sessionCount } }
            val totalUsageTime = remember(uiState.allAppsUsage) { uiState.allAppsUsage.sumOf { it.totalTimeVisible } }
            val avgSessionMillis = remember(totalUsageTime, totalSessions) {
                if (totalSessions > 0) totalUsageTime / totalSessions else 0L
            }
            Column(modifier = Modifier.animateItem()) {
                UsagePatternItem(
                    totalSessions = totalSessions,
                    avgSessionMillis = avgSessionMillis,
                    formatDuration = viewModel::formatDuration,
                    index = 4,
                    total = aboutYouTotal,
                    onClick = {
                        isOtherAppsExpanded = !isOtherAppsExpanded
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        item(key = "insight_other_analytics_header") {
            Column(modifier = Modifier.animateItem()) {
                MoreInsightsHeaderCard(
                    isExpanded = isMoreInsightsExpanded,
                    onClick = { isMoreInsightsExpanded = !isMoreInsightsExpanded },
                    index = 5,
                    total = aboutYouTotal
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        if (isMoreInsightsExpanded) {
            val websiteTotal = uiState.websiteUsage.sumOf { it.totalTimeVisible }
            val appTotal = uiState.allAppsUsage.sumOf { it.totalTimeVisible }
            val combinedTotal = appTotal + websiteTotal
            val webShare = if (combinedTotal > 0L) (websiteTotal.toFloat() / combinedTotal) * 100f else 0f
            val appShare = if (combinedTotal > 0L) (appTotal.toFloat() / combinedTotal) * 100f else 0f

            val weeklyAvg = uiState.weeklyAvgTime
            val screenTime = uiState.totalScreenTime
            val trendStr = if (weeklyAvg > 0L) {
                val diffPct = (((screenTime - weeklyAvg).toFloat() / weeklyAvg) * 100f).roundToInt()
                if (diffPct < 0) "${-diffPct}% vs 7d avg"
                else if (diffPct > 0) "+${diffPct}% vs 7d avg"
                else "Equal to 7d avg"
            } else {
                "No 7d avg"
            }

            val avgAppFocus = if (regularApps.isNotEmpty()) screenTime / regularApps.size else 0L
            val focusSpanStr = "${viewModel.formatDuration(avgAppFocus)} / app"

            item(key = "insight_grid_row1") {
                Column(modifier = Modifier.animateItem()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AnalyticsMiniCard(
                            title = "Weekly Trend Progress",
                            value = trendStr,
                            icon = ZenithIcons.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsMiniCard(
                            title = "Average App Focus Span",
                            value = focusSpanStr,
                            icon = ZenithIcons.Schedule,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            item(key = "insight_grid_row2") {
                val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                val primeWindowStr = remember(uiState.hourlyUsage, is24Hour) {
                    val totals = LongArray(24)
                    uiState.hourlyUsage.forEach { hourInfo ->
                        if (hourInfo.hour in 0..23) {
                            totals[hourInfo.hour] = hourInfo.usageTimeMillis
                        }
                    }
                    var maxWindowSum = 0L
                    var bestWindowStart = -1
                    for (h in 0..21) {
                        val windowSum = totals[h] + totals[h + 1] + totals[h + 2]
                        if (windowSum > maxWindowSum) {
                            maxWindowSum = windowSum
                            bestWindowStart = h
                        }
                    }
                    if (bestWindowStart != -1 && maxWindowSum > 0L) {
                        val locale = java.util.Locale.getDefault()
                        com.etrisad.zenith.util.DateTimeUtils.formatHourRange(bestWindowStart, bestWindowStart + 3, is24Hour, locale)
                    } else {
                        "—"
                    }
                }
                val leftBottomCardShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 8.dp)
                val rightBottomCardShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 24.dp)
                Column(modifier = Modifier.animateItem()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AnalyticsMiniCard(
                            title = "App vs Web Ratio",
                            value = "Apps: ${appShare.roundToInt()}% · Web: ${webShare.roundToInt()}%",
                            icon = ZenithIcons.Language,
                            shape = leftBottomCardShape,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsMiniCard(
                            title = "Prime Activity Window",
                            value = primeWindowStr,
                            icon = ZenithIcons.Lightbulb,
                            shape = rightBottomCardShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        item(key = "app_usage_header") {
            Column(modifier = Modifier.animateItem()) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "App Usage",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }

        itemsIndexed(
            items = regularApps,
            key = { _, app -> "regular-${app.packageName}" }
        ) { index, app ->
            Column(modifier = Modifier.animateItem()) {
                UsageItem(
                    app = app,
                    type = appTypes[app.packageName] ?: "OTHER",
                    category = categoryCatalog.resolve(app.packageName, app.appName),
                    formatDuration = viewModel::formatDuration,
                    index = index,
                    total = totalAppsCount,
                    onClick = {
                        onAppClick(
                            AppClickTarget(
                                packageName = app.packageName,
                                appName = app.appName,
                                sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS,
                                streak = streaksByPackage[app.packageName] ?: 0
                            )
                        )
                    },
                    sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
        if (lowWebsiteUsage.isNotEmpty()) {
            val otherWebIndex = regularApps.size
            val otherWebItemCount = if (isWebsiteExpanded) lowWebsiteUsage.size else 0

            item(key = "other_web_header") {
                Column(modifier = Modifier.animateItem()) {
                    GroupedCard(
                        index = otherWebIndex,
                        total = totalAppsCount,
                        onClick = { isWebsiteExpanded = !isWebsiteExpanded }
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "Other Websites",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${lowWebsiteUsage.size} domains visited",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = viewModel.formatDuration(lowWebsiteUsage.sumOf { it.totalTimeVisible }),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    ZenithIcon(
                                        symbol = if (isWebsiteExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Language,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = Color.Transparent
                            )
                        )
                    }
                    if (isWebsiteExpanded) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            if (isWebsiteExpanded) {
                itemsIndexed(
                    items = lowWebsiteUsage,
                    key = { _, site -> "other-web-${site.packageName}" }
                ) { index, site ->
                    Column(modifier = Modifier.animateItem()) {
                        UsageItem(
                            app = site,
                            type = "WEBSITE",
                            formatDuration = viewModel::formatDuration,
                            index = otherWebIndex + 1 + index,
                            total = totalAppsCount,
                            onClick = {}
                        )
                        if (index < lowWebsiteUsage.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
        if (totalLowUsageTime > 0) {
            val otherAppSectionSize = if (lowWebsiteUsage.isNotEmpty()) 1 + (if (isWebsiteExpanded) lowWebsiteUsage.size else 0) else 0
            val otherAppIndex = regularApps.size + otherAppSectionSize

            item(key = "other_apps_header") {
                Column(modifier = Modifier.animateItem()) {
                    if (lowWebsiteUsage.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    GroupedCard(
                        index = otherAppIndex,
                        total = totalAppsCount,
                        onClick = { isOtherAppsExpanded = !isOtherAppsExpanded }
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "Other Apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${lowUsageApps.size} apps with minimal usage",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = viewModel.formatDuration(totalLowUsageTime),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    ZenithIcon(
                                        symbol = if (isOtherAppsExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Android,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = Color.Transparent
                            )
                        )
                    }
                    if (isOtherAppsExpanded) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            if (isOtherAppsExpanded) {
                itemsIndexed(
                    items = lowUsageApps,
                    key = { _, app -> "low-${app.packageName}" }
                ) { index, app ->
                    Column(modifier = Modifier.animateItem()) {
                        UsageItem(
                            app = app,
                            type = appTypes[app.packageName] ?: "OTHER",
                        category = categoryCatalog.resolve(app.packageName, app.appName),
                            formatDuration = viewModel::formatDuration,
                            index = otherAppIndex + 1 + index,
                            total = totalAppsCount,
                            onClick = {
                                onAppClick(
                                    AppClickTarget(
                                        packageName = app.packageName,
                                        appName = app.appName,
                                        sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS,
                                        streak = streaksByPackage[app.packageName] ?: 0
                                    )
                                )
                            },
                            sharedOrigin = AppSharedTransition.ORIGIN_USAGE_STATS
                        )
                        if (index < lowUsageApps.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

    SnapshotShieldSheets(focusViewModel = focusViewModel)
}
    }
}

@Composable
private fun SnapshotShieldSheets(focusViewModel: FocusViewModel) {
    val focusUiState by focusViewModel.uiState.collectAsState()
    if (focusUiState.isSettingsSheetOpen && focusUiState.selectedAppForFocus != null) {
        val appInfo = focusUiState.selectedAppForFocus!!
        val existingShield = (focusUiState.activeShields + focusUiState.activeGoals)
            .find { it.packageName == appInfo.packageName }

        if (focusUiState.selectedFocusType == FocusType.GOAL) {
            GoalSettingsBottomSheet(
                appInfo = appInfo,
                usageToday = focusUiState.selectedAppUsageToday,
                existingShield = existingShield,
                onDismiss = { focusViewModel.closeSettingsSheet() },
                onSave = { limit, reminders, goalReminder, isCaller, isSound, soundUri, period, isHudEnabled, isGoalOverlayEnabled ->
                    focusViewModel.saveFocus(
                        packageName = appInfo.packageName,
                        appName = appInfo.appName,
                        timeLimitMinutes = limit,
                        maxEmergencyUses = 3,
                        isRemindersEnabled = reminders,
                        isStrictModeEnabled = false,
                        isAutoQuitEnabled = false,
                        maxUsesPerPeriod = 5,
                        refreshPeriodMinutes = 60,
                        goalReminderPeriodMinutes = goalReminder,
                        isDelayAppEnabled = false,
                        isGoalCallerEnabled = isCaller,
                        isGoalCallerSoundEnabled = isSound,
                        goalCallerSoundUri = soundUri,
                        limitPeriod = period,
                        isHUDEnabled = isHudEnabled,
                        isGoalOverlayEnabled = isGoalOverlayEnabled
                    )
                }
            )
        } else {
            ShieldSettingsBottomSheet(
                appInfo = appInfo,
                usageToday = focusUiState.selectedAppUsageToday,
                existingShield = existingShield,
                onDismiss = { focusViewModel.closeSettingsSheet() },
                onSave = { limit, emergency, sessionPrompt, reminders, strict, pausePoint, endOverlay, autoQuit, maxUses, refresh, delayApp, period, days ->
                    focusViewModel.saveFocus(
                        packageName = appInfo.packageName,
                        appName = appInfo.appName,
                        timeLimitMinutes = limit,
                        maxEmergencyUses = emergency,
                        isSessionPromptEnabled = sessionPrompt,
                        isRemindersEnabled = reminders,
                        isStrictModeEnabled = strict,
                        isPausePointEnabled = pausePoint,
                        isAutoQuitEnabled = autoQuit,
                        isEndOverlayEnabled = endOverlay,
                        maxUsesPerPeriod = maxUses,
                        refreshPeriodMinutes = refresh,
                        goalReminderPeriodMinutes = 120,
                        isDelayAppEnabled = delayApp,
                        limitPeriod = period,
                        activeDays = days
                    )
                }
            )
        }
    }
}

@Composable
private fun UsageBreakdownDashboard(
    totalTime: Long,
    targetTime: Long,
    yesterdayTime: Long,
    shieldUsage: Long,
    goalUsage: Long,
    otherUsage: Long,
    topApp: AppUsageInfo?,
    activeGoalsCount: Int,
    activeShieldsCount: Int,
    formatDuration: (Long) -> String,
    highlightedCategory: String?,
    onCategoryClick: (String) -> Unit,
    categoryUsage: List<Pair<AppCategory, Long>>,
    onOpenCategory: (AppCategory) -> Unit,
    showCategories: Boolean,
    onShowCategoriesChange: (Boolean) -> Unit
) {
    var showAllCategories by rememberSaveable { mutableStateOf(false) }
    val selectedIndex = if (showCategories) 1 else 0

    val visibleSlices = remember(categoryUsage) {
        categoryUsage.filter { it.second > 0L }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = selectedIndex,
            transitionSpec = {
                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                        scaleIn(initialScale = 0.95f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                    .togetherWith(
                        fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                scaleOut(targetScale = 0.95f, animationSpec = spring(stiffness = Spring.StiffnessLow))
                    )
                    .using(SizeTransform(clip = false))
            },
            label = "BreakdownModeAnim"
        ) { mode ->
            if (mode == 0) {
                ZenithDashboard(
                    totalTime = totalTime,
                    targetTime = targetTime,
                    yesterdayTime = yesterdayTime,
                    shieldUsage = shieldUsage,
                    goalUsage = goalUsage,
                    otherUsage = otherUsage,
                    topApp = topApp,
                    activeGoalsCount = activeGoalsCount,
                    activeShieldsCount = activeShieldsCount,
                    formatDuration = formatDuration,
                    highlightedCategory = highlightedCategory,
                    onCategoryClick = onCategoryClick
                )
            } else {
                CategoryZenithDashboard(
                    categoryUsage = categoryUsage,
                    formatDuration = formatDuration,
                    showAll = showAllCategories,
                    highlightedCategory = highlightedCategory,
                    onCategoryClick = onCategoryClick,
                    onOpenCategory = onOpenCategory
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val options = listOf("Type", "Categories")
            WeekStepperIndicator(
                rangeLabel = options[selectedIndex],
                showPrevious = true,
                showNext = true,
                isLoading = false,
                onPrevious = {
                    onShowCategoriesChange(!showCategories)
                    if (highlightedCategory != null) onCategoryClick(highlightedCategory)
                },
                onNext = {
                    onShowCategoriesChange(!showCategories)
                    if (highlightedCategory != null) onCategoryClick(highlightedCategory)
                }
            )

            Box(
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedIndex == 1 && visibleSlices.size > 3,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + slideInHorizontally { it / 2 },
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + slideOutHorizontally { it / 2 }
                ) {
                    TextButton(
                        onClick = { showAllCategories = !showAllCategories },
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = if (showAllCategories) "Show less" else "Show more",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryZenithDashboard(
    categoryUsage: List<Pair<AppCategory, Long>>,
    formatDuration: (Long) -> String,
    showAll: Boolean,
    highlightedCategory: String?,
    onCategoryClick: (String) -> Unit,
    onOpenCategory: (AppCategory) -> Unit
) {
    val visibleSlices = remember(categoryUsage) {
        categoryUsage.filter { it.second > 0L }
    }
    val rawTotal = remember(visibleSlices) {
        visibleSlices.sumOf { it.second }.toFloat().coerceAtLeast(1f)
    }
    val minAngleThreshold = 15f

    val visibleTotal = remember(visibleSlices, rawTotal, highlightedCategory) {
        visibleSlices.sumOf { (category, millis) ->
            val angle = (millis.toFloat() / rawTotal) * 360f
            if (angle >= minAngleThreshold || highlightedCategory == category.id) millis else 0L
        }.toFloat().coerceAtLeast(1f)
    }

    val progress = remember(visibleSlices) { Animatable(0f) }
    LaunchedEffect(visibleSlices) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }

    val baseStroke = 26.dp
    val highlightStroke = 38.dp

    val sliceInfo = visibleSlices.map { (category, millis) ->
        Triple(category, millis, appCategoryColor(category))
    }

    val strokeAnimations = visibleSlices.map { (category, millis) ->
        val isHighlighted = highlightedCategory == category.id
        val stroke by animateDpAsState(
            targetValue = if (isHighlighted) highlightStroke else baseStroke,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "Stroke_${category.id}"
        )
        val alpha by animateFloatAsState(
            targetValue = if (highlightedCategory == null || isHighlighted) 1f else 0.3f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "Alpha_${category.id}"
        )
        category to (stroke to alpha)
    }.toMap()

    val topSlices = remember(visibleSlices) {
        visibleSlices.take(3)
    }
    val total = remember(visibleSlices) { visibleSlices.sumOf { it.second } }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val totalVisibleCount = visibleSlices.count { (category, millis) ->
                    (millis.toFloat() / rawTotal) * 360f >= minAngleThreshold || highlightedCategory == category.id
                }
                val gap = if (totalVisibleCount > 1) 22f else 0f

                androidx.compose.foundation.Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                ) {
                    val radius = (size.minDimension - highlightStroke.toPx()) / 2
                    val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                    val arcSize = androidx.compose.ui.geometry.Size(radius * 2, radius * 2)
                    val topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius)

                    var currentAngle = -90f
                    sliceInfo.forEach { (category, millis, color) ->
                        val animProps = strokeAnimations[category] ?: (baseStroke to 1f)
                        val strokeW = animProps.first.toPx()
                        val alpha = animProps.second
                        val angle = (millis.toFloat() / rawTotal) * 360f
                        val isVis = angle >= minAngleThreshold || highlightedCategory == category.id
                        val effectiveMillis = if (isVis) millis else 0L
                        val segmentAngle = if (visibleTotal > 0f) (effectiveMillis / visibleTotal) * 360f * progress.value else 0f

                        if (segmentAngle > 0.1f) {
                            val sweep = (segmentAngle - gap).coerceAtLeast(0f)
                            if (sweep > 2f) {
                                drawArc(
                                    color = color.copy(alpha = alpha),
                                    startAngle = currentAngle + gap / 2,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                )
                            } else if (highlightedCategory == category.id) {
                                drawArc(
                                    color = color,
                                    startAngle = currentAngle + segmentAngle / 2 - 1f,
                                    sweepAngle = 2f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                )
                            }
                        }
                        if (isVis) {
                            currentAngle += segmentAngle
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = formatDuration(visibleSlices.sumOf { it.second }),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp),
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                val anyHighlighted = highlightedCategory != null
                AnimatedContent(
                    targetState = showAll,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                scaleIn(initialScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                            .togetherWith(
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                        scaleOut(targetScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow))
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "CategoryListTransition"
                ) { expanded ->
                    if (visibleSlices.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No category usage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (!expanded) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            topSlices.forEach { (category, millis) ->
                                val color = appCategoryColor(category)
                                val catContainerKey = remember(category.id) {
                                    categoryContainerSharedKey(
                                        category.id,
                                        AppSharedTransition.ORIGIN_USAGE_STATS_DASHBOARD
                                    )
                                }
                                DashboardSmallCard(
                                    icon = appCategoryIcon(category),
                                    label = category.label,
                                    value = formatDuration(millis),
                                    containerColor = color.copy(alpha = 0.16f),
                                    iconSectionColor = color,
                                    iconColor = Color.White,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .appSharedBounds(
                                            key = catContainerKey,
                                            zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                                            clipShape = RoundedCornerShape(20.dp)
                                        )
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            if (highlightedCategory == category.id) {
                                                onOpenCategory(category)
                                            } else {
                                                onCategoryClick(category.id)
                                            }
                                        },
                                    isHighlighted = highlightedCategory == category.id,
                                    anyHighlighted = anyHighlighted
                                )
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                visibleSlices.forEach { (category, millis) ->
                                    CategoryLegendRow(
                                        category = category,
                                        millis = millis,
                                        total = total,
                                        formatDuration = formatDuration,
                                        onOpenCategory = onOpenCategory
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryLegendRow(
    category: AppCategory,
    millis: Long,
    total: Long,
    formatDuration: (Long) -> String,
    onOpenCategory: (AppCategory) -> Unit
) {
    val color = appCategoryColor(category)
    val percent = if (total > 0L) (millis.toFloat() / total * 100f).roundToInt() else 0
    val containerKey = remember(category.id) {
        categoryContainerSharedKey(category.id, AppSharedTransition.ORIGIN_USAGE_STATS_DASHBOARD)
    }
    val iconKey = remember(category.id) {
        categoryIconSharedKey(category.id, AppSharedTransition.ORIGIN_USAGE_STATS_DASHBOARD)
    }
    val titleKey = remember(category.id) {
        categoryTitleSharedKey(category.id, AppSharedTransition.ORIGIN_USAGE_STATS_DASHBOARD)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = containerKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                clipShape = RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpenCategory(category) }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .appSharedBounds(
                    key = iconKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_ICON,
                    clipShape = CircleShape
                )
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            ZenithIcon(
                symbol = appCategoryIcon(category),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = color
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.appSharedBounds(
                    key = titleKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_TITLE
                )
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = formatDuration(millis),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun ZenithDashboard(
    totalTime: Long,
    targetTime: Long,
    yesterdayTime: Long,
    shieldUsage: Long,
    goalUsage: Long,
    otherUsage: Long,
    topApp: AppUsageInfo?,
    activeGoalsCount: Int,
    activeShieldsCount: Int,
    formatDuration: (Long) -> String,
    highlightedCategory: String?,
    onCategoryClick: (String) -> Unit
) {
    val rawTotal = remember(shieldUsage, goalUsage, otherUsage) {
        (shieldUsage + goalUsage + otherUsage).toFloat().coerceAtLeast(1f)
    }
    val minAngleThreshold = 20f

    val shieldIsVisible = remember(shieldUsage, rawTotal, highlightedCategory) {
        (shieldUsage.toFloat() / rawTotal) * 360f >= minAngleThreshold || highlightedCategory == "SHIELD"
    }
    val goalIsVisible = remember(goalUsage, rawTotal, highlightedCategory) {
        (goalUsage.toFloat() / rawTotal) * 360f >= minAngleThreshold || highlightedCategory == "GOAL"
    }
    val otherIsVisible = remember(otherUsage, rawTotal, highlightedCategory) {
        (otherUsage.toFloat() / rawTotal) * 360f >= minAngleThreshold || highlightedCategory == "OTHER"
    }

    val visibleTotal = remember(shieldIsVisible, goalIsVisible, otherIsVisible, shieldUsage, goalUsage, otherUsage) {
        (
            (if (shieldIsVisible) shieldUsage else 0L) +
            (if (goalIsVisible) goalUsage else 0L) +
            (if (otherIsVisible) otherUsage else 0L)
        ).toFloat().coerceAtLeast(1f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
        ) {
            val animShieldAngle by animateFloatAsState(
                targetValue = if (shieldIsVisible) (shieldUsage.toFloat() / visibleTotal) * 360f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "ShieldAngle"
            )
            val animGoalAngle by animateFloatAsState(
                targetValue = if (goalIsVisible) (goalUsage.toFloat() / visibleTotal) * 360f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "GoalAngle"
            )
            val animOtherAngle by animateFloatAsState(
                targetValue = if (otherIsVisible) (otherUsage.toFloat() / visibleTotal) * 360f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "OtherAngle"
            )

            val baseStroke = 26.dp
            val highlightStroke = 38.dp

            val animShieldStroke by animateDpAsState(
                targetValue = if (highlightedCategory == "SHIELD") highlightStroke else baseStroke,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "ShieldStroke"
            )
            val animGoalStroke by animateDpAsState(
                targetValue = if (highlightedCategory == "GOAL") highlightStroke else baseStroke,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "GoalStroke"
            )
            val animOtherStroke by animateDpAsState(
                targetValue = if (highlightedCategory == "OTHER") highlightStroke else baseStroke,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "OtherStroke"
            )

            val animShieldAlpha by animateFloatAsState(
                targetValue = if (highlightedCategory == null || highlightedCategory == "SHIELD") 1f else 0.3f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "ShieldAlpha"
            )
            val animGoalAlpha by animateFloatAsState(
                targetValue = if (highlightedCategory == null || highlightedCategory == "GOAL") 1f else 0.3f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "GoalAlpha"
            )
            val animOtherAlpha by animateFloatAsState(
                targetValue = if (highlightedCategory == null || highlightedCategory == "OTHER") 1f else 0.3f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "OtherAlpha"
            )

            val shieldColor = MaterialTheme.colorScheme.primary
            val goalColor = MaterialTheme.colorScheme.tertiary
            val otherColor = MaterialTheme.colorScheme.secondary

            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            ) {
                val radius = (size.minDimension - highlightStroke.toPx()) / 2
                val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                val arcSize = androidx.compose.ui.geometry.Size(radius * 2, radius * 2)
                val topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius)

                var currentAngle = -90f
                val totalVisibleCount = (if (shieldIsVisible) 1 else 0) + (if (goalIsVisible) 1 else 0) + (if (otherIsVisible) 1 else 0)
                val gap = if (totalVisibleCount > 1) 22f else 0f

                fun drawSegment(angle: Float, alpha: Float, strokeWidth: Float, color: Color, category: String) {
                    if (angle > 0.1f) {
                        val sweep = (angle - gap).coerceAtLeast(0f)
                        if (sweep > 2f) {
                            drawArc(
                                color = color.copy(alpha = alpha),
                                startAngle = currentAngle + gap / 2,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        } else if (highlightedCategory == category) {
                            drawArc(
                                color = color,
                                startAngle = currentAngle + angle / 2 - 1f,
                                sweepAngle = 2f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                    currentAngle += angle
                }

                drawSegment(animShieldAngle, animShieldAlpha, animShieldStroke.toPx(), shieldColor, "SHIELD")
                drawSegment(animGoalAngle, animGoalAlpha, animGoalStroke.toPx(), goalColor, "GOAL")
                drawSegment(animOtherAngle, animOtherAlpha, animOtherStroke.toPx(), otherColor, "OTHER")
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(
                    targetState = totalTime,
                    transitionSpec = {
                        (slideInVertically { height -> height / 2 } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)))
                            .togetherWith(slideOutVertically { height -> -height / 2 } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)))
                    },
                    label = "TotalTimeAnimation"
                ) { targetTimeValue ->
                    Text(
                        text = formatDuration(targetTimeValue),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp),
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val anyHighlighted = highlightedCategory != null
            DashboardSmallCard(
                icon = ZenithIcons.Android,
                label = "Other Apps",
                value = formatDuration(otherUsage),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconSectionColor = MaterialTheme.colorScheme.secondary,
                iconColor = MaterialTheme.colorScheme.onSecondary,
                textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onCategoryClick("OTHER") },
                isHighlighted = highlightedCategory == "OTHER",
                anyHighlighted = anyHighlighted
            )
            DashboardSmallCard(
                icon = ZenithIcons.TrackChanges,
                label = "Goal Apps",
                value = formatDuration(goalUsage),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconSectionColor = MaterialTheme.colorScheme.tertiary,
                iconColor = MaterialTheme.colorScheme.onTertiary,
                textColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onCategoryClick("GOAL") },
                isHighlighted = highlightedCategory == "GOAL",
                anyHighlighted = anyHighlighted
            )
            DashboardSmallCard(
                icon = ZenithIcons.Shield,
                label = "Shield Apps",
                value = formatDuration(shieldUsage),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                iconSectionColor = MaterialTheme.colorScheme.primary,
                iconColor = MaterialTheme.colorScheme.onPrimary,
                textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onCategoryClick("SHIELD") },
                isHighlighted = highlightedCategory == "SHIELD",
                anyHighlighted = anyHighlighted
            )
        }
    }
}

@Composable
fun DashboardSmallCard(
    icon: MaterialSymbol,
    label: String,
    value: String,
    containerColor: Color,
    iconSectionColor: Color,
    iconColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    anyHighlighted: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)
) {
    val animAlpha by animateFloatAsState(
        targetValue = if (!anyHighlighted || isHighlighted) 1f else 0.4f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "CardAlpha"
    )
    
    val animScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "CardScale"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animAlpha
                scaleX = animScale
                scaleY = animScale
            },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(42.dp)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(48.dp))
                    .background(iconSectionColor),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = iconColor
                )
            }
            
            Box(modifier = Modifier.fillMaxSize()) {
                val animatedHighlightAlpha by animateFloatAsState(
                    targetValue = if (isHighlighted) 0f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "HighlightAlpha"
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(iconSectionColor.copy(alpha = animatedHighlightAlpha))
                )

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 4.dp, end = 12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (slideInVertically { height -> height / 2 } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)))
                                .togetherWith(slideOutVertically { height -> -height / 2 } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)))
                        },
                        label = "ValueAnimation"
                    ) { targetValue ->
                        Text(
                            text = targetValue,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GroupedCard(
    index: Int,
    total: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    sharedContainerKey: AppSharedKey? = null,
    content: @Composable () -> Unit
) {
    val shape = when {
        total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        index == total - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(8.dp)
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = sharedContainerKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        content()
    }
}

@Composable
fun HourlyStatsContent(
    hourlyUsage: List<HourlyUsageInfo>,
    selectedHour: Int?,
    onHourClick: (Int) -> Unit,
    formatDuration: (Long) -> String,
    bedtimeEnabled: Boolean,
    bedtimeStartTime: String,
    bedtimeEndTime: String,
    bedtimeDays: Set<Int>,
    dateMillis: Long,
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    showDatabaseIndicator: Boolean = false
) {
    val maxUsage = remember(hourlyUsage) { hourlyUsage.maxOfOrNull { it.usageTimeMillis }?.coerceAtLeast(1L) ?: 1L }
    
    val isBedtimeHour = remember(dateMillis, bedtimeEnabled, bedtimeStartTime, bedtimeEndTime, bedtimeDays) {
        val zoneId = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(dateMillis).atZone(zoneId).toLocalDate()
        
        val javaTodayDay = date.dayOfWeek.value
        val todayDay = if (javaTodayDay == 7) 1 else javaTodayDay + 1
        
        val javaYesterdayDay = date.minusDays(1).dayOfWeek.value
        val yesterdayDay = if (javaYesterdayDay == 7) 1 else javaYesterdayDay + 1
        
        val startH = bedtimeStartTime.substringBefore(':').toIntOrNull() ?: 22
        val endH = bedtimeEndTime.substringBefore(':').toIntOrNull() ?: 7
        
        val todayActive = bedtimeEnabled && todayDay in bedtimeDays
        val yesterdayActive = bedtimeEnabled && yesterdayDay in bedtimeDays
        
        { hour: Int ->
            if (startH <= endH) {
                todayActive && hour in startH until endH
            } else {
                (todayActive && hour >= startH) || (yesterdayActive && hour < endH)
            }
        }
    }
    
    val currentHourOnce = remember(dateMillis) {
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val targetDate = Instant.ofEpochMilli(dateMillis).atZone(zoneId).toLocalDate()
        if (today == targetDate) LocalTime.now(zoneId).hour else -1
    }
    
    Column(modifier = Modifier.padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(
                    symbol = ZenithIcons.Schedule,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Hourly Usage",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            AnimatedContent(
                targetState = selectedHour,
                transitionSpec = {
                    (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                     slideInVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) { it / 2 })
                        .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                                     slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) { -it / 2 })
                },
                label = "SelectedHourText"
            ) { hour ->
                if (hour != null) {
                    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                    val usage = hourlyUsage.find { it.hour == hour }?.usageTimeMillis ?: 0L
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = com.etrisad.zenith.util.DateTimeUtils.formatHourRange(hour, (hour + 1) % 24, is24Hour),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatDuration(usage),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                } else {
                    Text(
                        text = "Tap a bar for details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            hourlyUsage.forEach { hourInfo ->
                val isSelected = selectedHour == hourInfo.hour
                val isCurrentHour = hourInfo.hour == currentHourOnce
                
                val barHeight = (hourInfo.usageTimeMillis.toFloat() / maxUsage).coerceIn(0.05f, 1f)
                val animatedHeight by animateFloatAsState(
                    targetValue = barHeight,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "HourlyBarHeight"
                )
                
                val isBedtime = isBedtimeHour(hourInfo.hour)
                val baseColor = if (isBedtime) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary

                val barColor = when {
                    isSelected -> baseColor
                    isCurrentHour -> baseColor.copy(alpha = 0.7f)
                    else -> baseColor.copy(alpha = 0.3f)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 1.5.dp)
                        .fillMaxHeight(animatedHeight)
                        .clip(CircleShape)
                        .background(barColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onHourClick(hourInfo.hour) }
                )
            }
        }
        
        if (showDatabaseIndicator) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                hourlyUsage.forEach { hourInfo ->
                    val indicatorColor = when {
                        hourInfo.usageTimeMillis == 0L && !hourInfo.isLive -> MaterialTheme.colorScheme.error
                        hourInfo.isLive -> MaterialTheme.colorScheme.tertiary
                        hourInfo.hasDatabaseRecord -> MaterialTheme.colorScheme.primary
                        hourInfo.hasSystemData -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.error
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 1.5.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
            Text(com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(0, is24Hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(12, is24Hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(com.etrisad.zenith.util.DateTimeUtils.formatClockTime(23, 59, is24Hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EfficiencyScoreItem(
    efficiency: Float,
    goalUsage: Long,
    shieldUsage: Long,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = efficiency / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "EfficiencyProgress"
    )
    GroupedCard(index = index, total = total, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Stars,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Focus Efficiency",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (efficiency >= 50) "Productive Day!" else "Distraction Heavy",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${efficiency.roundToInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            LinearWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                stroke = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { 4.dp.toPx() }, cap = StrokeCap.Round)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Goal: ${formatDuration(goalUsage)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Shield: ${formatDuration(shieldUsage)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TimeProfileItem(
    profile: String,
    index: Int,
    total: Int,
    onClick: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val profileDetails = when (profile) {
        "Early Bird" -> "Your productivity peaks in the morning. Use this time for tasks that require high concentration."
        "Day Runner" -> "You are most active during core working hours. Maintain your momentum throughout the day."
        "Evening Active" -> "Your energy increases as the day gets darker. Perfect for reflection or creative projects."
        "Night Owl" -> "You prefer to be active late at night. Be careful with blue light exposure before bed."
        else -> "Continue using the device to determine your chronotype profile."
    }

    GroupedCard(index = index, total = total, onClick = { 
        isExpanded = !isExpanded
        onClick()
    }) {
        Column {
            ListItem(
                headlineContent = {
                    Text(
                        text = "Daily Chronotype",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingContent = {
                    Text(
                        text = "Your peak activity period",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                trailingContent = {
                    SuggestionChip(
                        onClick = { },
                        label = { Text(profile) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = null,
                        shape = CircleShape
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeOut()
            ) {
                Text(
                    text = profileDetails,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
fun UsagePatternItem(
    totalSessions: Int,
    avgSessionMillis: Long,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onClick: () -> Unit
) {
    GroupedCard(index = index, total = total, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.MonitorWeight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Usage Pattern",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total $totalSessions unlocks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatDuration(avgSessionMillis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = "avg / session",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GoalHeatmapItem(
    history: List<DailyUsage>,
    targetMillis: Long,
    index: Int,
    total: Int,
    selectedDateMillis: Long,
    onDayClick: (Long) -> Unit
) {
    val last14Days = remember(history) { history.takeLast(14) }
    val heatmapShapesList = heatmapShapes()
    GroupedCard(index = index, total = total) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Goal Consistency",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                last14Days.forEach { day ->
                    val isMet = day.totalTime > 0 && day.totalTime <= targetMillis
                    val isSelected = day.date == selectedDateMillis
                    
                    val targetMetAlpha = remember(day.totalTime, targetMillis) {
                        val proximity = if (targetMillis > 0) (day.totalTime.toFloat() / targetMillis).coerceIn(0f, 1f) else 0f
                        (1f - (proximity * 0.6f)).coerceAtLeast(0.4f)
                    }

                    val finalTargetColor = when {
                        day.totalTime == 0L -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        isMet -> MaterialTheme.colorScheme.tertiary.copy(alpha = targetMetAlpha)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    }
                    
                    val animatedColor by animateColorAsState(
                        targetValue = finalTargetColor,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "HeatmapColor"
                    )
                    
                    val animatedScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.2f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                        label = "HeatmapScale"
                    )

                    val dayShape = if (day.totalTime == 0L) {
                        RoundedCornerShape(4.dp)
                    } else {
                        remember(day.date) { heatmapShapesList.random() }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = animatedScale
                                scaleY = animatedScale
                            }
                            .clip(dayShape)
                            .background(animatedColor)
                            .clickable { onDayClick(day.date) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Last 14 Days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Target Met", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun WeeklyStatsDoubleCard(
    avgTime: Long,
    topApps: List<AppUsageInfo>,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int
) {
    val shape = when {
        total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        index == total - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(8.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Weekly Avg",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                AnimatedContent(
                    targetState = avgTime,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn(spring(stiffness = Spring.StiffnessLow)))
                            .togetherWith(slideOutVertically { -it / 2 } + fadeOut(spring(stiffness = Spring.StiffnessLow)))
                    },
                    label = "WeeklyAvgAnim"
                ) { targetAvg ->
                    Text(
                        text = formatDuration(targetAvg),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Top Activities",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                AnimatedContent(
                    targetState = topApps,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.8f) + fadeIn(spring(stiffness = Spring.StiffnessLow)))
                            .togetherWith(scaleOut(targetScale = 0.8f) + fadeOut(spring(stiffness = Spring.StiffnessLow)))
                    },
                    label = "TopAppsAnim"
                ) { targetApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy((-12).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (targetApps.isEmpty()) {
                            Text("-", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            targetApps.take(3).forEach { app ->
                                key(app.packageName) {
                                    val isWebsite = WebsiteRepository.isWebsitePackageName(app.packageName)
                                    val shape = appIconShape(isWebsite)
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data("app-icon://${app.packageName}")
                                            .crossfade(500)
                                            .build(),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(shape)
                                            .background(
                                                if (isWebsite) MaterialTheme.colorScheme.surfaceVariant
                                                else MaterialTheme.colorScheme.surface,
                                                shape
                                            )
                                            .padding(2.dp)
                                            .clip(shape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LongTermStatsSection(
    viewModel: HomeViewModel,
    onAppClick: (String) -> Unit,
    getAppType: (String) -> String? = { null }
) {
    val selectedRange by viewModel.selectedStatsRange.collectAsState()
    val offset by viewModel.selectedPeriodOffset.collectAsState()
    val longTermUsageFlow = remember(selectedRange, offset) {
        viewModel.getLongTermAppUsage(selectedRange, offset)
    }
    val longTermUsage by longTermUsageFlow.collectAsState(initial = emptyList())
    val totalPeriod = remember(longTermUsage) { longTermUsage.sumOf { it.totalTimeVisible } }
    val prevTotalFlow = remember(selectedRange, offset) {
        viewModel.getLongTermTotal(selectedRange, offset + 1)
    }
    val prevTotal by prevTotalFlow.collectAsState(initial = 0L)
    val periodLabel = remember(selectedRange, offset) { viewModel.getPeriodRangeLabel(selectedRange, offset) }
    val periodDays = remember(selectedRange, offset) { viewModel.getPeriodDayMillis(selectedRange, offset) }
    val earliestTick by viewModel.earliestDataDate.collectAsState()
    val dataNote = remember(earliestTick, periodDays) { viewModel.dataStartNoteFor(periodDays) }
    val longTermHistoryFlow = remember(selectedRange, offset) {
        viewModel.getLongTermDailyHistory(selectedRange, offset)
    }
    val dailyHistory by longTermHistoryFlow.collectAsState(initial = emptyList())

    Column {
        GroupedCard(index = 2, total = 5, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            LongTermSection(
                title = "Heatmap",
                accentColor = MaterialTheme.colorScheme.primary,
                highlightColor = MaterialTheme.colorScheme.tertiary,
                selectedRange = selectedRange,
                onRangeSelected = viewModel::selectStatsRange,
                rangeLabel = periodLabel,
                canGoNewer = offset > 0,
                onPreviousPeriod = { viewModel.prevPeriod() },
                onNextPeriod = { viewModel.nextPeriod() },
                totalMillis = totalPeriod,
                prevTotal = prevTotal,
                dailyHistory = dailyHistory,
                heatmapEmptyText = "No daily data",
                formatDuration = viewModel::formatLongDuration,
                periodDays = periodDays,
                dayAppLoader = viewModel::getDayAppBreakdown,
                onAppClick = onAppClick,
                getAppType = getAppType,
                dataNote = dataNote
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}
@Composable
fun UsageItem(
    app: AppUsageInfo,
    type: String?,
    category: AppCategory? = null,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    accentColor: Color = MaterialTheme.colorScheme.secondary,
    sharedOrigin: String? = null
) {
    val iconSharedKey = remember(app.packageName, sharedOrigin) {
        appIconSharedKey(app.packageName, sharedOrigin)
    }
    val titleSharedKey = remember(app.packageName, sharedOrigin) {
        appTitleSharedKey(app.packageName, sharedOrigin)
    }
    val containerSharedKey = remember(app.packageName, sharedOrigin) {
        appContainerSharedKey(app.packageName, sharedOrigin)
    }

    GroupedCard(
        index = index,
        total = total,
        onClick = onClick,
        modifier = modifier,
        containerColor = containerColor,
        sharedContainerKey = containerSharedKey
    ) {
        ListItem(
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .appSharedBounds(
                                key = titleSharedKey,
                                scaleToBounds = true,
                                zIndexInOverlay = AppSharedTransition.Z_TITLE
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val badgeColor = when (type) {
                        "GOAL" -> MaterialTheme.colorScheme.tertiary
                        "SHIELD" -> MaterialTheme.colorScheme.primary
                        "WEBSITE" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val badgeText = when (type) {
                        "GOAL" -> "Goal"
                        "SHIELD" -> "Shield"
                        "WEBSITE" -> "Website"
                        else -> "Other"
                    }
                    val isWebsitePackage = app.packageName.startsWith("zenith-web:")
                    if (isWebsitePackage && (type == "SHIELD" || type == "GOAL")) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Language,
                                contentDescription = "Website",
                                tint = badgeColor,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.1f),
                        contentColor = badgeColor,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    category?.takeIf { it != AppCategory.UNCATEGORIZED }?.let { cat ->
                        Spacer(modifier = Modifier.width(4.dp))
                        val catColor = appCategoryColor(cat)
                        Surface(
                            color = catColor.copy(alpha = 0.12f),
                            contentColor = catColor,
                            shape = CircleShape,
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ZenithIcon(
                                    symbol = appCategoryIcon(cat),
                                    contentDescription = cat.label,
                                    modifier = Modifier.size(12.dp),
                                    tint = catColor
                                )
                            }
                        }
                    }
                }
            },
            trailingContent = {
                Text(
                    text = formatDuration(app.totalTimeVisible),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            },
            leadingContent = {
                val isWebsite = app.packageName.startsWith("zenith-web:")
                val shape = appIconShape(isWebsite)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .appSharedBounds(
                            key = iconSharedKey,
                            scaleToBounds = true,
                            zIndexInOverlay = AppSharedTransition.Z_ICON
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data("app-icon://${app.packageName}")
                            .crossfade(500)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(40.dp)
                            .then(
                                if (isWebsite) Modifier.background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    shape
                                ) else Modifier
                            )
                            .clip(shape),
                        contentScale = ContentScale.Crop,
                        error = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(shape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                ZenithIcon(
                                    symbol = if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    )
                }
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun CategoryInsightItem(
    categoryUsage: List<Pair<AppCategory, Long>>,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onCategoryClick: (AppCategory) -> Unit
) {
    val topEntry = categoryUsage.firstOrNull()
    val topCategory = topEntry?.first
    val topTime = topEntry?.second ?: 0L
    val totalTime = categoryUsage.sumOf { it.second }
    val share = if (totalTime > 0L) (topTime.toFloat() / totalTime) * 100f else 0f

    var isExpanded by remember { mutableStateOf(false) }
    val insightContainerKey = remember(topCategory?.id) {
        topCategory?.let {
            categoryContainerSharedKey(it.id, AppSharedTransition.ORIGIN_USAGE_STATS_INSIGHT)
        }
    }
    val insightIconKey = remember(topCategory?.id) {
        topCategory?.let {
            categoryIconSharedKey(it.id, AppSharedTransition.ORIGIN_USAGE_STATS_INSIGHT)
        }
    }

    GroupedCard(
        index = index,
        total = total,
        sharedContainerKey = insightContainerKey,
        onClick = {
            isExpanded = !isExpanded
            topCategory?.let { onCategoryClick(it) }
        }
    ) {
        Column {
            ListItem(
                headlineContent = {
                    Text(
                        text = "Top Category",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingContent = {
                    Text(
                        text = if (topCategory != null) "${topCategory.label} · ${formatDuration(topTime)}" else "No category data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingContent = {
                    val color = topCategory?.let { appCategoryColor(it) } ?: MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .appSharedBounds(
                                key = insightIconKey,
                                scaleToBounds = true,
                                zIndexInOverlay = AppSharedTransition.Z_ICON,
                                clipShape = CircleShape
                            )
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = topCategory?.let { appCategoryIcon(it) } ?: ZenithIcons.Apps,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                trailingContent = {
                    if (topCategory != null) {
                        SuggestionChip(
                            onClick = { },
                            label = { Text("${share.roundToInt()}%") },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = appCategoryColor(topCategory).copy(alpha = 0.15f),
                                labelColor = appCategoryColor(topCategory)
                            ),
                            border = null,
                            shape = CircleShape
                        )
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeOut()
            ) {
                val details = if (topCategory != null) {
                    "Your most used category is ${topCategory.label}, accounting for ${share.roundToInt()}% of your tracked screen time (${formatDuration(topTime)}). ${topCategory.description}"
                } else {
                    "Start using apps and assigning them to categories to see insights here."
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
fun PeakHourInsightItem(
    hourlyUsage: List<HourlyUsageInfo>,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onHourClick: (Int) -> Unit
) {
    val peakHourData = remember(hourlyUsage) {
        val hourlyTotals = LongArray(24)
        hourlyUsage.forEach { hourInfo ->
            if (hourInfo.hour in 0..23) {
                hourlyTotals[hourInfo.hour] = hourInfo.usageTimeMillis
            }
        }
        val bestHour = hourlyTotals.indices.maxByOrNull { hourlyTotals[it] }?.takeIf { hourlyTotals[it] > 0L }
        Pair(bestHour, bestHour?.let { hourlyTotals[it] } ?: 0L)
    }

    val peakHour = peakHourData.first
    val peakTime = peakHourData.second
    val locale = remember { java.util.Locale.getDefault() }

    var isExpanded by remember { mutableStateOf(false) }

    GroupedCard(
        index = index,
        total = total,
        onClick = {
            isExpanded = !isExpanded
            peakHour?.let { onHourClick(it) }
        }
    ) {
        Column {
            ListItem(
                headlineContent = {
                    Text(
                        text = "Peak Activity Hour",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingContent = {
                    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                    Text(
                        text = peakHour?.let { "${com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(it, is24Hour, locale)} · ${formatDuration(peakTime)}" } ?: "No hourly data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                trailingContent = {
                    if (peakHour != null) {
                        val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                        SuggestionChip(
                            onClick = { },
                            label = { Text(com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(peakHour, is24Hour, locale)) },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null,
                            shape = CircleShape
                        )
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeOut()
            ) {
                val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                val details = if (peakHour != null) {
                    val startLabel = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(peakHour, 0, is24Hour, locale)
                    val endLabel = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(peakHour, 59, is24Hour, locale)
                    "Your screen time peaks between $startLabel and $endLabel, with ${formatDuration(peakTime)} spent during this hour."
                } else {
                    "Continue using apps to discover your peak usage hour."
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
fun AppDiversityInsightItem(
    totalAppsCount: Int,
    totalWebsitesCount: Int,
    index: Int,
    total: Int,
    onClick: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    GroupedCard(
        index = index,
        total = total,
        onClick = {
            isExpanded = !isExpanded
            onClick()
        }
    ) {
        Column {
            ListItem(
                headlineContent = {
                    Text(
                        text = "App Activity Diversity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingContent = {
                    Text(
                        text = "$totalAppsCount apps · $totalWebsitesCount websites today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                trailingContent = {
                    SuggestionChip(
                        onClick = { },
                        label = { Text("${totalAppsCount + totalWebsitesCount} total") },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            labelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        border = null,
                        shape = CircleShape
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeOut()
            ) {
                Text(
                    text = "You interacted with $totalAppsCount distinct applications and $totalWebsitesCount web domains today. Exploring a balanced variety of apps helps maintain mindful screen time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
fun MoreInsightsHeaderCard(
    isExpanded: Boolean,
    onClick: () -> Unit,
    index: Int,
    total: Int
) {
    GroupedCard(index = index, total = total, onClick = onClick) {
        ListItem(
            headlineContent = {
                Text(
                    text = "Other Analytics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            supportingContent = {
                Text(
                    text = if (isExpanded) "Tap to collapse extra insights" else "Tap to expand extra insights",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            trailingContent = {
                ZenithIcon(
                    symbol = if (isExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Composable
private fun AnalyticsMiniCard(
    title: String,
    value: String,
    icon: MaterialSymbol,
    color: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = RoundedCornerShape(8.dp),
    modifier: Modifier = Modifier
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = color
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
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
