package com.jaryjay.defender.detect

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.jaryjay.defender.core.BrowserLayout
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Screen
import com.jaryjay.defender.core.WebPage
import com.jaryjay.defender.core.hostOf

private const val MAX_NODES = 600
private const val MAX_PAGE_NODES = 150

object ScreenReader {
    fun read(root: AccessibilityNodeInfo): Screen? {
        val app = root.packageName?.toString() ?: return null
        val layout = Hardcoded.supportedBrowsers[app]
        val page = if (layout != null) readBrowser(root, app, layout) else readEmbeddedPage(root)
        return Screen(app, page)
    }

    private fun readBrowser(root: AccessibilityNodeInfo, app: String, layout: BrowserLayout): WebPage {
        fun find(id: String) = root.findAccessibilityNodeInfosByViewId("$app:id/$id").orEmpty()

        val addressBars = layout.addressIds.flatMap(::find)
        val isTyping = addressBars.any { it.isFocused }
        val webView = if (isTyping) null else findWebView(root).webView
        return WebPage(
            addresses = if (isTyping) emptyList() else addressBars.mapNotNull { it.text?.toString() },
            title = webView?.title.orEmpty(),
            heading = webView?.let(::findHeading).orEmpty(),
            isIncognito = layout.incognitoIds.any { id -> find(id).any { it.isVisibleToUser } },
        )
    }

    private fun readEmbeddedPage(root: AccessibilityNodeInfo): WebPage? {
        val result = findWebView(root)
        val webView = result.webView ?: return null
        return WebPage(
            addresses = result.textOutside.filter { hostOf(it) != null },
            title = webView.title,
            heading = findHeading(webView),
        )
    }

    private class SearchResult(val webView: AccessibilityNodeInfo?, val textOutside: List<String>)

    private fun findWebView(root: AccessibilityNodeInfo): SearchResult {
        val minimumHeight = root.height / 2
        val queue = ArrayDeque(listOf(root))
        val textOutside = mutableListOf<String>()
        var webView: AccessibilityNodeInfo? = null
        var visited = 0

        while (queue.isNotEmpty() && visited++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (!node.isVisibleToUser) continue
            if (node.className == "android.webkit.WebView") {
                if (webView == null && node.height >= minimumHeight) webView = node
                continue
            }
            if (!node.isEditable) {
                listOfNotNull(node.text, node.contentDescription).mapTo(textOutside) { it.toString() }
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return SearchResult(webView, textOutside)
    }

    private fun findHeading(webView: AccessibilityNodeInfo): String {
        val queue = ArrayDeque(listOf(webView))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_PAGE_NODES) {
            val node = queue.removeFirst()
            if (node.isHeading && node.title.isNotBlank()) return node.title
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return ""
    }

    private val AccessibilityNodeInfo.title get() = (text ?: contentDescription)?.toString().orEmpty()

    private val AccessibilityNodeInfo.height get() = Rect().also(::getBoundsInScreen).height()
}
