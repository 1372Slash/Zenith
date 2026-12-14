package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationCatalog
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.i18n.TranslationScreenGroup
import com.etrisad.zenith.i18n.TranslationScreens
import com.etrisad.zenith.i18n.TranslationValidator
import com.etrisad.zenith.ui.components.GroupPosition
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithScrollableToggleGroup
import com.etrisad.zenith.ui.components.ZenithSearchBar
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.components.translationLocaleContainerSharedKey
import com.etrisad.zenith.ui.screens.home.GroupedCard

private enum class StatusFilter { ALL, MISSING, TRANSLATED, INVALID }

private enum class RowStatus { TRANSLATED, MISSING, INVALID }

private data class VisibleScreenGroup(
    val group: TranslationScreenGroup,
    val keys: List<String>,
    val visibleKeys: List<String>
)

private fun rowStatus(catalog: TranslationCatalog?, key: String): RowStatus {
    val value = catalog?.strings?.get(key)
    if (value.isNullOrBlank()) return RowStatus.MISSING
    val validation = TranslationValidator.validate(BaseStrings.english(key), value)
    return if (validation.isValid) RowStatus.TRANSLATED else RowStatus.INVALID
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TranslationStringListScreen(
    locale: String,
    translationRepository: TranslationRepository,
    innerPadding: PaddingValues
) {
    val strings = LocalAppStrings.current
    val catalogs by translationRepository.catalogs.collectAsState()
    val catalog = catalogs[locale]

    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(StatusFilter.ALL) }
    var expandedGroups by remember { mutableStateOf(setOf(TranslationScreens.all.first().id)) }
    var showZenMode by remember { mutableStateOf(false) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var resumedProgress by remember(locale) { mutableStateOf(false) }

    LaunchedEffect(catalog) {
        if (!resumedProgress && catalog != null) {
            resumedProgress = true
            val target = TranslationScreens.all.firstOrNull { group ->
                TranslationScreens.keysOf(group.id).any { rowStatus(catalog, it) != RowStatus.TRANSLATED }
            }
            if (target != null) expandedGroups = setOf(target.id)
        }
    }

    val query = search.trim().lowercase()
    val nextEmpty = BaseStrings.keys.firstOrNull { rowStatus(catalog, it) != RowStatus.TRANSLATED }

    fun matches(key: String): Boolean {
        val status = rowStatus(catalog, key)
        val statusMatch = when (filter) {
            StatusFilter.ALL -> true
            StatusFilter.MISSING -> status == RowStatus.MISSING
            StatusFilter.TRANSLATED -> status == RowStatus.TRANSLATED
            StatusFilter.INVALID -> status == RowStatus.INVALID
        }
        if (!statusMatch) return false
        if (query.isEmpty()) return true
        val english = BaseStrings.english(key).lowercase()
        val translation = catalog?.strings?.get(key).orEmpty().lowercase()
        return key.lowercase().contains(query) || english.contains(query) || translation.contains(query)
    }

    val visibleGroups = TranslationScreens.all.mapNotNull { group ->
        val groupKeys = TranslationScreens.keysOf(group.id)
        val visibleKeys = groupKeys.filter { matches(it) }
        if (visibleKeys.isEmpty()) {
            null
        } else {
            VisibleScreenGroup(group = group, keys = groupKeys, visibleKeys = visibleKeys)
        }
    }

    val localeSharedKey = remember(locale) {
        translationLocaleContainerSharedKey(locale)
    }

    SharedScreenContainer(key = localeSharedKey) { isExiting ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .sharedSkipToLookaheadSize(),
        userScrollEnabled = !isExiting,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = innerPadding.calculateTopPadding() + 16.dp,
            bottom = innerPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            val fraction by animateFloatAsState(
                targetValue = catalog?.progressFraction() ?: 0f,
                label = "languageProgress"
            )
            val isComplete = catalog?.isComplete == true
            val message = when {
                isComplete -> strings.t(StringKey.Language.encourageDone)
                catalog != null && catalog.translated == catalog.total ->
                    strings.t(StringKey.Language.fixInvalid)
                catalog == null || catalog.translated == 0 ->
                    strings.t(StringKey.Language.encourageStart)
                else -> strings.t(StringKey.Language.encourage, catalog.remaining)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        wavelength = 24.dp
                    )
                    Text(
                        text = "${(fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = catalog?.displayName ?: TranslationRepository.displayNameFor(locale),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${catalog?.translated ?: 0}/${catalog?.total ?: BaseStrings.values.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedContent(
                        targetState = message,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "languageMessage"
                    ) { current ->
                        Text(
                            text = current,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isComplete) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    AnimatedVisibility(
                        visible = catalog != null && !isComplete && catalog.remaining > 0
                    ) {
                        Text(
                            text = catalog?.let {
                                TranslationScreens.estimateLeftText(
                                    strings,
                                    it.estimateMinutesLeft()
                                )
                            }.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            ZenithSearchBar(
                value = search,
                onValueChange = { search = it },
                placeholder = strings.t(StringKey.Language.searchHint)
            )
            Spacer(modifier = Modifier.height(8.dp))
            ZenithScrollableToggleGroup(
                options = StatusFilter.entries.map { option ->
                    ZenithToggleOption(
                        text = when (option) {
                            StatusFilter.ALL -> strings.t(StringKey.Language.filterAll)
                            StatusFilter.MISSING -> strings.t(StringKey.Language.filterMissing)
                            StatusFilter.TRANSLATED -> strings.t(StringKey.Language.filterTranslated)
                            StatusFilter.INVALID -> strings.t(StringKey.Language.filterInvalid)
                        },
                        icon = when (option) {
                            StatusFilter.ALL -> Icons.Outlined.FormatListBulleted
                            StatusFilter.MISSING -> Icons.Outlined.ErrorOutline
                            StatusFilter.TRANSLATED -> Icons.Outlined.CheckCircle
                            StatusFilter.INVALID -> Icons.Outlined.WarningAmber
                        }
                    )
                },
                selectedIndex = StatusFilter.entries.indexOf(filter),
                onSelect = { index -> filter = StatusFilter.entries[index] },
                size = ZenithButtonSize.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            ZenithGroupedButton(size = ZenithButtonSize.Large) {
                ZenithButtonWeighted(
                    onClick = { nextEmpty?.let { editingKey = it } },
                    text = strings.t(StringKey.Language.fillNext),
                    size = ZenithButtonSize.Large,
                    type = ZenithButtonType.Tonal,
                    enabled = nextEmpty != null,
                    isLast = false
                )
                ZenithButtonWeighted(
                    onClick = { showZenMode = true },
                    text = strings.t(StringKey.Language.zenMode),
                    size = ZenithButtonSize.Large,
                    enabled = nextEmpty != null,
                    isFirst = false
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        val filtered = query.isNotEmpty() || filter != StatusFilter.ALL
        visibleGroups.forEachIndexed { index, section ->
            val group = section.group
            val groupKeys = section.keys
            val visibleKeys = section.visibleKeys
            val translated = groupKeys.count { rowStatus(catalog, it) == RowStatus.TRANSLATED }
            val isExpanded = filtered || group.id in expandedGroups
            val isDone = groupKeys.isNotEmpty() && translated == groupKeys.size

            item(key = "screen_header_${group.id}") {
                val accent = if (isDone) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                val fraction =
                    if (groupKeys.isEmpty()) 0f else translated.toFloat() / groupKeys.size
                val percent = if (groupKeys.isEmpty()) 0 else translated * 100 / groupKeys.size
                Column(
                    modifier = Modifier.animateItem()
                ) {
                    GroupedCard(
                        index = index,
                        total = visibleGroups.size,
                        onClick = if (filtered) {
                            null
                        } else {
                            {
                                expandedGroups = if (isExpanded) {
                                    expandedGroups - group.id
                                } else {
                                    expandedGroups + group.id
                                }
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = TranslationScreens.iconFor(group.id),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = accent
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = TranslationScreens.labelOf(group.id, strings),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$translated/${groupKeys.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = strings.t(StringKey.Language.percent, percent),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) {
                                            Icons.Outlined.ExpandLess
                                        } else {
                                            Icons.Outlined.ExpandMore
                                        },
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearWavyProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    .copy(alpha = 0.5f),
                                wavelength = 16.dp
                            )
                        }
                    }
                }
            }

            if (isExpanded) {
                val statuses = visibleKeys.map { rowStatus(catalog, it) }
                items(
                    count = visibleKeys.size,
                    key = { rowIndex -> "string_${group.id}_${visibleKeys[rowIndex]}" }
                ) { rowIndex ->
                    val stringKey = visibleKeys[rowIndex]
                    val status = statuses[rowIndex]
                    val position = if (status == RowStatus.TRANSLATED) {
                        GroupPosition.Single
                    } else {
                        GroupPosition.Middle
                    }
                    Column(
                        modifier = Modifier.animateItem()
                    ) {
                        TranslationStringCard(
                            stringKey = stringKey,
                            translation = catalog?.strings?.get(stringKey),
                            status = status,
                            position = position,
                            onClick = { editingKey = stringKey }
                        )
                    }
                }
            }
        }

        if (visibleGroups.isEmpty()) {
            item {
                Text(
                    text = strings.t(StringKey.Language.noneFound),
                    modifier = Modifier.padding(vertical = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    }

    if (showZenMode) {
        TranslationZenModeSheet(
            locale = locale,
            translationRepository = translationRepository,
            onDismiss = { showZenMode = false }
        )
    }

    editingKey?.let { key ->
        TranslationEditorSheet(
            locale = locale,
            initialKey = key,
            translationRepository = translationRepository,
            onDismiss = { editingKey = null }
        )
    }
}

@Composable
private fun TranslationStringCard(
    stringKey: String,
    translation: String?,
    status: RowStatus,
    position: GroupPosition,
    onClick: () -> Unit
) {
    val done = status == RowStatus.TRANSLATED
    val containerColor by animateColorAsState(
        targetValue = if (done) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "stringCardColor"
    )
    val shape = when (position) {
        GroupPosition.Top -> RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 24.dp,
            bottomStart = 8.dp,
            bottomEnd = 8.dp
        )
        GroupPosition.Middle -> RoundedCornerShape(8.dp)
        GroupPosition.Bottom -> RoundedCornerShape(
            topStart = 8.dp,
            topEnd = 8.dp,
            bottomStart = 24.dp,
            bottomEnd = 24.dp
        )
        GroupPosition.Single -> RoundedCornerShape(24.dp)
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringKey.substringAfter('.'),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = translation?.takeIf { it.isNotBlank() }
                        ?: BaseStrings.english(stringKey),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = when (status) {
                    RowStatus.TRANSLATED -> Icons.Outlined.CheckCircle
                    RowStatus.INVALID -> Icons.Outlined.ErrorOutline
                    RowStatus.MISSING -> Icons.AutoMirrored.Outlined.ArrowForward
                },
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(16.dp),
                tint = when (status) {
                    RowStatus.TRANSLATED -> MaterialTheme.colorScheme.primary
                    RowStatus.INVALID -> MaterialTheme.colorScheme.error
                    RowStatus.MISSING -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
