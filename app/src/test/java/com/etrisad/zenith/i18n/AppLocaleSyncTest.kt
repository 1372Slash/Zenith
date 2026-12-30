package com.etrisad.zenith.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLocaleSyncTest {

    private val sampleBundled = setOf("en", "id", "it", "pt-BR", "ru", "zh-CN")

    @Test
    fun parseCoverage_parsesValidEntriesAndClampsOutOfRange() {
        val parsed = AppLocaleSync.parseCoverage("en:100,id:83,it:83,pt-BR:3,ru:64,zh-CN:0,bad,extra:150,neg:-5")
        assertEquals(100, parsed["en"])
        assertEquals(83, parsed["id"])
        assertEquals(83, parsed["it"])
        assertEquals(3, parsed["pt-BR"])
        assertEquals(64, parsed["ru"])
        assertEquals(0, parsed["zh-CN"])
        assertEquals(100, parsed["extra"])
        assertEquals(0, parsed["neg"])
        assertEquals(8, parsed.size)
    }

    @Test
    fun canonicalBundledTag_matchesLegacyAndRegionalVariants() {
        assertEquals("id", AppLocaleSync.canonicalBundledTag("in", sampleBundled))
        assertEquals("id", AppLocaleSync.canonicalBundledTag("id-ID", sampleBundled))
        assertEquals("pt-BR", AppLocaleSync.canonicalBundledTag("pt_br", sampleBundled))
        assertEquals("zh-CN", AppLocaleSync.canonicalBundledTag("zh-Hans-CN", sampleBundled))
        assertEquals("en", AppLocaleSync.canonicalBundledTag("en-US", sampleBundled))
        assertNull(AppLocaleSync.canonicalBundledTag("ja", sampleBundled))
        assertNull(AppLocaleSync.canonicalBundledTag("", sampleBundled))
    }

    @Test
    fun canonicalTag_defaultsBlankToEnglishAndPreservesCustomLocales() {
        assertEquals("en", AppLocaleSync.canonicalTag(""))
        assertEquals("en", AppLocaleSync.canonicalTag("   "))
        assertEquals("id", AppLocaleSync.canonicalTag("in"))
        assertEquals("ja", AppLocaleSync.canonicalTag("ja"))
    }

    @Test
    fun buildConfigCoverage_containsEnglishAtFullCoverage() {
        assertTrue(AppLocaleSync.isBundled("en"))
        assertEquals(100, AppLocaleSync.bundledCoveragePercent("en"))
    }
}
