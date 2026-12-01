package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.i18n.TranslationValidator
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithInputField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationZenModeSheet(
    locale: String,
    translationRepository: TranslationRepository,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val catalogs by translationRepository.catalogs.collectAsState()
    val catalog = catalogs[locale]

    fun unfinished(current: com.etrisad.zenith.i18n.TranslationCatalog?, key: String): Boolean {
        val value = current?.strings?.get(key)
        if (value.isNullOrBlank()) return true
        return !TranslationValidator.validate(BaseStrings.english(key), value).isValid
    }

    var currentKey by remember(locale) {
        mutableStateOf(BaseStrings.keys.filter { unfinished(catalog, it) }.randomOrNull())
    }
    var text by remember(currentKey) {
        mutableStateOf(catalog?.strings?.get(currentKey).orEmpty())
    }

    LaunchedEffect(currentKey, text) {
        val key = currentKey ?: return@LaunchedEffect
        val stored = catalog?.strings?.get(key).orEmpty()
        if (text == stored) return@LaunchedEffect
        delay(800)
        translationRepository.setString(locale, key, text)
    }

    val draftHolder = remember(currentKey) { mutableStateOf("") }
    SideEffect { draftHolder.value = text }
    DisposableEffect(currentKey) {
        val key = currentKey
        onDispose {
            if (key != null) {
                translationRepository.saveInBackground(locale, key, draftHolder.value)
            }
        }
    }

    fun advance() {
        val latest = translationRepository.catalog(locale)
        val remaining = BaseStrings.keys.filter { key ->
            key != currentKey && unfinished(latest, key)
        }
        currentKey = remaining.randomOrNull()
        text = currentKey?.let { latest?.strings?.get(it).orEmpty() } ?: ""
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val remainingCount = BaseStrings.keys.count { unfinished(catalog, it) }
    val validation = currentKey?.let {
        TranslationValidator.validate(BaseStrings.english(it), text)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SelfImprovement,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.t(StringKey.Language.zenMode),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Language.zenRemaining, remainingCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                if (remainingCount > 0) {
                    Text(
                        text = com.etrisad.zenith.i18n.TranslationScreens.estimateLeftText(
                            strings,
                            TranslationRepository.estimateMinutes(remainingCount)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            val validationMessage = when (validation?.issue) {
                TranslationValidator.Issue.MISSING_PLACEHOLDER ->
                    strings.t(StringKey.Language.placeholderMissing, validation.placeholder.orEmpty())
                TranslationValidator.Issue.UNEXPECTED_PLACEHOLDER ->
                    strings.t(StringKey.Language.placeholderUnexpected, validation.placeholder.orEmpty())
                else -> null
            }

            AnimatedContent(
                targetState = currentKey,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 12 }) togetherWith
                        fadeOut(tween(120))
                },
                label = "zenString"
            ) { animatedKey ->
                if (animatedKey == null) {
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = strings.t(StringKey.Language.zenDoneTitle),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.t(StringKey.Language.zenDoneBody),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        ZenithButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            text = strings.t(StringKey.Language.zenClose),
                            size = ZenithButtonSize.Large
                        )
                    }
                } else {
                    val animatedSource = BaseStrings.english(animatedKey)
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = animatedKey,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.t(StringKey.Language.zenDesc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.t(StringKey.Language.englishSource),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Text(
                                text = animatedSource,
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        val placeholders = TranslationValidator.placeholders(animatedSource)
                        if (placeholders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.t(
                                    StringKey.Language.placeholders,
                                    placeholders.joinToString(" ")
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.t(StringKey.Language.yourTranslation),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            AnimatedVisibility(visible = currentKey != null) {
                Column {
                    ZenithInputField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = false,
                        minLines = 3,
                        isError = validation != null &&
                            !validation.isValid &&
                            validation.issue != TranslationValidator.Issue.EMPTY
                    )
                    AnimatedVisibility(visible = validationMessage != null) {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = validationMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (currentKey != null) {
                ZenithGroupedButton(size = ZenithButtonSize.Large) {
                    ZenithButtonWeighted(
                        onClick = {
                            val key = currentKey ?: return@ZenithButtonWeighted
                            coroutineScope.launch {
                                translationRepository.setString(locale, key, text)
                                advance()
                            }
                        },
                        text = strings.t(StringKey.Language.zenSaveNext),
                        size = ZenithButtonSize.Large,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = { advance() },
                        text = strings.t(StringKey.Language.zenSkip),
                        size = ZenithButtonSize.Large,
                        type = ZenithButtonType.Tonal,
                        isFirst = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            ZenithButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                text = strings.t(StringKey.Language.zenClose),
                size = ZenithButtonSize.Large,
                type = ZenithButtonType.Tonal
            )
        }
    }
}
