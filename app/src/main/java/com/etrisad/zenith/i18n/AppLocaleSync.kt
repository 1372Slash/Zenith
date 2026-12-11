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

    private const val PREFS = "app_locale_sync"
    private const val KEY_LAST_SYSTEM_TAG = "last_system_tag"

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

    fun isBundled(tag: String): Boolean {
        if (tag.isBlank()) return false
        val primary = primaryTag(tag)
        return bundledLocales.any { primaryTag(it) == primary }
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
        val locales = if (isBundled(tag)) {
            LocaleList.forLanguageTags(tag)
        } else {
            LocaleList.getEmptyLocaleList()
        }
        runCatching { manager.setApplicationLocales(locales) }
    }

    fun pendingSystemSelection(context: Context): String? {
        val tag = currentSystemTag(context) ?: return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_SYSTEM_TAG, null) == tag) return null
        prefs.edit().putString(KEY_LAST_SYSTEM_TAG, tag).apply()
        return tag.takeIf { isBundled(it) }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun localeManager(context: Context): LocaleManager? =
        context.getSystemService(LocaleManager::class.java)
}
