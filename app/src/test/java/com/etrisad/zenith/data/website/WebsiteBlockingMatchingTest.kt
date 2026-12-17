package com.etrisad.zenith.data.website

import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.service.MultiWindowPackageResolver
import com.etrisad.zenith.service.ParsedSchedule
import com.etrisad.zenith.service.SharedMonitoringState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WebsiteBlockingMatchingTest {

    @Test
    fun `extractDomain normalizes scheme case trailing slash path and www`() {
        assertEquals("reddit.com", WebsiteRepository.extractDomain("https://reddit.com/"))
        assertEquals("reddit.com", WebsiteRepository.extractDomain("https://WWW.Reddit.com/r/android"))
        assertEquals("reddit.com", WebsiteRepository.extractDomain("Reddit.com/r/kotlin?sort=top"))
        assertEquals("m.reddit.com", WebsiteRepository.extractDomain("https://m.reddit.com:443/"))
        assertEquals("youtube.com", WebsiteRepository.extractDomain("  www.YouTube.com.  "))
    }

    @Test
    fun `domainsMatch matches exact and subdomains without matching unrelated suffixes`() {
        assertTrue(WebsiteRepository.domainsMatch("reddit.com", "reddit.com"))
        assertTrue(WebsiteRepository.domainsMatch("m.reddit.com", "reddit.com"))
        assertTrue(WebsiteRepository.domainsMatch("old.reddit.com", "reddit.com"))
        assertTrue(WebsiteRepository.domainsMatch("www.reddit.com", "reddit.com"))
        assertFalse(WebsiteRepository.domainsMatch("notreddit.com", "reddit.com"))
        assertFalse(WebsiteRepository.domainsMatch("reddit.com.evil.org", "reddit.com"))
    }

    @Test
    fun `findMatchingWebsitePackage resolves exact and parent domain rules`() {
        val rules = setOf("zenith-web:reddit.com", "com.android.chrome")

        assertEquals(
            "zenith-web:reddit.com",
            WebsiteRepository.findMatchingWebsitePackage("zenith-web:reddit.com", rules)
        )
        assertEquals(
            "zenith-web:reddit.com",
            WebsiteRepository.findMatchingWebsitePackage("zenith-web:m.reddit.com", rules)
        )
        assertEquals(
            "zenith-web:reddit.com",
            WebsiteRepository.findMatchingWebsitePackage("zenith-web:old.reddit.com", rules)
        )
        assertNull(
            WebsiteRepository.findMatchingWebsitePackage("zenith-web:notreddit.com", rules)
        )
    }

    @Test
    fun `schedule matching catches mobile subdomain for blocked website`() {
        val blockSchedule = ParsedSchedule(
            id = 10L,
            startMinutes = 8 * 60,
            endMinutes = 20 * 60,
            mode = ScheduleMode.BLOCK,
            packageNames = setOf("zenith-web:reddit.com"),
            activeDays = setOf(Calendar.WEDNESDAY)
        )
        val allowSchedule = ParsedSchedule(
            id = 11L,
            startMinutes = 8 * 60,
            endMinutes = 20 * 60,
            mode = ScheduleMode.ALLOW,
            packageNames = setOf("zenith-web:wikipedia.org"),
            activeDays = setOf(Calendar.WEDNESDAY)
        )

        assertTrue(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = "zenith-web:m.reddit.com",
                schedules = listOf(blockSchedule),
                dayOfWeek = Calendar.WEDNESDAY,
                minuteOfDay = 12 * 60
            )
        )
        assertFalse(
            MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = "zenith-web:en.wikipedia.org",
                schedules = listOf(allowSchedule),
                dayOfWeek = Calendar.WEDNESDAY,
                minuteOfDay = 12 * 60
            )
        )
    }

    @Test
    fun `blacklist mode does not exempt mobile subdomain of a scheduled website`() {
        val prevMode = SharedMonitoringState.blockingMode
        val prevTargeted = SharedMonitoringState.targetedPackages
        val prevBlacklisted = SharedMonitoringState.blacklistedPackages
        try {
            SharedMonitoringState.blockingMode = BlockingMode.BLACKLIST
            SharedMonitoringState.targetedPackages = setOf("zenith-web:reddit.com")
            SharedMonitoringState.blacklistedPackages = emptySet()

            assertFalse(SharedMonitoringState.isBlockingExempt("zenith-web:reddit.com"))
            assertFalse(SharedMonitoringState.isBlockingExempt("zenith-web:m.reddit.com"))
            assertTrue(SharedMonitoringState.isBlockingExempt("zenith-web:example.com"))
        } finally {
            SharedMonitoringState.blockingMode = prevMode
            SharedMonitoringState.targetedPackages = prevTargeted
            SharedMonitoringState.blacklistedPackages = prevBlacklisted
        }
    }
}
