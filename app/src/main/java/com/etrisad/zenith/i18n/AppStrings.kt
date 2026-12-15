package com.etrisad.zenith.i18n

import android.content.res.Resources
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

class AppStrings(
    private val overrides: Map<String, String> = emptyMap(),
    val localeTag: String = "",
    private val localizedResources: Resources? = null
) {

    fun t(key: String, vararg args: Any): String {
        val template = overrides[key]?.takeIf { it.isNotBlank() }
            ?: localizedResources?.let { AndroidStringBridge.resolve(it, key) }
            ?: BaseStrings.values[key]
            ?: key
        if (args.isEmpty()) return template
        val locale = if (localeTag.isNotBlank()) Locale.forLanguageTag(localeTag) else Locale.getDefault()
        return try {
            String.format(locale, template, *args)
        } catch (_: Exception) {
            template
        }
    }

    fun overrideOf(key: String): String? = overrides[key]

    val overrideCount: Int get() = overrides.size
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings() }
