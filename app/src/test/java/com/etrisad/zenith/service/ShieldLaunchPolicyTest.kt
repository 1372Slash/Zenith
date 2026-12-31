package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.screens.profile.calcSessionPromptShieldXp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldLaunchPolicyTest {

    private fun shield(
        timeLimitMinutes: Int = 30,
        isSessionPromptEnabled: Boolean = true,
        type: FocusType = FocusType.SHIELD
    ) = ShieldEntity(
        packageName = "com.example.app",
        appName = "Example",
        type = type,
        timeLimitMinutes = timeLimitMinutes,
        isSessionPromptEnabled = isSessionPromptEnabled
    )

    @Test
    fun defaultShieldAlwaysShowsLaunchOverlayAndBlocks() {
        val s = shield(timeLimitMinutes = 30, isSessionPromptEnabled = true)
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 0L))
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 10 * 60_000L))
        assertTrue(ShieldLaunchPolicy.isShieldBlockingNow(s, totalUsageMillis = 0L))
    }

    @Test
    fun basicTimeLimitBypassesLaunchOverlayUntilLimitReached() {
        val s = shield(timeLimitMinutes = 30, isSessionPromptEnabled = false)

        assertTrue(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 0L))
        assertTrue(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 29 * 60_000L + 59_000L))
        assertFalse(ShieldLaunchPolicy.isShieldBlockingNow(s, totalUsageMillis = 15 * 60_000L))

        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 30 * 60_000L))
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 45 * 60_000L))
        assertTrue(ShieldLaunchPolicy.isShieldBlockingNow(s, totalUsageMillis = 30 * 60_000L))
    }

    @Test
    fun zeroMinuteLimitNeverBypassesEvenWhenSessionPromptDisabled() {
        val s = shield(timeLimitMinutes = 0, isSessionPromptEnabled = false)
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 0L))
        assertTrue(ShieldLaunchPolicy.isShieldBlockingNow(s, totalUsageMillis = 0L))
    }

    @Test
    fun mindfulGatewayNeverBypassesLaunchOverlay() {
        val s = shield(timeLimitMinutes = 30, isSessionPromptEnabled = false)
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 0L, isMindfulGateway = true))
    }

    @Test
    fun goalEntityIsNeverHandledByShieldLaunchPolicy() {
        val g = shield(timeLimitMinutes = 30, isSessionPromptEnabled = false, type = FocusType.GOAL)
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(g, totalUsageMillis = 0L))
        assertFalse(ShieldLaunchPolicy.isShieldBlockingNow(g, totalUsageMillis = 60 * 60_000L))
    }

    @Test
    fun sessionPromptOnlyShieldHasNoTimeLimitAndAlwaysPrompts() {
        val s = shield(timeLimitMinutes = 0, isSessionPromptEnabled = true)
        assertFalse(s.hasTimeLimit)
        assertFalse(ShieldLaunchPolicy.shouldBypassLaunchOverlay(s, totalUsageMillis = 0L))
        assertTrue(ShieldLaunchPolicy.isShieldBlockingNow(s, totalUsageMillis = 0L))
    }

    @Test
    fun sessionPromptOnlyXpScalesWithFrictionAndZeroesOnEmergencyUse() {
        assertEquals(50, calcSessionPromptShieldXp(maxUsesPerPeriod = 1, refreshPeriodMinutes = 1440, usedEmergencyToday = false))
        assertEquals(40, calcSessionPromptShieldXp(maxUsesPerPeriod = 2, refreshPeriodMinutes = 360, usedEmergencyToday = false))
        assertEquals(5, calcSessionPromptShieldXp(maxUsesPerPeriod = 5, refreshPeriodMinutes = 60, usedEmergencyToday = false))
        assertEquals(0, calcSessionPromptShieldXp(maxUsesPerPeriod = 1, refreshPeriodMinutes = 1440, usedEmergencyToday = true))
    }
}
