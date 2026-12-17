package com.etrisad.zenith.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DevUsageOverrideStoreTest {

    @Before
    fun setUp() {
        DevUsageOverrideStore.clearForTest()
    }

    @After
    fun tearDown() {
        DevUsageOverrideStore.clearForTest()
    }

    @Test
    fun increaseAppUsage_replacesSystemValueAndPreservesOtherApps() {
        val date = "2026-12-15"
        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.a",
            dateStr = date,
            targetMillis = 60 * 60_000L,
            currentSystemMillis = 15 * 60_000L
        )

        val result = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = mapOf(
                "com.example.a" to 15 * 60_000L,
                "com.example.b" to 10 * 60_000L
            ),
            dateStr = date
        )

        assertEquals(60 * 60_000L, result["com.example.a"])
        assertEquals(10 * 60_000L, result["com.example.b"])
        assertTrue(DevUsageOverrideStore.hasAppOverride("com.example.a", date))
        assertTrue(DevUsageOverrideStore.hasAnyAppOverride(date))
    }

    @Test
    fun decreaseAppUsage_andSetToZero_updatesAndRemovesEntry() {
        val date = "2026-12-15"
        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.a",
            dateStr = date,
            targetMillis = 5 * 60_000L,
            currentSystemMillis = 30 * 60_000L
        )
        val reduced = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = mapOf("com.example.a" to 30 * 60_000L),
            dateStr = date
        )
        assertEquals(5 * 60_000L, reduced["com.example.a"])

        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.a",
            dateStr = date,
            targetMillis = 0L,
            currentSystemMillis = 30 * 60_000L
        )
        val zeroed = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = mapOf("com.example.a" to 30 * 60_000L),
            dateStr = date
        )
        assertNull(zeroed["com.example.a"])
    }

    @Test
    fun continuedUsageAfterEdit_accumulatesDeltaOnTopOfTarget() {
        val date = "2026-12-15"
        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.a",
            dateStr = date,
            targetMillis = 45 * 60_000L,
            currentSystemMillis = 15 * 60_000L
        )

        val later = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = mapOf("com.example.a" to 18 * 60_000L),
            dateStr = date
        )
        assertEquals(48 * 60_000L, later["com.example.a"])
    }

    @Test
    fun editAppWithNoSystemUsageYet_addsEntryToUsageMap() {
        val date = "2026-12-15"
        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.unused",
            dateStr = date,
            targetMillis = 25 * 60_000L,
            currentSystemMillis = 0L
        )

        val result = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = emptyMap(),
            dateStr = date
        )
        assertEquals(25 * 60_000L, result["com.example.unused"])
    }

    @Test
    fun nextDay_ignoresPreviousDayOverrides() {
        DevUsageOverrideStore.setAppOverrideForTest(
            packageName = "com.example.a",
            dateStr = "2026-12-15",
            targetMillis = 90 * 60_000L,
            currentSystemMillis = 10 * 60_000L
        )

        val nextDay = DevUsageOverrideStore.applyAppOverrides(
            rawAppUsageMap = mapOf("com.example.a" to 5 * 60_000L),
            dateStr = "2026-12-16"
        )
        assertEquals(5 * 60_000L, nextDay["com.example.a"])
        assertFalse(DevUsageOverrideStore.hasAppOverride("com.example.a", "2026-12-16"))
        assertFalse(DevUsageOverrideStore.hasAnyAppOverride("2026-12-16"))
    }
}
