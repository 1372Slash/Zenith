package com.etrisad.zenith.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteUrlTrackerTest {

    private class FakeUrlNode(
        override val viewIdResourceName: String? = null,
        override val className: String? = "android.view.View",
        override val text: String? = null,
        override val contentDescription: String? = null,
        private val children: List<FakeUrlNode> = emptyList(),
        private val xmlViewIdLookup: Map<String, List<FakeUrlNode>> = emptyMap(),
    ) : UrlNode {
        var recycleCount: Int = 0
            private set

        val spawnedCopies = mutableListOf<FakeUrlNode>()

        override val childCount: Int get() = children.size

        override fun getChild(index: Int): UrlNode? {
            val child = children.getOrNull(index) ?: return null
            return child.spawnCopy()
        }

        override fun findByViewId(viewId: String): List<UrlNode> {
            return xmlViewIdLookup[viewId]?.map { it.spawnCopy() } ?: emptyList()
        }

        override fun recycle() {
            recycleCount++
        }

        private fun spawnCopy(): FakeUrlNode {
            val copy = FakeUrlNode(
                viewIdResourceName = viewIdResourceName,
                className = className,
                text = text,
                contentDescription = contentDescription,
                children = children,
                xmlViewIdLookup = xmlViewIdLookup,
            )
            spawnedCopies += copy
            return copy
        }

        fun assertAllSpawnedRecycledOnce() {
            for (copy in spawnedCopies) {
                assertEquals(
                    "Node ${copy.viewIdResourceName ?: copy.className} should be recycled exactly once",
                    1,
                    copy.recycleCount
                )
                copy.assertAllSpawnedRecycledOnce()
            }
            for (child in children) {
                child.assertAllSpawnedRecycledOnce()
            }
            for (list in xmlViewIdLookup.values) {
                for (item in list) {
                    item.assertAllSpawnedRecycledOnce()
                }
            }
        }
    }

    @Test
    fun `getUrlBarViewIds includes both Compose tags and XML ids for Waterfox and Gecko browsers`() {
        val geckoPackages = listOf(
            "net.waterfox.android.release",
            "net.waterfox.android",
            "net.waterfox.android.nightly",
            "org.mozilla.firefox",
            "org.mozilla.fenix",
            "org.mozilla.fennec_fdroid",
            "org.ironfoxoss.ironfox",
            "io.github.forkmaintainers.iceraven",
        )

        for (pkg in geckoPackages) {
            val ids = WebsiteUrlTracker.getUrlBarViewIds(pkg)
            assertEquals("Expected ADDRESSBAR_URL_BOX first for $pkg", "ADDRESSBAR_URL_BOX", ids.first())
            assertTrue("Missing ADDRESSBAR_URL for $pkg", "ADDRESSBAR_URL" in ids)
            assertTrue("Missing MINIMAL_ADDRESS_BAR for $pkg", "MINIMAL_ADDRESS_BAR" in ids)
            assertTrue("Missing ADDRESSBAR_SEARCH_BOX for $pkg", "ADDRESSBAR_SEARCH_BOX" in ids)
            assertTrue(
                "Missing mozac_browser_toolbar_url_view for $pkg",
                "$pkg:id/mozac_browser_toolbar_url_view" in ids
            )
            assertTrue(
                "Missing mozac_browser_toolbar_edit_url_view for $pkg",
                "$pkg:id/mozac_browser_toolbar_edit_url_view" in ids
            )
            assertTrue("Missing url_bar_title for $pkg", "$pkg:id/url_bar_title" in ids)
            assertTrue("Missing toolbar_edit_text for $pkg", "$pkg:id/toolbar_edit_text" in ids)
        }
    }

    @Test
    fun `getUrlBarViewIds preserves browser-specific secondary ids for non-Gecko browsers`() {
        val ddgIds = WebsiteUrlTracker.getUrlBarViewIds("com.duckduckgo.mobile.android")
        assertEquals("com.duckduckgo.mobile.android:id/omniboxTextInput", ddgIds.first())
        assertTrue("com.duckduckgo.mobile.android:id/search_edit_text" in ddgIds)
        assertTrue("com.duckduckgo.mobile.android:id/omnibox_text" in ddgIds)

        val samsungIds = WebsiteUrlTracker.getUrlBarViewIds("com.sec.android.app.sbrowser")
        assertEquals("com.sec.android.app.sbrowser:id/url_bar", samsungIds.first())
        assertTrue("com.sec.android.app.sbrowser:id/location_bar_edit_text" in samsungIds)

        val vanadiumIds = WebsiteUrlTracker.getUrlBarViewIds("app.vanadium.browser")
        assertEquals("app.vanadium.browser:id/url_bar", vanadiumIds.first())
    }

    @Test
    fun `findUrlByViewIds extracts Waterfox Compose ADDRESSBAR_URL_BOX via resourceName scan and skips WebView content`() {
        val webViewWithMisleadingLink = FakeUrlNode(
            className = "android.webkit.WebView",
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "ADDRESSBAR_URL_BOX",
                    className = "android.widget.TextView",
                    text = "ads.tracker.example"
                ),
                FakeUrlNode(
                    className = "android.widget.TextView",
                    text = "https://other.example.org"
                ),
            ),
        )
        val composeToolbar = FakeUrlNode(
            className = "androidx.compose.ui.platform.ComposeView",
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "ADDRESSBAR_URL_BOX",
                    className = "android.widget.Button",
                    text = null,
                    contentDescription = " x.com/home. Search or enter address",
                ),
            ),
        )
        val root = FakeUrlNode(
            className = "androidx.coordinatorlayout.widget.CoordinatorLayout",
            children = listOf(webViewWithMisleadingLink, composeToolbar),
            xmlViewIdLookup = emptyMap(),
        )

        var captured: WebsiteUrlTracker.Companion.ExtractedUrl? = null
        val domain = WebsiteUrlTracker.findUrlByViewIds(
            rootNode = root,
            packageName = "net.waterfox.android.release",
            onExtracted = { captured = it },
        )

        assertEquals("x.com", domain)
        assertNotNull(captured)
        assertEquals("x.com/home", captured!!.siteIdentifier)
        assertEquals("Root node must not be recycled by helper", 0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlByViewIds extracts Waterfox Compose MinimalDisplayToolbar domain`() {
        val root = FakeUrlNode(
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "MINIMAL_ADDRESS_BAR",
                    className = "android.view.View",
                    text = null,
                    contentDescription = " old.reddit.com/r/grapheneos. Search or enter address",
                ),
            ),
        )

        var captured: WebsiteUrlTracker.Companion.ExtractedUrl? = null
        val domain = WebsiteUrlTracker.findUrlByViewIds(
            rootNode = root,
            packageName = "net.waterfox.android.release",
            onExtracted = { captured = it },
        )

        assertEquals("old.reddit.com", domain)
        assertEquals("old.reddit.com/r", captured?.siteIdentifier)
        assertEquals(0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlByViewIds extracts Waterfox XML mozac_browser_toolbar_url_view domain`() {
        val urlNode = FakeUrlNode(
            viewIdResourceName = "net.waterfox.android.release:id/mozac_browser_toolbar_url_view",
            className = "android.widget.TextView",
            text = "https://www.youtube.com/shorts/abc123",
        )
        val root = FakeUrlNode(
            xmlViewIdLookup = mapOf(
                "net.waterfox.android.release:id/mozac_browser_toolbar_url_view" to listOf(urlNode),
            ),
        )

        var captured: WebsiteUrlTracker.Companion.ExtractedUrl? = null
        val domain = WebsiteUrlTracker.findUrlByViewIds(
            rootNode = root,
            packageName = "net.waterfox.android.release",
            onExtracted = { captured = it },
        )

        assertEquals("youtube.com", domain)
        assertEquals("youtube.com/shorts", captured?.siteIdentifier)
        assertEquals(0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlByViewIds extracts URL from child node inside ADDRESSBAR_URL_BOX container`() {
        val root = FakeUrlNode(
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "ADDRESSBAR_URL_BOX",
                    className = "android.view.View",
                    text = null,
                    contentDescription = null,
                    children = listOf(
                        FakeUrlNode(
                            viewIdResourceName = "ADDRESSBAR_URL",
                            className = "android.widget.TextView",
                            text = "en.wikipedia.org/wiki/Waterfox",
                        ),
                    ),
                ),
            ),
        )

        val domain = WebsiteUrlTracker.findUrlByViewIds(root, "net.waterfox.android.release")

        assertEquals("en.wikipedia.org", domain)
        assertEquals(0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlByViewIds returns null on Waterfox homepage hint`() {
        val root = FakeUrlNode(
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "ADDRESSBAR_URL_BOX",
                    className = "android.widget.Button",
                    text = null,
                    contentDescription = "Search or enter address",
                ),
            ),
        )

        assertNull(WebsiteUrlTracker.findUrlByViewIds(root, "net.waterfox.android.release"))
        assertEquals(0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlNode matches uppercase Compose ADDRESSBAR_URL_BOX case-insensitively`() {
        val root = FakeUrlNode(
            children = listOf(
                FakeUrlNode(
                    viewIdResourceName = "ADDRESSBAR_URL_BOX",
                    className = "android.widget.Button",
                    text = null,
                    contentDescription = " bbc.co.uk/news. Search or enter address",
                ),
            ),
        )

        val domain = WebsiteUrlTracker.findUrlNode(root)
        assertEquals("bbc.co.uk", domain)
        assertEquals(0, root.recycleCount)
        root.assertAllSpawnedRecycledOnce()
    }

    @Test
    fun `findUrlNodeQuick does not recycle root when root itself matches`() {
        val root = FakeUrlNode(
            className = "android.widget.EditText",
            text = "https://github.com/1372Slash/Zenith",
        )

        val domain = WebsiteUrlTracker.findUrlNodeQuick(root)
        assertEquals("github.com", domain)
        assertEquals(0, root.recycleCount)
    }

    @Test
    fun `extractUrlDomainWithIdentifier rejects internal pages and emails while extracting valid URLs`() {
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("about:blank"))
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("about:home"))
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("moz-extension://uuid/popup.html"))
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("chrome://settings"))
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("file:///sdcard/page.html"))
        assertNull(WebsiteUrlTracker.extractUrlDomainWithIdentifier("user@example.com"))

        val yt = WebsiteUrlTracker.extractUrlDomainWithIdentifier("https://www.youtube.com/shorts/xyz")
        assertNotNull(yt)
        assertEquals("youtube.com", yt!!.domain)
        assertEquals("youtube.com/shorts", yt.siteIdentifier)

        val ytChannel = WebsiteUrlTracker.extractUrlDomainWithIdentifier("youtube.com/@veritasium")
        assertNotNull(ytChannel)
        assertEquals("youtube.com", ytChannel!!.domain)
        assertEquals("youtube.com/@veritasium", ytChannel.siteIdentifier)

        val shortDomain = WebsiteUrlTracker.extractUrlDomainWithIdentifier(" x.com. Search or enter address")
        assertNotNull(shortDomain)
        assertEquals("x.com", shortDomain!!.domain)
        assertEquals("x.com", shortDomain.siteIdentifier)
    }

    @Test
    fun `isUrlBarViewId matches Waterfox Compose and XML ids and rejects unrelated ids`() {
        val pkg = "net.waterfox.android.release"
        assertTrue(WebsiteUrlTracker.isUrlBarViewId("ADDRESSBAR_URL_BOX", pkg))
        assertTrue(WebsiteUrlTracker.isUrlBarViewId("MINIMAL_ADDRESS_BAR", pkg))
        assertTrue(WebsiteUrlTracker.isUrlBarViewId("$pkg:id/mozac_browser_toolbar_url_view", pkg))
        assertFalse(WebsiteUrlTracker.isUrlBarViewId("$pkg:id/menu_button", pkg))
    }
}
