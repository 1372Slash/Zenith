package com.etrisad.zenith.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.website.URL_BAR_ID_LIST
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.geckoUrlBarInfo
import java.util.ArrayDeque

internal interface UrlNode {
    val viewIdResourceName: String?
    val className: String?
    val text: String?
    val contentDescription: String?
    val childCount: Int
    fun getChild(index: Int): UrlNode?
    fun findByViewId(viewId: String): List<UrlNode>
    fun recycle()
}

private class AccessibilityUrlNode(
    private val raw: AccessibilityNodeInfo,
) : UrlNode {
    override val viewIdResourceName: String? get() = raw.viewIdResourceName?.toString()
    override val className: String? get() = raw.className?.toString()
    override val text: String? get() = raw.text?.toString()
    override val contentDescription: String? get() = raw.contentDescription?.toString()
    override val childCount: Int get() = raw.childCount
    override fun getChild(index: Int): UrlNode? = raw.getChild(index)?.let(::AccessibilityUrlNode)
    override fun findByViewId(viewId: String): List<UrlNode> = try {
        raw.findAccessibilityNodeInfosByViewId(viewId)?.map(::AccessibilityUrlNode) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }
    override fun recycle() {
        try {
            raw.recycle()
        } catch (_: Exception) {
        }
    }
}

class WebsiteUrlTracker(
    private val service: AccessibilityService,
) {
    @Volatile private var lastSiteIdentifier: String? = null

    fun currentSiteIdentifier(): String? = lastSiteIdentifier

    fun getUrlBarViewIds(packageName: String): List<String> =
        Companion.getUrlBarViewIds(packageName)

    fun findUrlByViewIds(rootNode: AccessibilityNodeInfo, packageName: String): String? {
        return findUrlByViewIds(AccessibilityUrlNode(rootNode), packageName) { extracted ->
            recordExtractedUrl(extracted)
        }
    }

    fun extractUrlFromAccessibilityNode(browserPackage: String? = null): String? {
        try {
            val allWindows = try { service.windows } catch (_: Exception) { null }
            if (allWindows != null) {
                for (win in allWindows) {
                    val winRoot = win.root ?: continue
                    val pkg = winRoot.packageName?.toString() ?: "?"
                    if (browserPackage != null && pkg != browserPackage) {
                        winRoot.recycle()
                        continue
                    }
                    var found = findUrlByViewIds(winRoot, pkg)
                    if (found == null) {
                        found = findUrlNode(winRoot)
                    }
                    winRoot.recycle()
                    if (found != null) return found
                }
            }

            val root = service.rootInActiveWindow
            if (root != null) {
                val pkg = root.packageName?.toString() ?: "?"
                if (browserPackage != null && pkg != browserPackage) {
                    root.recycle()
                    return null
                }

                var result = findUrlByViewIds(root, pkg)
                if (result == null) {
                    val rText = root.text?.toString()
                    if (rText != null) {
                        val d = extractUrlDomain(rText)
                        if (d != null) { root.recycle(); return d }
                    }
                    val rDesc = root.contentDescription?.toString()
                    if (rDesc != null) {
                        val d = extractUrlDomain(rDesc)
                        if (d != null) { root.recycle(); return d }
                    }

                    val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    if (focused != null) {
                        val fText = focused.text?.toString()
                        if (fText != null) {
                            val d = extractUrlDomain(fText)
                            if (d != null) { focused.recycle(); root.recycle(); return d }
                        }
                        val fDesc = focused.contentDescription?.toString()
                        if (fDesc != null) {
                            val d = extractUrlDomain(fDesc)
                            if (d != null) { focused.recycle(); root.recycle(); return d }
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 26) {
                            val fHint = focused.hintText?.toString()
                            if (fHint != null) {
                                val d = extractUrlDomain(fHint)
                                if (d != null) { focused.recycle(); root.recycle(); return d }
                            }
                        }
                        focused.recycle()
                    }
                    result = findUrlNode(root)
                }
                root.recycle()
                return result
            }
            return null
        } catch (e: Exception) {
            return null
        }
    }

    fun findUrlNodeQuick(node: AccessibilityNodeInfo?): String? {
        if (node == null) return null
        return findUrlNodeQuick(AccessibilityUrlNode(node)) { extracted ->
            recordExtractedUrl(extracted)
        }
    }

    private fun findUrlNode(node: AccessibilityNodeInfo?): String? {
        if (node == null) return null
        return findUrlNode(AccessibilityUrlNode(node)) { extracted ->
            recordExtractedUrl(extracted)
        }
    }

    fun extractUrlDomain(text: String): String? {
        val extracted = extractUrlDomainWithIdentifier(text) ?: return null
        recordExtractedUrl(extracted, rawText = text)
        return extracted.domain
    }

    private fun recordExtractedUrl(extracted: ExtractedUrl, rawText: String? = null) {
        lastSiteIdentifier = extracted.siteIdentifier
        val logText = rawText ?: extracted.siteIdentifier
        OverlayLogBuffer.d(
            "WebBlocker",
            "extract domain=${extracted.domain} isKnownBrowser=${WebsiteRepository.isKnownBrowser(logText)} searchBarDetected=${hasSearchBar(logText)} urlLength=${logText.length}"
        )
    }

    fun checkAccessibilityEvent(event: AccessibilityEvent): String? {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val pkg = event.packageName?.toString() ?: return null
            val isKnown = WebsiteRepository.isKnownBrowser(pkg)
            val browserSupported = isKnown || pkg.lowercase().contains("browser") || pkg.lowercase().contains("chrome")
            OverlayLogBuffer.d(
                "WebBlocker",
                "checkAccessibilityEvent pkg=$pkg isKnownBrowser=$isKnown browserSupported=$browserSupported"
            )
            if (isKnown) {
                val source = event.source
                if (source != null) {
                    try {
                        val srcText = source.text?.toString()?.trim()
                        if (!srcText.isNullOrBlank()) {
                            val domain = extractUrlDomain(srcText)
                            if (domain != null) return domain
                        }
                        val viewId = source.viewIdResourceName?.toString()
                        if (!viewId.isNullOrBlank() && isUrlBarViewId(viewId, pkg)) {
                            val srcDesc = source.contentDescription?.toString()?.trim()
                            if (!srcDesc.isNullOrBlank()) {
                                return extractUrlDomain(srcDesc)
                            }
                        }
                    } finally {
                        source.recycle()
                    }
                }
            }
        }
        return null
    }

    fun checkViewTextChanged(packageName: String, event: AccessibilityEvent): String? {
        if (!WebsiteRepository.isKnownBrowser(packageName)) return null
        val className = event.className?.toString() ?: ""
        val isUrlInput = className.contains("EditText") || className.contains("UrlBar") ||
            className.contains("Omnibox") || className.contains("Url") ||
            className.contains("LocationBar")
        if (!isUrlInput) return null

        val rawText = event.text?.joinToString("") ?: return null
        if (rawText.isBlank()) return null
        return extractUrlDomain(rawText)
    }

    fun extractFromWindowStateChange(packageName: String, event: AccessibilityEvent): String? {
        if (!WebsiteRepository.isKnownBrowser(packageName)) return null

        val isKnown = WebsiteRepository.isKnownBrowser(packageName)
        val browserSupported = isKnown || packageName.lowercase().contains("browser") || packageName.lowercase().contains("chrome")
        OverlayLogBuffer.d(
            "WebBlocker",
            "extractFromWindowStateChange pkg=$packageName isKnownBrowser=$isKnown browserSupported=$browserSupported"
        )

        try {
            val source = event.source
            if (source != null) {
                try {
                    val srcText = source.text?.toString()?.trim()
                    if (!srcText.isNullOrBlank()) {
                        val srcDomain = extractUrlDomain(srcText)
                        if (srcDomain != null) return srcDomain
                    }
                    val viewId = source.viewIdResourceName?.toString()
                    if (!viewId.isNullOrBlank() && isUrlBarViewId(viewId, packageName)) {
                        val srcDesc = source.contentDescription?.toString()?.trim()
                        if (!srcDesc.isNullOrBlank()) {
                            val descDomain = extractUrlDomain(srcDesc)
                            if (descDomain != null) return descDomain
                        }
                    }
                } finally {
                    source.recycle()
                }
            }
        } catch (_: Exception) {}

        val eventText = event.text?.joinToString("")?.trim()
        if (eventText != null && eventText.isNotBlank()) {
            OverlayLogBuffer.d(
                "WebBlocker",
                "extractFromWindowStateChange eventText=$eventText (redacted if long)"
            )
            val domainFromEvent = extractUrlDomain(eventText)
            if (domainFromEvent != null) return domainFromEvent
        }

        try {
            val root = service.rootInActiveWindow
            if (root != null) {
                try {
                    if (root.packageName?.toString() == packageName) {
                        val result = findUrlByViewIds(root, packageName) ?: findUrlNodeQuick(root)
                        if (result != null) OverlayLogBuffer.d(
                            "WebBlocker",
                            "extractFromWindowStateChange foundUrl=$result"
                        ) else OverlayLogBuffer.d(
                            "WebBlocker",
                            "extractFromWindowStateChange noUrlFound"
                        )
                        if (result != null) return result
                    }
                } finally {
                    root.recycle()
                }
            }
        } catch (_: Exception) {}

        return null
    }

    fun extractFromActiveWindow(packageName: String): String? {
        try {
            var result: String? = null
            val root = service.rootInActiveWindow
            if (root != null) {
                try {
                    if (root.packageName?.toString() == packageName) {
                        result = findUrlByViewIds(root, packageName)
                            ?: findUrlNodeQuick(root)
                            ?: findUrlNode(root)
                    }
                } finally {
                    root.recycle()
                }
            }
            if (result != null) return result

            val allWindows = try { service.windows } catch (_: Exception) { null }
            if (allWindows != null) {
                for (win in allWindows) {
                    val winRoot = win.root ?: continue
                    try {
                        if (winRoot.packageName?.toString() == packageName) {
                            result = findUrlByViewIds(winRoot, packageName)
                                ?: findUrlNodeQuick(winRoot)
                                ?: findUrlNode(winRoot)
                        }
                    } finally {
                        winRoot.recycle()
                    }
                    if (result != null) return result
                }
            }
            return null
        } catch (_: Exception) {}
        return null
    }

    companion object {
        private const val MAX_RESOURCE_SCAN_NODES = 250

        private val COMPOSE_GECKO_TAGS = listOf(
            "ADDRESSBAR_URL_BOX",
            "ADDRESSBAR_URL",
            "MINIMAL_ADDRESS_BAR",
            "ADDRESSBAR_SEARCH_BOX",
        )

        private val INTERNAL_SCHEMES = listOf(
            "about:",
            "chrome://",
            "chrome-native://",
            "moz-extension://",
            "resource://",
            "file://",
            "data:",
            "javascript:",
            "content:",
        )

        internal data class ExtractedUrl(
            val domain: String,
            val siteIdentifier: String,
        )

        internal fun isGeckoFamilyPackage(packageName: String): Boolean {
            val lower = packageName.lowercase()
            return lower.contains("waterfox") ||
                lower.contains("firefox") ||
                lower.contains("fenix") ||
                lower.contains("fennec") ||
                lower.contains("ironfox") ||
                lower.contains("iceraven") ||
                lower.contains("mozilla")
        }

        internal fun getPriorityUrlBarViewIds(packageName: String): List<String> {
            val known = URL_BAR_ID_LIST[packageName]
            if (known != null) {
                return (listOf(known.displayUrlBarId) + known.fallbackUrlBarIds).distinct()
            }
            if (isGeckoFamilyPackage(packageName)) {
                val gecko = geckoUrlBarInfo(packageName)
                return (listOf(gecko.displayUrlBarId) + gecko.fallbackUrlBarIds).distinct()
            }
            return emptyList()
        }

        internal fun getFallbackUrlBarViewIds(packageName: String): List<String> = listOf(
            "$packageName:id/url_bar",
            "$packageName:id/url_field",
            "$packageName:id/url",
            "$packageName:id/url_input",
            "$packageName:id/url_text",
            "$packageName:id/address_bar",
            "$packageName:id/address_edit_text",
            "$packageName:id/location_bar",
            "$packageName:id/search_box",
            "$packageName:id/search_box_text",
            "$packageName:id/search_bar",
            "$packageName:id/omnibox",
            "$packageName:id/edit_url",
            "$packageName:id/toolbar_url",
            "$packageName:id/mozac_browser_toolbar_url_view",
            "$packageName:id/mozac_browser_toolbar_edit_url_view",
            "ADDRESSBAR_URL_BOX",
            "ADDRESSBAR_URL",
            "MINIMAL_ADDRESS_BAR",
            "ADDRESSBAR_SEARCH_BOX",
        )

        fun getUrlBarViewIds(packageName: String): List<String> {
            return (getPriorityUrlBarViewIds(packageName) + getFallbackUrlBarViewIds(packageName)).distinct()
        }

        internal fun isUrlBarViewId(viewId: String, packageName: String): Boolean {
            if (viewId in getUrlBarViewIds(packageName)) return true
            val lower = viewId.lowercase()
            return lower.contains("addressbar_url") ||
                lower.contains("minimal_address_bar") ||
                lower.contains("addressbar_search_box") ||
                lower.contains("mozac_browser_toolbar_url") ||
                lower.contains("mozac_browser_toolbar_edit_url") ||
                lower.contains("url_bar") ||
                lower.contains("omnibox") ||
                lower.contains("location_bar") ||
                lower.contains("address_bar")
        }

        internal fun extractUrlDomainWithIdentifier(text: String): ExtractedUrl? {
            if (text.isBlank() || text.length > 2048 || text.contains("\n")) return null

            val trimmed = text.trim()
            val lower = trimmed.lowercase()
            if (INTERNAL_SCHEMES.any { lower.startsWith(it) }) return null

            val filtered = WebsiteRepository.filterUrlFromText(text)
            val urlText = if (filtered != null) {
                if (!filtered.startsWith("http://", ignoreCase = true) &&
                    !filtered.startsWith("https://", ignoreCase = true)
                ) {
                    "https://$filtered"
                } else {
                    filtered
                }
            } else {
                when {
                    trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("www.", ignoreCase = true) -> trimmed
                    trimmed.contains(".") && !trimmed.contains(" ") && !trimmed.contains("@") &&
                        trimmed.length > trimmed.lastIndexOf('.') + 2 -> "https://$trimmed"
                    else -> return null
                }
            }
            val domain = WebsiteRepository.extractDomain(urlText)
            if (domain.isBlank() || !domain.contains(".") || domain.endsWith(".")) return null

            val parts = domain.split(".")
            val tld = parts.lastOrNull() ?: ""
            if (tld.isEmpty() || !tld.any { it.isLetter() }) return null

            val identifier = WebsiteRepository.extractSiteIdentifier(urlText).urlIdentifier
            return ExtractedUrl(domain = domain, siteIdentifier = identifier)
        }

        private fun hasSearchBar(text: String): Boolean {
            val searchKeywords = listOf("search", "q", "query", "omnibox", "url_bar", "address_bar")
            val lower = text.lowercase()
            return searchKeywords.any { lower.contains(it) }
        }

        private fun isWebContentView(className: String?): Boolean {
            return className == "android.webkit.WebView" ||
                className == "org.mozilla.geckoview.GeckoView"
        }

        private fun extractFromSingleNode(
            node: UrlNode,
            maxChildDepth: Int = 2,
        ): ExtractedUrl? {
            val text = node.text
            if (!text.isNullOrBlank()) {
                val extracted = extractUrlDomainWithIdentifier(text)
                if (extracted != null) return extracted
            }
            val desc = node.contentDescription
            if (!desc.isNullOrBlank()) {
                val extracted = extractUrlDomainWithIdentifier(desc)
                if (extracted != null) return extracted
            }
            if (maxChildDepth > 0 && node.childCount > 0) {
                val limit = minOf(node.childCount, 8)
                for (i in 0 until limit) {
                    val child = node.getChild(i) ?: continue
                    val extracted = try {
                        extractFromSingleNode(child, maxChildDepth - 1)
                    } finally {
                        child.recycle()
                    }
                    if (extracted != null) return extracted
                }
            }
            return null
        }

        internal fun findUrlByViewIds(
            rootNode: UrlNode,
            packageName: String,
            onExtracted: (ExtractedUrl) -> Unit = {},
        ): String? {
            val priorityIds = getPriorityUrlBarViewIds(packageName)
            for (id in priorityIds) {
                val nodes = rootNode.findByViewId(id)
                var found: ExtractedUrl? = null
                for (node in nodes) {
                    if (found == null) {
                        found = extractFromSingleNode(node)
                    }
                    node.recycle()
                }
                if (found != null) {
                    onExtracted(found)
                    return found.domain
                }
            }

            val hasComposePriorityTags = priorityIds.any { !it.contains(":id/") }
            if (hasComposePriorityTags) {
                val found = findUrlByResourceName(rootNode, priorityIds)
                if (found != null) {
                    onExtracted(found)
                    return found.domain
                }
            }

            val prioritySet = priorityIds.toSet()
            val remainingFallbackXmlIds = getFallbackUrlBarViewIds(packageName)
                .filter { it !in prioritySet && it.contains(":id/") }
            for (id in remainingFallbackXmlIds) {
                val nodes = rootNode.findByViewId(id)
                var found: ExtractedUrl? = null
                for (node in nodes) {
                    if (found == null) {
                        found = extractFromSingleNode(node)
                    }
                    node.recycle()
                }
                if (found != null) {
                    onExtracted(found)
                    return found.domain
                }
            }

            if (!hasComposePriorityTags) {
                val found = findUrlByResourceName(rootNode, COMPOSE_GECKO_TAGS)
                if (found != null) {
                    onExtracted(found)
                    return found.domain
                }
            }

            return null
        }

        internal fun findUrlByResourceName(
            rootNode: UrlNode,
            targetIds: List<String>,
        ): ExtractedUrl? {
            if (targetIds.isEmpty()) return null
            val targetPriority = HashMap<String, Int>(targetIds.size)
            for (i in targetIds.indices) {
                targetPriority.putIfAbsent(targetIds[i], i)
            }

            val queue = ArrayDeque<UrlNode>()
            queue.add(rootNode)
            var visited = 0
            var bestPriority = Int.MAX_VALUE
            var bestExtracted: ExtractedUrl? = null

            while (queue.isNotEmpty() && visited < MAX_RESOURCE_SCAN_NODES) {
                val current = queue.poll() ?: continue
                visited++
                try {
                    val resName = current.viewIdResourceName
                    val priority = if (resName != null) targetPriority[resName] else null
                    if (priority != null && priority < bestPriority) {
                        val extracted = extractFromSingleNode(current)
                        if (extracted != null) {
                            bestPriority = priority
                            bestExtracted = extracted
                            if (priority == 0) {
                                while (queue.isNotEmpty()) {
                                    val pending = queue.poll()
                                    if (pending != null && pending !== rootNode) pending.recycle()
                                }
                                return bestExtracted
                            }
                        }
                    }

                    if (!isWebContentView(current.className)) {
                        for (i in 0 until current.childCount) {
                            val child = current.getChild(i) ?: continue
                            queue.add(child)
                        }
                    }
                } finally {
                    if (current !== rootNode) current.recycle()
                }
            }

            while (queue.isNotEmpty()) {
                val pending = queue.poll()
                if (pending != null && pending !== rootNode) pending.recycle()
            }
            return bestExtracted
        }

        internal fun findUrlNodeQuick(
            rootNode: UrlNode,
            onExtracted: (ExtractedUrl) -> Unit = {},
        ): String? {
            val queue = ArrayDeque<UrlNode>()
            queue.add(rootNode)
            var depth = 0
            while (queue.isNotEmpty() && depth < 60) {
                val current = queue.poll() ?: continue
                depth++
                val cls = current.className ?: ""
                val text = current.text
                val desc = current.contentDescription
                if (cls.contains("EditText") || cls.contains("UrlBar") || cls.contains("Omnibox") || cls.contains("LocationBar")) {
                    val extracted = text?.takeIf { it.isNotBlank() }?.let(::extractUrlDomainWithIdentifier)
                        ?: desc?.takeIf { it.isNotBlank() }?.let(::extractUrlDomainWithIdentifier)
                    if (extracted != null) {
                        if (current !== rootNode) current.recycle()
                        while (queue.isNotEmpty()) {
                            val pending = queue.poll()
                            if (pending != null && pending !== rootNode) pending.recycle()
                        }
                        onExtracted(extracted)
                        return extracted.domain
                    }
                }
                for (i in 0 until current.childCount) {
                    val child = current.getChild(i) ?: continue
                    queue.add(child)
                }
                if (current !== rootNode) current.recycle()
            }
            while (queue.isNotEmpty()) {
                val pending = queue.poll()
                if (pending != null && pending !== rootNode) pending.recycle()
            }
            return null
        }

        internal fun findUrlNode(
            node: UrlNode?,
            onExtracted: (ExtractedUrl) -> Unit = {},
        ): String? {
            if (node == null) return null

            val className = node.className ?: ""
            val viewId = node.viewIdResourceName ?: ""
            val lowerViewId = viewId.lowercase()
            val text = node.text
            val contentDesc = node.contentDescription

            val isUrlInput = className.contains("EditText") || className.contains("TextView") ||
                className.contains("UrlBar") || className.contains("Omnibox") ||
                className.contains("Url") || className.contains("SearchView") ||
                className.contains("LocationBar") || className.contains("Location") ||
                className.contains("AutoComplete") || className.contains("MultiAutoComplete")

            val isUrlId = lowerViewId.contains("url_bar") || lowerViewId.contains("omnibox") ||
                lowerViewId.contains("location_bar") || lowerViewId.contains("search_box") ||
                lowerViewId.contains("url") || lowerViewId.contains("address_bar") ||
                lowerViewId.contains("addressbar") || lowerViewId.contains("mozac_browser_toolbar")

            val hasText = text != null && text.isNotBlank() && text.length < 2048
            val hasDesc = contentDesc != null && contentDesc.isNotBlank() && contentDesc.length < 2048
            val isPotentialUrl = (hasText && (text!!.contains(".") || text.startsWith("http") || text.startsWith("www"))) ||
                (hasDesc && (contentDesc!!.contains(".") || contentDesc.startsWith("http") || contentDesc.startsWith("www")))

            if (isUrlInput || isUrlId || isPotentialUrl) {
                if (text != null && text.isNotBlank()) {
                    val extracted = extractUrlDomainWithIdentifier(text)
                    if (extracted != null) {
                        onExtracted(extracted)
                        return extracted.domain
                    }
                }
                if (contentDesc != null && contentDesc.isNotBlank()) {
                    val extracted = extractUrlDomainWithIdentifier(contentDesc)
                    if (extracted != null) {
                        onExtracted(extracted)
                        return extracted.domain
                    }
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val result = try {
                    findUrlNode(child, onExtracted)
                } finally {
                    child.recycle()
                }
                if (result != null) return result
            }
            return null
        }
    }
}
