package com.etrisad.zenith.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationRepositoryKeyAndXmlTest {

    @Test
    fun toKey_resolvesCanonicalLegacyAndAndroidI18nXmlNames() {
        assertEquals(StringKey.Hub.categories, TranslationRepository.toKey("hub.categories"))
        assertEquals(StringKey.Hub.categories, TranslationRepository.toKey("hub_categories"))
        assertEquals(StringKey.Hub.categories, TranslationRepository.toKey("i18n_hub_categories"))
        assertEquals(
            StringKey.Language.saveString,
            TranslationRepository.toKey("i18n_language_save_string")
        )
        assertEquals(
            StringKey.Overlay.incentiveLockBody,
            TranslationRepository.toKey("i18n_overlay_incentive_lock_body")
        )
        assertNull(TranslationRepository.toKey("onboarding_next"))
        assertNull(TranslationRepository.toKey("unknown_key"))
    }

    @Test
    fun unescapeXml_decodesEntitiesNewlinesQuotesAndOuterQuotes() {
        assertEquals(
            "Ora d'Inizio Giornata",
            TranslationRepository.unescapeXml("Ora d\\'Inizio Giornata")
        )
        assertEquals(
            "Line 1\nLine 2 & \"quoted\" <ok>",
            TranslationRepository.unescapeXml("Line 1\\nLine 2 &amp; \\\"quoted\\\" &lt;ok&gt;")
        )
        assertEquals(
            "Trimmed outer quotes",
            TranslationRepository.unescapeXml("\"Trimmed outer quotes\"")
        )
        assertEquals(
            "Backslash \\n literal",
            TranslationRepository.unescapeXml("Backslash \\\\n literal")
        )
    }

    @Test
    fun mergeAuthors_locksPreviousAuthorsAndOnlyAppendsNewUniqueNames() {
        val locked = listOf("lidnessmu", "DarkPulseDev", "IronicBoy")
        assertEquals(
            "lidnessmu, DarkPulseDev, IronicBoy",
            TranslationRepository.mergeAuthors(locked, "")
        )
        assertEquals(
            "lidnessmu, DarkPulseDev, IronicBoy, Alex",
            TranslationRepository.mergeAuthors(locked, "Alex")
        )
        assertEquals(
            "lidnessmu, DarkPulseDev, IronicBoy, Alex, Maria",
            TranslationRepository.mergeAuthors(locked, "darkpulsedev, Alex; Maria")
        )
    }

    @Test
    fun catalogEffectiveLockedAuthors_preservesExistingAndLockedAuthors() {
        val catalog = TranslationCatalog(
            locale = "it",
            displayName = "Italiano",
            author = "DZAladan, Marco",
            lockedAuthors = listOf("DZAladan")
        )
        assertEquals(listOf("DZAladan", "Marco"), catalog.effectiveLockedAuthors)
    }

    @Test
    fun bundledAuthorsFor_returnsExpectedCreditsIncludingLegacyAlias() {
        assertEquals(listOf("1372Slash"), AppLocaleSync.bundledAuthorsFor("en"))
        assertEquals(listOf("1372Slash"), AppLocaleSync.bundledAuthorsFor("in"))
        assertEquals(listOf("DZAladan"), AppLocaleSync.bundledAuthorsFor("it"))
        assertEquals(
            listOf("lidnessmu", "DarkPulseDev", "IronicBoy"),
            AppLocaleSync.bundledAuthorsFor("ru")
        )
        assertEquals(listOf("João Vitor"), AppLocaleSync.bundledAuthorsFor("pt-BR"))
        assertEquals(listOf("federation132"), AppLocaleSync.bundledAuthorsFor("zh-CN"))
    }
}
