package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.AppLocaleSync
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithInputField
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TranslationMetadataSheet(
    locale: String,
    initialName: String,
    initialAuthor: String,
    initialNotes: String,
    localeEditable: Boolean,
    lockedAuthors: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (locale: String, name: String, author: String, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    var localeText by remember { mutableStateOf(locale) }
    val normalizedLocked = remember(lockedAuthors, localeText) {
        TranslationRepository.mergeAuthorLists(
            AppLocaleSync.bundledAuthorsFor(localeText.trim()),
            lockedAuthors
        )
    }
    val hasLockedAuthors = normalizedLocked.isNotEmpty()
    var name by remember { mutableStateOf(initialName) }
    var author by remember {
        mutableStateOf(if (lockedAuthors.isNotEmpty()) "" else initialAuthor)
    }
    var notes by remember { mutableStateOf(initialNotes) }
    var showError by remember { mutableStateOf(false) }

    val combinedAuthor = remember(normalizedLocked, author) {
        if (hasLockedAuthors) {
            TranslationRepository.mergeAuthors(normalizedLocked, author)
        } else {
            author.trim()
        }
    }

    val localeValid = TranslationRepository.isValidLocaleTag(localeText.trim())
    val nameMissing = name.isBlank()
    val authorMissing = combinedAuthor.isBlank()
    val hasValidationError = nameMissing || authorMissing || !localeValid
    val missingFields = buildList {
        if (nameMissing) add(strings.t(StringKey.Language.metadataName))
        if (!localeValid) add(strings.t(StringKey.Language.metadataLocale))
        if (authorMissing) add(strings.t(StringKey.Language.metadataAuthor))
    }

    val topShape = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 28.dp,
        bottomStart = 8.dp,
        bottomEnd = 8.dp
    )
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 28.dp,
        bottomEnd = 28.dp
    )
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            filled = true
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = name.trim().ifBlank { strings.t(StringKey.Language.metadataTitle) },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(StringKey.Language.metadataTitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.t(StringKey.Language.metadataDesc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(modifier = Modifier.height(20.dp))

                        MetadataFieldCard(
                            title = strings.t(StringKey.Language.metadataName),
                            required = true,
                            icon = ZenithIcons.Language,
                            shape = topShape,
                            containerColor = containerColor
                        ) {
                            ZenithInputField(
                                value = name,
                                onValueChange = { name = it },
                                singleLine = true,
                                isError = showError && nameMissing,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            if (showError && nameMissing) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FieldError(strings.t(StringKey.Language.metadataNameRequired))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        MetadataFieldCard(
                            title = strings.t(StringKey.Language.metadataLocale),
                            required = true,
                            icon = ZenithIcons.Code,
                            shape = middleShape,
                            containerColor = containerColor
                        ) {
                            ZenithInputField(
                                value = localeText,
                                onValueChange = { if (localeEditable) localeText = it },
                                singleLine = true,
                                enabled = localeEditable,
                                isError = showError && !localeValid,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            if (showError && !localeValid) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FieldError(strings.t(StringKey.Language.invalidLocale))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        MetadataFieldCard(
                            title = if (hasLockedAuthors) {
                                strings.t(StringKey.Language.metadataNewAuthor)
                            } else {
                                strings.t(StringKey.Language.metadataAuthor)
                            },
                            required = !hasLockedAuthors,
                            icon = ZenithIcons.Person,
                            shape = middleShape,
                            containerColor = containerColor
                        ) {
                            if (hasLockedAuthors) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    normalizedLocked.forEach { lockedName ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = 10.dp,
                                                    vertical = 6.dp
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                ZenithIcon(
                                                    symbol = ZenithIcons.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Text(
                                                    text = lockedName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            ZenithInputField(
                                value = author,
                                onValueChange = { author = it },
                                singleLine = true,
                                placeholder = if (hasLockedAuthors) {
                                    strings.t(StringKey.Language.metadataNewAuthor)
                                } else {
                                    strings.t(StringKey.Language.metadataAuthor)
                                },
                                isError = showError && authorMissing,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )

                            AnimatedVisibility(visible = hasLockedAuthors && author.isNotBlank()) {
                                Column {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = strings.t(StringKey.Language.byAuthor, combinedAuthor),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.t(StringKey.Language.metadataGithubHint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (showError && authorMissing) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FieldError(strings.t(StringKey.Language.metadataAuthorRequired))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        MetadataFieldCard(
                            title = strings.t(StringKey.Language.metadataNotes),
                            required = false,
                            icon = ZenithIcons.Notes,
                            shape = bottomShape,
                            containerColor = containerColor,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            ZenithInputField(
                                value = notes,
                                onValueChange = { notes = it },
                                singleLine = false,
                                minLines = 2,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .navigationBarsPadding()
                ) {
                AnimatedVisibility(visible = showError && hasValidationError) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = strings.t(StringKey.Language.metadataRequired),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = missingFields.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                ZenithButton(
                    onClick = {
                        if (hasValidationError) {
                            showError = true
                        } else {
                            showError = false
                            scope.launch {
                                sheetState.hide()
                                onSave(localeText.trim(), name, combinedAuthor, notes)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(StringKey.Language.metadataSave),
                    size = ZenithButtonSize.Large
                )
            }
            }
        }
    }
}

@Composable
private fun MetadataFieldCard(
    title: String,
    required: Boolean,
    icon: MaterialSymbol,
    shape: Shape,
    containerColor: Color,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(iconContainerColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = iconContentColor
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                RequiredFieldLabel(text = title, required = required)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun RequiredFieldLabel(text: String, required: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        if (required) {
            Text(
                text = " *",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun FieldError(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}
