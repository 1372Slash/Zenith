package com.etrisad.zenith.ui.screens.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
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
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithScrollableToggleGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.screens.settings.PreferenceCategory
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    preferencesRepository: UserPreferencesRepository,
    developerModeEnabled: Boolean,
    onBack: () -> Unit,
    onNavigate: (SearchDestination) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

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
    LaunchedEffect(Unit) {
        if (!hasRequestedInitialFocus) {
            hasRequestedInitialFocus = true
            runCatching { focusRequester.requestFocus() }
        }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
    ) {
        SearchTopBar(
            query = query,
            onQueryChange = { query = it },
            onClear = {
                query = ""
                selectedSection = null
            },
            onBack = {
                keyboardController?.hide()
                onBack()
            },
            onSearchSubmit = { submitQuery(query) },
            focusRequester = focusRequester
        )

        AnimatedContent(
            targetState = query.isBlank(),
            transitionSpec = {
                fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
            },
            label = "SearchBodyTransition",
            modifier = Modifier.weight(1f)
        ) { isIdle ->
            if (isIdle) {
                SearchDiscoveryContent(
                    searchHistory = searchHistory,
                    suggestions = SettingsSearchCatalog.defaultSuggestions,
                    developerModeEnabled = developerModeEnabled,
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
                    onSelectSection = { selectedSection = it },
                    onResultClick = ::openResult,
                    onSuggestionClick = { suggestion ->
                        query = suggestion.query
                        selectedSection = null
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onSearchSubmit: () -> Unit,
    focusRequester: FocusRequester
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ZenithButton(
            onClick = onBack,
            type = ZenithButtonType.Tonal,
            size = ZenithButtonSize.Medium,
            height = 48.dp,
            icon = ZenithIcons.ArrowBack,
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            isDisableExpand = true,
            modifier = Modifier.widthIn(min = 48.dp)
        )

        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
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

                AnimatedVisibility(
                    visible = query.isNotEmpty(),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchDiscoveryContent(
    searchHistory: List<String>,
    suggestions: List<SearchSuggestion>,
    developerModeEnabled: Boolean,
    onSelectHistory: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onOpenCategory: (String) -> Unit
) {
    val strings = LocalAppStrings.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp)
    ) {
        if (searchHistory.isNotEmpty()) {
            item(key = "history_header") {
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

            itemsIndexed(
                items = searchHistory,
                key = { _, item -> "history_$item" }
            ) { index, historyItem ->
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

            item(key = "history_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        item(key = "suggestions_section") {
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

        item(key = "browse_header") {
            Spacer(modifier = Modifier.height(8.dp))
            PreferenceCategory(title = "Categories")
        }

        val quickCategories = buildList {
            add(Triple("Features", strings.t(StringKey.Hub.features), ZenithIcons.AutoFixHigh))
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

@Composable
private fun SearchResultsContent(
    query: String,
    results: List<SearchResult>,
    totalCount: Int,
    availableSections: List<SearchSection>,
    selectedSection: SearchSection?,
    onSelectSection: (SearchSection?) -> Unit,
    onResultClick: (SearchResult) -> Unit,
    onSuggestionClick: (SearchSuggestion) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp)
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
                                text = section.label,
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

private fun sectionIcon(section: SearchSection): MaterialSymbol = when (section) {
    SearchSection.FEATURES -> ZenithIcons.AutoFixHigh
    SearchSection.GENERAL -> ZenithIcons.Settings
    SearchSection.APPEARANCE -> ZenithIcons.Palette
    SearchSection.PRIVACY -> ZenithIcons.Security
    SearchSection.PERFORMANCE -> ZenithIcons.Speed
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
