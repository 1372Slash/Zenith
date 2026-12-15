package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import kotlinx.coroutines.launch

@Composable
internal fun rememberEnglishExportAction(
    translationRepository: TranslationRepository
): (String) -> Unit {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var pendingText by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingText
        pendingText = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        }.onSuccess {
            Toast.makeText(context, strings.t(StringKey.Language.exported), Toast.LENGTH_SHORT).show()
        }.onFailure { error ->
            Toast.makeText(
                context,
                strings.t(StringKey.Language.exportFailed, error.message ?: ""),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    return { locale ->
        translationRepository.exportEnglishSource(locale)
            .onSuccess { text ->
                pendingText = text
                launcher.launch("zenith-${locale}-english.txt")
            }
            .onFailure { error ->
                val message = if (error.message == TranslationRepository.NOTHING_TO_EXPORT) {
                    strings.t(StringKey.Language.exportNothing)
                } else {
                    strings.t(StringKey.Language.exportFailed, error.message ?: "")
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
    }
}

@Composable
internal fun rememberTranslationRestoreAction(
    translationRepository: TranslationRepository
): (String) -> Unit {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var pendingLocale by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val locale = pendingLocale
        pendingLocale = null
        if (uri == null || locale == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(
                    context,
                    strings.t(StringKey.Language.importFailed, "unreadable file"),
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            translationRepository.restoreFromText(locale, text)
                .onSuccess { count ->
                    Toast.makeText(
                        context,
                        strings.t(StringKey.Language.restoreSuccess, count),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .onFailure { error ->
                    Toast.makeText(
                        context,
                        strings.t(StringKey.Language.importFailed, error.message ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    return { locale ->
        pendingLocale = locale
        launcher.launch(
            arrayOf(
                "application/json",
                "application/xml",
                "text/xml",
                "text/plain",
                "*/*"
            )
        )
    }
}
