package com.etrisad.zenith.i18n

import android.content.Context

object AppStringsHolder {

    @Volatile
    var current: AppStrings = AppStrings()
        private set

    fun update(localeTag: String, catalogs: Map<String, TranslationCatalog>) {
        current = TranslationRepository.appStringsFor(localeTag, catalogs)
    }

    fun update(context: Context, localeTag: String, catalogs: Map<String, TranslationCatalog>) {
        current = TranslationRepository.appStringsFor(context, localeTag, catalogs)
    }
}
