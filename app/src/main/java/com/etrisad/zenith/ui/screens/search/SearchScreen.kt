package com.etrisad.zenith.ui.screens.search

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.ActiveRouteTransition
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithScrollableToggleGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.ZenithSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.searchBarSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.screens.settings.PreferenceCategory
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.LocalZenithBackdrop
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    preferencesRepository: UserPreferencesRepository,
    developerModeEnabled: Boolean,
    sharedOrigin: String? = null,
    onBack: () -> Unit,
    onNavigate: (SearchDestination) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val sharedBarKey = remember(sharedOrigin) { searchBarSharedKey(sharedOrigin) }
    val animScope = LocalSharedTransitionAnimationScope.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val currentImeBottomPx by rememberUpdatedState(imeBottomPx)
    var isPoppingBack by remember { mutableStateOf(false) }

    val searchHistory by preferencesRepository.searchHistoryFlow.collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf<SearchSection?>(null) }

    val catalog = remember(strings, developerModeEnabled) {
        SettingsSearchCatalog.build(strings = strings, includeDeveloper = developerModeEnabled)
    }

    val allResults = remember(query, catalog, developerModeEnabled) {
        SettingsSearchEngine.search(
            query = query,
            items = catalog,
            includeDeveloper = developerModeEnabled
        )
    }

    val availableSections = remember(allResults) {
        allResults.map { it.item.section }.distinct()
    }

    LaunchedEffect(availableSections) {
        if (selectedSection != null && selectedSection !in availableSections) {
            selectedSection = null
        }
    }

    val filteredResults = remember(allResults, selectedSection) {
        if (selectedSection == null) allResults
        else allResults.filter { it.item.section == selectedSection }
    }

    var hasRequestedInitialFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sharedBarKey, animScope) {
        if (!hasRequestedInitialFocus) {
            hasRequestedInitialFocus = true
            if (sharedBarKey != null && animScope != null) {
                snapshotFlow {
                    animScope.transition.currentState == EnterExitState.Visible &&
                        animScope.transition.targetState == EnterExitState.Visible &&
                        AppSharedTransition.activeRouteTransition !is ActiveRouteTransition.SearchBar
                }.first { it }
            }
            if (!isPoppingBack) {
                runCatching { focusRequester.requestFocus() }
            }
        }
    }

    fun handleBack() {
        if (isPoppingBack) return
        isPoppingBack = true
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        if (sharedBarKey != null && currentImeBottomPx > 0) {
            scope.launch {
                val startMs = SystemClock.uptimeMillis()
                while (currentImeBottomPx > 0 && SystemClock.uptimeMillis() - startMs < 240L) {
                    delay(16L)
                }
                onBack()
            }
        } else {
            onBack()
        }
    }

    BackHandler(enabled = sharedBarKey != null) {
        handleBack()
    }

    fun submitQuery(text: String) {
        val trimmed = text.trim()
        if (trimmed.length >= 2) {
            scope.launch { preferencesRepository.addSearchHistory(trimmed) }
        }
        keyboardController?.hide()
    }

    fun openResult(result: SearchResult) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            scope.launch { preferencesRepository.addSearchHistory(trimmed) }
        }
        keyboardController?.hide()
        onNavigate(result.item.destination)
    }

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val isSharedSearchActive = AppSharedTransition.activeRouteTransition is ActiveRouteTransition.SearchBar
    val backgroundColor = MaterialTheme.colorScheme.background
    val searchBackdrop = rememberLayerBackdrop {
        drawRect(backgroundColor)
        drawContent()
    }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
    val liveBottomInset = bottomInsets.asPaddingValues().calculateBottomPadding()
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit
    var frozenBottomInset by remember { mutableStateOf(liveBottomInset) }
    if (!isExiting) {
        frozenBottomInset = liveBottomInset
    }
    val bottomInsetHeight = when {
        isExiting -> frozenBottomInset
        isSharedSearchActive -> navBarBottom
        else -> liveBottomInset
    }

    var contentEntered by remember { mutableStateOf(reduceMotion || sharedBarKey == null) }
    var staggerStage by remember { mutableIntStateOf(if (reduceMotion) 12 else 0) }
    LaunchedEffect(reduceMotion, sharedBarKey) {
        if (reduceMotion) {
            contentEntered = true
            staggerStage = 12
        } else {
            contentEntered = true
            val stepMs = ZenithMotion.scaledDurationMillis(36L, durationScale)
            for (stage in 1..12) {
                staggerStage = stage
                delay(stepMs)
            }
        }
    }

    val bodyTargetShown = contentEntered && !isExiting
    val bodyProgress by animateFloatAsState(
        targetValue = if (bodyTargetShown) 1f else 0f,
        animationSpec = if (bodyTargetShown) {
            ZenithMotion.defaultSpatial(durationScale = durationScale)
        } else {
            tween(
                durationMillis = ZenithMotion.scaledDurationMillis(170, durationScale),
                easing = FastOutLinearInEasing
            )
        },
        label = "SearchBodyReveal"
    )
    val bodyAlpha by animateFloatAsState(
        targetValue = if (bodyTargetShown) 1f else 0f,
        animationSpec = if (bodyTargetShown) {
            ZenithMotion.defaultEffects(durationScale = durationScale)
        } else {
            tween(
                durationMillis = ZenithMotion.scaledDurationMillis(140, durationScale),
                easing = FastOutLinearInEasing
            )
        },
        label = "SearchBodyAlpha"
    )
    val bodyShiftPx = with(density) { (if (isExiting) 24.dp else 32.dp).toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        AnimatedContent(
            targetState = query.isBlank(),
            transitionSpec = {
                fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
            },
            label = "SearchBodyTransition",
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (reduceMotion || sharedBarKey == null) {
                        Modifier
                    } else {
                        Modifier.graphicsLayer {
                            val clamped = bodyProgress.coerceIn(0f, 1.05f)
                            alpha = bodyAlpha.coerceIn(0f, 1f)
                            translationY = (1f - clamped) * bodyShiftPx
                            val scale = 0.96f + 0.04f * clamped
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0.85f)
                        }
                    }
                )
                .then(if (liquidGlassEnabled && !isSharedSearchActive) Modifier.layerBackdrop(searchBackdrop) else Modifier)
        ) { isIdle ->
            if (isIdle) {
                SearchDiscoveryContent(
                    searchHistory = searchHistory,
                    suggestions = SettingsSearchCatalog.defaultSuggestions,
                    developerModeEnabled = developerModeEnabled,
                    topPadding = statusBarTop + 12.dp,
                    bottomPadding = bottomInsetHeight + 84.dp,
                    staggerStage = staggerStage,
                    onSelectHistory = { item -> query = item },
                    onRemoveHistory = { item ->
                        scope.launch { preferencesRepository.removeSearchHistoryItem(item) }
                    },
                    onClearHistory = {
                        scope.launch { preferencesRepository.clearSearchHistory() }
                    },
                    onSelectSuggestion = { suggestion -> query = suggestion.query },
                    onOpenCategory = { categoryName ->
                        keyboardController?.hide()
                        onNavigate(
                            SearchDestination.Route(
                                Screen.SettingsCategory.createRoute(categoryName)
                            )
                        )
                    }
                )
            } else {
                SearchResultsContent(
                    query = query,
                    results = filteredResults,
                    totalCount = allResults.size,
                    availableSections = availableSections,
                    selectedSection = selectedSection,
                    topPadding = statusBarTop + 12.dp,
                    bottomPadding = bottomInsetHeight + 84.dp,
                    onSelectSection = { selectedSection = it },
                    onResultClick = ::openResult,
                    onSuggestionClick = { suggestion ->
                        query = suggestion.query
                        selectedSection = null
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 20.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            backgroundColor.copy(alpha = 0.92f * bodyAlpha.coerceIn(0f, 1f)),
                            backgroundColor.copy(alpha = 0.65f * bodyAlpha.coerceIn(0f, 1f)),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            backgroundColor.copy(alpha = (if (liquidGlassEnabled) 0.55f else 0.92f) * bodyAlpha.coerceIn(0f, 1f)),
                            backgroundColor.copy(alpha = (if (liquidGlassEnabled) 0.78f else 0.98f) * bodyAlpha.coerceIn(0f, 1f))
                        )
                    )
                )
                .padding(bottom = bottomInsetHeight)
        ) {
            CompositionLocalProvider(
                LocalZenithBackdrop provides if (liquidGlassEnabled) searchBackdrop else null
            ) {
                SearchBottomBar(
                    query = query,
                    onQueryChange = { query = it },
                    onClear = {
                        query = ""
                        selectedSection = null
                    },
                    onBack = ::handleBack,
                    onSearchSubmit = { submitQuery(query) },
                    focusRequester = focusRequester,
                    sharedBarKey = sharedBarKey,
                    isExiting = isExiting,
                    isInputDisabled = isExiting || isPoppingBack
                )
            }
        }
    }
}

@Composable
private fun SearchBottomBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onSearchSubmit: () -> Unit,
    focusRequester: FocusRequester,
    sharedBarKey: ZenithSharedKey?,
    isExiting: Boolean,
    isInputDisabled: Boolean
) {
    val barShape = RoundedCornerShape(26.dp)
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val density = LocalDensity.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isSharedSearchActive = AppSharedTransition.activeRouteTransition is ActiveRouteTransition.SearchBar
    val useGlassSurface = liquidGlassEnabled && !isSharedSearchActive
    val animateBackButton = sharedBarKey != null && !reduceMotion

    val backProgress = remember { Animatable(if (animateBackButton) 0f else 1f) }
    val backAlpha = remember { Animatable(if (animateBackButton) 0f else 1f) }
    LaunchedEffect(animateBackButton, isExiting) {
        if (!animateBackButton) {
            backProgress.snapTo(1f)
            backAlpha.snapTo(1f)
        } else if (isExiting) {
            launch {
                backAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = ZenithMotion.scaledDurationMillis(130, durationScale),
                        easing = FastOutLinearInEasing
                    )
                )
            }
            backProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = ZenithMotion.scaledDurationMillis(160, durationScale),
                    easing = FastOutLinearInEasing
                )
            )
        } else {
            delay(ZenithMotion.scaledDurationMillis(55L, durationScale))
            launch {
                backAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale)
                )
            }
            backProgress.animateTo(
                targetValue = 1f,
                animationSpec = ZenithMotion.fastSpatial(durationScale = durationScale)
            )
        }
    }
    val backOffsetPx = with(density) { 28.dp.toPx() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ZenithButton(
            onClick = onBack,
            type = ZenithButtonType.Tonal,
            size = ZenithButtonSize.Medium,
            height = 52.dp,
            icon = ZenithIcons.ArrowBack,
            containerColor = if (useGlassSurface) {
                Color.Transparent
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            isDisableExpand = true,
            modifier = Modifier
                .widthIn(min = 52.dp)
                .then(
                    if (animateBackButton) {
                        Modifier.graphicsLayer {
                            val p = backProgress.value
                            val s = (0.55f + 0.45f * p).coerceAtLeast(0.01f)
                            alpha = backAlpha.value.coerceIn(0f, 1f)
                            scaleX = s
                            scaleY = s
                            translationX = (1f - p) * backOffsetPx
                        }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (useGlassSurface) {
                        Modifier.zenithLiquidGlass(
                            shape = { CircleShape },
                            refractionHeight = 14.dp,
                            refractionAmount = 20.dp
                        )
                    } else {
                        Modifier
                    }
                )
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .appSharedBounds(
                    key = sharedBarKey,
                    zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                    enter = AppSharedTransition.containerEnter,
                    exit = AppSharedTransition.containerExit,
                    clipShape = barShape,
                    boundsTransform = AppSharedTransition.searchBarBoundsTransform
                ),
            propagateMinConstraints = true
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (useGlassSurface) {
                            Modifier.zenithLiquidGlass(
                                shape = { barShape },
                                refractionHeight = 16.dp,
                                refractionAmount = 22.dp,
                                surfaceTint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                    alpha = if (isDark) 0.56f else 0.72f
                                )
                            )
                        } else {
                            Modifier
                        }
                    ),
                shape = barShape,
                color = if (useGlassSurface) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .sharedSkipToLookaheadSize()
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Search,
                        contentDescription = null,
                        tint = if (query.isNotEmpty()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (isInputDisabled) {
                            Text(
                                text = query.ifEmpty { "Search settings…" },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (query.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search settings…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() })
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = query.isNotEmpty() && !isInputDisabled,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f)
                    ) {
                        ZenithButton(
                            onClick = onClear,
                            type = ZenithButtonType.Text,
                            size = ZenithButtonSize.Small,
                            icon = ZenithIcons.Close,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            isDisableExpand = true
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchDiscoveryContent(
    searchHistory: List<String>,
    suggestions: List<SearchSuggestion>,
    developerModeEnabled: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    staggerStage: Int,
    onSelectHistory: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onOpenCategory: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val hasHistory = searchHistory.isNotEmpty()
    val suggestionsStageIndex = if (hasHistory) 1 else 0
    val browseHeaderStageIndex = suggestionsStageIndex + 1

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding)
    ) {
        if (hasHistory) {
            item(key = "history_header") {
                SearchStaggerContainer(index = 0, staggerStage = staggerStage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent searches",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        ZenithButton(
                            onClick = onClearHistory,
                            text = "Clear all",
                            type = ZenithButtonType.Text,
                            size = ZenithButtonSize.Small,
                            isDisableExpand = true
                        )
                    }
                }
            }

            itemsIndexed(
                items = searchHistory,
                key = { _, item -> "history_$item" }
            ) { index, historyItem ->
                SearchStaggerContainer(index = 0, staggerStage = staggerStage) {
                    SearchHistoryRow(
                        query = historyItem,
                        shape = groupedCardShape(index, searchHistory.size),
                        onClick = { onSelectHistory(historyItem) },
                        onRemove = { onRemoveHistory(historyItem) }
                    )
                    if (index < searchHistory.lastIndex) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            item(key = "history_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        item(key = "suggestions_section") {
            SearchStaggerContainer(index = suggestionsStageIndex, staggerStage = staggerStage) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PreferenceCategory(title = "Suggestions")

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        suggestions.forEach { suggestion ->
                            SuggestionButton(
                                suggestion = suggestion,
                                onClick = { onSelectSuggestion(suggestion) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "browse_header") {
            SearchStaggerContainer(index = browseHeaderStageIndex, staggerStage = staggerStage) {
                Spacer(modifier = Modifier.height(8.dp))
                PreferenceCategory(title = "Categories")
            }
        }

        val quickCategories = buildList {
            add(Triple("protection", strings.t(StringKey.Hub.protection), ZenithIcons.Shield))
            add(Triple("focus_tracking", strings.t(StringKey.Hub.focusTracking), ZenithIcons.AutoFixHigh))
            add(Triple("notifications_overlays", strings.t(StringKey.Hub.notificationsOverlays), ZenithIcons.NotificationsActive))
            add(Triple("Appearance", strings.t(StringKey.Hub.appearance), ZenithIcons.Palette))
            add(Triple("Performance", strings.t(StringKey.Hub.performance), ZenithIcons.Timer))
            add(Triple("Privacy", strings.t(StringKey.Hub.privacy), ZenithIcons.Security))
            add(Triple("Data Management", strings.t(StringKey.Hub.data), ZenithIcons.Storage))
            if (developerModeEnabled) {
                add(Triple("developer", strings.t(StringKey.Hub.developer), ZenithIcons.Build))
            }
        }

        itemsIndexed(
            items = quickCategories,
            key = { _, entry -> "cat_${entry.first}" }
        ) { index, (routeCategory, title, icon) ->
            SearchStaggerContainer(
                index = (browseHeaderStageIndex + 1 + index).coerceAtMost(11),
                staggerStage = staggerStage
            ) {
                QuickCategoryRow(
                    title = title,
                    icon = icon,
                    shape = groupedCardShape(index, quickCategories.size),
                    onClick = { onOpenCategory(routeCategory) }
                )
                if (index < quickCategories.lastIndex) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun SearchStaggerContainer(
    index: Int,
    staggerStage: Int,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val density = LocalDensity.current
    val revealed = reduceMotion || staggerStage > index
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale),
        label = "SearchStaggerAlpha_$index"
    )
    val shift by animateFloatAsState(
        targetValue = if (revealed) 0f else 1f,
        animationSpec = ZenithMotion.defaultSpatial(durationScale = durationScale),
        label = "SearchStaggerShift_$index"
    )
    val shiftPx = with(density) { 18.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (reduceMotion) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        this.alpha = alpha.coerceIn(0f, 1f)
                        this.translationY = shift * shiftPx
                    }
                }
            )
    ) {
        content()
    }
}

@Composable
private fun SearchResultsContent(
    query: String,
    results: List<SearchResult>,
    totalCount: Int,
    availableSections: List<SearchSection>,
    selectedSection: SearchSection?,
    topPadding: Dp,
    bottomPadding: Dp,
    onSelectSection: (SearchSection?) -> Unit,
    onResultClick: (SearchResult) -> Unit,
    onSuggestionClick: (SearchSuggestion) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding)
    ) {
        if (availableSections.size >= 2) {
            item(key = "section_filters") {
                val filterEntries: List<SearchSection?> = remember(availableSections) {
                    listOf(null) + availableSections
                }
                val selectedIdx = filterEntries.indexOf(selectedSection).coerceAtLeast(0)
                ZenithScrollableToggleGroup(
                    options = filterEntries.map { section ->
                        if (section == null) {
                            ZenithToggleOption(
                                text = "All ($totalCount)",
                                icon = ZenithIcons.FormatListBulleted
                            )
                        } else {
                            ZenithToggleOption(
                                text = sectionLabel(section, strings),
                                icon = sectionIcon(section)
                            )
                        }
                    },
                    selectedIndex = selectedIdx,
                    onSelect = { idx -> onSelectSection(filterEntries.getOrNull(idx)) },
                    size = ZenithButtonSize.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }

        if (results.isEmpty()) {
            item(key = "empty_results") {
                EmptySearchResultsCard(
                    query = query,
                    suggestions = SettingsSearchCatalog.defaultSuggestions.take(4),
                    onSuggestionClick = onSuggestionClick
                )
            }
        } else {
            item(key = "results_meta") {
                Text(
                    text = if (results.size == 1) "1 result" else "${results.size} results",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                )
            }

            itemsIndexed(
                items = results,
                key = { _, result -> result.item.id }
            ) { index, result ->
                val topCorner: Dp = if (index == 0) 24.dp else 8.dp
                val bottomCorner: Dp = if (index == results.lastIndex) 24.dp else 8.dp
                val hasDescriptionCard = result.matchedByDescription && !result.matchedIntentHint.isNullOrBlank()

                SearchResultItem(
                    result = result,
                    query = query,
                    topCorner = topCorner,
                    bottomCorner = bottomCorner,
                    onClick = { onResultClick(result) }
                )

                if (index < results.lastIndex) {
                    Spacer(modifier = Modifier.height(if (hasDescriptionCard) 8.dp else 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SearchHistoryRow(
    query: String,
    shape: Shape,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZenithIcon(
                symbol = ZenithIcons.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = query,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ZenithButton(
                onClick = onRemove,
                type = ZenithButtonType.Text,
                size = ZenithButtonSize.Small,
                icon = ZenithIcons.Close,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                isDisableExpand = true
            )
        }
    }
}

@Composable
private fun SuggestionButton(
    suggestion: SearchSuggestion,
    onClick: () -> Unit
) {
    ZenithButton(
        onClick = onClick,
        text = suggestion.label,
        icon = suggestion.icon,
        type = ZenithButtonType.Tonal,
        size = ZenithButtonSize.Medium,
        containerColor = if (suggestion.isDescriptive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (suggestion.isDescriptive) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        isDisableExpand = true
    )
}

@Composable
private fun QuickCategoryRow(
    title: String,
    icon: MaterialSymbol,
    shape: Shape,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            ZenithIcon(
                symbol = ZenithIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun SearchResultItem(
    result: SearchResult,
    query: String,
    topCorner: Dp,
    bottomCorner: Dp,
    onClick: () -> Unit
) {
    val item = result.item
    val highlightColor = MaterialTheme.colorScheme.primary
    val highlightedTitle = remember(item.title, query, highlightColor) {
        buildHighlightedTitle(item.title, query, highlightColor)
    }
    val intentHint = result.matchedIntentHint?.takeIf { result.matchedByDescription && it.isNotBlank() }

    val mainCardShape = if (intentHint != null) {
        RoundedCornerShape(
            topStart = topCorner,
            topEnd = topCorner,
            bottomStart = 8.dp,
            bottomEnd = 8.dp
        )
    } else {
        RoundedCornerShape(
            topStart = topCorner,
            topEnd = topCorner,
            bottomStart = bottomCorner,
            bottomEnd = bottomCorner
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = mainCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = item.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = highlightedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.breadcrumb,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ZenithIcon(
                    symbol = ZenithIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }

        if (intentHint != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(
                    topStart = 8.dp,
                    topEnd = 8.dp,
                    bottomStart = bottomCorner,
                    bottomEnd = bottomCorner
                ),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = intentHint,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptySearchResultsCard(
    query: String,
    suggestions: List<SearchSuggestion>,
    onSuggestionClick: (SearchSuggestion) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "No results for \"$query\"",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { suggestion ->
                    SuggestionButton(
                        suggestion = suggestion,
                        onClick = { onSuggestionClick(suggestion) }
                    )
                }
            }
        }
    }
}

private fun sectionLabel(
    section: SearchSection,
    strings: com.etrisad.zenith.i18n.AppStrings
): String = when (section) {
    SearchSection.PROTECTION -> strings.t(StringKey.Hub.protection)
    SearchSection.FOCUS_TRACKING -> strings.t(StringKey.Hub.focusTracking)
    SearchSection.NOTIFICATIONS_OVERLAYS -> strings.t(StringKey.Hub.notificationsOverlays)
    SearchSection.GENERAL -> strings.t(StringKey.General.title)
    SearchSection.APPEARANCE -> strings.t(StringKey.Hub.appearance)
    SearchSection.PRIVACY -> strings.t(StringKey.Hub.privacy)
    SearchSection.PERFORMANCE -> strings.t(StringKey.Hub.performance)
    SearchSection.DATA -> strings.t(StringKey.Hub.data)
    SearchSection.NAVIGATION -> section.label
    SearchSection.DEVELOPER -> strings.t(StringKey.Hub.developer)
}

private fun sectionIcon(section: SearchSection): MaterialSymbol = when (section) {
    SearchSection.PROTECTION -> ZenithIcons.Shield
    SearchSection.FOCUS_TRACKING -> ZenithIcons.AutoFixHigh
    SearchSection.NOTIFICATIONS_OVERLAYS -> ZenithIcons.NotificationsActive
    SearchSection.GENERAL -> ZenithIcons.Settings
    SearchSection.APPEARANCE -> ZenithIcons.Palette
    SearchSection.PRIVACY -> ZenithIcons.Security
    SearchSection.PERFORMANCE -> ZenithIcons.Timer
    SearchSection.DATA -> ZenithIcons.Storage
    SearchSection.NAVIGATION -> ZenithIcons.Explore
    SearchSection.DEVELOPER -> ZenithIcons.Build
}

private fun groupedCardShape(index: Int, total: Int): Shape = when {
    total <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    index == total - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(8.dp)
}

private fun buildHighlightedTitle(
    title: String,
    query: String,
    highlightColor: androidx.compose.ui.graphics.Color
): AnnotatedString {
    val tokens = query.trim().split(Regex("\\s+")).filter { it.length >= 2 }
    if (tokens.isEmpty()) return AnnotatedString(title)

    val lowerTitle = title.lowercase()
    return buildAnnotatedString {
        append(title)
        for (token in tokens) {
            val lowerToken = token.lowercase()
            var start = lowerTitle.indexOf(lowerToken)
            while (start >= 0) {
                val end = (start + lowerToken.length).coerceAtMost(title.length)
                addStyle(
                    style = SpanStyle(color = highlightColor, fontWeight = FontWeight.ExtraBold),
                    start = start,
                    end = end
                )
                start = lowerTitle.indexOf(lowerToken, startIndex = end)
            }
        }
    }
}
