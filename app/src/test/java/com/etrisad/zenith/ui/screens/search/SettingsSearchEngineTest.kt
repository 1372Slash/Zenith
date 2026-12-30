package com.etrisad.zenith.ui.screens.search

import com.etrisad.zenith.i18n.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchEngineTest {

    private val catalog = SettingsSearchCatalog.build(
        strings = AppStrings(),
        includeDeveloper = true
    )

    @Test
    fun `standard keyword search matches issue 144 examples`() {
        val gatewayResults = SettingsSearchEngine.search("gateway", catalog)
        assertTrue(gatewayResults.isNotEmpty())
        assertEquals("mindful_gateway", gatewayResults.first().item.id)

        val blockResults = SettingsSearchEngine.search("block", catalog)
        assertTrue(blockResults.size >= 3)
        assertTrue(blockResults.any { it.item.id == "blocking_mode" })
        assertTrue(blockResults.any { it.item.id == "website_blocking" })
    }

    @Test
    fun `describing feature queries in English match expected features without AI`() {
        val reels = SettingsSearchEngine.search("stop endless scrolling on tiktok and reels", catalog)
        assertEquals("reels_shield", reels.firstOrNull()?.item?.id)

        val tamper = SettingsSearchEngine.search("prevent me from uninstalling zenith", catalog)
        assertEquals("tamper_protection", tamper.firstOrNull()?.item?.id)

        val audio = SettingsSearchEngine.search("pause music when app gets blocked", catalog)
        assertEquals("pause_media", audio.firstOrNull()?.item?.id)

        val pausePoint = SettingsSearchEngine.search("make me breathe or solve math before opening an app", catalog)
        assertEquals("pause_point", pausePoint.firstOrNull()?.item?.id)

        val eyeCare = SettingsSearchEngine.search("remind me to rest my eyes every 20 minutes", catalog)
        assertEquals("eye_care", eyeCare.firstOrNull()?.item?.id)

        val redirect = SettingsSearchEngine.search("open a productive app instead of distracting one", catalog)
        assertEquals("redirect_shield", redirect.firstOrNull()?.item?.id)

        val backup = SettingsSearchEngine.search("save backup of my data for a new phone", catalog)
        assertEquals("backup_restore", backup.firstOrNull()?.item?.id)
    }

    @Test
    fun `describing feature queries in Indonesian match expected features without AI`() {
        val tamper = SettingsSearchEngine.search("cegah hapus aplikasi zenith", catalog)
        assertEquals("tamper_protection", tamper.firstOrNull()?.item?.id)

        val audio = SettingsSearchEngine.search("matikan musik saat aplikasi diblokir", catalog)
        assertEquals("pause_media", audio.firstOrNull()?.item?.id)

        val reels = SettingsSearchEngine.search("batasi reels dan video pendek", catalog)
        assertEquals("reels_shield", reels.firstOrNull()?.item?.id)

        val language = SettingsSearchEngine.search("ganti bahasa aplikasi", catalog)
        assertEquals("language_settings", language.firstOrNull()?.item?.id)
    }

    @Test
    fun `fuzzy search tolerates minor typos`() {
        val pomodoro = SettingsSearchEngine.search("pomodro", catalog)
        assertEquals("pomodoro", pomodoro.firstOrNull()?.item?.id)

        val gateway = SettingsSearchEngine.search("gatway", catalog)
        assertEquals("mindful_gateway", gateway.firstOrNull()?.item?.id)

        val bedtime = SettingsSearchEngine.search("bedtme", catalog)
        assertEquals("bedtime", bedtime.firstOrNull()?.item?.id)
    }

    @Test
    fun `developer items are hidden unless developer mode is enabled`() {
        val hidden = SettingsSearchEngine.search("database records", catalog, includeDeveloper = false)
        assertFalse(hidden.any { it.item.id == "database_debug" })

        val visible = SettingsSearchEngine.search("database records", catalog, includeDeveloper = true)
        assertEquals("database_debug", visible.firstOrNull()?.item?.id)
    }

    @Test
    fun `search catalog reflects split settings categories and pomodoro count up`() {
        assertTrue(catalog.any { it.section == SearchSection.PROTECTION && it.id == "mindful_gateway" })
        assertTrue(catalog.any { it.section == SearchSection.FOCUS_TRACKING && it.id == "pomodoro" })
        assertTrue(catalog.any { it.section == SearchSection.NOTIFICATIONS_OVERLAYS && it.id == "session_usage_overlay" })
        assertFalse(catalog.any { it.breadcrumb.startsWith("Features ›") })

        val countUp = SettingsSearchEngine.search("count up stopwatch", catalog)
        assertEquals("pomodoro", countUp.firstOrNull()?.item?.id)
    }

    @Test
    fun `blank and gibberish queries return empty results`() {
        assertTrue(SettingsSearchEngine.search("", catalog).isEmpty())
        assertTrue(SettingsSearchEngine.search("   ", catalog).isEmpty())
        assertTrue(SettingsSearchEngine.search("zzzzqqqxxx", catalog).isEmpty())
    }
}
