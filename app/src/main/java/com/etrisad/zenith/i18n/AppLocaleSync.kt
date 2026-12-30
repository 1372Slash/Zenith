package com.etrisad.zenith.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import com.etrisad.zenith.BuildConfig
import java.util.Locale

object AppLocaleSync {

    val bundledLocales: Set<String> =
        BuildConfig.BUNDLED_LOCALES.split(",").filter { it.isNotBlank() }.toSet()

    val bundledCoverage: Map<String, Int> =
        parseCoverage(BuildConfig.BUNDLED_LOCALE_COVERAGE)

    val bundledAuthors: Map<String, List<String>> = mapOf(
        "en" to listOf("1372Slash"),
        "id" to listOf("1372Slash"),
        "it" to listOf("DZAladan"),
        "ru" to listOf("lidnessmu", "DarkPulseDev", "IronicBoy"),
        "pt-BR" to listOf("João Vitor"),
        "zh-CN" to listOf("federation132")
    )

    private const val PREFS = "app_locale_sync"
    private const val KEY_LAST_SYSTEM_TAG = "last_system_tag"

    internal fun parseCoverage(raw: String): Map<String, Int> =
        raw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val tag = parts[0].trim()
                    val pct = parts[1].trim().toIntOrNull()?.coerceIn(0, 100)
                    if (tag.isNotEmpty() && pct != null) tag to pct else null
                } else {
                    null
                }
            }
            .toMap()

    private fun primaryTag(tag: String): String {
        val primary = tag.trim().lowercase(Locale.ROOT)
            .substringBefore('-')
            .substringBefore('_')
        return when (primary) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            else -> primary
        }
    }

    internal fun canonicalBundledTag(
        tag: String,
        supported: Set<String> = bundledLocales
    ): String? {
        val trimmed = tag.trim()
        if (trimmed.isEmpty()) return null
        supported.firstOrNull { it.equals(trimmed, ignoreCase = true) }?.let { return it }
        val normalized = trimmed.replace('_', '-')
        supported.firstOrNull { it.equals(normalized, ignoreCase = true) }?.let { return it }
        val primary = primaryTag(normalized)
        return supported.firstOrNull { primaryTag(it) == primary }
    }

    fun canonicalTag(tag: String): String {
        val trimmed = tag.trim()
        if (trimmed.isEmpty()) return "en"
        return canonicalBundledTag(trimmed) ?: trimmed
    }

    fun isBundled(tag: String): Boolean = canonicalBundledTag(tag) != null

    fun bundledCoveragePercent(tag: String): Int {
        val canonical = canonicalBundledTag(tag) ?: return 0
        return bundledCoverage[canonical] ?: if (canonical == "en") 100 else 0
    }

    fun bundledAuthorsFor(tag: String): List<String> {
        val canonical = canonicalBundledTag(tag) ?: return emptyList()
        return bundledAuthors[canonical].orEmpty()
    }

    fun currentSystemTag(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = localeManager(context)?.applicationLocales ?: return null
        if (locales.isEmpty) return null
        return locales[0].toLanguageTag()
    }

    fun applyToSystem(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = localeManager(context) ?: return
        val canonical = canonicalTag(tag)
        val locales = if (isBundled(canonical)) {
            LocaleList.forLanguageTags(canonical)
        } else {
            LocaleList.getEmptyLocaleList()
        }
        val targetSystemTag = if (!locales.isEmpty) locales[0].toLanguageTag() else null
        val currentTag = currentSystemTag(context)

        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (targetSystemTag != null) {
            editor.putString(KEY_LAST_SYSTEM_TAG, targetSystemTag)
        } else {
            editor.remove(KEY_LAST_SYSTEM_TAG)
        }
        editor.commit()

        if (currentTag == targetSystemTag) return
        runCatching { manager.setApplicationLocales(locales) }
    }

    fun pendingSystemSelection(context: Context): String? {
        val tag = currentSystemTag(context) ?: return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_SYSTEM_TAG, null) == tag) return null
        prefs.edit().putString(KEY_LAST_SYSTEM_TAG, tag).apply()
        return canonicalBundledTag(tag)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun localeManager(context: Context): LocaleManager? =
        context.getSystemService(LocaleManager::class.java)
}
