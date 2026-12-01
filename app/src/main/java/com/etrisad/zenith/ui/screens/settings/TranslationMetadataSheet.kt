package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithInputField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationMetadataSheet(
    locale: String,
    initialName: String,
    initialAuthor: String,
    initialNotes: String,
    localeEditable: Boolean,
    onDismiss: () -> Unit,
    onSave: (locale: String, name: String, author: String, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var localeText by remember { mutableStateOf(locale) }
    var name by remember { mutableStateOf(initialName) }
    var author by remember { mutableStateOf(initialAuthor) }
    var notes by remember { mutableStateOf(initialNotes) }
    var showError by remember { mutableStateOf(false) }

    val localeValid = TranslationRepository.isValidLocaleTag(localeText.trim())
    val nameMissing = name.isBlank()
    val authorMissing = author.isBlank()
    val hasValidationError = nameMissing || authorMissing || !localeValid
    val missingFields = buildList {
        if (nameMissing) add(strings.t(StringKey.Language.metadataName))
        if (!localeValid) add(strings.t(StringKey.Language.metadataLocale))
        if (authorMissing) add(strings.t(StringKey.Language.metadataAuthor))
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.9f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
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
                    text = strings.t(StringKey.Language.metadataTitle),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Language.metadataDesc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Language.metadataRequiredHint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            RequiredFieldLabel(
                text = strings.t(StringKey.Language.metadataName),
                required = true
            )
            Spacer(modifier = Modifier.height(6.dp))
            ZenithInputField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                isError = showError && nameMissing,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            if (showError && nameMissing) {
                Spacer(modifier = Modifier.height(4.dp))
                FieldError(strings.t(StringKey.Language.metadataNameRequired))
            }

            Spacer(modifier = Modifier.height(12.dp))
            RequiredFieldLabel(
                text = strings.t(StringKey.Language.metadataLocale),
                required = true
            )
            Spacer(modifier = Modifier.height(6.dp))
            ZenithInputField(
                value = localeText,
                onValueChange = { if (localeEditable) localeText = it },
                singleLine = true,
                enabled = localeEditable,
                isError = showError && !localeValid,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            if (showError && !localeValid) {
                Spacer(modifier = Modifier.height(4.dp))
                FieldError(strings.t(StringKey.Language.invalidLocale))
            }

            Spacer(modifier = Modifier.height(12.dp))
            RequiredFieldLabel(
                text = strings.t(StringKey.Language.metadataAuthor),
                required = true
            )
            Spacer(modifier = Modifier.height(6.dp))
            ZenithInputField(
                value = author,
                onValueChange = { author = it },
                singleLine = true,
                isError = showError && authorMissing,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            if (showError && authorMissing) {
                Spacer(modifier = Modifier.height(4.dp))
                FieldError(strings.t(StringKey.Language.metadataAuthorRequired))
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.t(StringKey.Language.metadataNotes),
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            ZenithInputField(
                value = notes,
                onValueChange = { notes = it },
                singleLine = false,
                minLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium
            )

            AnimatedVisibility(visible = showError && hasValidationError) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = strings.t(StringKey.Language.metadataRequired),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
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
            }

            Spacer(modifier = Modifier.height(16.dp))
            ZenithButton(
                onClick = {
                    if (hasValidationError) {
                        showError = true
                    } else {
                        showError = false
                        onSave(localeText.trim(), name, author, notes)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = strings.t(StringKey.Language.metadataSave),
                size = ZenithButtonSize.Large
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun RequiredFieldLabel(text: String, required: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
        if (required) {
            Text(
                text = " *",
                style = MaterialTheme.typography.labelLarge,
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
