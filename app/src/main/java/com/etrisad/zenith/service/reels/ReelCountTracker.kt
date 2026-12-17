package com.etrisad.zenith.service.reels

import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.ConcurrentHashMap

class ReelCountTracker(
    private val uptimeMillis: () -> Long = { SystemClock.uptimeMillis() },
    private val onReelCounted: (String) -> Unit
) {

    companion object {
        const val PAGER_SETTLE_RECHECK_MS = 250L

        private const val UNKNOWN_INDEX = -1
        private const val PAGER_SETTLE_MS = 150L
        private const val PAGED_REEL_HISTORY = 50
        private const val MAX_SKIPPED_REELS = 10
        private const val PROGRESSION_CACHE_SIZE = 50
    }

    private class PagerPosition(val index: Int, val scrolledAt: Long)
    private class PagedReel(
        val sessionStartedAt: Long,
        val index: Int,
        val author: String,
        var text: String
    )
    private class PagedSession(val startedAt: Long) {
        var current: PagedReel? = null
        val seenIndices = HashSet<Int>()
    }

    private val stateLock = Any()
    private val lastDynamicText = HashMap<String, String>(8)
    private val recentDynamicReels = HashMap<String, ArrayDeque<String>>(8)

    private val pagerPositions = ConcurrentHashMap<String, PagerPosition>()
    private val pagedSessions = HashMap<String, PagedSession>(8)
    private val recentPagedReels = HashMap<String, ArrayDeque<PagedReel>>(8)

    fun isScriptSupported(packageName: String): Boolean =
        ReelAppConfig.dataFor(packageName) != null

    fun onPagerEvent(event: AccessibilityEvent): Boolean {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return false
        val pkg = event.packageName?.toString() ?: return false
        val pagerClassName = ReelAppConfig.dataFor(pkg)?.pagerClassName ?: return false
        if (event.className?.toString() != pagerClassName || event.scrollDeltaY == 0) return false
        if (event.fromIndex < 0) return false
        pagerPositions[pkg] = PagerPosition(event.fromIndex, uptimeMillis())
        return true
    }

    fun onEvent(event: AccessibilityEvent, dynamicComparator: String?) {
        val pkg = event.packageName?.toString() ?: return
        handleComparator(pkg, event.eventType, dynamicComparator)
    }

    internal fun handleComparator(pkg: String, eventType: Int, dynamicComparator: String?) {
        val data = ReelAppConfig.dataFor(pkg) ?: return
        val countEvents = synchronized(stateLock) {
            if (dynamicComparator == null) {
                lastDynamicText.remove(pkg)
                pagedSessions.remove(pkg)
                recentPagedReels.remove(pkg)
                return
            }
            if ((eventType and data.eventType) == 0) return

            if (data.pagerClassName != null) {
                checkForPagedReelProgression(pkg, dynamicComparator)
            } else {
                checkForReelProgression(
                    pkg,
                    dynamicComparator,
                    data.deduplicateComparators,
                    data.initialComparator
                )
            }
        }
        repeat(countEvents) { onReelCounted(pkg) }
    }

    fun onLeftViewer(packageName: String) {
        synchronized(stateLock) {
            lastDynamicText.remove(packageName)
            pagedSessions.remove(packageName)
        }
    }

    fun onLeftApp(packageName: String) {
        synchronized(stateLock) {
            lastDynamicText.remove(packageName)
            pagedSessions.remove(packageName)
            recentPagedReels.remove(packageName)
            pagerPositions.remove(packageName)
        }
    }

    fun resetAll() {
        synchronized(stateLock) {
            lastDynamicText.clear()
            pagedSessions.clear()
            recentPagedReels.clear()
            pagerPositions.clear()
            recentDynamicReels.clear()
        }
    }

    private fun checkForReelProgression(
        pkg: String,
        currentText: String,
        deduplicateComparators: Boolean,
        initialComparator: String?
    ): Int {
        if (currentText.trim().isBlank()) {
            if (!initialComparator.isNullOrBlank() && lastDynamicText[pkg].isNullOrEmpty()) {
                lastDynamicText[pkg] = initialComparator
                return if (shouldCountDynamicReel(pkg, initialComparator, deduplicateComparators)) 1 else 0
            }
            return 0
        }

        val previousText = lastDynamicText[pkg] ?: ""
        if (currentText == previousText) return 0

        val isInitial = previousText.isEmpty()
        val isSubstantialChange = isInitial || isSubstantialTextChange(currentText, previousText)

        if (isSubstantialChange) {
            lastDynamicText[pkg] = currentText
            return if (shouldCountDynamicReel(pkg, currentText, deduplicateComparators)) 1 else 0
        } else if (currentText.length > previousText.length) {
            lastDynamicText[pkg] = currentText
            if (deduplicateComparators) {
                recordRecentDynamicReel(pkg, currentText)
            }
        }
        return 0
    }

    private fun shouldCountDynamicReel(
        pkg: String,
        comparator: String,
        deduplicateComparators: Boolean
    ): Boolean {
        if (!deduplicateComparators) return true
        val recent = recentDynamicReels.getOrPut(pkg) { ArrayDeque() }
        val seenRecently = recent.any { !isSubstantialTextChange(comparator, it) }
        if (seenRecently) return false
        recordRecentDynamicReel(pkg, comparator)
        return true
    }

    private fun recordRecentDynamicReel(pkg: String, comparator: String) {
        val recent = recentDynamicReels.getOrPut(pkg) { ArrayDeque() }
        if (recent.lastOrNull() == comparator) return
        recent.addLast(comparator)
        if (recent.size > PROGRESSION_CACHE_SIZE) {
            recent.removeFirst()
        }
    }

    private fun checkForPagedReelProgression(pkg: String, currentText: String): Int {
        val now = uptimeMillis()
        val session = pagedSessions.getOrPut(pkg) { PagedSession(startedAt = now) }
        val position = pagerPositions[pkg]
        if (position != null && now - position.scrolledAt < PAGER_SETTLE_MS) return 0
        if (currentText.isBlank()) return 0
        val author = currentText.substringBefore('\n').trim()
        if (author.isEmpty()) return 0

        val index = position?.takeIf { it.scrolledAt >= session.startedAt }?.index ?: UNKNOWN_INDEX
        val reel = PagedReel(session.startedAt, index, author, currentText)
        val previous = session.current
        if (previous != null && !isDifferentReel(previous, reel)) {
            previous.text = currentText
            return 0
        }

        session.current = reel
        var counted = 0
        val countedWhilePassing = index != UNKNOWN_INDEX && index in session.seenIndices
        if (previous != null && previous.index != UNKNOWN_INDEX && index != UNKNOWN_INDEX) {
            counted += countPassedReels(session, previous.index, index)
        }
        if (index != UNKNOWN_INDEX) session.seenIndices.add(index)

        val recent = recentPagedReels.getOrPut(pkg) { ArrayDeque() }
        val seenRecently = recent.any { !isDifferentReel(it, reel) }
        if (!seenRecently) {
            recent.addLast(reel)
            if (recent.size > PAGED_REEL_HISTORY) recent.removeFirst()
        }
        if (!seenRecently && !countedWhilePassing) {
            counted += 1
        }
        return counted
    }

    private fun countPassedReels(session: PagedSession, from: Int, to: Int): Int {
        var counted = 0
        val passed = if (to > from) from + 1 until to else to + 1 until from
        for (passedIndex in passed.take(MAX_SKIPPED_REELS)) {
            if (session.seenIndices.add(passedIndex)) {
                counted += 1
            }
        }
        return counted
    }

    private fun isDifferentReel(first: PagedReel, second: PagedReel): Boolean {
        if (first.sessionStartedAt == second.sessionStartedAt &&
            first.index != UNKNOWN_INDEX && second.index != UNKNOWN_INDEX
        ) {
            return first.index != second.index || first.author != second.author
        }
        return first.author != second.author || isSubstantialTextChange(first.text, second.text)
    }

    private fun isSubstantialTextChange(currentText: String, previousText: String): Boolean {
        if (currentText.isEmpty() || previousText.isEmpty()) return true

        fun countWords(text: String, wordCounts: HashMap<String, Int>) {
            val len = text.length
            var start = -1
            for (i in 0 until len) {
                if (text[i].isWhitespace()) {
                    if (start != -1) {
                        val word = text.substring(start, i)
                        wordCounts[word] = wordCounts.getOrDefault(word, 0) + 1
                        start = -1
                    }
                } else {
                    if (start == -1) start = i
                }
            }
            if (start != -1) {
                val word = text.substring(start, len)
                wordCounts[word] = wordCounts.getOrDefault(word, 0) + 1
            }
        }

        val currentWords = HashMap<String, Int>()
        val previousWords = HashMap<String, Int>()

        countWords(currentText, currentWords)
        countWords(previousText, previousWords)

        if (currentWords.isEmpty() || previousWords.isEmpty()) return true

        var intersectionSize = 0
        var totalSmaller = 0

        val smallerMap = if (currentWords.size < previousWords.size) currentWords else previousWords
        val largerMap = if (currentWords.size < previousWords.size) previousWords else currentWords

        for ((word, count) in smallerMap) {
            totalSmaller += count
            val largerCount = largerMap[word] ?: 0
            intersectionSize += minOf(count, largerCount)
        }

        if (totalSmaller == 0) return true

        val overlapRatio = intersectionSize.toFloat() / totalSmaller
        return overlapRatio < 0.90f
    }
}
