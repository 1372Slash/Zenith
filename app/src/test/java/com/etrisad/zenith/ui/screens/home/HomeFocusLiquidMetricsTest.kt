package com.etrisad.zenith.ui.screens.home

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.HomeFocusCardStyle
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.resolveExpressiveShapeIndices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFocusLiquidMetricsTest {

    private fun baseShield(
        packageName: String = "com.example.app",
        type: FocusType = FocusType.SHIELD,
        timeLimitMinutes: Int = 60,
        remainingTimeMillis: Long = 30 * 60_000L,
        maxUsesPerPeriod: Int = 0,
        currentPeriodUses: Int = 0,
        refreshPeriodMinutes: Int = 60,
        lastPeriodResetTimestamp: Long = 0L,
        isPaused: Boolean = false,
        pauseEndTimestamp: Long = 0L
    ): ShieldEntity = ShieldEntity(
        packageName = packageName,
        appName = "Example",
        type = type,
        timeLimitMinutes = timeLimitMinutes,
        remainingTimeMillis = remainingTimeMillis,
        maxUsesPerPeriod = maxUsesPerPeriod,
        currentPeriodUses = currentPeriodUses,
        refreshPeriodMinutes = refreshPeriodMinutes,
        lastPeriodResetTimestamp = lastPeriodResetTimestamp,
        isPaused = isPaused,
        pauseEndTimestamp = pauseEndTimestamp
    )

    @Test
    fun goalProgress_risesFromZeroToFull() {
        val partial = baseShield(
            type = FocusType.GOAL,
            timeLimitMinutes = 60,
            remainingTimeMillis = 15 * 60_000L
        )
        val metrics = computeHomeFocusBadgeMetrics(partial, nowMillis = 10_000L)
        assertEquals(0.75f, metrics.fillFraction, 0.001f)
        assertEquals(45 * 60_000L, metrics.elapsedMillis)
        assertFalse(metrics.isGoalComplete)
        assertFalse(metrics.isCritical)

        val done = baseShield(
            type = FocusType.GOAL,
            timeLimitMinutes = 60,
            remainingTimeMillis = 0L
        )
        val doneMetrics = computeHomeFocusBadgeMetrics(done, nowMillis = 10_000L)
        assertEquals(1f, doneMetrics.fillFraction, 0.001f)
        assertTrue(doneMetrics.isGoalComplete)
    }

    @Test
    fun shieldProgress_drainsAndMarksCriticalBelowTwentyPercent() {
        val healthy = baseShield(
            type = FocusType.SHIELD,
            timeLimitMinutes = 60,
            remainingTimeMillis = 30 * 60_000L
        )
        val healthyMetrics = computeHomeFocusBadgeMetrics(healthy, nowMillis = 10_000L)
        assertEquals(0.5f, healthyMetrics.fillFraction, 0.001f)
        assertFalse(healthyMetrics.isCritical)

        val low = baseShield(
            type = FocusType.SHIELD,
            timeLimitMinutes = 60,
            remainingTimeMillis = 6 * 60_000L
        )
        val lowMetrics = computeHomeFocusBadgeMetrics(low, nowMillis = 10_000L)
        assertEquals(0.1f, lowMetrics.fillFraction, 0.001f)
        assertTrue(lowMetrics.isCritical)
    }

    @Test
    fun sessionPromptShield_tracksRemainingUsesAndExhaustedState() {
        val now = 1_000_000L
        val active = baseShield(
            type = FocusType.SHIELD,
            timeLimitMinutes = 0,
            remainingTimeMillis = 0L,
            maxUsesPerPeriod = 5,
            currentPeriodUses = 2,
            refreshPeriodMinutes = 60,
            lastPeriodResetTimestamp = now - 60_000L
        )
        val activeMetrics = computeHomeFocusBadgeMetrics(active, nowMillis = now)
        assertTrue(activeMetrics.isSessionPromptOnly)
        assertEquals(3, activeMetrics.remainingUses)
        assertEquals(0.6f, activeMetrics.fillFraction, 0.001f)
        assertFalse(activeMetrics.isCritical)

        val exhausted = active.copy(currentPeriodUses = 5)
        val exhaustedMetrics = computeHomeFocusBadgeMetrics(exhausted, nowMillis = now)
        assertTrue(exhaustedMetrics.usesExhausted)
        assertTrue(exhaustedMetrics.isLocked)
        assertTrue(exhaustedMetrics.isCritical)
        assertEquals(0f, exhaustedMetrics.fillFraction, 0.001f)
    }

    @Test
    fun pausedShield_isLockedWithoutCriticalErrorState() {
        val paused = baseShield(
            type = FocusType.SHIELD,
            timeLimitMinutes = 60,
            remainingTimeMillis = 5 * 60_000L,
            isPaused = true,
            pauseEndTimestamp = 50_000L
        )
        val metrics = computeHomeFocusBadgeMetrics(paused, nowMillis = 10_000L)
        assertTrue(metrics.isEffectivelyPaused)
        assertTrue(metrics.isLocked)
        assertFalse(metrics.isCritical)
    }

    @Test
    fun resolveExpressiveShapeIndices_avoidsAdjacentAndPreferAllUnique() {
        val duplicateIds = listOf("a", "a", "a", "b", "b")
        val indices = resolveExpressiveShapeIndices(duplicateIds)
        assertEquals(duplicateIds.size, indices.size)
        for (i in 1 until indices.size) {
            assertNotEquals(indices[i - 1], indices[i])
        }

        val unique = resolveExpressiveShapeIndices(listOf("x", "x", "x"), preferAllUnique = true)
        assertEquals(3, unique.toSet().size)
    }

    @Test
    fun formatCompactHomeDuration_formatsReadableCompactUnits() {
        assertEquals("0m", formatCompactHomeDuration(0L))
        assertEquals("45s", formatCompactHomeDuration(45_000L))
        assertEquals("25m", formatCompactHomeDuration(25 * 60_000L))
        assertEquals("1h", formatCompactHomeDuration(60 * 60_000L))
        assertEquals("1h 15m", formatCompactHomeDuration(75 * 60_000L))
    }

    @Test
    fun defaultHomeFocusCardStyle_isExpressiveShapes() {
        assertEquals(HomeFocusCardStyle.EXPRESSIVE_SHAPES, UserPreferences().homeFocusCardStyle)
    }

    @Test
    fun buildHoneycombRows_formsCompactWideStartSilhouettesAndPreventsNeighborCollisions() {
        assertEquals(listOf(3), buildCircularHoneycombRowSizes(3, 3))
        assertEquals(listOf(1, 2, 1), buildCircularHoneycombRowSizes(4, 3))
        assertEquals(listOf(2, 3), buildCircularHoneycombRowSizes(5, 3))
        assertEquals(listOf(2, 3, 2), buildCircularHoneycombRowSizes(7, 3))
        assertEquals(listOf(3, 2, 3), buildCircularHoneycombRowSizes(8, 3))
        assertEquals(listOf(3, 2, 3, 1), buildCircularHoneycombRowSizes(9, 3))
        assertEquals(listOf(3, 2, 3, 2), buildCircularHoneycombRowSizes(10, 3))
        assertEquals(listOf(2, 3, 2, 3, 2), buildCircularHoneycombRowSizes(12, 3))

        val items = (1..10).map { "pkg.same" }
        val rows = buildHoneycombRows(items = items, wideRowCount = 3, idOf = { it })
        assertEquals(listOf(3, 2, 3, 2), rows.map { it.cells.size })

        rows.forEachIndexed { rowIdx, row ->
            for (c in 1 until row.cells.size) {
                assertNotEquals(row.cells[c - 1].shapeIndex, row.cells[c].shapeIndex)
                assertNotEquals(row.cells[c - 1].toneIndex, row.cells[c].toneIndex)
            }
            if (rowIdx > 0) {
                val prev = rows[rowIdx - 1].cells
                row.cells.forEach { cell ->
                    prev.filter { kotlin.math.abs(it.xCenter - cell.xCenter) <= 0.75 }.forEach { neighbor ->
                        assertNotEquals(neighbor.shapeIndex, cell.shapeIndex)
                        assertNotEquals(neighbor.toneIndex, cell.toneIndex)
                    }
                }
            }
        }
    }

    @Test
    fun resolveEffectiveHomeFocusFilter_fallsBackToAllWhenNoWebsitesExist() {
        assertEquals(
            HomeFocusFilterMode.ALL,
            resolveEffectiveHomeFocusFilter(HomeFocusFilterMode.WEBSITES, hasAnyWebsite = false)
        )
        assertEquals(
            HomeFocusFilterMode.ALL,
            resolveEffectiveHomeFocusFilter(HomeFocusFilterMode.APPS, hasAnyWebsite = false)
        )
        assertEquals(
            HomeFocusFilterMode.WEBSITES,
            resolveEffectiveHomeFocusFilter(HomeFocusFilterMode.WEBSITES, hasAnyWebsite = true)
        )
        assertEquals(
            HomeFocusFilterMode.APPS,
            resolveEffectiveHomeFocusFilter(HomeFocusFilterMode.APPS, hasAnyWebsite = true)
        )
    }
}
