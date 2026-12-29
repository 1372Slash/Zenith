package com.etrisad.zenith.data.website

import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.AppCategoryDefaults
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteRepositoryBrowserTest {

    @After
    fun tearDown() {
        WebsiteRepository.clearBrowserCache()
    }

    @Test
    fun `waterfox package variants are recognized as known browsers`() {
        val waterfoxPackages = listOf(
            "net.waterfox.android.release",
            "net.waterfox.android",
            "net.waterfox.android.debug",
            "net.waterfox.android.fenix",
            "net.waterfox.android.firefox_beta",
            "net.waterfox.android.beta",
            "net.waterfox.android.nightly",
        )

        for (pkg in waterfoxPackages) {
            assertTrue("Expected $pkg to be recognized as a browser", WebsiteRepository.isKnownBrowser(pkg))
        }

        assertTrue("net.waterfox.android.release" in WebsiteRepository.KNOWN_BROWSERS)
        assertTrue("net.waterfox.android" in WebsiteRepository.KNOWN_BROWSERS)
        assertTrue("net.waterfox.android.release" in URL_BAR_ID_LIST)
        assertTrue("net.waterfox.android.release" in NEW_TAB_BUTTON_ID_LIST)
        assertEquals(AppCategory.UTILITIES, AppCategoryDefaults.forPackage("net.waterfox.android.release"))
    }

    @Test
    fun `existing browsers remain recognized and non-browsers are rejected`() {
        val knownBrowsers = listOf(
            "app.vanadium.browser",
            "com.duckduckgo.mobile.android",
            "org.mozilla.firefox",
            "org.mozilla.fenix",
            "org.mozilla.fennec_fdroid",
            "org.ironfoxoss.ironfox",
            "io.github.forkmaintainers.iceraven",
            "com.android.chrome",
            "com.brave.browser",
            "org.cromite.cromite",
        )
        for (pkg in knownBrowsers) {
            assertTrue("Expected $pkg to be recognized as a browser", WebsiteRepository.isKnownBrowser(pkg))
        }

        val nonBrowsers = listOf(
            "com.etrisad.zenith",
            "com.whatsapp",
            "com.instagram.android",
            "com.android.settings",
            "net.mullvad.mullvadvpn",
            "com.samsung.android.app.cocktailbarservice",
            "com.trivia.quiz",
        )
        for (pkg in nonBrowsers) {
            assertFalse("Expected $pkg NOT to be recognized as a browser", WebsiteRepository.isKnownBrowser(pkg))
        }
    }

    @Test
    fun `dynamically detected browser packages are honored and cleared properly`() {
        val customBrowser = "org.example.customgecko"
        assertFalse(WebsiteRepository.isKnownBrowser(customBrowser))

        WebsiteRepository.registerDetectedBrowserForTest(customBrowser)
        assertTrue(WebsiteRepository.isKnownBrowser(customBrowser))

        WebsiteRepository.clearBrowserCache(customBrowser)
        assertFalse(WebsiteRepository.isKnownBrowser(customBrowser))
    }

    @Test
    fun `filterUrlFromText parses Waterfox Compose Origin content descriptions and full domains`() {
        assertEquals(
            "youtube.com/watch?v=dQw4w9WgXcQ",
            WebsiteRepository.filterUrlFromText(" youtube.com/watch?v=dQw4w9WgXcQ. Search or enter address")
        )
        assertEquals(
            "https://www.youtube.com/shorts/abc123",
            WebsiteRepository.filterUrlFromText(" https://www.youtube.com/shorts/abc123. Search or enter address")
        )
        assertEquals(
            "x.com/home",
            WebsiteRepository.filterUrlFromText(" x.com/home. Search or enter address")
        )
        assertEquals(
            "x.com",
            WebsiteRepository.filterUrlFromText(" x.com. Search or enter address")
        )
        assertEquals(
            "fb.com",
            WebsiteRepository.filterUrlFromText(" fb.com. Search or enter address")
        )
        assertEquals(
            "t.co/xyz",
            WebsiteRepository.filterUrlFromText(" t.co/xyz. Search or enter address")
        )
        assertEquals(
            "old.reddit.com/r/grapheneos",
            WebsiteRepository.filterUrlFromText(" old.reddit.com/r/grapheneos. Search or enter address")
        )
        assertEquals(
            "en.wikipedia.org/wiki/Waterfox",
            WebsiteRepository.filterUrlFromText(" en.wikipedia.org/wiki/Waterfox. Search or enter address")
        )
        assertEquals(
            "bbc.co.uk/news",
            WebsiteRepository.filterUrlFromText(" bbc.co.uk/news. Search or enter address")
        )
        assertEquals(
            "github.com/1372Slash/Zenith",
            WebsiteRepository.filterUrlFromText(" Cached | github.com/1372Slash/Zenith. Search or enter address")
        )
        assertEquals(
            "youtube.com/@veritasium",
            WebsiteRepository.filterUrlFromText(" youtube.com/@veritasium. Search or enter address")
        )
    }

    @Test
    fun `filterUrlFromText ignores non-url hints internal pages emails and bare ip addresses`() {
        assertNull(WebsiteRepository.filterUrlFromText("Search or enter address"))
        assertNull(WebsiteRepository.filterUrlFromText("about:blank"))
        assertNull(WebsiteRepository.filterUrlFromText("about:home"))
        assertNull(WebsiteRepository.filterUrlFromText("chrome://newtab"))
        assertNull(WebsiteRepository.filterUrlFromText("moz-extension://1234-abcd/popup.html"))
        assertNull(WebsiteRepository.filterUrlFromText("file:///storage/emulated/0/index.html"))
        assertNull(WebsiteRepository.filterUrlFromText("user@example.com"))
        assertNull(WebsiteRepository.filterUrlFromText("1.1.1.1"))
        assertNull(WebsiteRepository.filterUrlFromText("Dr. Smith at 9 a.m."))
        assertNull(WebsiteRepository.filterUrlFromText("bbc.co.123"))
    }

    @Test
    fun `waterfox new tab button mapping supports both xml ids and compose tab counter`() {
        val info = NEW_TAB_BUTTON_ID_LIST["net.waterfox.android.release"]
        assertNotNull(info)
        assertEquals("net.waterfox.android.release:id/tabs_tray", info!!.tabSwitcherId)
        assertEquals("net.waterfox.android.release:id/new_tab_button", info.newTabButtonId)
        assertEquals("ADDRESSBAR_TABS_COUNTER", info.composeTabSwitcherTag)
        assertTrue(info.fallbackContentDescriptions.contains("New tab"))
    }
}
