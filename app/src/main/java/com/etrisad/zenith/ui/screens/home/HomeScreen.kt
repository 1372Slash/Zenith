package com.etrisad.zenith.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.UninstalledAppCard
import com.etrisad.zenith.ui.components.focus.AppTypeTab
import com.etrisad.zenith.ui.components.focus.AccessibilityWarningCard
import com.etrisad.zenith.ui.components.focus.isWebsiteType
import com.etrisad.zenith.ui.components.focus.rememberAccessibilityServiceEnabled
import com.etrisad.zenith.ui.components.focus.activeShieldSection
import com.etrisad.zenith.ui.components.focus.activeTypeTabRow
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.onboarding.LocalOnboardingScroll
import com.etrisad.zenith.ui.onboarding.LocalOnboardingTargets
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.appCategoryColor
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ShieldSortHeader
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.HomeUiState
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.ShieldSortType
import kotlinx.coroutines.launch

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.math.pow

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.data.preferences.HomeQuickActionsDefaults
import com.etrisad.zenith.data.preferences.HomeFocusCardStyle
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import java.time.LocalDate
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    userPreferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onSeeFullList: () -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onBedtimeClick: () -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onDismissUninstalled: (String) -> Unit,
    onAlarmClick: () -> Unit = {},
    onPomodoroClick: () -> Unit = {},
    onStatsClick: () -> Unit = onSeeFullList,
    customizeState: HomeCustomizeState = remember { HomeCustomizeState() },
    onNavigateRoute: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences by viewModel.homeScreenPreferences.collectAsState()
    val bannerPrefs by userPreferencesRepository.bannerPrefsFlow.collectAsState(
        initial = UserPreferencesRepository.BannerPrefs()
    )

    val coroutineScope = rememberCoroutineScope()

    val onSetTarget = remember {
        { minutes: Int ->
            coroutineScope.launch {
                userPreferencesRepository.setScreenTimeTarget(minutes)
            }
            Unit
        }
    }
    val onDaySelected = remember(viewModel) {
        { date: Long? -> viewModel.selectDate(date) }
    }
    val onSaveQuickActions = remember(userPreferencesRepository, coroutineScope) {
        { actions: List<String> ->
            coroutineScope.launch {
                userPreferencesRepository.setHomeQuickActions(actions)
            }
            Unit
        }
    }

    HomeScreenContent(
        uiState = uiState,
        preferences = preferences,
        customizeState = customizeState,
        onSetQuickActions = onSaveQuickActions,
        onNavigateRoute = onNavigateRoute,
        bannerUri = bannerPrefs.userBannerUri,
        showBanner = bannerPrefs.profileBannerOnHome,
        innerPadding = innerPadding,
        onSetTarget = onSetTarget,
        onSetBlockAppsOnTargetReached = { enabled ->
            coroutineScope.launch {
                userPreferencesRepository.setBlockAppsOnTargetReached(enabled)
            }
        },
        formatDuration = viewModel::formatDuration,
        onShieldSortTypeChange = viewModel::onShieldSortTypeChange,
        onGoalSortTypeChange = viewModel::onGoalSortTypeChange,
        onSeeFullList = onSeeFullList,
        onAppClick = onAppClick,
        onBedtimeClick = onBedtimeClick,
        onAlarmClick = onAlarmClick,
        onPomodoroClick = onPomodoroClick,
        onStatsClick = onStatsClick,
        onDaySelected = onDaySelected,
        onRefresh = { viewModel.onRefresh() },
        olderWeekLoader = viewModel::getGlobalWeekHistory,
        onDeleteShield = onDeleteShield,
        onDismissUninstalled = onDismissUninstalled
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    preferences: com.etrisad.zenith.data.preferences.UserPreferences,
    customizeState: HomeCustomizeState,
    onSetQuickActions: (List<String>) -> Unit,
    onNavigateRoute: (String) -> Unit,
    innerPadding: PaddingValues,
    bannerUri: String = "",
    showBanner: Boolean = false,
    onSetTarget: (Int) -> Unit,
    onSetBlockAppsOnTargetReached: (Boolean) -> Unit = {},
    formatDuration: (Long) -> String,
    onShieldSortTypeChange: (ShieldSortType) -> Unit,
    onGoalSortTypeChange: (ShieldSortType) -> Unit,
    onSeeFullList: () -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onBedtimeClick: () -> Unit,
    onAlarmClick: () -> Unit = {},
    onPomodoroClick: () -> Unit = {},
    onStatsClick: () -> Unit,
    onDaySelected: (Long?) -> Unit,
    onRefresh: () -> Unit,
    olderWeekLoader: (suspend (chunkOffset: Int) -> List<DailyUsage>)? = null,
    onDeleteShield: (ShieldEntity) -> Unit = {},
    onDismissUninstalled: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val pullToRefreshState = rememberPullToRefreshState()
    var isManualRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading) isManualRefreshing = false
    }

    val bedtimeStatus = rememberBedtimeStatus(preferences)
    val pomodoroStatus = rememberPomodoroStatus(preferences)
    val categoryCatalog = remember(preferences) { CategoryCatalog(preferences) }
    val todayCategoryUsage = remember(uiState.allAppsUsage, categoryCatalog) {
        uiState.allAppsUsage.groupBy { categoryCatalog.resolve(it.packageName) }
            .mapValues { (_, apps) -> apps.sumOf { it.totalTimeVisible } }
            .filter { it.value > 0L }
    }
    var activeTab by remember { mutableStateOf(AppTypeTab.APPS) }
    var isClassicTabSliding by remember { mutableStateOf(false) }
    var classicTabSlideStartPending by remember { mutableStateOf(false) }
    var classicTabSlideDirection by remember { mutableIntStateOf(1) }
    val classicTabSlideProgress = remember { Animatable(1f) }
    val classicReduceMotion = LocalReduceMotion.current
    val classicDurationScale = LocalAnimationDurationScale.current

    LaunchedEffect(activeTab) {
        if (!isClassicTabSliding) return@LaunchedEffect
        try {
            if (classicReduceMotion) {
                classicTabSlideProgress.snapTo(1f)
                classicTabSlideStartPending = false
            } else {
                classicTabSlideProgress.snapTo(0f)
                classicTabSlideStartPending = false
                classicTabSlideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = ZenithMotion.scaledDurationMillis(300, classicDurationScale),
                        easing = FastOutSlowInEasing
                    )
                )
            }
        } finally {
            classicTabSlideStartPending = false
            isClassicTabSliding = false
        }
    }

    val classicTabSlideModifier = if (isClassicTabSliding) {
        Modifier.graphicsLayer {
            val p = if (classicTabSlideStartPending) 0f else classicTabSlideProgress.value
            translationX = (1f - p) * (size.width / 4f) * classicTabSlideDirection
            alpha = p
        }
    } else {
        Modifier
    }

    var focusFilterMode by remember { mutableStateOf(HomeFocusFilterMode.ALL) }
    val hasWebsiteShield = remember(uiState.activeShields) {
        uiState.activeShields.any { it.isWebsiteType() }
    }
    val hasWebsiteGoal = remember(uiState.activeGoals) {
        uiState.activeGoals.any { it.isWebsiteType() }
    }
    val hasAnyWebsite = hasWebsiteShield || hasWebsiteGoal
    val effectiveFilterMode = resolveEffectiveHomeFocusFilter(focusFilterMode, hasAnyWebsite)
    val showAppsFilter = effectiveFilterMode != HomeFocusFilterMode.WEBSITES
    val showWebsitesFilter = effectiveFilterMode != HomeFocusFilterMode.APPS
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60000)
            value = System.currentTimeMillis()
        }
    }
    val isAccessibilityEnabled = rememberAccessibilityServiceEnabled()

    val listState = rememberLazyListState()
    var isResumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }
    val isHeroVisible by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val guideScrollHub = LocalOnboardingScroll.current
    val guideTargets = LocalOnboardingTargets.current
    var guideListTopPx by remember { mutableStateOf(0) }
    val guideHeaderPx = with(LocalDensity.current) { innerPadding.calculateTopPadding().roundToPx() }

    suspend fun scrollGuideTo(index: Int, anchorId: String) {
        val viewportHeight = listState.layoutInfo.viewportSize.height
        if (viewportHeight <= 0) return
        val visibleTop = maxOf(guideListTopPx, guideHeaderPx)
        val centreTop = visibleTop + viewportHeight / 2f

        if (guideTargets.bounds(anchorId) == null) {
            val aim = -(centreTop - guideListTopPx).roundToInt()
            listState.animateScrollToItem(index, scrollOffset = aim)
        }

        val anchor = guideTargets.await(anchorId, timeoutMs = 800) ?: return
        val targetTop = centreTop - anchor.height / 2f
        val delta = anchor.top - targetTop
        if (delta > 1f || delta < -1f) listState.animateScrollBy(delta)

        withFrameNanos { }
        val settled = guideTargets.bounds(anchorId) ?: return
        val residue = settled.top - (centreTop - settled.height / 2f)
        if (residue > 1f || residue < -1f) listState.scrollBy(residue)
    }

    DisposableEffect(guideScrollHub, listState, innerPadding) {
        guideScrollHub.register("usage_dashboard") { scrollGuideTo(0, "home.dashboard.target") }
        guideScrollHub.register("usage_trends") { scrollGuideTo(1, "home.trends") }
        guideScrollHub.register("top_apps") { scrollGuideTo(4, "home.top_apps") }
        guideScrollHub.register("quick_actions") { scrollGuideTo(5, "home.quick_actions") }
        guideScrollHub.register("focus_list") { scrollGuideTo(6, "home.focus_list") }
        onDispose {
            listOf("usage_dashboard", "usage_trends", "top_apps", "quick_actions", "focus_list")
                .forEach { guideScrollHub.unregister(it) }
        }
    }
    val editorScrollOffsetPx = with(LocalDensity.current) {
        -(innerPadding.calculateTopPadding() + 16.dp).roundToPx()
    }
    val quickActionDrag = remember { QuickActionDragState() }
    var quickActionDraft by remember { mutableStateOf(preferences.homeQuickActions) }
    var quickEditPending by remember { mutableStateOf(false) }
    val homeScope = rememberCoroutineScope()

    LaunchedEffect(preferences.homeQuickActions) {
        if (!customizeState.quickEditOpen) quickActionDraft = preferences.homeQuickActions
    }

    fun finishQuickActionDrag() {
        val source = quickActionDrag.source
        val insertion = quickActionDrag.hoverIndex
        if (source != null && insertion >= 0) {
            val next = applyQuickActionDrop(quickActionDraft, source, insertion)
            if (next != quickActionDraft) quickActionDraft = next
        }
        quickActionDrag.clear()
    }

    fun closeQuickActionEditor(save: Boolean) {
        if (save) {
            onSetQuickActions(quickActionDraft)
        } else {
            quickActionDraft = preferences.homeQuickActions
        }
        quickActionDrag.clear()
        customizeState.quickEditOpen = false
    }

    fun startQuickActionEditor() {
        if (quickEditPending || customizeState.quickEditOpen) return
        customizeState.menuOpen = false
        quickEditPending = true
        homeScope.launch {
            try {
                listState.animateScrollToItem(
                    QUICK_ACTIONS_ITEM_INDEX,
                    scrollOffset = editorScrollOffsetPx
                )
                quickActionDraft = preferences.homeQuickActions
                customizeState.quickEditOpen = true
            } finally {
                quickEditPending = false
            }
        }
    }

    BackHandler(enabled = customizeState.quickEditOpen) {
        closeQuickActionEditor(save = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = {
            isManualRefreshing = true
            onRefresh()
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
        modifier = Modifier.fillMaxSize()
    ) {
        val targetMillis = preferences.screenTimeTargetMinutes * 60 * 1000L
        val useExpressiveFocusShapes = preferences.homeFocusCardStyle == HomeFocusCardStyle.EXPRESSIVE_SHAPES
        LazyColumn(
            state = listState,
            userScrollEnabled = !customizeState.quickEditOpen,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { guideListTopPx = it.positionInWindow().y.roundToInt() },
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = 150.dp
            )
        ) {
            item(key = "usage_dashboard") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    UsageDashboard(
                        totalScreenTime = uiState.totalScreenTime,
                        globalCurrentStreak = uiState.globalCurrentStreak,
                        screenTimeTargetMinutes = preferences.screenTimeTargetMinutes,
                        formatDuration = formatDuration,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                        bannerUri = bannerUri,
                        showBanner = showBanner,
                        heroGradientBallsEnabled = preferences.heroGradientBallsEnabled,
                        heroBallsIdleAnimationEnabled = preferences.heroBallsIdleAnimationEnabled && !LocalReduceMotion.current && isResumed && isHeroVisible,
                        heroAmbientGlowScale = preferences.heroAmbientGlowScale,
                        dataDayKey = uiState.selectedDateMillis,
                        dataReady = !uiState.isLoading,
                        todayCategoryUsage = todayCategoryUsage
                    )
                    val today = remember { LocalDate.now() }
                    val lastDayOfMonth = today.lengthOfMonth()
                    val isInLastWeekOfMonth = today.dayOfMonth > (lastDayOfMonth - 7)
                    val currentMonthKey = remember(today) { RecapRange.monthOf(today).key }
                    val hasOpenedThisMonthRecap = preferences.recapLastOpened == currentMonthKey
                    val showRecapBanner = preferences.recapDebugForce || (isInLastWeekOfMonth && !hasOpenedThisMonthRecap)

                    if (showRecapBanner) {
                        Spacer(modifier = Modifier.height(4.dp))
                        RecapBanner(
                            onClick = {
                                onNavigateRoute(
                                    Screen.Recap.createRoute(AppSharedTransition.ORIGIN_HOME_RECAP)
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            item(key = "usage_trends") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .onboardingAnchor("home.trends")
                ) {
                    UsageTrendsRow(
                        yesterdayScreenTime = uiState.yesterdayScreenTime,
                        percentageChange = uiState.percentageChange,
                        formatDuration = formatDuration
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            item(key = "data_warning") {
                val selectedUsage = remember(uiState.dailyUsageHistory, uiState.selectedDateMillis) {
                    uiState.dailyUsageHistory.find { it.date == uiState.selectedDateMillis }
                }
                val isFreshInstall = remember(uiState.dailyUsageHistory) {
                    uiState.dailyUsageHistory.none { !it.isLive && it.hasDatabaseRecord }
                }

                val showSystemWarning = selectedUsage != null && 
                                 !selectedUsage.hasDatabaseRecord && 
                                 selectedUsage.hasSystemData && 
                                 !selectedUsage.isLive

                val showFreshInstallWarning = selectedUsage != null && 
                                             selectedUsage.isLive && 
                                             isFreshInstall

                AnimatedVisibility(
                    visible = showSystemWarning || showFreshInstallWarning,
                    enter = expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) + fadeIn(),
                    exit = shrinkVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) + fadeOut(),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    val containerColor = if (showFreshInstallWarning) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                    }
                    
                    val contentColor = if (showFreshInstallWarning) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    }

                    val icon = if (showFreshInstallWarning) ZenithIcons.Analytics else ZenithIcons.Info
                    
                    val message = if (showFreshInstallWarning) {
                        strings.t(StringKey.Home.dataInaccurateNotice)
                    } else {
                        strings.t(StringKey.Home.pastDayInaccurateNotice)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = containerColor
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZenithIcon(
                                symbol = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item(key = "usage_history") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    UsageHistoryCard(
                        history = uiState.dailyUsageHistory,
                        targetMillis = targetMillis,
                        showDatabaseIndicator = preferences.showDatabaseIndicator,
                        selectedDateMillis = uiState.selectedDateMillis,
                        formatDuration = formatDuration,
                        onDaySelected = { usage ->
                            onDaySelected(usage?.date)
                        },
                        olderWeekLoader = olderWeekLoader,
                        loaderKey = "global",
                        shape = RoundedCornerShape(8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            item(key = "top_apps") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .onboardingAnchor("home.top_apps")
                ) {
                    TopAppsSection(
                        topApps = uiState.topApps,
                        formatDuration = formatDuration,
                        expressiveColors = preferences.expressiveColors,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                        onSeeFullList = onSeeFullList,
                        onAppClick = { app ->
                            onAppClick(
                                AppClickTarget(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    sharedOrigin = AppSharedTransition.ORIGIN_TOP_APPS
                                )
                            )
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            item(key = "quick_actions") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .onboardingAnchor("home.quick_actions")
                ) {
                AnimatedContent(
                    targetState = customizeState.quickEditOpen,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) +
                                scaleIn(initialScale = 0.94f, animationSpec = tween(220)))
                            .togetherWith(
                                fadeOut(animationSpec = tween(140)) +
                                        scaleOut(targetScale = 0.98f, animationSpec = tween(140))
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "QuickActionsMode",
                    modifier = Modifier.fillMaxWidth()
                ) { editing ->
                    if (editing) {
                        QuickActionsEditRow(
                            actions = quickActionDraft,
                            bedtimeStatus = bedtimeStatus,
                            pomodoroStatus = pomodoroStatus,
                            onRemove = { actionId ->
                                if (quickActionDraft.size > HomeQuickActionsDefaults.MIN) {
                                    quickActionDraft = quickActionDraft.filterNot { it == actionId }
                                }
                            },
                            dragState = quickActionDrag,
                            onDragEnd = { finishQuickActionDrag() },
                            animatedVisibilityScope = this@AnimatedContent
                        )
                    } else {
                        QuickActionsSection(
                            actions = quickActionDraft,
                            bedtimeStatus = bedtimeStatus,
                            pomodoroStatus = pomodoroStatus,
                            animatedVisibilityScope = this@AnimatedContent,
                            onActionClick = { type ->
                                when (type) {
                                    QuickActionType.ALARM -> onAlarmClick()
                                    QuickActionType.POMODORO -> onPomodoroClick()
                                    QuickActionType.STATS -> onStatsClick()
                                    QuickActionType.BEDTIME -> onBedtimeClick()
                                    else -> type.route?.let(onNavigateRoute)
                                }
                            }
                        )
                    }
                }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (useExpressiveFocusShapes) {
                item(key = "home_focus_filter") {
                    val showWebsiteA11yBanner = !isAccessibilityEnabled && hasAnyWebsite

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        AnimatedVisibility(
                            visible = showWebsiteA11yBanner,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) + fadeIn(),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) + fadeOut()
                        ) {
                            val compactMessage = when {
                                hasWebsiteShield && hasWebsiteGoal -> strings.t(StringKey.Home.webA11yBothCompact)
                                hasWebsiteShield -> strings.t(StringKey.Home.webA11yShieldCompact)
                                else -> strings.t(StringKey.Home.webA11yGoalCompact)
                            }
                            Column {
                                CompactWebsiteAccessibilityBanner(
                                    message = compactMessage,
                                    actionLabel = strings.t(StringKey.Home.enable)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onboardingAnchor("home.focus_list"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasAnyWebsite) {
                                HomeFocusFilterChip(
                                    selected = effectiveFilterMode,
                                    onSelect = { focusFilterMode = it }
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            ZenithToggleButtonGroup(
                                modifier = Modifier.width(104.dp),
                                size = ZenithButtonSize.Medium,
                                options = listOf(
                                    ZenithToggleOption(icon = ZenithIcons.SortByAlpha),
                                    ZenithToggleOption(icon = ZenithIcons.Timer)
                                ),
                                selectedIndices = setOf(
                                    if (uiState.shieldSortType == ShieldSortType.ALPHABETICAL) 0 else 1
                                ),
                                onToggle = { index ->
                                    val sort = if (index == 0) {
                                        ShieldSortType.ALPHABETICAL
                                    } else {
                                        ShieldSortType.REMAINING_TIME
                                    }
                                    onShieldSortTypeChange(sort)
                                    onGoalSortTypeChange(sort)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                if (preferences.incentiveLockEnabled && !preferences.incentiveLockGoalsMetToday) {
                    item(key = "incentive_lock") {
                        HomeIncentiveLockCard(
                            uiState = uiState,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp)
                        )
                    }
                }

                homeFocusLiquidSection(
                    key = "unified_focus",
                    title = strings.t(StringKey.Home.activeFocus),
                    shields = uiState.activeGoals + uiState.activeShields,
                    sortType = uiState.shieldSortType,
                    onSortTypeChange = { sort ->
                        onShieldSortTypeChange(sort)
                        onGoalSortTypeChange(sort)
                    },
                    includeApps = showAppsFilter,
                    includeWebsites = showWebsitesFilter,
                    onClick = onAppClick,
                    sharedOrigin = AppSharedTransition.ORIGIN_HOME,
                    nowMillis = nowMillis,
                    uninstalledPackages = uiState.uninstalledShieldPackageNames,
                    onDeleteShield = onDeleteShield,
                    onDismissUninstalled = onDismissUninstalled,
                    showHeader = false,
                    showTypeBadge = true,
                    toneStartOffset = 0
                )
            } else {
                activeTypeTabRow(
                    tabValue = activeTab,
                    onTabChange = { newTab ->
                        if (newTab != activeTab) {
                            classicTabSlideDirection = if (newTab.ordinal > activeTab.ordinal) 1 else -1
                            if (!classicReduceMotion) {
                                classicTabSlideStartPending = true
                                isClassicTabSliding = true
                            }
                            activeTab = newTab
                        }
                    },
                    horizontalPadding = 16.dp
                )

                activeShieldSection(
                    key = "goals",
                    title = strings.t(StringKey.Home.activeGoals),
                    shields = uiState.activeGoals,
                    sortType = uiState.goalSortType,
                    onSortTypeChange = onGoalSortTypeChange,
                    tabValue = activeTab,
                    isHomeScreen = true,
                    onClick = onAppClick,
                    sharedOrigin = AppSharedTransition.ORIGIN_HOME,
                    nowMillis = nowMillis,
                    uninstalledPackages = uiState.uninstalledShieldPackageNames,
                    onDeleteShield = onDeleteShield,
                    onDismissUninstalled = onDismissUninstalled,
                    showHeader = true,
                    horizontalPadding = 16.dp,
                    itemModifier = classicTabSlideModifier,
                    suppressItemFade = isClassicTabSliding
                )

                item(key = "classic_shields_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item(key = "shields_header") {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .then(classicTabSlideModifier)
                    ) {
                        ShieldSortHeader(
                            title = strings.t(StringKey.Home.activeShields),
                            currentSortType = uiState.shieldSortType,
                            onSortTypeChange = onShieldSortTypeChange
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (preferences.incentiveLockEnabled && !preferences.incentiveLockGoalsMetToday) {
                    item(key = "incentive_lock") {
                        HomeIncentiveLockCard(
                            uiState = uiState,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp)
                                .then(classicTabSlideModifier)
                        )
                    }
                }

                if (activeTab == AppTypeTab.WEBSITES && !isAccessibilityEnabled) {
                    item(key = "accessibility_warning") {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .then(classicTabSlideModifier)
                        ) {
                            AccessibilityWarningCard()
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                activeShieldSection(
                    key = "shields",
                    title = strings.t(StringKey.Home.shields),
                    shields = uiState.activeShields,
                    sortType = uiState.shieldSortType,
                    onSortTypeChange = onShieldSortTypeChange,
                    tabValue = activeTab,
                    isHomeScreen = true,
                    onClick = onAppClick,
                    sharedOrigin = AppSharedTransition.ORIGIN_HOME,
                    nowMillis = nowMillis,
                    uninstalledPackages = uiState.uninstalledShieldPackageNames,
                    onDeleteShield = onDeleteShield,
                    onDismissUninstalled = onDismissUninstalled,
                    showHeader = false,
                    horizontalPadding = 16.dp,
                    itemModifier = classicTabSlideModifier,
                    suppressItemFade = isClassicTabSliding
                )
            }
        }
    }

        AnimatedVisibility(
            visible = customizeState.quickEditOpen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(2f),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut()
        ) {
            QuickActionsEditSheet(
                actions = quickActionDraft,
                bedtimeStatus = bedtimeStatus,
                pomodoroStatus = pomodoroStatus,
                dragState = quickActionDrag,
                expressiveColors = preferences.expressiveColors,
                onDragEnd = { finishQuickActionDrag() },
                onSave = { closeQuickActionEditor(save = true) },
                onCancel = { closeQuickActionEditor(save = false) }
            )
        }

        if (quickActionDrag.source != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
            ) {
                QuickActionDragLayer(
                    dragState = quickActionDrag,
                    actions = quickActionDraft,
                    bedtimeStatus = bedtimeStatus,
                    pomodoroStatus = pomodoroStatus
                )
            }
        }
    }

    if (customizeState.menuOpen) {
        HomeCustomizeMenuSheet(
            onDismiss = { customizeState.menuOpen = false },
            onEditTarget = {
                customizeState.menuOpen = false
                customizeState.targetOpen = true
            },
            onEditQuickActions = { startQuickActionEditor() }
        )
    }

    if (customizeState.targetOpen) {
        ScreenTimeTargetBottomSheet(
            initialMinutes = preferences.screenTimeTargetMinutes,
            initialBlockOnTargetReached = preferences.blockAppsOnTargetReached,
            onDismiss = { customizeState.targetOpen = false },
            onSave = {
                onSetTarget(it)
                customizeState.targetOpen = false
            },
            onBlockOnTargetReachedChange = onSetBlockAppsOnTargetReached
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeIncentiveLockCard(
    uiState: HomeUiState,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        val tierLabel = when {
            uiState.incentiveProgress < 0.25f -> strings.t(StringKey.Home.incentiveLocked)
            uiState.incentiveProgress < 0.5f -> strings.t(StringKey.Home.incentiveLimited)
            uiState.incentiveProgress < 0.75f -> strings.t(StringKey.Home.incentiveModerate)
            else -> strings.t(StringKey.Home.incentiveAlmost)
        }
        val animatedProgress by animateFloatAsState(
            targetValue = uiState.incentiveProgress,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = 100f),
            label = "IncentiveProgress"
        )
        val percentage = (uiState.incentiveProgress * 100).toInt()
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(24.dp),
                            filled = true
                        )
                    }
                    if (uiState.incentiveTier.bonusUses < Int.MAX_VALUE) {
                        val total = uiState.incentiveTier.bonusUses
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                ZenithIcon(
                                    symbol = ZenithIcons.Timer,
                                    contentDescription = strings.t(StringKey.Home.bonus),
                                    modifier = Modifier.size(10.dp),
                                    tint = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    filled = uiState.bonusUsesLeft > 0
                                )
                                Text(
                                    text = "${uiState.bonusUsesLeft}/$total",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Home.shieldsTier, tierLabel),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.t(StringKey.Home.shieldsHint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun RecapBanner(onClick: () -> Unit) {
    val strings = LocalAppStrings.current
    val recapKey = remember {
        com.etrisad.zenith.ui.components.recapEntryContainerSharedKey(
            AppSharedTransition.ORIGIN_HOME_RECAP
        )
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .appSharedBounds(
                key = recapKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                clipShape = RoundedCornerShape(8.dp)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.t(StringKey.Home.recapTitle),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = strings.t(StringKey.Home.recapSubtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                )
            }
            ZenithIcon(
                symbol = ZenithIcons.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private const val QUICK_ACTIONS_ITEM_INDEX = 5

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun UsageDashboard(
    totalScreenTime: Long,
    globalCurrentStreak: Int,
    screenTimeTargetMinutes: Int,
    formatDuration: (Long) -> String,
    shape: Shape = RoundedCornerShape(32.dp),
    bannerUri: String = "",
    showBanner: Boolean = false,
    heroGradientBallsEnabled: Boolean = false,
    heroBallsIdleAnimationEnabled: Boolean = false,
    heroAmbientGlowScale: Float = 1.4f,
    dataDayKey: Long = 0L,
    dataReady: Boolean = true,
    todayCategoryUsage: Map<AppCategory, Long> = emptyMap()
) {
    val strings = LocalAppStrings.current
    val bannerVisible = showBanner && bannerUri.isNotEmpty()
    val baseContainerColor = if (heroGradientBallsEnabled) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (bannerVisible) Color.Transparent else baseContainerColor
        ),
        shape = shape
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (heroGradientBallsEnabled && !bannerVisible && todayCategoryUsage.isNotEmpty()) {
                HeroGradientBalls(
                    categories = todayCategoryUsage,
                    dataKey = dataDayKey,
                    dataReady = dataReady,
                    idleAnimationEnabled = heroBallsIdleAnimationEnabled,
                    baseScale = heroAmbientGlowScale,
                    modifier = Modifier.matchParentSize()
                )
            }
            if (bannerVisible) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(bannerUri).crossfade(300).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                    loading = {
                        Box(
                            modifier = Modifier.matchParentSize()
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                )
                        )
                    },
                    error = {
                        Box(
                            modifier = Modifier.matchParentSize()
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                )
                        )
                    }
                )
                Box(
                    modifier = Modifier.matchParentSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                )
            }
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onboardingAnchor("home.dashboard.target"),
                contentAlignment = Alignment.Center
            ) {
                if (screenTimeTargetMinutes > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                CircleShape
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.LocalFireDepartment,
                            contentDescription = strings.t(StringKey.Home.streak),
                            tint = if (globalCurrentStreak > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                            filled = globalCurrentStreak > 0
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        AnimatedContent(
                            targetState = globalCurrentStreak,
                            transitionSpec = {
                                (slideInVertically { height -> height } + fadeIn()).togetherWith(
                                    slideOutVertically { height -> -height } + fadeOut())
                            },
                            label = "StreakAnimation"
                        ) { targetStreak ->
                            Text(
                                text = "$targetStreak",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Text(
                    text = strings.t(StringKey.Home.dailyScreenTime),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val hours = totalScreenTime / (1000 * 60 * 60)
            val minutes = (totalScreenTime / (1000 * 60)) % 60
            val seconds = (totalScreenTime / 1000) % 60

            Row(
                modifier = Modifier.animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy, 
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                AnimatedVisibility(
                    visible = hours > 0,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        DigitTicker(hours.toString(), MaterialTheme.typography.displayLarge, MaterialTheme.colorScheme.onSurface, prefix = "h")
                        TickerUnit("h")
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }

                AnimatedVisibility(
                    visible = minutes > 0 || hours > 0,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        DigitTicker(minutes.toString(), MaterialTheme.typography.displayLarge, MaterialTheme.colorScheme.onSurface, prefix = "m")
                        TickerUnit("m")
                    }
                }

                AnimatedVisibility(
                    visible = hours == 0L && minutes == 0L,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        DigitTicker(seconds.toString(), MaterialTheme.typography.displayLarge, MaterialTheme.colorScheme.onSurface, prefix = "s")
                        TickerUnit("s")
                    }
                }
            }

            val targetMillis = screenTimeTargetMinutes * 60 * 1000L
            val isTargetSet = screenTimeTargetMinutes > 0
            val isExceeded = isTargetSet && totalScreenTime > targetMillis

            if (isTargetSet) {
                AnimatedContent(
                    targetState = isExceeded to (targetMillis - totalScreenTime),
                    transitionSpec = {
                        fadeIn(animationSpec = tween(300)).togetherWith(fadeOut(animationSpec = tween(300)))
                    },
                    label = "TargetStatusAnimation"
                ) { (exceeded, remaining) ->
                    Text(
                        text = if (exceeded)
                            strings.t(StringKey.Home.limitExceeded)
                        else
                            strings.t(StringKey.Home.targetRemaining, formatDuration(targetMillis), formatDuration(remaining)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val progress = if (isTargetSet) {
                if (isExceeded) 0f
                else ((targetMillis - totalScreenTime).toFloat() / targetMillis).coerceIn(0f, 1f)
            } else {
                0.7f
            }

            val dashboardProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = spring(dampingRatio = 0.4f, stiffness = 50f),
                label = "DashboardProgress"
            )

            LinearWavyProgressIndicator(
                progress = { dashboardProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
                color = if (isExceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = (if (isExceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = 0.1f)
            )
        }
        }
    }
}

@Composable
fun HeroGradientBalls(
    categories: Map<AppCategory, Long>,
    dataKey: Long,
    dataReady: Boolean,
    idleAnimationEnabled: Boolean,
    baseScale: Float = 1.4f,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val total = categories.values.fold(0L) { acc, millis -> acc + millis }.toFloat().coerceAtLeast(1f)
    val brightness = categories.size.coerceIn(1, 5) / 5f
    val baseAlpha = 0.3f + brightness * 0.35f

    val categoryColors = HashMap<AppCategory, Color>(categories.size)
    for (category in categories.keys) {
        categoryColors[category] = appCategoryColor(category)
    }

    val specs = remember(categories, categoryColors, density) {
        categories.entries
            .sortedWith(
                compareByDescending<Map.Entry<AppCategory, Long>> { it.value }
                    .thenBy { it.key.id }
            )
            .mapIndexed { index, entry ->
                val (category, millis) = entry
                val share = millis.toFloat() / total
                val rnd = java.util.Random(category.id.hashCode().toLong() * 31)
                HeroBallSpec(
                    id = category.id,
                    color = categoryColors.getValue(category),
                    radius = ((36f + share * 150f) * density.density) / 2f,
                    alpha = (baseAlpha * (0.55f + share * 0.6f)).coerceIn(0f, 0.72f),
                    anchorX = 0.12f + rnd.nextFloat() * 0.76f,
                    anchorY = 0.12f + rnd.nextFloat() * 0.76f,
                    driftX = 0.018f + rnd.nextFloat() * 0.032f,
                    driftY = 0.014f + rnd.nextFloat() * 0.028f,
                    phaseOffset = rnd.nextFloat() * TWO_PI,
                    speedX = if (rnd.nextBoolean()) 1 else 2,
                    speedY = if (rnd.nextBoolean()) 1 else 2,
                    order = index
                )
            }
    }
    val specsById = remember(specs) { specs.associateBy { it.id } }
    val orderedIds = remember(specs) { specs.map { it.id } }
    val states = remember { mutableStateMapOf<String, HeroBallState>() }

    LaunchedEffect(dataReady, dataKey, orderedIds) {
        if (!dataReady) return@LaunchedEffect
        val desired = orderedIds.toSet()

        orderedIds.forEachIndexed { index, id ->
            val state = states.getOrPut(id) { HeroBallState(specsById.getValue(id)) }
            state.presenceJob?.cancel()
            state.presenceJob = launch {
                if (state.presence.value <= 0.01f) {
                    val remaining = state.createdAt + index * HERO_BALL_STAGGER_MS -
                        android.os.SystemClock.uptimeMillis()
                    if (remaining > 0L) delay(remaining)
                }
                state.presence.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            }
        }

        states.values
            .filter { it.id !in desired }
            .sortedByDescending { it.order }
            .forEachIndexed { index, state ->
                state.presenceJob?.cancel()
                state.presenceJob = launch {
                    delay(index * (HERO_BALL_STAGGER_MS / 2))
                    state.presence.animateTo(0f, tween(240, easing = FastOutLinearInEasing))
                    states.remove(state.id)
                }
            }
    }

    LaunchedEffect(specs, dataReady) {
        if (!dataReady) return@LaunchedEffect
        specs.forEach { spec ->
            val state = states[spec.id] ?: return@forEach
            state.spec = spec
            launch {
                state.radius.animateTo(
                    spec.radius,
                    spring(dampingRatio = 0.7f, stiffness = 45f)
                )
            }
            launch {
                state.peakAlpha.animateTo(spec.alpha, tween(600, easing = FastOutSlowInEasing))
            }
        }
    }

    val idlePhase = if (idleAnimationEnabled) {
        rememberInfiniteTransition(label = "hero_balls_idle").animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hero_balls_phase"
        )
    } else {
        null
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val phase = idlePhase?.value

        states.values.forEach { state ->
            val presence = state.presence.value
            if (presence <= 0.001f) return@forEach
            val ball = state.spec

            val driftX: Float
            val driftY: Float
            if (phase != null) {
                driftX = (sin(phase * ball.speedX + ball.phaseOffset) - sin(ball.phaseOffset)) * ball.driftX * width * 0.5f
                driftY = (cos(phase * ball.speedY + ball.phaseOffset * 1.7f) - cos(ball.phaseOffset * 1.7f)) * ball.driftY * height * 0.5f
            } else {
                driftX = 0f
                driftY = 0f
            }
            val cx = ball.anchorX * width + driftX
            val cy = ball.anchorY * height + driftY
            val pulse = if (phase != null) {
                1f + 0.04f * (sin(phase * 2f + ball.phaseOffset) - sin(ball.phaseOffset)) * 0.5f
            } else {
                1f
            }
            val scale = 0.6f + 0.4f * presence
            val radius = (state.radius.value * scale * pulse * baseScale).coerceAtLeast(1f)
            val alpha = state.peakAlpha.value

            drawCircle(
                brush = Brush.radialGradient(
                    0f to ball.color.copy(alpha = alpha),
                    0.45f to ball.color.copy(alpha = alpha * 0.55f),
                    0.78f to ball.color.copy(alpha = alpha * 0.18f),
                    1f to Color.Transparent,
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy),
                alpha = presence
            )
        }
    }
}

private const val TWO_PI = 6.2831855f
private const val HERO_BALL_STAGGER_MS = 70L

private data class HeroBallSpec(
    val id: String,
    val color: Color,
    val radius: Float,
    val alpha: Float,
    val anchorX: Float,
    val anchorY: Float,
    val driftX: Float,
    val driftY: Float,
    val phaseOffset: Float,
    val speedX: Int,
    val speedY: Int,
    val order: Int
)

private class HeroBallState(initial: HeroBallSpec) {
    val id: String = initial.id
    val order: Int = initial.order
    val createdAt: Long = android.os.SystemClock.uptimeMillis()
    var spec by mutableStateOf(initial)
    val presence = Animatable(0f)
    val radius = Animatable(initial.radius)
    val peakAlpha = Animatable(initial.alpha)
    var presenceJob: kotlinx.coroutines.Job? = null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTimeTargetBottomSheet(
    initialMinutes: Int,
    initialBlockOnTargetReached: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
    onBlockOnTargetReachedChange: ((Boolean) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialHours = (initialMinutes / 60).coerceAtLeast(0)
    val hourItemCount = maxOf(24, initialHours + 1)
    val hourState = com.etrisad.zenith.ui.components.focus.rememberZenithScrollFieldState(
        itemCount = hourItemCount,
        index = initialHours
    )
    val minuteState = com.etrisad.zenith.ui.components.focus.rememberZenithScrollFieldState(
        itemCount = 60,
        index = (initialMinutes % 60).coerceIn(0, 59)
    )
    var blockOnTargetReached by remember(initialBlockOnTargetReached) { mutableStateOf(initialBlockOnTargetReached) }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 100.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(StringKey.Home.dailyTargetTitle),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(StringKey.Home.dailyTargetSubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = containerColor
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.t(StringKey.Home.hours),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            com.etrisad.zenith.ui.components.focus.ZenithScrollField(
                                state = hourState,
                                contentDescription = "Select hours between 0 and ${hourItemCount - 1}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp),
                                parentContainerColor = containerColor,
                                showContainer = false,
                                fieldAccessibilityDescription = { index ->
                                    if (index == 1) "$index hour" else "$index hours"
                                }
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = containerColor
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.t(StringKey.Home.minutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            com.etrisad.zenith.ui.components.focus.ZenithScrollField(
                                state = minuteState,
                                contentDescription = "Select minutes between 0 and 59",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp),
                                parentContainerColor = containerColor,
                                showContainer = false,
                                fieldAccessibilityDescription = { index ->
                                    if (index == 1) "$index minute" else "$index minutes"
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    val presets = listOf(120, 240, 360, 480)
                    val currentMinutes = hourState.selectedOption * 60 + minuteState.selectedOption
                    presets.forEachIndexed { index, preset ->
                        val isSelected = currentMinutes == preset
                        val label = "${preset / 60}h"
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = {
                                scope.launch {
                                    launch { hourState.animateScrollToOption(preset / 60) }
                                    launch { minuteState.animateScrollToOption(preset % 60) }
                                }
                            },
                            text = label,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == presets.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }

                if (onBlockOnTargetReachedChange != null) {
                    Spacer(modifier = Modifier.height(24.dp))
                    com.etrisad.zenith.ui.components.focus.PreferenceCategory(title = strings.t(StringKey.Home.settings))
                    val toggleShape = RoundedCornerShape(24.dp)
                    com.etrisad.zenith.ui.components.focus.CardGroup(
                        shape = toggleShape,
                        containerColor = containerColor
                    ) {
                        com.etrisad.zenith.ui.components.focus.SettingsToggle(
                            title = strings.t(StringKey.Home.blockOnLimit),
                            description = strings.t(StringKey.Home.blockOnLimitDesc),
                            checked = blockOnTargetReached,
                            onCheckedChange = { enabled ->
                                blockOnTargetReached = enabled
                                onBlockOnTargetReachedChange(enabled)
                            },
                            icon = ZenithIcons.Block,
                            shape = toggleShape
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                ZenithGroupedButton {
                    if (initialMinutes > 0) {
                        ZenithButtonWeighted(
                            onClick = {
                                scope.launch {
                                    sheetState.hide()
                                    onSave(0)
                                }
                            },
                            text = strings.t(StringKey.Home.remove),
                            type = ZenithButtonType.Tonal,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            weight = 1f,
                            isFirst = true,
                            isLast = false
                        )
                    }
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onSave(hourState.selectedOption * 60 + minuteState.selectedOption)
                            }
                        },
                        text = strings.t(StringKey.Home.saveTarget),
                        weight = 1.5f,
                        isFirst = initialMinutes <= 0,
                        isLast = true
                    )
                }
            }
        }
    }
}

@Composable
fun UsageTrendsRow(
    yesterdayScreenTime: Long,
    percentageChange: Float,
    formatDuration: (Long) -> String
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    strings.t(StringKey.Home.yesterday),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (yesterdayScreenTime > 0) formatDuration(yesterdayScreenTime) else "-",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    strings.t(StringKey.Home.trend),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (yesterdayScreenTime > 0) {
                        ZenithIcon(
                            symbol = if (percentageChange >= 0) ZenithIcons.TrendingUp else ZenithIcons.TrendingDown,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (percentageChange >= 0) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        
                        val absPercentage = abs(percentageChange).toInt()
                        val percentageText = if (absPercentage > 100) "100" else absPercentage.toString()
                        val suffix = if (absPercentage > 100) "%+" else "%"
                        
                        AnimatedContent(
                            targetState = "$percentageText$suffix",
                            transitionSpec = {
                                (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                            },
                            label = "TrendAnimation"
                        ) { targetText ->
                            Text(
                                text = targetText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (percentageChange >= 0) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
                            )
                        }
                    } else {
                        Text(
                            "-",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopAppsSection(
    topApps: List<AppUsageInfo>,
    formatDuration: (Long) -> String,
    expressiveColors: Boolean,
    shape: Shape = RoundedCornerShape(32.dp),
    onSeeFullList: () -> Unit,
    onAppClick: (AppUsageInfo) -> Unit
) {
    val strings = LocalAppStrings.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { expanded = !expanded },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t(StringKey.Home.topUsedApps),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                            scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                           scaleOut(targetScale = 0.8f, animationSpec = spring(stiffness = Spring.StiffnessLow))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy((-12).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        topApps.take(3).reversed().forEach { app ->
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data("app-icon://${app.packageName}")
                                    .crossfade(500)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(1.5.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                ZenithIcon(
                    symbol = if (expanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                    contentDescription = if (expanded) strings.t(StringKey.Home.collapse) else strings.t(StringKey.Home.expand)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    topApps.forEachIndexed { index, app ->
                        val itemShape = when {
                            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        val containerKey = remember(app.packageName) {
                            appContainerSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }
                        val titleKey = remember(app.packageName) {
                            appTitleSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }
                        val iconKey = remember(app.packageName) {
                            appIconSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .appSharedBounds(
                                    key = containerKey,
                                    zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                                    animatePlaceholderSize = false,
                                    enter = AppSharedTransition.containerEnter,
                                    exit = AppSharedTransition.containerExit
                                )
                                .clip(itemShape)
                                .clickable { onAppClick(app) },
                            shape = itemShape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (expressiveColors) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.appSharedBounds(
                                            key = titleKey,
                                            scaleToBounds = true,
                                            zIndexInOverlay = AppSharedTransition.Z_TITLE
                                        )
                                    )
                                },
                                trailingContent = {
                                    Text(
                                        text = formatDuration(app.totalTimeVisible),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .appSharedBounds(
                                                key = iconKey,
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
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop,
                                            error = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    ZenithIcon(
                                                        symbol = ZenithIcons.Android,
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
                        if (index < topApps.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val seeFullListShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    val seeFullListSharedKey = remember {
                        com.etrisad.zenith.ui.components.usageStatsContainerSharedKey(
                            AppSharedTransition.ORIGIN_HOME_TOP_APPS_LIST
                        )
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appSharedBounds(
                                key = seeFullListSharedKey,
                                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                                clipShape = seeFullListShape
                            )
                            .clip(seeFullListShape)
                            .clickable { onSeeFullList() },
                        shape = seeFullListShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.t(StringKey.Home.seeFullList),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            ZenithIcon(
                                symbol = ZenithIcons.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

data class BedtimeStatus(
    val isActive: Boolean,
    val timeRemaining: String,
    val progress: Float
)

data class PomodoroStatus(
    val isActive: Boolean,
    val isBreak: Boolean,
    val progress: Float
)

@Composable
fun rememberPomodoroStatus(prefs: UserPreferences): PomodoroStatus {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val sessionEnd = prefs.pomodoroSessionEndTimestamp
    val breakEnd = prefs.pomodoroBreakEndTimestamp
    val active = prefs.isPomodoroRunning(now)
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    if (!active) return PomodoroStatus(false, false, 0f)
    val onBreak = breakEnd > now
    if (prefs.pomodoroTimerMode == com.etrisad.zenith.data.preferences.PomodoroTimerMode.COUNT_UP) {
        if (onBreak) {
            val total = com.etrisad.zenith.util.PomodoroCountUp.PUZZLE_UNLOCK_MILLIS
            val remaining = (breakEnd - now).coerceAtLeast(0L)
            val progress = (remaining.toFloat() / total).coerceIn(0f, 1f)
            return PomodoroStatus(true, true, progress)
        }
        val isPaused = com.etrisad.zenith.service.SharedMonitoringState.isPomodoroPaused ||
            prefs.isPomodoroCountUpPersistedPaused()
        val elapsed = prefs.computeCountUpElapsedMillis(
            now = now,
            isPaused = isPaused,
            pauseTimestamp = com.etrisad.zenith.service.SharedMonitoringState.pomodoroPauseTimestamp
        )
        return PomodoroStatus(true, false, com.etrisad.zenith.util.PomodoroCountUp.ringProgress(elapsed))
    }
    val total = if (onBreak) prefs.pomodoroBreakDurationMinutes * 60_000L
        else prefs.pomodoroSessionDurationMinutes * 60_000L
    val remaining = ((if (onBreak) breakEnd else sessionEnd) - now).coerceAtLeast(0L)
    val progress = if (total <= 0L) 0f
    else if (onBreak) (remaining.toFloat() / total).coerceIn(0f, 1f)
    else (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
    return PomodoroStatus(true, onBreak, progress)
}

@Composable
fun rememberBedtimeStatus(prefs: UserPreferences): BedtimeStatus {
    var status by remember { mutableStateOf(BedtimeStatus(false, "", 1f)) }
    var tick by remember { mutableStateOf(0L) }
    
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(60000)
        }
    }
    
    LaunchedEffect(prefs, tick) {
        if (!prefs.bedtimeEnabled) {
            status = BedtimeStatus(false, "", 1f)
            return@LaunchedEffect
        }
        val cal = Calendar.getInstance()
        cal.timeInMillis = tick
        val currentDay = cal.get(Calendar.DAY_OF_WEEK)
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayDay = cal.get(Calendar.DAY_OF_WEEK)
        
        val startParts = prefs.bedtimeStartTime.split(":")
        val endParts = prefs.bedtimeEndTime.split(":")
        val startMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0)
        val endMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0)

        val effectiveStartMinutes = startMinutes - 30

        var isActive = false
        if (effectiveStartMinutes <= endMinutes) {
            if (currentDay in prefs.bedtimeDays) {
                isActive = currentMinutes in effectiveStartMinutes until endMinutes
            }
        } else {
            if (currentDay in prefs.bedtimeDays && currentMinutes >= effectiveStartMinutes) {
                isActive = true
            } else if (yesterdayDay in prefs.bedtimeDays && currentMinutes < endMinutes) {
                isActive = true
            }
        }

        if (isActive) {
            val nowAdj = if (currentMinutes < effectiveStartMinutes && effectiveStartMinutes > endMinutes) currentMinutes + 1440 else currentMinutes
            val startAdj = effectiveStartMinutes
            val endAdj = if (endMinutes < effectiveStartMinutes) endMinutes + 1440 else endMinutes
            
            val totalDuration = endAdj - startAdj
            val elapsed = nowAdj - startAdj
            val progress = (elapsed.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
            
            val remainingMinutes = (endAdj - nowAdj).coerceAtLeast(0)
            val h = remainingMinutes / 60
            val m = remainingMinutes % 60
            val timeStr = if (h > 0) "${h}h ${m}m" else "${m}m"
            
            status = BedtimeStatus(true, timeStr, progress)
        } else {
            status = BedtimeStatus(false, "", 1f)
        }
    }
    return status
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QuickActionsSection(
    actions: List<String>,
    bedtimeStatus: BedtimeStatus,
    pomodoroStatus: PomodoroStatus,
    onActionClick: (QuickActionType) -> Unit,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val densityScale = 1f / density.density.pow(0.2f)
    val types = remember(actions) { actions.mapNotNull(QuickActionType::fromId) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp * densityScale)
            .animateContentSize(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        types.forEach { type ->
            key(type.id) {
                val tileKey = remember(type.id) {
                    com.etrisad.zenith.ui.components.quickActionTileSharedKey(type.id)
                }
                val navSharedKey = remember(type.id) {
                    if (type == QuickActionType.STATS) {
                        com.etrisad.zenith.ui.components.usageStatsContainerSharedKey(
                            AppSharedTransition.ORIGIN_HOME_QUICK_ACTION
                        )
                    } else if (type != QuickActionType.FOCUS && type != QuickActionType.SETTINGS) {
                        com.etrisad.zenith.ui.components.featureContainerSharedKey(
                            type.id,
                            AppSharedTransition.ORIGIN_HOME_QUICK_ACTION
                        )
                    } else {
                        null
                    }
                }
                val pillModifier = Modifier
                    .appSharedBounds(
                        key = navSharedKey,
                        zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                        clipShape = RoundedCornerShape(30.dp),
                        enter = AppSharedTransition.quickActionReturnEnter,
                        boundsTransform = AppSharedTransition.quickActionBoundsTransform
                    )
                    .then(
                        if (animatedVisibilityScope != null && !AppSharedTransition.isSharedRouteActive) {
                            Modifier.appSharedBounds(
                                key = tileKey,
                                zIndexInOverlay = AppSharedTransition.Z_ICON,
                                alwaysActive = true,
                                animatedVisibilityScopeOverride = animatedVisibilityScope,
                                clipShape = RoundedCornerShape(30.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                QuickActionCardContent(
                    type = type,
                    bedtimeStatus = bedtimeStatus,
                    pomodoroStatus = pomodoroStatus,
                    densityScale = densityScale,
                    pillModifier = pillModifier,
                    onClick = { onActionClick(type) }
                )
            }
        }
    }
}

fun LazyListScope.shieldList(
    shields: List<ShieldEntity>,
    formatDuration: (Long) -> String,
    onAppClick: (String) -> Unit,
    uninstalledPackages: Set<String> = emptySet(),
    onDeleteShield: (ShieldEntity) -> Unit = {},
    onDismissUninstalled: (String) -> Unit = {}
) {
    itemsIndexed(
        items = shields,
        key = { _, shield -> shield.packageName }
    ) { index, shield ->
        val shape = when {
            shields.size == 1 -> RoundedCornerShape(24.dp)
            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            index == shields.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            else -> RoundedCornerShape(8.dp)
        }
        Column(modifier = Modifier.animateItem()) {
            ShieldItem(shield = shield, shape = shape, formatDuration = formatDuration, onAppClick = onAppClick)
            if (shield.packageName in uninstalledPackages) {
                Spacer(modifier = Modifier.height(4.dp))
                UninstalledAppCard(
                    appName = shield.appName,
                    onDelete = { onDeleteShield(shield) },
                    onDismissToday = { onDismissUninstalled(shield.packageName) }
                )
            }
            if (index < shields.size - 1) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShieldItem(
    shield: ShieldEntity,
    shape: RoundedCornerShape,
    formatDuration: (Long) -> String,
    onAppClick: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60000)
            value = System.currentTimeMillis()
        }
    }
    val isEffectivelyPaused = remember(shield.isPaused, shield.pauseEndTimestamp, nowMillis) {
        shield.isPaused && (shield.pauseEndTimestamp == 0L || nowMillis < shield.pauseEndTimestamp)
    }

    val nextResetTimestamp = remember(shield.lastPeriodResetTimestamp, shield.refreshPeriodMinutes) {
        shield.lastPeriodResetTimestamp + (shield.refreshPeriodMinutes * 60 * 1000L)
    }
    val remainingResetMillis = (nextResetTimestamp - nowMillis).coerceAtLeast(0L)
    val periodExpired = shield.lastPeriodResetTimestamp > 0L && remainingResetMillis <= 0L
    val effectivePeriodUses = if (periodExpired) 0 else shield.currentPeriodUses
    val remainingUses = (shield.maxUsesPerPeriod - effectivePeriodUses).coerceAtLeast(0)
    val isSessionPromptOnly = shield.type == FocusType.SHIELD && !shield.hasTimeLimit
    val usesExhausted = remember(effectivePeriodUses, shield.maxUsesPerPeriod) {
        effectivePeriodUses >= shield.maxUsesPerPeriod && shield.maxUsesPerPeriod > 0
    }

    val totalLimitMillis = remember(shield.timeLimitMinutes) { shield.timeLimitMinutes.toLong() * 60 * 1000L }
    val remainingMillis = shield.remainingTimeMillis.coerceAtMost(totalLimitMillis.coerceAtLeast(0L))
    val progress = if (isSessionPromptOnly) {
        if (shield.maxUsesPerPeriod > 0) (remainingUses.toFloat() / shield.maxUsesPerPeriod).coerceIn(0f, 1f) else 0f
    } else {
        if (totalLimitMillis > 0) remainingMillis.toFloat() / totalLimitMillis else 0f
    }

    val isLocked = isEffectivelyPaused || (usesExhausted && remainingResetMillis > 0)

    val saturation by animateFloatAsState(
        targetValue = if (isLocked) 0f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "IconSaturation"
    )

    val iconAlpha by animateFloatAsState(
        targetValue = if (isLocked) 0.6f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "IconAlpha"
    )

    val colorFilter = remember(saturation) {
        val matrix = ColorMatrix().apply { setToSaturation(saturation) }
        ColorFilter.colorMatrix(matrix)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onAppClick(shield.packageName) },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            ListItem(
                headlineContent = {
                    Text(
                        text = shield.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingContent = {
                    val timeLabel = if (shield.type == FocusType.GOAL) strings.t(StringKey.Home.toGo) else strings.t(StringKey.Home.left)
                    
                    AnimatedContent(
                        targetState = Triple(usesExhausted, remainingMillis, remainingResetMillis),
                        transitionSpec = {
                            fadeIn(animationSpec = tween(200)).togetherWith(fadeOut(animationSpec = tween(200)))
                        },
                        label = "ShieldRemainingTimeAnimation"
                    ) { (isExhausted, remaining, resetMillis) ->
                        val mainText = if (isExhausted && resetMillis > 0) {
                            strings.t(StringKey.Home.usesExhaustedReset, formatDuration(resetMillis))
                        } else if (isSessionPromptOnly) {
                            "$remainingUses/${shield.maxUsesPerPeriod} uses left"
                        } else {
                            "${formatDuration(remaining)} $timeLabel"
                        }
                        Text(
                            text = mainText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isExhausted && resetMillis > 0) {
                                MaterialTheme.colorScheme.error
                            } else if (shield.type == FocusType.GOAL) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                },
                leadingContent = {
                    Box(
                        modifier = Modifier.size(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data("app-icon://${shield.packageName}")
                                .crossfade(500)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            alpha = iconAlpha,
                            error = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Android,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = iconAlpha)
                                    )
                                }
                            }
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = shield.currentStreak > 0,
                            enter = fadeIn(spring(stiffness = Spring.StiffnessLow)) +
                                    scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                            exit = fadeOut(spring(stiffness = Spring.StiffnessLow)) +
                                    scaleOut(spring(stiffness = Spring.StiffnessLow)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 4.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.dp)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.LocalFireDepartment,
                                        contentDescription = strings.t(StringKey.Home.streak),
                                        modifier = Modifier.size(10.dp),
                                        tint = MaterialTheme.colorScheme.onTertiary,
                                        filled = true
                                    )
                                    Text(
                                        text = "${shield.currentStreak}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiary,
                                        modifier = Modifier.padding(start = 2.dp)
                                    )
                                }
                            }
                        }

                        if (isLocked) {
                            val (badgeProgress, badgeIcon, badgeColor) = when {
                                isEffectivelyPaused -> {
                                    val remainingPauseMillis = if (shield.pauseEndTimestamp == 0L) -1L
                                    else (shield.pauseEndTimestamp - nowMillis).coerceAtLeast(0L)
                                    val initialPauseDuration = remember(shield.pauseEndTimestamp) {
                                        val diff = shield.pauseEndTimestamp - System.currentTimeMillis()
                                        when {
                                            diff <= 3600000L -> 3600000L
                                            diff <= 21600000L -> 21600000L
                                            else -> 86400000L
                                        }
                                    }
                                    val progress = if (shield.pauseEndTimestamp == 0L) 1f
                                    else (remainingPauseMillis.toFloat() / initialPauseDuration).coerceIn(0f, 1f)
                                    Triple(progress, ZenithIcons.Pause, MaterialTheme.colorScheme.secondary)
                                }
                                else -> {
                                    val resetPeriodMillis = shield.refreshPeriodMinutes * 60 * 1000L
                                    val progress = if (resetPeriodMillis > 0) {
                                        (remainingResetMillis.toFloat() / resetPeriodMillis).coerceIn(0f, 1f)
                                    } else 1f
                                    Triple(progress, ZenithIcons.History, MaterialTheme.colorScheme.error)
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .offset(x = 2.dp, y = (-2).dp),
                                tonalElevation = 4.dp,
                                shadowElevation = 4.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        progress = { badgeProgress },
                                        modifier = Modifier.size(14.dp),
                                        color = badgeColor,
                                        strokeWidth = 1.5.dp,
                                        trackColor = badgeColor.copy(alpha = 0.2f),
                                        strokeCap = StrokeCap.Round
                                    )
                                    ZenithIcon(
                                        symbol = badgeIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(8.dp),
                                        tint = badgeColor
                                    )
                                }
                            }
                        }
                    }
                },
                trailingContent = {
                    val percentage = if (shield.type == FocusType.GOAL) {
                        ((1f - progress) * 100).toInt()
                    } else {
                        (progress * 100).toInt()
                    }
                    Text(
                        text = "$percentage%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = ListItemDefaults.colors(
                    containerColor = Color.Transparent
                )
            )

            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 100f),
                label = "Progress"
            )

            val indicatorColor = if (shield.type == FocusType.GOAL) {
                MaterialTheme.colorScheme.primary
            } else {
                if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            }

            LinearWavyProgressIndicator(
                progress = { if (shield.type == FocusType.GOAL) 1f - animatedProgress else animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(8.dp)
                    .clip(CircleShape),
                color = indicatorColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
fun EmptyShieldsMessage(message: String) {
    AnimatedVisibility(
        visible = true,
        enter = scaleIn(animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f)) + fadeIn()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZenithIcon(
                    symbol = ZenithIcons.Security,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun DigitTicker(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    prefix: String = ""
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom
    ) {
        text.forEachIndexed { index, char ->
            val key = "${prefix}_${text.length - index}"
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    if (targetState.isDigit() && initialState.isDigit()) {
                        if (targetState > initialState) {
                            (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                        } else {
                            (slideInVertically { -it / 2 } + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
                        }
                    } else {
                        fadeIn() togetherWith fadeOut()
                    }
                },
                label = "DigitTicker_$key",
                contentAlignment = Alignment.BottomStart
            ) { targetChar ->
                Text(
                    text = targetChar.toString(),
                    style = style.copy(
                        letterSpacing = (-2).sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Bottom,
                            trim = LineHeightStyle.Trim.Both
                        )
                    ),
                    fontWeight = FontWeight.Bold,
                    color = color,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun TickerUnit(unit: String) {
    Text(
        text = unit,
        style = MaterialTheme.typography.displayLarge.copy(
            letterSpacing = (-2).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Bottom,
                trim = LineHeightStyle.Trim.Both
            )
        ),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Preview(showBackground = true)
@Composable
fun HomeScreenExpressivePreview() {
    ZenithTheme(expressiveColors = true) {
        HomeScreenContent(
            uiState = HomeUiState(
                totalScreenTime = 3600000 * 3 + 1800000,
                topApps = listOf(
                    AppUsageInfo("com.instagram", "Instagram", 3600000),
                    AppUsageInfo("com.twitter", "X", 1800000),
                    AppUsageInfo("com.youtube", "YouTube", 900000)
                ),
                activeShields = listOf(
                    ShieldEntity("com.instagram", "Instagram", FocusType.SHIELD, 60, remainingTimeMillis = 30 * 60 * 1000L),
                    ShieldEntity("com.twitter", "X", FocusType.SHIELD, 30, remainingTimeMillis = 5 * 60 * 1000L)
                ),
                activeGoals = listOf(
                    ShieldEntity("com.duolingo", "Duolingo", FocusType.GOAL, 30, remainingTimeMillis = 10 * 60 * 1000L)
                )
            ),
            preferences = com.etrisad.zenith.data.preferences.UserPreferences(expressiveColors = true),
            customizeState = remember { HomeCustomizeState() },
            onSetQuickActions = {},
            onNavigateRoute = {},
            onSetTarget = {},
            formatDuration = { "3h 30m" },
            onShieldSortTypeChange = {},
            onGoalSortTypeChange = {},
            onSeeFullList = {},
            onAppClick = {},
            onBedtimeClick = {},
            onStatsClick = {},
            onDaySelected = {},
            onRefresh = {},
            innerPadding = PaddingValues()
        )
    }
}
