package com.etrisad.zenith.util

import com.etrisad.zenith.data.manager.GitHubUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityAndSecurityTest {

    @Test
    fun semVerComparisonHandlesPreReleasesAndPrefixes() {
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0", "1.6.6") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("v1.7.0-beta1", "1.6.6") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0", "1.7.0-beta1") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0-rc1", "1.7.0-beta1") > 0)
        assertEquals(0, GitHubUpdateManager.compareVersions("v1.6.6", "1.6.6"))
        assertTrue(GitHubUpdateManager.compareVersions("1.6.5", "1.6.6") < 0)
    }
}
