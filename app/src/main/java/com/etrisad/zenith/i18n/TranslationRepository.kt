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
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class TranslationCatalog(
    val locale: String,
    val displayName: String,
    val strings: Map<String, String> = emptyMap(),
    val author: String = "",
    val notes: String = ""
) {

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

    init {
        scope.launch {
            seedBundledCatalogs()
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

    fun displayNameOf(locale: String): String = displayNameFor(locale)

    suspend fun ensureCatalog(locale: String): TranslationCatalog? =
        withContext(Dispatchers.IO) {
            val tag = locale.trim()
            if (tag.isEmpty()) return@withContext null
            _catalogs.value[tag]?.let { return@withContext it }
            val created = TranslationCatalog(tag, displayNameFor(tag))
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
            val tag = locale.trim()
            require(isValidLocaleTag(tag)) { "Invalid locale tag" }
            require(name.isNotBlank()) { "Missing language name" }
            require(author.isNotBlank()) { "Missing translator name" }
            require(_catalogs.value[tag]?.hasMetadata != true) { "Language already added" }
            val created = TranslationCatalog(
                locale = tag,
                displayName = name.trim(),
                author = author.trim(),
                notes = notes.trim(),
                strings = _catalogs.value[tag]?.strings.orEmpty()
            )
            write(created)
            _catalogs.value = _catalogs.value + (tag to created)
            created
        }
    }

    suspend fun updateMetadata(locale: String, name: String, author: String, notes: String) =
        withContext(Dispatchers.IO) {
            val current = _catalogs.value[locale] ?: return@withContext
            val updated = current.copy(
                displayName = name.trim().ifBlank { current.displayName },
                author = author.trim(),
                notes = notes.trim()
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
            val locale = json.optString("locale").trim()
            require(locale.isNotEmpty()) { "Missing locale" }
            require(isValidLocaleTag(locale)) { "Invalid locale tag" }
            val name = json.optString("name").ifBlank { displayNameFor(locale) }
            val strings = readStrings(json.optJSONObject("strings") ?: json)
            require(strings.isNotEmpty()) { "No known strings in file" }
            val existing = _catalogs.value[locale]
            val merged = (existing?.strings ?: emptyMap()) + strings
            val updated = TranslationCatalog(
                locale = locale,
                displayName = name,
                strings = merged,
                author = json.optString("author").ifBlank { existing?.author.orEmpty() },
                notes = json.optString("notes").ifBlank { existing?.notes.orEmpty() }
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
        val catalog = _catalogs.value[locale] ?: error("Unknown language")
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
        languages.keys().forEach { tag ->
            if (!isValidLocaleTag(tag)) return@forEach
            val entry = languages.optJSONObject(tag) ?: return@forEach
            val name = entry.optString("name").ifBlank { displayNameFor(tag) }
            val strings = readStrings(entry.optJSONObject("strings") ?: JSONObject())
            if (strings.isEmpty()) return@forEach
            val merged = (_catalogs.value[tag]?.strings ?: emptyMap()) + strings
            val updated = TranslationCatalog(
                locale = tag,
                displayName = name,
                strings = merged,
                author = entry.optString("author").ifBlank {
                    _catalogs.value[tag]?.author.orEmpty()
                },
                notes = entry.optString("notes").ifBlank {
                    _catalogs.value[tag]?.notes.orEmpty()
                }
            )
            write(updated)
            _catalogs.value = _catalogs.value + (tag to updated)
            total += strings.size
        }
        return total
    }

    private fun mergeInto(locale: String, strings: Map<String, String>): Int {
        if (strings.isEmpty()) return 0
        val current = _catalogs.value[locale] ?: TranslationCatalog(locale, displayNameFor(locale))
        val merged = current.strings + strings
        val updated = current.copy(strings = merged)
        write(updated)
        _catalogs.value = _catalogs.value + (locale to updated)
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
                    result[locale] = TranslationCatalog(
                        locale = locale,
                        displayName = name,
                        strings = strings,
                        author = json.optString("author"),
                        notes = json.optString("notes")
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

    private fun fileFor(locale: String): File =
        File(directory, locale.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    companion object {

        const val NOTHING_TO_EXPORT = "NOTHING_TO_EXPORT"

        fun toKey(name: String): String? {
            if (name in BaseStrings.values) return name
            return keysByNormalizedForm[normalizeName(name)]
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

        fun isValidLocaleTag(tag: String): Boolean =
            tag.matches(Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*"))

        fun appStringsFor(localeTag: String, catalogs: Map<String, TranslationCatalog>): AppStrings =
            AppStrings(catalogs[localeTag]?.strings.orEmpty(), localeTag)

        fun appStringsFor(
            context: Context,
            localeTag: String,
            catalogs: Map<String, TranslationCatalog>
        ): AppStrings {
            val tag = localeTag.trim()
            val localized = if (tag.isNotEmpty() && AppLocaleSync.isBundled(tag)) {
                AndroidStringBridge.localizedResources(context, tag)
            } else {
                null
            }
            return AppStrings(
                overrides = catalogs[tag]?.strings.orEmpty(),
                localeTag = tag,
                localizedResources = localized
            )
        }
    }

    private fun escapedKey(key: String): String = key.replace('.', '_').replace('-', '_')

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "\\'")

    private fun unescapeXml(value: String): String = value
        .replace("\\'", "'")
        .replace("\\\"", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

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
