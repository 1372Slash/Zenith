package com.etrisad.zenith.i18n

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class TranslationCatalog(
    val locale: String,
    val displayName: String,
    val strings: Map<String, String> = emptyMap(),
    val author: String = "",
    val notes: String = "",
    val lockedAuthors: List<String> = emptyList()
) {

    val effectiveLockedAuthors: List<String>
        get() = TranslationRepository.parseAuthors(
            (lockedAuthors + TranslationRepository.parseAuthors(author)).joinToString(", ")
        )

    val hasMetadata: Boolean get() = displayName.isNotBlank() && author.isNotBlank()
    val total: Int get() = BaseStrings.values.size

    val translated: Int get() = BaseStrings.values.keys.count { !strings[it].isNullOrBlank() }

    val remaining: Int get() = (total - translated).coerceAtLeast(0)

    val percent: Int get() = (progressFraction() * 100).toInt()

    fun estimateMinutesLeft(secondsPerString: Int = 25): Int =
        TranslationRepository.estimateMinutes(remaining, secondsPerString)

    val invalid: Int get() = BaseStrings.values.keys.count { key ->
        val value = strings[key]
        if (value.isNullOrBlank()) false
        else TranslationValidator.validate(BaseStrings.english(key), value).issue ==
            TranslationValidator.Issue.UNEXPECTED_PLACEHOLDER ||
            TranslationValidator.validate(BaseStrings.english(key), value).issue ==
            TranslationValidator.Issue.MISSING_PLACEHOLDER
    }

    val isComplete: Boolean get() = translated == total && invalid == 0

    fun progressFraction(): Float = if (total == 0) 0f else translated.toFloat() / total.toFloat()
}

class TranslationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, "translations")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _catalogs = MutableStateFlow<Map<String, TranslationCatalog>>(emptyMap())
    val catalogs: StateFlow<Map<String, TranslationCatalog>> = _catalogs.asStateFlow()

    private val _bundledCatalogs = MutableStateFlow<Map<String, TranslationCatalog>>(emptyMap())
    val bundledCatalogs: StateFlow<Map<String, TranslationCatalog>> = _bundledCatalogs.asStateFlow()

    init {
        scope.launch {
            seedBundledCatalogs()
            _bundledCatalogs.value = readBundledCatalogs()
            refresh()
        }
    }

    private suspend fun seedBundledCatalogs() = withContext(Dispatchers.IO) {
        runCatching {
            val assets = appContext.assets.list("translations")?.filter { it.endsWith(".json") }
                ?: return@runCatching
            if (assets.isEmpty()) return@runCatching
            directory.mkdirs()
            assets.forEach { assetName ->
                val target = File(directory, assetName)
                if (!target.exists()) {
                    appContext.assets.open("translations/$assetName").use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _catalogs.value = readCatalogs()
    }

    fun catalog(locale: String): TranslationCatalog? = _catalogs.value[locale]

    fun bundledCatalog(locale: String): TranslationCatalog? {
        val canonical = AppLocaleSync.canonicalBundledTag(locale) ?: locale.trim()
        return _bundledCatalogs.value[canonical]
    }

    fun displayNameOf(locale: String): String = displayNameFor(locale)

    private fun bundledStringsOf(locale: String): Map<String, String> {
        val canonical = AppLocaleSync.canonicalBundledTag(locale) ?: return emptyMap()
        if (canonical == "en") return emptyMap()
        val cached = _bundledCatalogs.value
        if (cached.isNotEmpty()) return cached[canonical]?.strings.orEmpty()
        val loaded = readBundledCatalogs()
        if (loaded.isNotEmpty()) _bundledCatalogs.value = loaded
        return loaded[canonical]?.strings.orEmpty()
    }

    private fun lockedAuthorsOf(locale: String): List<String> {
        val canonical = AppLocaleSync.canonicalBundledTag(locale) ?: locale.trim()
        val bundled = AppLocaleSync.bundledAuthorsFor(canonical)
        val existing = _catalogs.value[canonical] ?: _catalogs.value[locale]
        val existingAuthors = existing?.let {
            it.lockedAuthors + parseAuthors(it.author)
        }.orEmpty()
        return mergeAuthorLists(bundled, existingAuthors)
    }

    suspend fun ensureCatalog(locale: String): TranslationCatalog? =
        withContext(Dispatchers.IO) {
            val rawTag = locale.trim()
            if (rawTag.isEmpty()) return@withContext null
            val tag = AppLocaleSync.canonicalBundledTag(rawTag) ?: rawTag
            _catalogs.value[tag]?.let { return@withContext it }
            val locked = AppLocaleSync.bundledAuthorsFor(tag)
            val created = TranslationCatalog(
                locale = tag,
                displayName = nativeDisplayNameFor(tag).ifBlank { displayNameFor(tag) },
                strings = bundledStringsOf(tag),
                author = formatAuthors(locked),
                lockedAuthors = locked
            )
            write(created)
            _catalogs.value = _catalogs.value + (tag to created)
            created
        }

    suspend fun createCatalog(
        locale: String,
        name: String,
        author: String,
        notes: String = ""
    ): Result<TranslationCatalog> = withContext(Dispatchers.IO) {
        runCatching {
            val rawTag = locale.trim()
            require(isValidLocaleTag(rawTag)) { "Invalid locale tag" }
            val tag = AppLocaleSync.canonicalBundledTag(rawTag) ?: rawTag
            require(name.isNotBlank()) { "Missing language name" }
            val locked = lockedAuthorsOf(tag)
            val mergedAuthor = mergeAuthors(locked, author)
            require(mergedAuthor.isNotBlank()) { "Missing translator name" }
            require(_catalogs.value[tag]?.hasMetadata != true) { "Language already added" }
            val finalLocked = parseAuthors(mergedAuthor)
            val created = TranslationCatalog(
                locale = tag,
                displayName = name.trim(),
                author = mergedAuthor,
                notes = notes.trim(),
                strings = bundledStringsOf(tag) + _catalogs.value[tag]?.strings.orEmpty(),
                lockedAuthors = finalLocked
            )
            write(created)
            _catalogs.value = _catalogs.value + (tag to created)
            created
        }
    }

    suspend fun updateMetadata(locale: String, name: String, author: String, notes: String) =
        withContext(Dispatchers.IO) {
            val current = _catalogs.value[locale] ?: return@withContext
            val locked = lockedAuthorsOf(locale)
            val mergedAuthor = mergeAuthors(locked, author)
            val updated = current.copy(
                displayName = name.trim().ifBlank { current.displayName },
                author = mergedAuthor,
                notes = notes.trim(),
                lockedAuthors = parseAuthors(mergedAuthor)
            )
            write(updated)
            _catalogs.value = _catalogs.value + (locale to updated)
        }

    fun saveInBackground(locale: String, key: String, value: String) {
        val current = _catalogs.value[locale] ?: return
        if (current.strings[key] == value) return
        scope.launch { setString(locale, key, value) }
    }

    suspend fun setString(locale: String, key: String, value: String) = withContext(Dispatchers.IO) {
        val current = _catalogs.value[locale] ?: return@withContext
        val updated = current.copy(strings = current.strings + (key to value))
        write(updated)
        _catalogs.value = _catalogs.value + (locale to updated)
    }

    suspend fun resetString(locale: String, key: String) = withContext(Dispatchers.IO) {
        val current = _catalogs.value[locale] ?: return@withContext
        val updated = current.copy(strings = current.strings - key)
        write(updated)
        _catalogs.value = _catalogs.value + (locale to updated)
    }

    suspend fun renameCatalog(locale: String, newName: String) = withContext(Dispatchers.IO) {
        val current = _catalogs.value[locale] ?: return@withContext
        val updated = current.copy(displayName = newName.trim().ifBlank { displayNameFor(locale) })
        write(updated)
        _catalogs.value = _catalogs.value + (locale to updated)
    }

    suspend fun deleteCatalog(locale: String) = withContext(Dispatchers.IO) {
        runCatching { fileFor(locale).delete() }
        _catalogs.value = _catalogs.value - locale
    }

    suspend fun importJson(text: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = extractJsonObject(text) ?: error("Unsupported file format")
            val rawLocale = json.optString("locale").trim()
            require(rawLocale.isNotEmpty()) { "Missing locale" }
            require(isValidLocaleTag(rawLocale)) { "Invalid locale tag" }
            val locale = AppLocaleSync.canonicalBundledTag(rawLocale) ?: rawLocale
            val name = json.optString("name").ifBlank {
                nativeDisplayNameFor(locale).ifBlank { displayNameFor(locale) }
            }
            val strings = readStrings(json.optJSONObject("strings") ?: json)
            require(strings.isNotEmpty()) { "No known strings in file" }
            val existing = _catalogs.value[locale]
            val base = existing?.strings ?: bundledStringsOf(locale)
            val merged = base + strings
            val mergedAuthor = mergeAuthors(
                lockedAuthorsOf(locale),
                json.optString("author")
            )
            val updated = TranslationCatalog(
                locale = locale,
                displayName = name,
                strings = merged,
                author = mergedAuthor,
                notes = json.optString("notes").ifBlank { existing?.notes.orEmpty() },
                lockedAuthors = parseAuthors(mergedAuthor)
            )
            write(updated)
            _catalogs.value = _catalogs.value + (locale to updated)
            locale
        }
    }

    fun exportJson(locale: String): Result<String> = runCatching {
        val catalog = _catalogs.value[locale] ?: error("Unknown language")
        val json = JSONObject()
        json.put("locale", catalog.locale)
        json.put("name", catalog.displayName)
        json.put("author", catalog.author)
        if (catalog.notes.isNotBlank()) json.put("notes", catalog.notes)
        json.put("version", 1)
        val strings = JSONObject()
        catalog.strings.forEach { (key, value) -> strings.put(key, value) }
        json.put("strings", strings)
        json.toString(2)
    }

    fun exportXml(locale: String): Result<String> = runCatching {
        val catalog = _catalogs.value[locale] ?: error("Unknown language")
        val builder = StringBuilder()
        builder.appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
        builder.appendLine("<!-- Zenith translation: ${catalog.displayName} (${catalog.locale}) -->")
        builder.appendLine("<resources>")
        catalog.strings.forEach { (key, value) ->
            builder.appendLine(
                "    <string name=\"${escapedKey(key)}\">${escapeXml(value)}</string>"
            )
        }
        builder.appendLine("</resources>")
        builder.toString()
    }

    fun exportEnglishSource(locale: String): Result<String> = runCatching {
        val canonical = AppLocaleSync.canonicalBundledTag(locale) ?: locale
        val catalog = _catalogs.value[locale]
            ?: _catalogs.value[canonical]
            ?: _bundledCatalogs.value[canonical]
            ?: error("Unknown language")
        val pending = BaseStrings.values.filter { (key, english) ->
            val value = catalog.strings[key]
            value.isNullOrBlank() ||
                !TranslationValidator.validate(english, value).isValid
        }
        require(pending.isNotEmpty()) { NOTHING_TO_EXPORT }

        val strings = JSONObject()
        pending.forEach { (key, value) -> strings.put(key, value) }
        val json = JSONObject()
        json.put("locale", catalog.locale)
        json.put("name", catalog.displayName)
        json.put("version", 1)
        json.put("strings", strings)

        buildString {
            appendLine("# Zenith translation export")
            appendLine("# target language: ${catalog.displayName} (${catalog.locale})")
            appendLine("# source language: English")
            appendLine("# unfinished strings: ${pending.size} of ${BaseStrings.values.size}")
            appendLine(
                "# generated: " +
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                        .format(java.util.Date())
            )
            appendLine("#")
            appendLine("# Instructions:")
            appendLine(
                "# - Translate every value inside \"strings\" into " +
                    "${catalog.displayName} (${catalog.locale})."
            )
            appendLine("# - Keep every JSON key, the locale value, and the structure unchanged.")
            appendLine("# - Keep placeholders such as %1\$s, %1\$d and {count} exactly as they are.")
            appendLine("# - Return valid JSON only, without markdown fences or commentary.")
            appendLine("# - Save the reply as a .json or .txt file, then use Restore from file.")
            appendLine("#")
            append(json.toString(2))
        }
    }

    suspend fun restoreFromText(locale: String, text: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = stripHeaderComments(text).trim()
                require(body.isNotEmpty()) { "Empty file" }
                val parsedXml = if (body.contains("<string")) parseXmlStrings(body) else null
                if (parsedXml != null && parsedXml.entries > 0) {
                    val applied = mergeInto(locale, parsedXml.strings)
                    require(applied > 0) {
                        buildString {
                            append("None of the ${parsedXml.entries} strings in this file ")
                            append("use Zenith's keys")
                            parsedXml.unknownName?.let { append(" (e.g. $it)") }
                        }
                    }
                    applied
                } else {
                    val json = extractJsonObject(body) ?: error("Unsupported file format")
                    if (json.has("languages")) {
                        val applied = applyBundle(json)
                        require(applied > 0) { "No known strings in file" }
                        applied
                    } else {
                        val strings = json.optJSONObject("strings") ?: json
                        val applied = mergeInto(locale, readStrings(strings))
                        require(applied > 0) { "No known strings in file" }
                        applied
                    }
                }
            }
        }

    fun localeTagInFile(text: String): String? {
        val head = text.take(LOCALE_SCAN_CHARS)
        LOCALE_IN_FILE.forEach { pattern ->
            val raw = pattern.find(head)?.groupValues?.getOrNull(1)?.trim()
            if (!raw.isNullOrEmpty()) {
                normalizeLocaleTag(raw)?.let { return it }
            }
        }
        return null
    }

    private fun normalizeLocaleTag(raw: String): String? {
        val cleaned = raw.trim().removePrefix("b+").replace('+', '-')
        val parts = cleaned.split('-').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val language = parts.first().lowercase()
        if (language.length !in 2..3 || !language.all { it.isLetter() }) return null
        val tail = parts.drop(1).map { part ->
            when {
                part.length == 3 && part.startsWith("r", ignoreCase = true) &&
                    part.drop(1).all { it.isUpperCase() } -> part.drop(1).uppercase()
                part.length == 2 -> part.uppercase()
                else -> part.replaceFirstChar { it.lowercase() }
            }
        }
        val tag = (listOf(language) + tail).joinToString("-")
        return tag.takeIf { isValidLocaleTag(it) }
    }

    suspend fun importBundleText(text: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val body = stripHeaderComments(text).trim()
            val json = JSONObject(body)
            val languages = json.optJSONObject("languages") ?: error("Not a backup file")
            val applied = applyBundle(json)
            require(languages.length() > 0 && applied > 0) { "No known strings in file" }
            applied
        }
    }

    fun exportBundle(): Result<String> = runCatching {
        val root = JSONObject()
        root.put("schema", "zenith-i18n-bundle")
        root.put("version", 1)
        val languages = JSONObject()
        _catalogs.value.values.sortedBy { it.locale }.forEach { catalog ->
            val entry = JSONObject()
            entry.put("name", catalog.displayName)
            entry.put("author", catalog.author)
            if (catalog.notes.isNotBlank()) entry.put("notes", catalog.notes)
            val strings = JSONObject()
            catalog.strings.forEach { (key, value) -> strings.put(key, value) }
            entry.put("strings", strings)
            languages.put(catalog.locale, entry)
        }
        root.put("languages", languages)
        root.toString(2)
    }

    fun compileSubmissionText(locale: String): Result<String> = runCatching {
        val catalog = _catalogs.value[locale] ?: error("Unknown language")
        require(catalog.isComplete) { "Incomplete" }
        val header = buildString {
            appendLine("# Zenith translation submission")
            appendLine("# language: ${catalog.displayName} (${catalog.locale})")
            appendLine("# translator: ${catalog.author}")
            if (catalog.notes.isNotBlank()) appendLine("# notes: ${catalog.notes}")
            appendLine("# progress: ${catalog.translated}/${catalog.total} (100%)")
            appendLine(
                "# generated: " +
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                        .format(java.util.Date())
            )
            appendLine("# Attach this file to a Zenith issue to have the language bundled.")
        }
        header + exportJson(locale).getOrThrow()
    }

    private fun applyBundle(json: JSONObject): Int {
        val languages = json.optJSONObject("languages") ?: return 0
        var total = 0
        languages.keys().forEach { rawTag ->
            if (!isValidLocaleTag(rawTag)) return@forEach
            val tag = AppLocaleSync.canonicalBundledTag(rawTag) ?: rawTag
            val entry = languages.optJSONObject(rawTag) ?: return@forEach
            val name = entry.optString("name").ifBlank {
                nativeDisplayNameFor(tag).ifBlank { displayNameFor(tag) }
            }
            val strings = readStrings(entry.optJSONObject("strings") ?: JSONObject())
            if (strings.isEmpty()) return@forEach
            val base = _catalogs.value[tag]?.strings ?: bundledStringsOf(tag)
            val merged = base + strings
            val mergedAuthor = mergeAuthors(
                lockedAuthorsOf(tag),
                entry.optString("author")
            )
            val updated = TranslationCatalog(
                locale = tag,
                displayName = name,
                strings = merged,
                author = mergedAuthor,
                notes = entry.optString("notes").ifBlank {
                    _catalogs.value[tag]?.notes.orEmpty()
                },
                lockedAuthors = parseAuthors(mergedAuthor)
            )
            write(updated)
            _catalogs.value = _catalogs.value + (tag to updated)
            total += strings.size
        }
        return total
    }

    private fun mergeInto(locale: String, strings: Map<String, String>): Int {
        if (strings.isEmpty()) return 0
        val target = AppLocaleSync.canonicalBundledTag(locale) ?: locale.trim()
        val bundledAuthors = AppLocaleSync.bundledAuthorsFor(target)
        val current = _catalogs.value[target] ?: TranslationCatalog(
            locale = target,
            displayName = nativeDisplayNameFor(target).ifBlank { displayNameFor(target) },
            strings = bundledStringsOf(target),
            author = formatAuthors(bundledAuthors),
            lockedAuthors = bundledAuthors
        )
        val merged = current.strings + strings
        val updated = current.copy(strings = merged)
        write(updated)
        _catalogs.value = _catalogs.value + (target to updated)
        return strings.size
    }

    private fun readStrings(json: JSONObject): Map<String, String> {
        val result = linkedMapOf<String, String>()
        json.keys().forEach { name ->
            val key = toKey(name) ?: return@forEach
            val value = json.optString(name)
            if (value.isNotEmpty()) result[key] = value
        }
        return result
    }

    private class ParsedXmlStrings(
        val strings: Map<String, String>,
        val entries: Int,
        val unknownName: String?
    )

    private fun parseXmlStrings(xml: String): ParsedXmlStrings {
        val result = linkedMapOf<String, String>()
        var entries = 0
        var unknown: String? = null
        XML_STRING.findAll(xml).forEach { match ->
            entries++
            val name = XML_NAME_ATTR.find(match.groupValues[1])?.groupValues?.get(1)
                ?: return@forEach
            val key = toKey(name)
            if (key == null) {
                if (unknown == null) unknown = name
                return@forEach
            }
            val value = unescapeXml(match.groupValues[2])
            if (value.isNotEmpty()) result[key] = value
        }
        return ParsedXmlStrings(result, entries, unknown)
    }

    private fun readBundledCatalogs(): Map<String, TranslationCatalog> {
        val result = linkedMapOf<String, TranslationCatalog>()
        AppLocaleSync.bundledLocales
            .filter { it != "en" }
            .sorted()
            .forEach { tag ->
                val assetName = sanitizedFileName(tag)
                val strings = runCatching {
                    appContext.assets.open("bundled_translations/$assetName").bufferedReader().use { reader ->
                        val json = JSONObject(reader.readText())
                        readStrings(json.optJSONObject("strings") ?: JSONObject())
                    }
                }.getOrDefault(emptyMap())
                val bundledAuthors = AppLocaleSync.bundledAuthorsFor(tag)
                result[tag] = TranslationCatalog(
                    locale = tag,
                    displayName = nativeDisplayNameFor(tag).ifBlank { displayNameFor(tag) },
                    strings = strings,
                    author = formatAuthors(bundledAuthors),
                    lockedAuthors = bundledAuthors
                )
            }
        return result
    }

    private fun readCatalogs(): Map<String, TranslationCatalog> {
        if (!directory.exists()) return emptyMap()
        val result = linkedMapOf<String, TranslationCatalog>()
        directory.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.forEach { file ->
                runCatching {
                    val json = JSONObject(file.readText())
                    val locale = json.optString("locale").ifBlank { file.nameWithoutExtension }
                    if (!isValidLocaleTag(locale)) return@forEach
                    val name = json.optString("name").ifBlank { displayNameFor(locale) }
                    val stringsObject = json.optJSONObject("strings") ?: JSONObject()
                    val strings = linkedMapOf<String, String>()
                    stringsObject.keys().forEach { key -> strings[key] = stringsObject.optString(key) }
                    val persistedLocked = json.optJSONArray("lockedAuthors")?.let { array ->
                        List(array.length()) { index -> array.optString(index) }
                    }.orEmpty()
                    val rawAuthor = json.optString("author")
                    val allLocked = mergeAuthorLists(
                        AppLocaleSync.bundledAuthorsFor(locale),
                        persistedLocked + parseAuthors(rawAuthor)
                    )
                    val mergedAuthor = formatAuthors(allLocked)
                    result[locale] = TranslationCatalog(
                        locale = locale,
                        displayName = name,
                        strings = strings,
                        author = mergedAuthor,
                        notes = json.optString("notes"),
                        lockedAuthors = allLocked
                    )
                }
            }
        return result
    }

    private fun write(catalog: TranslationCatalog) {
        directory.mkdirs()
        val json = JSONObject()
        json.put("locale", catalog.locale)
        json.put("name", catalog.displayName)
        json.put("author", catalog.author)
        val locked = catalog.effectiveLockedAuthors
        if (locked.isNotEmpty()) {
            val lockedArray = JSONArray()
            locked.forEach { lockedArray.put(it) }
            json.put("lockedAuthors", lockedArray)
        }
        if (catalog.notes.isNotBlank()) json.put("notes", catalog.notes)
        json.put("version", 1)
        val strings = JSONObject()
        catalog.strings.forEach { (key, value) -> strings.put(key, value) }
        json.put("strings", strings)

        val target = fileFor(catalog.locale)
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeText(json.toString(2))
        if (target.exists()) target.delete()
        temp.renameTo(target)
    }

    private fun sanitizedFileName(locale: String): String =
        locale.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"

    private fun fileFor(locale: String): File =
        File(directory, sanitizedFileName(locale))

    companion object {

        const val NOTHING_TO_EXPORT = "NOTHING_TO_EXPORT"

        fun toKey(name: String): String? {
            if (name in BaseStrings.values) return name
            val normalized = normalizeName(name)
            keysByNormalizedForm[normalized]?.let { return it }
            if (normalized.startsWith("i18n")) {
                keysByNormalizedForm[normalized.removePrefix("i18n")]?.let { return it }
            }
            return null
        }

        private fun normalizeName(name: String): String =
            name.lowercase().filter { it.isLetterOrDigit() }

        private val keysByNormalizedForm: Map<String, String> by lazy {
            BaseStrings.values.keys.associateBy { normalizeName(it) }
        }

        val suggestedLocaleTags: List<String> = listOf(
            "id", "ms", "jv", "su", "zh-CN", "zh-TW", "ja", "ko",
            "es", "pt-BR", "fr", "de", "it", "nl", "ru", "pl", "tr",
            "uk", "ar", "fa", "ur", "hi", "bn", "th", "vi"
        )

        fun estimateMinutes(strings: Int, secondsPerString: Int = 25): Int =
            kotlin.math.ceil(strings * secondsPerString / 60.0).toInt()

        fun displayNameFor(tag: String): String {
            if (tag.isBlank()) return ""
            val locale = Locale.forLanguageTag(tag)
            val name = locale.getDisplayName(Locale.getDefault()).ifBlank { tag }
            return name.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
        }

        fun nativeDisplayNameFor(tag: String): String {
            if (tag.isBlank()) return ""
            val locale = Locale.forLanguageTag(tag)
            val name = locale.getDisplayName(locale).ifBlank { tag }
            return name.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(locale) else it.toString()
            }
        }

        fun isValidLocaleTag(tag: String): Boolean =
            tag.matches(Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*"))

        fun parseAuthors(raw: String): List<String> =
            raw.split(',', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.ROOT) }

        fun mergeAuthorLists(locked: List<String>, additions: List<String>): List<String> {
            val result = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            (locked + additions).forEach { raw ->
                val cleaned = raw.trim()
                if (cleaned.isNotEmpty()) {
                    val key = cleaned.lowercase(Locale.ROOT)
                    if (seen.add(key)) {
                        result += cleaned
                    }
                }
            }
            return result
        }

        fun formatAuthors(authors: List<String>): String =
            mergeAuthorLists(authors, emptyList()).joinToString(", ")

        fun mergeAuthors(locked: List<String>, additionsRaw: String): String =
            formatAuthors(mergeAuthorLists(locked, parseAuthors(additionsRaw)))

        fun appStringsFor(localeTag: String, catalogs: Map<String, TranslationCatalog>): AppStrings =
            AppStrings(catalogs[localeTag]?.strings.orEmpty(), localeTag)

        fun appStringsFor(
            context: Context,
            localeTag: String,
            catalogs: Map<String, TranslationCatalog>
        ): AppStrings {
            val rawTag = localeTag.trim()
            val canonical = if (rawTag.isEmpty()) "" else AppLocaleSync.canonicalTag(rawTag)
            val localized = if (
                canonical.isNotEmpty() &&
                canonical != "en" &&
                AppLocaleSync.isBundled(canonical)
            ) {
                AndroidStringBridge.localizedResources(context, canonical)
            } else {
                null
            }
            val overrides = catalogs[canonical]?.strings
                ?: catalogs[rawTag]?.strings
                ?: emptyMap()
            return AppStrings(
                overrides = overrides,
                localeTag = canonical,
                localizedResources = localized
            )
        }
        internal fun unescapeXml(value: String): String {
            val entitiesDecoded = value
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&amp;", "&")
            val stripped = if (
                entitiesDecoded.length >= 2 &&
                entitiesDecoded.startsWith("\"") &&
                entitiesDecoded.endsWith("\"")
            ) {
                entitiesDecoded.substring(1, entitiesDecoded.length - 1)
            } else {
                entitiesDecoded
            }
            val out = StringBuilder(stripped.length)
            var i = 0
            while (i < stripped.length) {
                val c = stripped[i]
                if (c == '\\' && i + 1 < stripped.length) {
                    when (val next = stripped[i + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        '\'' -> out.append('\'')
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        else -> {
                            out.append('\\')
                            out.append(next)
                        }
                    }
                    i += 2
                } else {
                    out.append(c)
                    i++
                }
            }
            return out.toString()
        }
    }

    private fun escapedKey(key: String): String =
        "i18n_" + key.replace('.', '_').replace('-', '_')

    private fun escapeXml(value: String): String = value
        .replace("\\", "\\\\")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "\\\"")
        .replace("'", "\\'")
        .replace("\n", "\\n")
        .replace("\t", "\\t")

    private fun stripHeaderComments(text: String): String =
        text.lineSequence()
            .filterNot { it.trimStart().startsWith("#") }
            .joinToString("\n")

    private fun extractJsonObject(text: String): JSONObject? {
        var searchFrom = 0
        while (true) {
            val start = text.indexOf('{', searchFrom)
            if (start < 0) return null
            val end = matchingBrace(text, start)
            if (end > start) {
                runCatching { JSONObject(text.substring(start, end + 1)) }
                    .getOrNull()
                    ?.let { return it }
            }
            searchFrom = start + 1
        }
    }

    private fun matchingBrace(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until text.length) {
            val char = text[index]
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
            } else {
                when (char) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return index
                    }
                }
            }
        }
        return -1
    }
}

private val XML_STRING = Regex(
    """<string\s+([^>]*?)>(.*?)</string>""",
    RegexOption.DOT_MATCHES_ALL
)

private val XML_NAME_ATTR = Regex("""name\s*=\s*"([^"]+)""")

private const val LOCALE_SCAN_CHARS = 4000

private val LOCALE_IN_FILE = listOf(
    Regex("""values-b\+([a-zA-Z]{2,3}(?:\+[a-zA-Z]{2,8})+)"""),
    Regex("""values-([a-zA-Z]{2,3}(?:-r[A-Z]{2})?)"""),
    Regex("""xml:lang\s*=\s*"([^"]+)"""),
    Regex("""(?i)"locale"\s*:\s*"([^"]+)"""),
    Regex("""(?i)\blocale\s*=\s*"([^"]+)"""),
    Regex("""\(([a-z]{2,3}(?:-[A-Za-z]{2,8})?)\)""")
)
