package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.AppLocaleSync
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.i18n.TranslationScreens
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.GroupPosition
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import java.util.Locale

private data class AppLanguageOption(
    val tag: String,
    val nativeName: String,
    val localizedName: String,
    val badgeCode: String,
    val percent: Int,
    val isCustomDraft: Boolean,
    val author: String
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LanguageSettingsScreen(
    preferences: UserPreferences,
    preferencesRepository: UserPreferencesRepository,
    translationRepository: TranslationRepository,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null,
    onOpenTranslations: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val catalogs by translationRepository.catalogs.collectAsState()

    val storedActiveTag = remember(preferences.activeLanguageTag) {
        AppLocaleSync.canonicalTag(preferences.activeLanguageTag)
    }
    var optimisticTag by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(storedActiveTag) {
        if (optimisticTag == storedActiveTag) {
            optimisticTag = null
        }
    }
    val activeTag = optimisticTag ?: storedActiveTag
    val uiLocale = remember(activeTag) { Locale.forLanguageTag(activeTag) }

    val options = remember(catalogs, activeTag, strings) {
        buildList {
            add(
                AppLanguageOption(
                    tag = "en",
                    nativeName = "English",
                    localizedName = strings.t(StringKey.Language.english),
                    badgeCode = "EN",
                    percent = 100,
                    isCustomDraft = false,
                    author = TranslationRepository.mergeAuthors(
                        AppLocaleSync.bundledAuthorsFor("en"),
                        catalogs["en"]?.author.orEmpty()
                    )
                )
            )
            val addedTags = mutableSetOf("en")
            val bundledOptions = AppLocaleSync.bundledLocales
                .filter { it != "en" }
                .map { tag ->
                    addedTags += tag
                    val custom = catalogs[tag]
                    val bundledPercent = AppLocaleSync.bundledCoveragePercent(tag)
                    val effectivePercent = maxOf(bundledPercent, custom?.percent ?: 0)
                    AppLanguageOption(
                        tag = tag,
                        nativeName = custom?.displayName?.ifBlank { null }
                            ?: nativeDisplayNameFor(tag),
                        localizedName = localizedDisplayNameFor(tag, uiLocale),
                        badgeCode = languageBadgeCode(tag),
                        percent = effectivePercent,
                        isCustomDraft = false,
                        author = TranslationRepository.mergeAuthors(
                            AppLocaleSync.bundledAuthorsFor(tag),
                            custom?.author.orEmpty()
                        )
                    )
                }
                .sortedWith(
                    compareByDescending<AppLanguageOption> { it.percent }
                        .thenBy { it.nativeName.lowercase(Locale.ROOT) }
                )
            addAll(bundledOptions)

            val customOptions = catalogs.values
                .filter { it.locale !in addedTags }
                .map { catalog ->
                    AppLanguageOption(
                        tag = catalog.locale,
                        nativeName = catalog.displayName.ifBlank { nativeDisplayNameFor(catalog.locale) },
                        localizedName = localizedDisplayNameFor(catalog.locale, uiLocale),
                        badgeCode = languageBadgeCode(catalog.locale),
                        percent = catalog.percent,
                        isCustomDraft = true,
                        author = catalog.author
                    )
                }
                .sortedWith(
                    compareByDescending<AppLanguageOption> { it.percent }
                        .thenBy { it.nativeName.lowercase(Locale.ROOT) }
                )
            addAll(customOptions)
        }
    }

    val activeOption = remember(options, activeTag) {
        options.firstOrNull { it.tag.equals(activeTag, ignoreCase = true) }
            ?: options.first()
    }

    val onSelectLanguage: (String) -> Unit = { targetTag ->
        val canonical = AppLocaleSync.canonicalTag(targetTag)
        if (!canonical.equals(activeTag, ignoreCase = true)) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            optimisticTag = canonical
            val app = context.applicationContext as? ZenithApplication
            if (app != null) {
                app.selectAppLanguage(canonical)
            } else {
                AppLocaleSync.applyToSystem(context, canonical)
            }
        }
    }

    val sharedKey = remember(sharedOrigin) {
        settingsSubScreenContainerSharedKey("language_settings", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp
                )
        ) {
            ActiveLanguageHeroCard(
                option = activeOption,
                activeLabel = strings.t(StringKey.Language.activeLanguage),
                subtitle = strings.t(StringKey.Language.subtitle),
                percentLabel = strings.t(StringKey.Language.percent, activeOption.percent),
                completeLabel = strings.t(StringKey.Language.complete),
                authorLabel = activeOption.author.takeIf { it.isNotBlank() }?.let {
                    strings.t(StringKey.Language.byAuthor, it)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            PreferenceCategory(title = strings.t(StringKey.Language.appLanguage))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEachIndexed { index, option ->
                    val selected = option.tag.equals(activeTag, ignoreCase = true)
                    val position = when {
                        options.size == 1 -> GroupPosition.Single
                        index == 0 -> GroupPosition.Top
                        index == options.lastIndex -> GroupPosition.Bottom
                        else -> GroupPosition.Middle
                    }
                    AppLanguageOptionCard(
                        option = option,
                        selected = selected,
                        position = position,
                        percentText = strings.t(StringKey.Language.percent, option.percent),
                        draftText = strings.t(StringKey.Language.draft),
                        authorText = option.author.takeIf { it.isNotBlank() }?.let {
                            strings.t(StringKey.Language.byAuthor, it)
                        },
                        onClick = { onSelectLanguage(option.tag) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            PreferenceCategory(title = strings.t(StringKey.Language.translation))

            SettingsActionItem(
                title = strings.t(StringKey.Language.contributions),
                summary = strings.t(StringKey.Language.contributionsDesc),
                onClick = onOpenTranslations,
                icon = ZenithIcons.Public,
                shape = RoundedCornerShape(
                    topStart = 24.dp,
                    topEnd = 24.dp,
                    bottomStart = 8.dp,
                    bottomEnd = 8.dp
                ),
                containerSharedKey = remember {
                    settingsSubScreenContainerSharedKey(
                        "translation_languages",
                        AppSharedTransition.ORIGIN_LANGUAGE_SETTINGS
                    )
                }
            )

            Spacer(modifier = Modifier.height(4.dp))
            TranslationInfoCard(
                noteText = strings.t(StringKey.Language.note, BaseStrings.values.size),
                estimateText = strings.t(
                    StringKey.Language.estimateNew,
                    TranslationScreens.durationText(
                        strings,
                        TranslationRepository.estimateMinutes(BaseStrings.values.size)
                    )
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveLanguageHeroCard(
    option: AppLanguageOption,
    activeLabel: String,
    subtitle: String,
    percentLabel: String,
    completeLabel: String,
    authorLabel: String?
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (option.percent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "activeLanguageProgress"
    )
    val isComplete = option.percent >= 100
    val progressColor by animateColorAsState(
        targetValue = if (isComplete) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "activeLanguageProgressColor"
    )
    val iconShape = MaterialShapes.Cookie9Sided.toShape()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(iconShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        filled = true
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedContent(
                        targetState = option.nativeName,
                        transitionSpec = {
                            fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                fadeOut(spring(stiffness = Spring.StiffnessMedium))
                        },
                        label = "activeLanguageTitle"
                    ) { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = option.tag,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (isComplete) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = completeLabel,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxSize(),
                        color = progressColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        wavelength = 18.dp
                    )
                    Text(
                        text = percentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!authorLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = authorLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppLanguageOptionCard(
    option: AppLanguageOption,
    selected: Boolean,
    position: GroupPosition,
    percentText: String,
    draftText: String,
    authorText: String?,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "appLanguageOptionBackground"
    )
    val badgeBackgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "appLanguageOptionBadgeBackground"
    )
    val badgeContentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "appLanguageOptionBadgeContent"
    )

    val topCorner by animateDpAsState(
        targetValue = when {
            selected -> 24.dp
            position == GroupPosition.Top || position == GroupPosition.Single -> 24.dp
            else -> 8.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "appLanguageTopCorner"
    )
    val bottomCorner by animateDpAsState(
        targetValue = when {
            selected -> 24.dp
            position == GroupPosition.Bottom || position == GroupPosition.Single -> 24.dp
            else -> 8.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "appLanguageBottomCorner"
    )
    val shape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner
    )

    val subtitleParts = buildList {
        if (option.localizedName.isNotBlank() &&
            !option.localizedName.equals(option.nativeName, ignoreCase = true)
        ) {
            add(option.localizedName)
        }
        add(option.tag)
        if (option.isCustomDraft) {
            add(draftText)
        }
    }
    val subtitleText = subtitleParts.joinToString(" · ")
    val isPartial = option.percent < 100

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = backgroundColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(badgeBackgroundColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.badgeCode,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeContentColor,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.nativeName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!authorText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Person,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                            Text(
                                text = authorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = CircleShape,
                    color = when {
                        !isPartial -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = percentText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !isPartial -> MaterialTheme.colorScheme.onTertiaryContainer
                            selected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                        scaleIn(
                            initialScale = 0.6f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ),
                    exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                        scaleOut(targetScale = 0.6f)
                ) {
                    Row {
                        Spacer(modifier = Modifier.width(10.dp))
                        ZenithIcon(
                            symbol = ZenithIcons.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                            filled = true
                        )
                    }
                }
            }

            if (isPartial) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (option.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {}
                )
            }
        }
    }
}

@Composable
private fun TranslationInfoCard(
    noteText: String,
    estimateText: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(
            topStart = 8.dp,
            topEnd = 8.dp,
            bottomStart = 24.dp,
            bottomEnd = 24.dp
        ),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            MaterialTheme.colorScheme.secondaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = noteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = estimateText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun nativeDisplayNameFor(tag: String): String {
    if (tag.isBlank()) return ""
    val locale = Locale.forLanguageTag(tag)
    val name = locale.getDisplayName(locale).ifBlank { tag }
    return name.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(locale) else it.toString()
    }
}

private fun localizedDisplayNameFor(tag: String, displayLocale: Locale): String {
    if (tag.isBlank()) return ""
    val locale = Locale.forLanguageTag(tag)
    val name = locale.getDisplayName(displayLocale).ifBlank { tag }
    return name.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(displayLocale) else it.toString()
    }
}

private fun languageBadgeCode(tag: String): String {
    val primary = tag.trim()
        .substringBefore('-')
        .substringBefore('_')
        .uppercase(Locale.ROOT)
    return primary.take(3).ifBlank { "EN" }
}
