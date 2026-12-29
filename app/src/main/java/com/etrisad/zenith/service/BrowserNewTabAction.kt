package com.etrisad.zenith.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import com.etrisad.zenith.data.website.BrowserNewTabButtonInfo
import com.etrisad.zenith.data.website.NEW_TAB_BUTTON_ID_LIST
import com.etrisad.zenith.data.website.WebsiteRepository
import java.util.ArrayDeque

object BrowserNewTabAction {

    private const val TAG = "BrowserNewTabAction"
    private const val MAX_COMPOSE_SCAN_NODES = 250

    fun performNewTabClick(service: AccessibilityService, browserPackage: String): Boolean {
        if (!WebsiteRepository.isKnownBrowser(browserPackage)) {
            return false
        }

        val info = NEW_TAB_BUTTON_ID_LIST[browserPackage]
            ?: BrowserNewTabButtonInfo(
                fallbackContentDescriptions = listOf("New tab", "Add new tab", "Tabs", "Switch tabs"),
                composeTabSwitcherTag = if (WebsiteUrlTracker.isGeckoFamilyPackage(browserPackage)) {
                    "ADDRESSBAR_TABS_COUNTER"
                } else {
                    null
                },
            )

        try {
            var root = service.rootInActiveWindow
            if (root != null && root.packageName != browserPackage) {
                root.recycle()
                root = null
            }
            if (root == null) {
                val allWindows = try { service.windows } catch (_: Exception) { null }
                if (allWindows != null) {
                    for (win in allWindows) {
                        val winRoot = win.root ?: continue
                        if (winRoot.packageName == browserPackage) {
                            root = winRoot
                            break
                        }
                        winRoot.recycle()
                    }
                }
            }
            if (root == null) return false

            try {
                if (info.newTabButtonId != null) {
                    val newTabNodes = try {
                        root.findAccessibilityNodeInfosByViewId(info.newTabButtonId)
                    } catch (_: Exception) {
                        null
                    }
                    if (!newTabNodes.isNullOrEmpty()) {
                        clickNodeOrClickableChild(newTabNodes[0])
                        newTabNodes.forEach { it.recycle() }
                        return true
                    }
                    newTabNodes?.forEach { it.recycle() }
                }
                if (info.tabSwitcherId != null) {
                    val tabSwitcherNodes = try {
                        root.findAccessibilityNodeInfosByViewId(info.tabSwitcherId)
                    } catch (_: Exception) {
                        null
                    }
                    if (!tabSwitcherNodes.isNullOrEmpty()) {
                        clickNodeOrClickableChild(tabSwitcherNodes[0])
                        tabSwitcherNodes.forEach { it.recycle() }
                        return true
                    }
                    tabSwitcherNodes?.forEach { it.recycle() }
                }
                if (info.composeTabSwitcherTag != null) {
                    val composeNodes = try {
                        root.findAccessibilityNodeInfosByViewId(info.composeTabSwitcherTag)
                    } catch (_: Exception) {
                        null
                    }
                    if (!composeNodes.isNullOrEmpty()) {
                        clickNodeOrClickableChild(composeNodes[0])
                        composeNodes.forEach { it.recycle() }
                        return true
                    }
                    composeNodes?.forEach { it.recycle() }

                    val matchedNode = findNodeByResourceName(root, info.composeTabSwitcherTag)
                    if (matchedNode != null) {
                        try {
                            clickNodeOrClickableChild(matchedNode)
                        } finally {
                            if (matchedNode !== root) matchedNode.recycle()
                        }
                        return true
                    }
                }
                for (desc in info.fallbackContentDescriptions) {
                    val nodes = try {
                        root.findAccessibilityNodeInfosByText(desc)
                    } catch (_: Exception) {
                        null
                    }
                    if (!nodes.isNullOrEmpty()) {
                        try {
                            for (node in nodes) {
                                val contentDesc = node.contentDescription?.toString() ?: ""
                                val nodeText = node.text?.toString() ?: ""
                                if (contentDesc.contains(desc, ignoreCase = true) || nodeText.contains(desc, ignoreCase = true)) {
                                    if (node.isClickable) {
                                        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                                        return true
                                    }
                                    for (i in 0 until node.childCount) {
                                        val child = node.getChild(i) ?: continue
                                        if (child.isClickable) {
                                            child.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                                            child.recycle()
                                            return true
                                        }
                                        child.recycle()
                                    }
                                }
                            }
                        } finally {
                            nodes.forEach { it.recycle() }
                        }
                    }
                }

                return false
            } finally {
                root.recycle()
            }
        } catch (e: Exception) {
            return false
        }
    }

    private fun clickNodeOrClickableChild(node: AccessibilityNodeInfo) {
        if (node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (child.isClickable) {
                child.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                child.recycle()
                return
            }
            child.recycle()
        }
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun findNodeByResourceName(
        root: AccessibilityNodeInfo,
        targetResourceName: String,
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_COMPOSE_SCAN_NODES) {
            val current = queue.poll() ?: continue
            visited++
            if (current.viewIdResourceName?.toString() == targetResourceName) {
                while (queue.isNotEmpty()) {
                    val pending = queue.poll()
                    if (pending != null && pending !== root) pending.recycle()
                }
                return current
            }
            val cls = current.className?.toString()
            if (cls != "android.webkit.WebView" && cls != "org.mozilla.geckoview.GeckoView") {
                for (i in 0 until current.childCount) {
                    val child = current.getChild(i) ?: continue
                    queue.add(child)
                }
            }
            if (current !== root) current.recycle()
        }
        while (queue.isNotEmpty()) {
            val pending = queue.poll()
            if (pending != null && pending !== root) pending.recycle()
        }
        return null
    }
}
