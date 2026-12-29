package com.etrisad.zenith.data.website

data class BrowserNewTabButtonInfo(
    val tabSwitcherId: String? = null,
    val newTabButtonId: String? = null,
    val fallbackContentDescriptions: List<String> = emptyList(),
    val composeTabSwitcherTag: String? = null,
)

private fun geckoNewTabButtonInfo(packageName: String): BrowserNewTabButtonInfo = BrowserNewTabButtonInfo(
    tabSwitcherId = "$packageName:id/tabs_tray",
    newTabButtonId = "$packageName:id/new_tab_button",
    fallbackContentDescriptions = listOf("New tab", "Add new tab", "Tabs", "Switch tabs", "open tab"),
    composeTabSwitcherTag = "ADDRESSBAR_TABS_COUNTER",
)

val NEW_TAB_BUTTON_ID_LIST = mapOf(
    "com.android.chrome" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.android.chrome:id/tab_switcher_button",
        newTabButtonId = "com.android.chrome:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "com.chrome.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.chrome.beta:id/tab_switcher_button",
        newTabButtonId = "com.chrome.beta:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "com.chrome.dev" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.chrome.dev:id/tab_switcher_button",
        newTabButtonId = "com.chrome.dev:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "com.chrome.canary" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.chrome.canary:id/tab_switcher_button",
        newTabButtonId = "com.chrome.canary:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "org.chromium.chrome" to BrowserNewTabButtonInfo(
        tabSwitcherId = "org.chromium.chrome:id/tab_switcher_button",
        newTabButtonId = "org.chromium.chrome:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "com.android.chrome.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.android.chrome.beta:id/tab_switcher_button",
        newTabButtonId = "com.android.chrome.beta:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Switch tabs", "Tabs")
    ),
    "com.sec.android.app.sbrowser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.sec.android.app.sbrowser:id/tabs_switcher_button",
        newTabButtonId = "com.sec.android.app.sbrowser:id/new_tab_image_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.sec.android.app.sbrowser.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.sec.android.app.sbrowser.beta:id/tabs_switcher_button",
        newTabButtonId = "com.sec.android.app.sbrowser.beta:id/new_tab_image_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "org.mozilla.firefox" to geckoNewTabButtonInfo("org.mozilla.firefox"),
    "org.mozilla.firefox_beta" to geckoNewTabButtonInfo("org.mozilla.firefox_beta"),
    "org.mozilla.fenix" to geckoNewTabButtonInfo("org.mozilla.fenix"),
    "org.mozilla.focus" to geckoNewTabButtonInfo("org.mozilla.focus"),
    "org.mozilla.fennec_fdroid" to geckoNewTabButtonInfo("org.mozilla.fennec_fdroid"),
    "org.ironfoxoss.ironfox" to geckoNewTabButtonInfo("org.ironfoxoss.ironfox"),
    "io.github.forkmaintainers.iceraven" to geckoNewTabButtonInfo("io.github.forkmaintainers.iceraven"),
    "net.waterfox.android.release" to geckoNewTabButtonInfo("net.waterfox.android.release"),
    "net.waterfox.android" to geckoNewTabButtonInfo("net.waterfox.android"),
    "net.waterfox.android.debug" to geckoNewTabButtonInfo("net.waterfox.android.debug"),
    "net.waterfox.android.fenix" to geckoNewTabButtonInfo("net.waterfox.android.fenix"),
    "net.waterfox.android.firefox_beta" to geckoNewTabButtonInfo("net.waterfox.android.firefox_beta"),
    "com.microsoft.emmx" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.microsoft.emmx:id/tab_switcher_button",
        newTabButtonId = "com.microsoft.emmx:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.microsoft.emmx.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.microsoft.emmx.beta:id/tab_switcher_button",
        newTabButtonId = "com.microsoft.emmx.beta:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.microsoft.edge.canary" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.microsoft.edge.canary:id/tab_switcher_button",
        newTabButtonId = "com.microsoft.edge.canary:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.microsoft.edge.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.microsoft.edge.beta:id/tab_switcher_button",
        newTabButtonId = "com.microsoft.edge.beta:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.brave.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.brave.browser:id/tab_switcher_button",
        newTabButtonId = "com.brave.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.opera.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.opera.browser:id/tab_switcher_button",
        newTabButtonId = "com.opera.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.opera.mini.native" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.opera.mini.native:id/tab_switcher_button",
        newTabButtonId = "com.opera.mini.native:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.opera.browser.beta" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.opera.browser.beta:id/tab_switcher_button",
        newTabButtonId = "com.opera.browser.beta:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.duckduckgo.mobile.android" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.duckduckgo.mobile.android:id/tab_switcher_button",
        newTabButtonId = "com.duckduckgo.mobile.android:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.vivaldi.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.vivaldi.browser:id/tab_switcher_button",
        newTabButtonId = "com.vivaldi.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.kiwibrowser.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.kiwibrowser.browser:id/tab_switcher_button",
        newTabButtonId = "com.kiwibrowser.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "mark.via.gp" to BrowserNewTabButtonInfo(
        tabSwitcherId = "mark.via.gp:id/tab_switcher_button",
        newTabButtonId = "mark.via.gp:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "org.cromite.cromite" to BrowserNewTabButtonInfo(
        tabSwitcherId = "org.cromite.cromite:id/tab_switcher_button",
        newTabButtonId = "org.cromite.cromite:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "app.vanadium.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "app.vanadium.browser:id/tab_switcher_button",
        newTabButtonId = "app.vanadium.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "org.barebrowser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "org.barebrowser:id/tab_switcher_button",
        newTabButtonId = "org.barebrowser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.hicloud.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.hicloud.browser:id/tab_switcher_button",
        newTabButtonId = "com.hicloud.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.huawei.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.huawei.browser:id/tab_switcher_button",
        newTabButtonId = "com.huawei.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
    "com.petal.browser" to BrowserNewTabButtonInfo(
        tabSwitcherId = "com.petal.browser:id/tab_switcher_button",
        newTabButtonId = "com.petal.browser:id/new_tab_button",
        fallbackContentDescriptions = listOf("New tab", "Tabs", "Switch tabs")
    ),
)
