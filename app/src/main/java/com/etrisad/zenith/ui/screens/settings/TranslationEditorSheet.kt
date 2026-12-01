package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationModules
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TranslationEditorSheet(
    locale: String,
    initialKey: String,
    translationRepository: TranslationRepository,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val catalogs by translationRepository.catalogs.collectAsState()
    val catalog = catalogs[locale]

    var currentKey by remember(initialKey) { mutableStateOf(initialKey) }
    var initialized by remember(currentKey) { mutableStateOf(false) }
    var text by remember(currentKey) { mutableStateOf("") }

    LaunchedEffect(currentKey, catalog) {
        if (!initialized && catalog != null) {
            text = catalog.strings[currentKey].orEmpty()
            initialized = true
        }
    }

    LaunchedEffect(currentKey, text, initialized) {
        if (!initialized) return@LaunchedEffect
        val stored = catalog?.strings?.get(currentKey).orEmpty()
        if (text == stored) return@LaunchedEffect
        delay(800)
        translationRepository.setString(locale, currentKey, text)
    }

    val draftHolder = remember(currentKey) { mutableStateOf("") }
    SideEffect { draftHolder.value = text }
    DisposableEffect(currentKey) {
        val key = currentKey
        onDispose { translationRepository.saveInBackground(locale, key, draftHolder.value) }
    }

    val source = BaseStrings.english(currentKey)
    val sourcePlaceholders = TranslationValidator.placeholders(source)
    val validation = TranslationValidator.validate(source, text)
    val moduleKeys = TranslationModules.keysOf(TranslationModules.moduleOf(currentKey))
    val index = moduleKeys.indexOf(currentKey)
    val previousKey = if (index > 0) moduleKeys[index - 1] else null
    val nextKey = if (index in 0 until moduleKeys.lastIndex) moduleKeys[index + 1] else null

    fun saveThen(key: String?) {
        if (key == null) return
        coroutineScope.launch {
            translationRepository.setString(locale, currentKey, text)
            currentKey = key
            initialized = false
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = catalog?.displayName
                    ?: TranslationRepository.displayNameFor(locale),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            AnimatedContent(
                targetState = currentKey,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "editorHeader"
            ) { animatedKey ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TranslationModules.labelOf(
                            TranslationModules.moduleOf(animatedKey),
                            strings
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val animatedIndex = TranslationModules
                        .keysOf(TranslationModules.moduleOf(animatedKey))
                        .indexOf(animatedKey)
                    if (animatedIndex >= 0) {
                        Text(
                            text = strings.t(
                                StringKey.Language.position,
                                animatedIndex + 1,
                                TranslationModules
                                    .keysOf(TranslationModules.moduleOf(animatedKey))
                                    .size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = currentKey,
                    transitionSpec = {
                        (fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                    },
                    label = "editorString"
                ) { animatedKey ->
                    val animatedSource = BaseStrings.english(animatedKey)
                    Column {
                        Text(
                            text = animatedKey,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.t(StringKey.Language.englishSource),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            SelectionContainer {
                                Text(
                                    text = animatedSource,
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        val animatedPlaceholders =
                            TranslationValidator.placeholders(animatedSource)
                        if (animatedPlaceholders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.t(
                                    StringKey.Language.placeholders,
                                    animatedPlaceholders.joinToString(" ")
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.t(StringKey.Language.yourTranslation),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                ZenithInputField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    minLines = 4,
                    isError = !validation.isValid &&
                        validation.issue != TranslationValidator.Issue.EMPTY
                )

                val validationMessage = when (validation.issue) {
                    TranslationValidator.Issue.MISSING_PLACEHOLDER ->
                        strings.t(
                            StringKey.Language.placeholderMissing,
                            validation.placeholder.orEmpty()
                        )
                    TranslationValidator.Issue.UNEXPECTED_PLACEHOLDER ->
                        strings.t(
                            StringKey.Language.placeholderUnexpected,
                            validation.placeholder.orEmpty()
                        )
                    else -> null
                }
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

                Spacer(modifier = Modifier.height(16.dp))
                val isDirty = text != catalog?.strings?.get(currentKey).orEmpty()
                Text(
                    text = if (isDirty) {
                        strings.t(StringKey.Language.saving)
                    } else {
                        strings.t(StringKey.Language.autosaveOn)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Large) {
                    ZenithButtonWeighted(
                        onClick = {
                            coroutineScope.launch {
                                translationRepository.setString(locale, currentKey, text)
                                Toast.makeText(
                                    context,
                                    strings.t(StringKey.Language.saved),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        text = strings.t(StringKey.Language.saveString),
                        size = ZenithButtonSize.Large,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = {
                            text = ""
                            coroutineScope.launch {
                                translationRepository.resetString(locale, currentKey)
                            }
                        },
                        text = strings.t(StringKey.Language.resetToEnglish),
                        size = ZenithButtonSize.Large,
                        type = ZenithButtonType.Tonal,
                        isFirst = false
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                ZenithGroupedButton(size = ZenithButtonSize.Large) {
                    ZenithButtonWeighted(
                        onClick = { saveThen(previousKey) },
                        text = strings.t(StringKey.Language.previous),
                        size = ZenithButtonSize.Large,
                        type = ZenithButtonType.Tonal,
                        enabled = previousKey != null,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = { saveThen(nextKey) },
                        text = strings.t(StringKey.Language.next),
                        size = ZenithButtonSize.Large,
                        type = ZenithButtonType.Tonal,
                        enabled = nextKey != null,
                        isFirst = false
                    )
                }

                if (index >= 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearWavyProgressIndicator(
                        progress = { (index + 1).toFloat() / moduleKeys.size },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                            .copy(alpha = 0.5f),
                        wavelength = 20.dp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                ZenithButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(StringKey.Language.zenClose),
                    size = ZenithButtonSize.Large,
                    type = ZenithButtonType.Tonal
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
