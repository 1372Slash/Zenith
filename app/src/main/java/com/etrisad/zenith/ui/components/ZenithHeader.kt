package com.etrisad.zenith.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.zenithLiquidGlass

private class SmoothedHeaderValues(
    val alpha: State<Float>,
    val offset: State<Float>
)

@Composable
private fun rememberSmoothedHeaderValues(state: TopAppBarState): SmoothedHeaderValues {
    val alpha = animateFloatAsState(
        targetValue = (1f - state.collapsedFraction).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "SmoothedHeaderAlpha"
    )
    val offset = animateFloatAsState(
        targetValue = state.heightOffset,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "SmoothedHeaderOffset"
    )
    return SmoothedHeaderValues(alpha, offset)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithHeader(
    currentRoute: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    isNavRailVisible: Boolean = false,
    userName: String = "User",
    categoryName: String? = null,
    categoryDetailName: String? = null,
    pausePointTypeName: String? = null,
    onBack: () -> Unit,
    navigationIcon: @Composable (() -> Unit)? = null,
    showInfoButton: Boolean = false,
    onInfoClick: () -> Unit = {},
    infoNextToAction: Boolean = false,
    overMedia: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    var showBetaTranslationSheet by remember { mutableStateOf(false) }
    val isHome = currentRoute == Screen.Home.route
    val isDeepScreen =
        currentRoute?.startsWith("usage_stats") == true ||
        currentRoute?.startsWith("bedtime") == true ||
        currentRoute?.startsWith("grace_period") == true ||
        currentRoute?.startsWith("eye_care") == true ||
        currentRoute?.startsWith("reels_shield") == true ||
        currentRoute?.startsWith("redirect_shield") == true ||
        currentRoute?.startsWith("app_categories") == true ||
        currentRoute?.startsWith("lockdown") == true ||
        currentRoute?.startsWith("tamper_protection") == true ||
        currentRoute == Screen.DatabaseDebug.route ||
        currentRoute == Screen.DataRepairment.route ||
        currentRoute == Screen.FontTest.route ||
        currentRoute?.startsWith("gs_flex_customizer") == true ||
        currentRoute == Screen.SystemUsageDebug.route ||
        currentRoute == Screen.ScreenTimeDebug.route ||
        currentRoute?.startsWith("overlay_appearance") == true ||
        currentRoute?.startsWith("liquid_glass_customizer") == true ||
        currentRoute?.startsWith("hud_appearance") == true ||
        currentRoute?.startsWith("alarm") == true ||
        currentRoute?.startsWith("pomodoro") == true ||
        currentRoute?.startsWith("pause_point") == true ||
        currentRoute?.startsWith("settings_category") == true ||
        currentRoute?.startsWith("language_settings") == true ||
        currentRoute?.startsWith("translation_") == true ||
        currentRoute?.startsWith("app_detail") == true ||
        currentRoute?.startsWith("category_detail") == true ||
        currentRoute?.startsWith("profile") == true ||
        currentRoute?.startsWith("achievements") == true ||
        currentRoute == Screen.Level.route ||
        currentRoute?.startsWith("search") == true ||
        currentRoute?.startsWith("recap") == true

    val sideSlotWidth = 68.dp
    val density = LocalDensity.current
    var leftContentWidthPx by remember { mutableIntStateOf(0) }
    var rightContentWidthPx by remember { mutableIntStateOf(0) }

    val smoothed = rememberSmoothedHeaderValues(scrollBehavior.state)
    val smoothedAlpha = smoothed.alpha
    val smoothedOffset = smoothed.offset

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val topBgAlpha by animateFloatAsState(
        targetValue = when {
            overMedia -> 0.55f
            liquidGlassEnabled -> 0.72f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "HeaderTopBgAlpha"
    )
    val midBgAlpha by animateFloatAsState(
        targetValue = when {
            overMedia -> 0.25f
            liquidGlassEnabled -> 0.35f
            else -> 0.8f
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "HeaderMidBgAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = smoothedAlpha.value }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = topBgAlpha),
                        MaterialTheme.colorScheme.surface.copy(alpha = midBgAlpha),
                        Color.Transparent
                    )
                )
            )
    ) {
        CenterAlignedTopAppBar(
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            navigationIcon = {},
            title = {},
            actions = {},
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            )
        )

        val titleBias by animateFloatAsState(
            targetValue = if (isDeepScreen) -1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "TitleAlignment"
        )
        val measuredLeftDp = with(density) { leftContentWidthPx.toDp() }
        val measuredRightDp = with(density) { rightContentWidthPx.toDp() }
        val symmetricInset = maxOf(sideSlotWidth, measuredLeftDp, measuredRightDp) + 8.dp
        val titleStartPadding by animateDpAsState(
            targetValue = if (isDeepScreen) 80.dp else symmetricInset,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "TitleStartPadding"
        )
        val titleEndPadding by animateDpAsState(
            targetValue = if (isDeepScreen) maxOf(16.dp, measuredRightDp + 16.dp) else symmetricInset,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "TitleEndPadding"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .padding(start = titleStartPadding, end = titleEndPadding)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.08f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(1f),
            contentAlignment = BiasAlignment(horizontalBias = titleBias, verticalBias = 0f)
        ) {
            val title = when {
                isHome -> "home_header"
                currentRoute == Screen.Focus.route -> "Focus"
                currentRoute == Screen.Settings.route -> "Settings"
                currentRoute?.startsWith("usage_stats") == true -> "Usage Stats"
                currentRoute?.startsWith("bedtime") == true -> "Bedtime"
                currentRoute?.startsWith("grace_period") == true -> "Grace Period"
                currentRoute?.startsWith("eye_care") == true -> "Eye Care"
                currentRoute?.startsWith("reels_shield") == true -> "Reels Shield"
                currentRoute?.startsWith("redirect_shield") == true -> "Redirect Shield"
                currentRoute?.startsWith("app_categories") == true -> "App Categories"
                currentRoute?.startsWith("lockdown") == true -> "Lockdown"
                currentRoute?.startsWith("tamper_protection") == true -> "Tamper Protection"
                currentRoute == Screen.DatabaseDebug.route -> "Database"
                currentRoute == Screen.DataRepairment.route -> "Data Repairment"
                currentRoute == Screen.FontTest.route -> "M3 Expressive Editor"
                currentRoute?.startsWith("gs_flex_customizer") == true -> "GS Flex Designer"
                currentRoute == Screen.SystemUsageDebug.route -> "System Usage Fetch"
                currentRoute == Screen.ScreenTimeDebug.route -> "Usage Diagnostics"
                currentRoute?.startsWith("overlay_appearance") == true -> "Overlay Appearance"
                currentRoute?.startsWith("liquid_glass_customizer") == true -> "Liquid Glass"
                currentRoute?.startsWith("hud_appearance") == true -> "HUD Appearance"
                currentRoute?.startsWith("alarm") == true -> "Alarm"
                currentRoute?.startsWith("pomodoro") == true -> "Pomodoro"
                currentRoute?.startsWith("pause_point?") == true || currentRoute == "pause_point" -> "Pause Point"
                currentRoute?.startsWith("profile") == true -> "Profile"
                currentRoute?.startsWith("achievements") == true -> "Achievements"
                currentRoute == Screen.Level.route -> "Level"
                currentRoute?.startsWith("search") == true -> "Search"
                currentRoute?.startsWith("recap") == true -> "Recap"
                currentRoute?.startsWith("pause_point_type") == true ->
                    pausePointTypeName?.ifEmpty { null } ?: "Pause Point"
                currentRoute?.startsWith("settings_category") == true -> {
                    val raw = categoryName ?: ""
                    when (raw.lowercase()) {
                        "developer" -> "Developer"
                        "features", "protection" -> "Protection"
                        "focus_tracking" -> "Focus & Stats"
                        "notifications_overlays" -> "Alerts & HUD"
                        "appearance" -> "Appearance"
                        "performance" -> "Performance"
                        "data management" -> "Data Management"
                        "experimental" -> "Experimental"
                        else -> raw.replaceFirstChar { if (it.isLowerCase()) it.uppercase() else it.toString() }
                    }.ifEmpty { "Settings" }
                }
                currentRoute?.startsWith("language_settings") == true -> "Language"
                currentRoute?.startsWith("translation_languages") == true -> "Translations"
                currentRoute?.startsWith("translation_strings") == true -> "Strings"
                currentRoute?.startsWith("app_detail") == true -> "App Detail"
                currentRoute?.startsWith("category_detail") == true -> "Category Detail"
                else -> "Zenith"
            }

            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.92f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.92f))
                },
                label = "HeaderTitleAnimation"
            ) { state ->
                if (state == "home_header") {
                    val greeting = remember {
                        listOf(
                            "Welcome Back",
                            "Stay Focused",
                            "Keep Going",
                            "Stay Strong",
                            "You Got This"
                        ).random()
                    }
                    var stage by remember { mutableStateOf(0) }
                    LaunchedEffect(Unit) {
                        delay(1700)
                        stage = 1
                        delay(1700)
                        stage = 2
                    }

                    AnimatedContent(
                        targetState = stage,
                        transitionSpec = {
                            (fadeIn() + slideInVertically { it / 2 })
                                .togetherWith(fadeOut() + slideOutVertically { -it / 2 })
                        },
                        label = "HomeAppNameAnimation"
                    ) { currentStage ->
                        AutoShrinkHeaderTitle(
                            text = when (currentStage) {
                                0 -> greeting
                                1 -> userName
                                else -> "Zenith"
                            },
                            baseStyle = MaterialTheme.typography.headlineSmall,
                            fontWeight = if (currentStage == 2) FontWeight.ExtraBold else FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AutoShrinkHeaderTitle(
                            text = state,
                            baseStyle = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (isDeepScreen) TextAlign.Start else TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val isBetaLanguageRoute =
                            currentRoute?.startsWith("language_settings") == true ||
                                currentRoute?.startsWith("translation_") == true
                        if (currentRoute?.startsWith("reels_shield") == true || isBetaLanguageRoute) {
                            if (currentRoute?.startsWith("reels_shield") == true) {
                                val coroutineScope = rememberCoroutineScope()
                                val tooltipState = rememberTooltipState(isPersistent = true)
                                ZenithTooltipBox(
                                    tooltipText = "Beta",
                                    state = tooltipState,
                                    arrowPosition = TooltipArrowPosition.TopCenter
                                ) {
                                    Surface(
                                        onClick = {
                                            coroutineScope.launch {
                                                if (tooltipState.isVisible) tooltipState.dismiss() else tooltipState.show()
                                            }
                                        },
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "β",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    onClick = { showBetaTranslationSheet = true },
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "β",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .onSizeChanged { leftContentWidthPx = it.width }
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(2f),
            contentAlignment = Alignment.CenterStart
        ) {
            navigationIcon?.invoke()

            AnimatedVisibility(
                visible = isDeepScreen,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                        scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) +
                        slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                       scaleOut(targetScale = 0.92f) +
                       slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(48.dp)
                        .then(
                            if (liquidGlassEnabled) {
                                Modifier.zenithLiquidGlass(
                                    shape = { CircleShape },
                                    refractionHeight = 14.dp,
                                    refractionAmount = 20.dp
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            }
                        )
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(3f),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(
                modifier = Modifier.onSizeChanged { rightContentWidthPx = it.width },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnimatedVisibility(
                    visible = showInfoButton,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(
                                initialScale = 0.7f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) +
                            slideInHorizontally(
                                initialOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleOut(
                                targetScale = 0.7f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            slideOutHorizontally(
                                targetOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                ) {
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier
                        .size(48.dp)
                        .then(
                            if (liquidGlassEnabled) {
                                Modifier.zenithLiquidGlass(
                                    shape = { CircleShape },
                                    refractionHeight = 14.dp,
                                    refractionAmount = 20.dp
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Info,
                        contentDescription = "Screen info",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                }
                actions()
            }
        }
    }

    if (showBetaTranslationSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBetaTranslationSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = "Beta",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Translating many screens to be translatable takes more time. Please wait, one by one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AutoShrinkHeaderTitle(
    text: String,
    baseStyle: TextStyle,
    fontWeight: FontWeight,
    color: Color,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 13.sp
) {
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = constraints.maxWidth
        val maxSp = if (baseStyle.fontSize.value.isFinite() && baseStyle.fontSize.value > 0f) {
            baseStyle.fontSize.value
        } else {
            24f
        }
        val minSp = minFontSize.value.coerceAtMost(maxSp)
        val fittedSp = remember(text, baseStyle, fontWeight, maxWidthPx, minSp, textMeasurer) {
            if (maxWidthPx <= 0 || maxWidthPx == Int.MAX_VALUE) {
                maxSp
            } else {
                val baseMeasured = textMeasurer.measure(
                    text = text,
                    style = baseStyle.copy(fontSize = maxSp.sp, fontWeight = fontWeight),
                    maxLines = 1,
                    softWrap = false
                )
                if (baseMeasured.size.width <= maxWidthPx) {
                    maxSp
                } else {
                    var low = minSp
                    var high = maxSp
                    repeat(7) {
                        val mid = (low + high) * 0.5f
                        val m = textMeasurer.measure(
                            text = text,
                            style = baseStyle.copy(fontSize = mid.sp, fontWeight = fontWeight),
                            maxLines = 1,
                            softWrap = false
                        )
                        if (m.size.width <= maxWidthPx) {
                            low = mid
                        } else {
                            high = mid
                        }
                    }
                    low
                }
            }
        }
        val fittedStyle = if (fittedSp < maxSp - 0.05f) {
            baseStyle.copy(
                fontSize = fittedSp.sp,
                lineHeight = (fittedSp * 1.2f).sp
            )
        } else {
            baseStyle
        }
        Text(
            text = text,
            style = fittedStyle,
            fontWeight = fontWeight,
            color = color,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
