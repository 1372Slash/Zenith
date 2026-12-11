package com.etrisad.zenith.util

import com.etrisad.zenith.data.manager.GitHubUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class QualityAndSecurityTest {

    @Test
    fun copyBoundedAllowsDataWithinLimit() {
        val payload = ByteArray(1024) { (it % 127).toByte() }
        val out = ByteArrayOutputStream()
        val copied = BackupUtils.copyBounded(ByteArrayInputStream(payload), out, maxBytes = 1024L)
        assertEquals(1024L, copied)
        assertEquals(1024, out.size())
    }

    @Test
    fun copyBoundedRejectsZipBombExceedingLimit() {
        val payload = ByteArray(2048) { 1 }
        val out = ByteArrayOutputStream()
        try {
            BackupUtils.copyBounded(ByteArrayInputStream(payload), out, maxBytes = 1024L)
            fail("Expected IOException when stream exceeds maxBytes")
        } catch (expected: IOException) {
            assertTrue(expected.message?.contains("maximum allowed") == true)
        }
    }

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
