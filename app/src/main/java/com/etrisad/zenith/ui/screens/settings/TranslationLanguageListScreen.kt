package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.*
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationScreens
import com.etrisad.zenith.i18n.TranslationCatalog
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.GroupPosition
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithDropdownMenu
import com.etrisad.zenith.ui.components.ZenithDropdownMenuItem
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithInputField
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.components.translationLocaleContainerSharedKey
import kotlinx.coroutines.launch

private data class MetadataDraft(
    val locale: String,
    val name: String,
    val author: String,
    val notes: String,
    val isNew: Boolean,
    val openAfterSave: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TranslationLanguageListScreen(
    translationRepository: TranslationRepository,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null,
    onOpenLanguage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val catalogs by translationRepository.catalogs.collectAsState()
    val exportEnglish = rememberEnglishExportAction(translationRepository)
    val restoreTranslation = rememberTranslationRestoreAction(translationRepository)

    var showAddSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TranslationCatalog?>(null) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var metadataDraft by remember { mutableStateOf<MetadataDraft?>(null) }
    var pendingCompile by remember { mutableStateOf<String?>(null) }
    var exportPickerOpen by remember { mutableStateOf(false) }

    fun saveExport(uri: android.net.Uri?, xml: Boolean) {
        val locale = pendingExport ?: return
        if (uri == null) return
        val result = if (xml) translationRepository.exportXml(locale) else translationRepository.exportJson(locale)
        result.onSuccess { text ->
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
        }.onFailure { error ->
            Toast.makeText(
                context,
                strings.t(StringKey.Language.exportFailed, error.message ?: ""),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> saveExport(uri, xml = false) }

    val xmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/xml")
    ) { uri -> saveExport(uri, xml = true) }

    val compileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val locale = pendingCompile ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        translationRepository.compileSubmissionText(locale)
            .onSuccess { text ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }.onSuccess {
                    Toast.makeText(context, strings.t(StringKey.Language.compileDone), Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    Toast.makeText(
                        context,
                        strings.t(StringKey.Language.exportFailed, error.message ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .onFailure {
                Toast.makeText(context, strings.t(StringKey.Language.compileIncomplete), Toast.LENGTH_LONG).show()
            }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (text == null) {
                    Toast.makeText(context, strings.t(StringKey.Language.importFailed, "unreadable file"), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val onImported: (String) -> Unit = { label ->
                    Toast.makeText(
                        context,
                        strings.t(StringKey.Language.importSuccess, label),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                val onFailed: (Throwable) -> Unit = { error ->
                    Toast.makeText(
                        context,
                        strings.t(StringKey.Language.importFailed, error.message ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                }
                if (text.contains("\"languages\"")) {
                    translationRepository.importBundleText(text)
                        .onSuccess { count -> onImported(count.toString()) }
                        .onFailure(onFailed)
                } else if (text.contains("<string")) {
                    val locale = translationRepository.localeTagInFile(text)
                    if (locale == null) {
                        onFailed(Exception(strings.t(StringKey.Language.importNoLanguage)))
                    } else {
                        translationRepository.restoreFromText(locale, text)
                            .onSuccess { count ->
                                onImported(
                                    "${TranslationRepository.displayNameFor(locale)} ($count)"
                                )
                            }
                            .onFailure(onFailed)
                    }
                } else {
                    translationRepository.importJson(text)
                        .onSuccess { locale -> onImported(TranslationRepository.displayNameFor(locale)) }
                        .onFailure(onFailed)
                }
            }
        }
    }

    val sorted = catalogs.values.sortedBy { it.displayName.lowercase() }
    val exportable = sorted.filter { !it.isComplete }

    val sharedKey = remember(sharedOrigin) {
        settingsSubScreenContainerSharedKey("translation_languages", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) { isExiting ->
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
            Text(
                text = strings.t(StringKey.Language.languagesDesc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            ZenithGroupedButton(size = ZenithButtonSize.Large) {
                ZenithButtonWeighted(
                    onClick = { showAddSheet = true },
                    text = strings.t(StringKey.Language.add),
                    size = ZenithButtonSize.Large,
                    weight = 2f,
                    isLast = false
                )
                ZenithButton(
                    onClick = {
                        importLauncher.launch(
                            arrayOf(
                                "application/json",
                                "application/xml",
                                "text/xml",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Large,
                    isFirst = false,
                    isLast = false,
                    content = {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = strings.t(StringKey.Language.importJson),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                Box(modifier = Modifier.weight(1f)) {
                    ZenithButton(
                        onClick = {
                            if (exportable.size == 1) {
                                exportEnglish(exportable.first().locale)
                            } else {
                                exportPickerOpen = true
                            }
                        },
                        type = ZenithButtonType.Tonal,
                        size = ZenithButtonSize.Large,
                        fillMaxWidth = true,
                        enabled = exportable.isNotEmpty(),
                        isFirst = false,
                        isLast = true,
                        content = {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = strings.t(StringKey.Language.exportEnglish),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    ZenithDropdownMenu(
                        expanded = exportPickerOpen,
                        onDismissRequest = { exportPickerOpen = false }
                    ) {
                        exportable.forEach { catalog ->
                            ZenithDropdownMenuItem(
                                text = "${catalog.displayName} · ${catalog.locale}",
                                icon = Icons.Outlined.Translate,
                                onClick = {
                                    exportPickerOpen = false
                                    exportEnglish(catalog.locale)
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (sorted.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = strings.t(StringKey.Language.empty),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        itemsIndexed(sorted, key = { _, catalog -> catalog.locale }) { index, catalog ->
            var menuOpen by remember(catalog.locale) { mutableStateOf(false) }
            val position = when {
                sorted.size == 1 -> GroupPosition.Single
                index == 0 -> GroupPosition.Top
                index == sorted.lastIndex -> GroupPosition.Bottom
                else -> GroupPosition.Middle
            }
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
            val localeSharedKey = remember(catalog.locale) {
                translationLocaleContainerSharedKey(catalog.locale)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .appSharedBounds(
                        key = localeSharedKey,
                        zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                        clipShape = shape
                    )
                    .clickable {
                        if (catalog.hasMetadata) {
                            onOpenLanguage(catalog.locale)
                        } else {
                            metadataDraft = MetadataDraft(
                                locale = catalog.locale,
                                name = catalog.displayName,
                                author = catalog.author,
                                notes = catalog.notes,
                                isNew = false,
                                openAfterSave = true
                            )
                        }
                    },
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = catalog.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${catalog.locale} · " + if (catalog.isComplete) {
                                    strings.t(StringKey.Language.complete)
                                } else {
                                    strings.t(StringKey.Language.draft)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (catalog.author.isBlank()) {
                                    strings.t(StringKey.Language.metadataFirst)
                                } else {
                                    strings.t(StringKey.Language.byAuthor, catalog.author)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (catalog.author.isBlank()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = null)
                            }
                            ZenithDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.edit),
                                    icon = Icons.Outlined.Edit,
                                    onClick = {
                                        menuOpen = false
                                        onOpenLanguage(catalog.locale)
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.editDetails),
                                    icon = Icons.Outlined.Info,
                                    onClick = {
                                        menuOpen = false
                                        metadataDraft = MetadataDraft(
                                            locale = catalog.locale,
                                            name = catalog.displayName,
                                            author = catalog.author,
                                            notes = catalog.notes,
                                            isNew = false,
                                            openAfterSave = false
                                        )
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.restore),
                                    icon = Icons.Outlined.FileUpload,
                                    onClick = {
                                        menuOpen = false
                                        restoreTranslation(catalog.locale)
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.compileTxt),
                                    icon = Icons.Outlined.Description,
                                    onClick = {
                                        menuOpen = false
                                        if (!catalog.isComplete) {
                                            Toast.makeText(
                                                context,
                                                strings.t(StringKey.Language.compileIncomplete),
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            pendingCompile = catalog.locale
                                            compileLauncher.launch("zenith-${catalog.locale}-translation.txt")
                                        }
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.exportJson),
                                    icon = Icons.Outlined.DataObject,
                                    onClick = {
                                        menuOpen = false
                                        pendingExport = catalog.locale
                                        jsonLauncher.launch("${catalog.locale}-zenith-i18n.json")
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.exportXml),
                                    icon = Icons.Outlined.Code,
                                    onClick = {
                                        menuOpen = false
                                        pendingExport = catalog.locale
                                        xmlLauncher.launch("${catalog.locale}-zenith-i18n.xml")
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.share),
                                    icon = Icons.Outlined.Share,
                                    onClick = {
                                        menuOpen = false
                                        translationRepository.exportJson(catalog.locale).onSuccess { text ->
                                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Zenith ${catalog.displayName}")
                                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                                            }
                                            context.startActivity(
                                                android.content.Intent.createChooser(intent, strings.t(StringKey.Language.share))
                                            )
                                        }.onFailure { error ->
                                            Toast.makeText(
                                                context,
                                                strings.t(StringKey.Language.exportFailed, error.message ?: ""),
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                )
                                ZenithDropdownMenuItem(
                                    text = strings.t(StringKey.Language.delete),
                                    icon = Icons.Outlined.Delete,
                                    onClick = {
                                        menuOpen = false
                                        pendingDelete = catalog
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearWavyProgressIndicator(
                        progress = { catalog.progressFraction() },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (catalog.isComplete) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        wavelength = 20.dp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${catalog.translated}/${catalog.total} · " +
                            strings.t(StringKey.Language.percent, catalog.percent) +
                            if (catalog.isComplete) {
                                ""
                            } else {
                                " · " + TranslationScreens.estimateLeftText(
                                    strings,
                                    catalog.estimateMinutesLeft()
                                )
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (catalog.isComplete) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
    }

    if (showAddSheet) {
        var customTag by remember { mutableStateOf("") }
        val suggested = TranslationRepository.suggestedLocaleTags
            .sortedWith(
                compareBy(
                    { !catalogs.containsKey(it) },
                    { TranslationRepository.displayNameFor(it).lowercase() }
                )
            )

        val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = addSheetState,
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
                    text = strings.t(StringKey.Language.add),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Language.addDesc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.t(
                        StringKey.Language.estimateNew,
                        TranslationScreens.durationText(
                            strings,
                            TranslationRepository.estimateMinutes(BaseStrings.values.size)
                        )
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    suggested.forEachIndexed { index, tag ->
                        val existing = catalogs[tag]
                        val position = when {
                            suggested.size == 1 -> GroupPosition.Single
                            index == 0 -> GroupPosition.Top
                            index == suggested.lastIndex -> GroupPosition.Bottom
                            else -> GroupPosition.Middle
                        }
                        AddLanguageOptionCard(
                            tag = tag,
                            existing = existing,
                            position = position,
                            onClick = {
                                showAddSheet = false
                                if (existing != null && existing.hasMetadata) {
                                    onOpenLanguage(tag)
                                } else if (existing != null) {
                                    metadataDraft = MetadataDraft(
                                        locale = existing.locale,
                                        name = existing.displayName,
                                        author = existing.author,
                                        notes = existing.notes,
                                        isNew = false,
                                        openAfterSave = true
                                    )
                                } else {
                                    metadataDraft = MetadataDraft(
                                        locale = tag,
                                        name = TranslationRepository.displayNameFor(tag),
                                        author = "",
                                        notes = "",
                                        isNew = true,
                                        openAfterSave = true
                                    )
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.t(StringKey.Language.addCustom),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                ZenithInputField(
                    value = customTag,
                    onValueChange = { customTag = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = strings.t(StringKey.Language.customHint),
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                ZenithButton(
                    onClick = {
                        val tag = customTag.trim()
                        if (!TranslationRepository.isValidLocaleTag(tag)) {
                            Toast.makeText(context, strings.t(StringKey.Language.invalidLocale), Toast.LENGTH_SHORT).show()
                            return@ZenithButton
                        }
                        showAddSheet = false
                        metadataDraft = MetadataDraft(
                            locale = tag,
                            name = TranslationRepository.displayNameFor(tag),
                            author = "",
                            notes = "",
                            isNew = true,
                            openAfterSave = true
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(StringKey.Language.add),
                    size = ZenithButtonSize.Large
                )
            }
        }
    }

    metadataDraft?.let { draft ->
        TranslationMetadataSheet(
            locale = draft.locale,
            initialName = draft.name,
            initialAuthor = draft.author,
            initialNotes = draft.notes,
            localeEditable = draft.isNew,
            onDismiss = { metadataDraft = null },
            onSave = { tag, name, author, notes ->
                coroutineScope.launch {
                    if (draft.isNew) {
                        translationRepository.createCatalog(tag, name, author, notes)
                            .onSuccess { created ->
                                metadataDraft = null
                                if (draft.openAfterSave) onOpenLanguage(created.locale)
                            }
                            .onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.message ?: "",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    } else {
                        translationRepository.updateMetadata(draft.locale, name, author, notes)
                        metadataDraft = null
                        if (draft.openAfterSave) onOpenLanguage(draft.locale)
                    }
                }
            }
        )
    }

    pendingDelete?.let { catalog ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(strings.t(StringKey.Language.deleteTitle)) },
            text = { Text(strings.t(StringKey.Language.deleteBody, catalog.displayName)) },
            confirmButton = {
                TextButton(onClick = {
                    coroutineScope.launch { translationRepository.deleteCatalog(catalog.locale) }
                    pendingDelete = null
                }) {
                    Text(strings.t(StringKey.Language.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(strings.t(StringKey.Language.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddLanguageOptionCard(
    tag: String,
    existing: TranslationCatalog?,
    position: GroupPosition,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val status = when {
        existing == null -> strings.t(StringKey.Language.notStarted)
        existing.isComplete -> strings.t(StringKey.Language.complete)
        else -> strings.t(
            StringKey.Language.resume,
            existing.percent
        ) + " · " + strings.t(
            StringKey.Language.zenRemaining,
            existing.remaining
        ) + " · " + TranslationScreens.estimateLeftText(
            strings,
            existing.estimateMinutesLeft()
        )
    }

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
        color = MaterialTheme.colorScheme.surfaceContainerLow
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
                    .background(
                        if (existing != null) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (existing != null) {
                    CircularWavyProgressIndicator(
                        progress = { existing.progressFraction() },
                        modifier = Modifier.fillMaxSize(),
                        color = if (existing.isComplete) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        wavelength = 14.dp
                    )
                    Text(
                        text = strings.t(StringKey.Language.percent, existing.percent),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = TranslationRepository.displayNameFor(tag),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$tag · $status",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (existing != null && !existing.isComplete) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
