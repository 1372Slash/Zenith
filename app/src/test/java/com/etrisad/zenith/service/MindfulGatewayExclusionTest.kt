package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MindfulGatewayExclusionTest {

    @Before
    fun resetBefore() {
        SharedMonitoringState.blockingMode = BlockingMode.WHITELIST
        SharedMonitoringState.blacklistedPackages = emptySet()
        SharedMonitoringState.mindfulGatewayExcludedPackages = emptySet()
    }

    @After
    fun resetAfter() {
        SharedMonitoringState.blockingMode = BlockingMode.WHITELIST
        SharedMonitoringState.blacklistedPackages = emptySet()
        SharedMonitoringState.mindfulGatewayExcludedPackages = emptySet()
    }

    @Test
    fun appliesWhenGatewayEnabledAndNotExcludedOrBypassed() {
        assertTrue(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.social",
                gatewayEnabled = true,
                bypassed = false
            )
        )
    }

    @Test
    fun skipsWhenPackageIsExcludedFromMindfulGateway() {
        SharedMonitoringState.mindfulGatewayExcludedPackages = setOf("com.example.notes")

        assertFalse(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.notes",
                gatewayEnabled = true,
                bypassed = false
            )
        )
        assertTrue(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.social",
                gatewayEnabled = true,
                bypassed = false
            )
        )
    }

    @Test
    fun skipsWhenGatewayDisabledOrBypassed() {
        assertFalse(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.social",
                gatewayEnabled = false,
                bypassed = false
            )
        )
        assertFalse(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.social",
                gatewayEnabled = true,
                bypassed = true
            )
        )
    }

    @Test
    fun skipsExcludedPackageEvenInBlacklistMode() {
        SharedMonitoringState.blockingMode = BlockingMode.BLACKLIST
        SharedMonitoringState.blacklistedPackages = setOf("com.example.social", "com.example.notes")
        SharedMonitoringState.mindfulGatewayExcludedPackages = setOf("com.example.notes")

        assertFalse(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.notes",
                gatewayEnabled = true,
                bypassed = false
            )
        )
        assertTrue(
            SharedMonitoringState.appliesMindfulGateway(
                packageName = "com.example.social",
                gatewayEnabled = true,
                bypassed = false
            )
        )
    }

    @Test
    fun isMindfulGatewayExcludedHandlesEmptyAndConfiguredPackages() {
        SharedMonitoringState.mindfulGatewayExcludedPackages = setOf("com.example.notes")

        assertFalse(SharedMonitoringState.isMindfulGatewayExcluded(""))
        assertTrue(SharedMonitoringState.isMindfulGatewayExcluded("com.example.notes"))
        assertFalse(SharedMonitoringState.isMindfulGatewayExcluded("com.example.other"))
    }

    @Test
    fun defaultPreferencesHasNoExcludedGatewayPackages() {
        assertTrue(UserPreferences().mindfulGatewayExcludedPackages.isEmpty())
    }
}
