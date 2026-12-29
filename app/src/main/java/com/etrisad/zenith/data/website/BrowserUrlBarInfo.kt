package com.etrisad.zenith.data.website

data class BrowserUrlBarInfo(
    val displayUrlBarId: String,
    val fallbackUrlBarIds: List<String> = emptyList(),
)

internal fun geckoUrlBarInfo(packageName: String): BrowserUrlBarInfo = BrowserUrlBarInfo(
    displayUrlBarId = "ADDRESSBAR_URL_BOX",
    fallbackUrlBarIds = listOf(
        "ADDRESSBAR_URL",
        "MINIMAL_ADDRESS_BAR",
        "$packageName:id/mozac_browser_toolbar_url_view",
        "$packageName:id/mozac_browser_toolbar_edit_url_view",
        "$packageName:id/url_bar_title",
        "$packageName:id/toolbar_edit_text",
        "$packageName:id/display_url",
        "ADDRESSBAR_SEARCH_BOX",
    ),
)

val URL_BAR_ID_LIST = mapOf(
    "com.android.chrome" to BrowserUrlBarInfo("com.android.chrome:id/url_bar", listOf("com.android.chrome:id/search_box_text")),
    "com.chrome.beta" to BrowserUrlBarInfo("com.chrome.beta:id/url_bar", listOf("com.chrome.beta:id/search_box_text")),
    "com.chrome.dev" to BrowserUrlBarInfo("com.chrome.dev:id/url_bar", listOf("com.chrome.dev:id/search_box_text")),
    "com.chrome.canary" to BrowserUrlBarInfo("com.chrome.canary:id/url_bar", listOf("com.chrome.canary:id/search_box_text")),
    "org.chromium.chrome" to BrowserUrlBarInfo("org.chromium.chrome:id/url_bar", listOf("org.chromium.chrome:id/search_box_text")),
    "com.android.chrome.beta" to BrowserUrlBarInfo("com.android.chrome.beta:id/url_bar", listOf("com.android.chrome.beta:id/search_box_text")),
    "com.sec.android.app.sbrowser" to BrowserUrlBarInfo("com.sec.android.app.sbrowser:id/url_bar", listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text")),
    "com.sec.android.app.sbrowser.beta" to BrowserUrlBarInfo("com.sec.android.app.sbrowser.beta:id/url_bar", listOf("com.sec.android.app.sbrowser.beta:id/location_bar_edit_text")),
    "org.mozilla.firefox" to geckoUrlBarInfo("org.mozilla.firefox"),
    "org.mozilla.firefox_beta" to geckoUrlBarInfo("org.mozilla.firefox_beta"),
    "org.mozilla.fenix" to geckoUrlBarInfo("org.mozilla.fenix"),
    "org.mozilla.focus" to geckoUrlBarInfo("org.mozilla.focus"),
    "org.mozilla.fennec_fdroid" to geckoUrlBarInfo("org.mozilla.fennec_fdroid"),
    "org.ironfoxoss.ironfox" to geckoUrlBarInfo("org.ironfoxoss.ironfox"),
    "io.github.forkmaintainers.iceraven" to geckoUrlBarInfo("io.github.forkmaintainers.iceraven"),
    "net.waterfox.android.release" to geckoUrlBarInfo("net.waterfox.android.release"),
    "net.waterfox.android" to geckoUrlBarInfo("net.waterfox.android"),
    "net.waterfox.android.debug" to geckoUrlBarInfo("net.waterfox.android.debug"),
    "net.waterfox.android.fenix" to geckoUrlBarInfo("net.waterfox.android.fenix"),
    "net.waterfox.android.firefox_beta" to geckoUrlBarInfo("net.waterfox.android.firefox_beta"),
    "com.microsoft.emmx" to BrowserUrlBarInfo(
        "com.microsoft.emmx:id/url_bar",
        listOf(
            "com.microsoft.emmx:id/search_box_text",
            "com.microsoft.emmx:id/url_text",
            "com.microsoft.emmx:id/address_bar",
            "com.microsoft.emmx:id/omnibox_text",
            "com.microsoft.emmx:id/search_bar_text",
        )
    ),
    "com.microsoft.emmx.beta" to BrowserUrlBarInfo(
        "com.microsoft.emmx.beta:id/url_bar",
        listOf(
            "com.microsoft.emmx.beta:id/search_box_text",
            "com.microsoft.emmx.beta:id/url_text",
            "com.microsoft.emmx.beta:id/address_bar",
            "com.microsoft.emmx.beta:id/omnibox_text",
            "com.microsoft.emmx.beta:id/search_bar_text",
        )
    ),
    "com.microsoft.edge.canary" to BrowserUrlBarInfo(
        "com.microsoft.edge.canary:id/url_bar",
        listOf(
            "com.microsoft.edge.canary:id/search_box_text",
            "com.microsoft.edge.canary:id/url_text",
            "com.microsoft.edge.canary:id/address_bar",
            "com.microsoft.edge.canary:id/omnibox_text",
            "com.microsoft.edge.canary:id/search_bar_text",
        )
    ),
    "com.microsoft.edge.beta" to BrowserUrlBarInfo(
        "com.microsoft.edge.beta:id/url_bar",
        listOf(
            "com.microsoft.edge.beta:id/search_box_text",
            "com.microsoft.edge.beta:id/url_text",
            "com.microsoft.edge.beta:id/address_bar",
            "com.microsoft.edge.beta:id/omnibox_text",
            "com.microsoft.edge.beta:id/search_bar_text",
        )
    ),
    "com.brave.browser" to BrowserUrlBarInfo("com.brave.browser:id/url_bar", listOf("com.brave.browser:id/search_box_text")),
    "com.opera.browser" to BrowserUrlBarInfo("com.opera.browser:id/url_field"),
    "com.opera.mini.native" to BrowserUrlBarInfo("com.opera.mini.native:id/url_field"),
    "com.opera.browser.beta" to BrowserUrlBarInfo("com.opera.browser.beta:id/url_field"),
    "com.duckduckgo.mobile.android" to BrowserUrlBarInfo(
        "com.duckduckgo.mobile.android:id/omniboxTextInput",
        listOf(
            "com.duckduckgo.mobile.android:id/search_edit_text",
            "com.duckduckgo.mobile.android:id/omnibox_text",
        )
    ),
    "com.vivaldi.browser" to BrowserUrlBarInfo("com.vivaldi.browser:id/url_bar"),
    "com.kiwibrowser.browser" to BrowserUrlBarInfo("com.kiwibrowser.browser:id/url_bar"),
    "mark.via.gp" to BrowserUrlBarInfo("mark.via.gp:id/url_bar", listOf("mark.via.gp:id/location_bar")),
    "org.cromite.cromite" to BrowserUrlBarInfo("org.cromite.cromite:id/url_bar"),
    "app.vanadium.browser" to BrowserUrlBarInfo("app.vanadium.browser:id/url_bar"),
    "com.jqssun.titanium" to BrowserUrlBarInfo("com.jqssun.titanium:id/url_bar"),
    "io.github.jqssun.titanium" to BrowserUrlBarInfo("io.github.jqssun.titanium:id/url_bar"),
    "com.jqssun.android.titanium" to BrowserUrlBarInfo("com.jqssun.android.titanium:id/url_bar"),
    "org.barebrowser" to BrowserUrlBarInfo("org.barebrowser:id/url_bar"),
    "com.hicloud.browser" to BrowserUrlBarInfo("com.hicloud.browser:id/url_bar"),
    "com.huawei.browser" to BrowserUrlBarInfo("com.huawei.browser:id/url_bar"),
    "com.petal.browser" to BrowserUrlBarInfo("com.petal.browser:id/url_bar"),
)
