package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.AppLocaleSync
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.GroupPosition
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import kotlinx.coroutines.launch

private data class AppLanguageOption(
    val tag: String,
    val title: String,
    val subtitle: String
)

@OptIn(ExperimentalMaterial3Api::class)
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
    val coroutineScope = rememberCoroutineScope()
    val catalogs by translationRepository.catalogs.collectAsState()

    var showPicker by remember { mutableStateOf(false) }
    var pendingTag by remember {
        mutableStateOf(preferences.activeLanguageTag.ifBlank { "en" })
    }

    val activeTag = preferences.activeLanguageTag
    val activeLabel = when {
        activeTag.isBlank() || activeTag == "en" -> strings.t(StringKey.Language.english)
        catalogs[activeTag] != null -> catalogs[activeTag]!!.displayName
        AppLocaleSync.isBundled(activeTag) -> nativeDisplayNameFor(activeTag)
        else -> TranslationRepository.displayNameFor(activeTag)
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
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            )
    ) {
        Text(
            text = strings.t(StringKey.Language.subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(StringKey.Language.activeLanguage))

        SettingsActionItem(
            title = strings.t(StringKey.Language.appLanguage),
            summary = activeLabel,
            onClick = {
                pendingTag = preferences.activeLanguageTag
                showPicker = true
            },
            icon = Icons.Outlined.Translate,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(StringKey.Language.contributions),
            summary = strings.t(StringKey.Language.contributionsDesc),
            onClick = onOpenTranslations,
            icon = Icons.Outlined.Info,
            shape = RoundedCornerShape(8.dp),
            containerSharedKey = remember {
                settingsSubScreenContainerSharedKey("translation_languages", AppSharedTransition.ORIGIN_LANGUAGE_SETTINGS)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = strings.t(StringKey.Language.note, BaseStrings.values.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.t(
                        StringKey.Language.estimateNew,
                        com.etrisad.zenith.i18n.TranslationScreens.durationText(
                            strings,
                            com.etrisad.zenith.i18n.TranslationRepository
                                .estimateMinutes(BaseStrings.values.size)
                        )
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
    }

    if (showPicker) {
        val options = buildList {
            add(
                AppLanguageOption(
                    tag = "en",
                    title = strings.t(StringKey.Language.english),
                    subtitle = "en"
                )
            )
            val addedTags = mutableSetOf("en")
            AppLocaleSync.bundledLocales
                .filter { it != "en" }
                .sortedBy { nativeDisplayNameFor(it).lowercase() }
                .forEach { tag ->
                    addedTags += tag
                    val custom = catalogs[tag]
                    add(
                        AppLanguageOption(
                            tag = tag,
                            title = custom?.displayName?.ifBlank { null } ?: nativeDisplayNameFor(tag),
                            subtitle = tag + " · " + strings.t(StringKey.Language.percent, 100)
                        )
                    )
                }
            catalogs.values
                .filter { it.locale !in addedTags }
                .sortedBy { it.displayName.lowercase() }
                .forEach {
                    add(
                        AppLanguageOption(
                            tag = it.locale,
                            title = it.displayName,
                            subtitle = it.locale + " · " +
                                strings.t(StringKey.Language.percent, it.percent)
                        )
                    )
                }
        }
        val selectedTag = pendingTag.ifBlank { "en" }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = strings.t(StringKey.Language.appLanguage),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEachIndexed { index, option ->
                        val selected = option.tag == selectedTag
                        val position = when {
                            selected -> GroupPosition.Single
                            options.size == 1 -> GroupPosition.Single
                            index == 0 -> GroupPosition.Top
                            index == options.lastIndex -> GroupPosition.Bottom
                            else -> GroupPosition.Middle
                        }
                        AppLanguageOptionCard(
                            option = option,
                            selected = selected,
                            position = position,
                            onClick = { pendingTag = option.tag }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ZenithButton(
                    onClick = {
                        AppLocaleSync.applyToSystem(context, pendingTag)
                        coroutineScope.launch {
                            preferencesRepository.setActiveLanguageTag(pendingTag)
                        }
                        showPicker = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(StringKey.Language.save),
                    size = ZenithButtonSize.Large
                )
            }
        }
    }
}

private fun nativeDisplayNameFor(tag: String): String {
    if (tag.isBlank()) return ""
    val locale = java.util.Locale.forLanguageTag(tag)
    val name = locale.getDisplayName(locale).ifBlank { tag }
    return name.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(locale) else it.toString()
    }
}

@Composable
private fun AppLanguageOptionCard(
    option: AppLanguageOption,
    selected: Boolean,
    position: GroupPosition,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "appLanguageOptionBackground"
    )
    val iconBackgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "appLanguageOptionIconBackground"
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
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(iconBackgroundColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
