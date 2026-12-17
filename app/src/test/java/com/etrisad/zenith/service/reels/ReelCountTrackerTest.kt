package com.etrisad.zenith.service.reels

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class ReelCountTrackerTest {

    private val youtubePkg = "com.google.android.youtube"
    private val instagramLitePkg = ReelAppConfig.INSTAGRAM_LITE_PACKAGE
    private val instagramPkg = ReelAppConfig.INSTAGRAM_PACKAGE

    @Test
    fun `youtube first short is counted without swiping to next`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = "@creatorA Subscribe Funny cat jumping #shorts 12K 340"
        )

        assertEquals(listOf(youtubePkg), counted)
    }

    @Test
    fun `youtube watch single short then leave to home tab and reopen new short counts both`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = "@creatorA Subscribe First short video title #shorts 12K 340"
        )
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = null
        )
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = "@creatorB Subscribe Second completely different recipe #food 5K 90"
        )

        assertEquals(2, counted.size)
    }

    @Test
    fun `youtube returning to same short after tab switch does not double count`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        val shortA = "@creatorA Subscribe First short video title #shorts 12K 340"
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = shortA
        )
        tracker.onLeftViewer(youtubePkg)
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = shortA
        )

        assertEquals(1, counted.size)
    }

    @Test
    fun `youtube close app and reopen new short counts both`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = "@creatorA Subscribe Morning workout routine #fitness 8K 120"
        )
        tracker.onLeftApp(youtubePkg)
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = "@creatorC Subscribe Coding tips in kotlin #dev 20K 410"
        )

        assertEquals(2, counted.size)
    }

    @Test
    fun `youtube gradual text hydration does not double count even after leaving and returning`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        val partial = "@creatorA Subscribe Morning workout"
        val hydrated = "@creatorA Subscribe Morning workout routine for beginners #fitness 8K 120 Share Remix"
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = partial
        )
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = hydrated
        )
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = null
        )
        tracker.handleComparator(
            pkg = youtubePkg,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dynamicComparator = hydrated
        )

        assertEquals(1, counted.size)
    }

    @Test
    fun `youtube swiping through three shorts counts three and scrolling back deduplicates`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        val shortA = "@creatorA Subscribe Alpha video content #one 1K 10"
        val shortB = "@creatorB Subscribe Beta video content #two 2K 20"
        val shortC = "@creatorC Subscribe Gamma video content #three 3K 30"

        tracker.handleComparator(youtubePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, shortA)
        tracker.handleComparator(youtubePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, shortB)
        tracker.handleComparator(youtubePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, shortC)
        tracker.handleComparator(youtubePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, shortB)

        assertEquals(3, counted.size)
    }

    @Test
    fun `instagram lite counts initial reel on blank entry and increments on scroll`() {
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { 1_000L }) { counted += it }

        tracker.handleComparator(instagramLitePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, "")
        tracker.handleComparator(instagramLitePkg, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, "")
        tracker.handleComparator(instagramLitePkg, AccessibilityEvent.TYPE_VIEW_SCROLLED, "position:0")
        tracker.handleComparator(instagramLitePkg, AccessibilityEvent.TYPE_VIEW_SCROLLED, "position:1")

        assertEquals(2, counted.size)
    }

    @Test
    fun `instagram paged viewer still counts first reel and subsequent reel`() {
        var now = 1_000L
        val counted = mutableListOf<String>()
        val tracker = ReelCountTracker(uptimeMillis = { now }) { counted += it }

        tracker.handleComparator(
            instagramPkg,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            "author_one\nFirst caption text"
        )
        now += 500L
        tracker.handleComparator(
            instagramPkg,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            "author_one\nFirst caption text"
        )
        now += 500L
        tracker.handleComparator(
            instagramPkg,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            "author_two\nSecond caption text"
        )

        assertEquals(2, counted.size)
    }
}
