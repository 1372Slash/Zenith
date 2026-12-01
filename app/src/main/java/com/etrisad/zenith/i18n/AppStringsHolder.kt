package com.etrisad.zenith.i18n

object AppStringsHolder {

    @Volatile
    var current: AppStrings = AppStrings()
        private set

    fun update(localeTag: String, catalogs: Map<String, TranslationCatalog>) {
        current = TranslationRepository.appStringsFor(localeTag, catalogs)
    }
}
