package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShieldPauseStateTest {

    @Before
    fun setUp() {
        SharedMonitoringState.replaceAllShields(emptyList())
    }

    @After
    fun tearDown() {
        SharedMonitoringState.replaceAllShields(emptyList())
    }

    private fun shield(
        pkg: String = "com.example.app",
        isPaused: Boolean = false,
        pauseEndTimestamp: Long = 0L
    ) = ShieldEntity(
        packageName = pkg,
        appName = "Example",
        type = FocusType.SHIELD,
        timeLimitMinutes = 30,
        isPaused = isPaused,
        pauseEndTimestamp = pauseEndTimestamp
    )

    @Test
    fun putShieldImmediatelyReflectsPausedStateInSharedMonitoringState() {
        val active = shield(isPaused = false, pauseEndTimestamp = 0L)
        SharedMonitoringState.putShield(active)
        assertFalse(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 1_000L))

        val paused = active.copy(isPaused = true, pauseEndTimestamp = 10_000L)
        SharedMonitoringState.putShield(paused)
        assertTrue(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 5_000L))
    }

    @Test
    fun indefinitePauseRemainsPausedUntilResumed() {
        val pausedIndefinitely = shield(isPaused = true, pauseEndTimestamp = 0L)
        SharedMonitoringState.putShield(pausedIndefinitely)

        assertTrue(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = Long.MAX_VALUE / 2))

        SharedMonitoringState.putShield(pausedIndefinitely.copy(isPaused = false, pauseEndTimestamp = 0L))
        assertFalse(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 1_000L))
    }

    @Test
    fun timedPauseExpiresAtPauseEndTimestamp() {
        val pausedUntil = shield(isPaused = true, pauseEndTimestamp = 10_000L)
        SharedMonitoringState.putShield(pausedUntil)

        assertTrue(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 9_999L))
        assertFalse(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 10_000L))
        assertFalse(SharedMonitoringState.isPackageShieldPaused("com.example.app", nowMillis = 15_000L))
    }

    @Test
    fun removeShieldClearsPausedState() {
        SharedMonitoringState.putShield(shield(isPaused = true, pauseEndTimestamp = 0L))
        assertTrue(SharedMonitoringState.isPackageShieldPaused("com.example.app"))

        SharedMonitoringState.removeShield("com.example.app")
        assertFalse(SharedMonitoringState.isPackageShieldPaused("com.example.app"))
    }
}
