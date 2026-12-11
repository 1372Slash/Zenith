package com.etrisad.zenith.data.website

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class CompactDomainSetTest {

    @Test
    fun emptySetMatchesNothing() {
        val set = CompactDomainSet.EMPTY
        assertTrue(set.isEmpty())
        assertEquals(0, set.size)
        assertFalse("example.com" in set)
        assertFalse(WebsiteKeywordMatcher.matchesDomainSet(set, "https://example.com/page"))
    }

    @Test
    fun parsesCommentsBlanksDuplicatesAndMatchesSubdomains() {
        val raw = """
            # comment line
            
            Example.COM
            example.com
            sub.blocked.org
            z-domain.net
            a-domain.io
        """.trimIndent()

        val set = CompactDomainSet.fromInputStream(ByteArrayInputStream(raw.toByteArray(Charsets.UTF_8)))
        assertEquals(4, set.size)
        assertTrue("example.com" in set)
        assertTrue("sub.blocked.org" in set)
        assertTrue("z-domain.net" in set)
        assertTrue("a-domain.io" in set)
        assertFalse("other.com" in set)
        assertFalse("blocked.org" in set)

        // Subdomain matching via WebsiteKeywordMatcher
        assertTrue(WebsiteKeywordMatcher.matchesDomainSet(set, "https://www.example.com/path?x=1"))
        assertTrue(WebsiteKeywordMatcher.matchesDomainSet(set, "deep.sub.blocked.org/watch"))
        assertFalse(WebsiteKeywordMatcher.matchesDomainSet(set, "https://notexample.com"))
    }

    @Test
    fun largeDatasetBinarySearchIsExact() {
        val domains = (1..5_000).map { "site$it.example.test" }
        val set = CompactDomainSet.fromCollection(domains)
        assertEquals(5_000, set.size)
        assertTrue("site1.example.test" in set)
        assertTrue("site2500.example.test" in set)
        assertTrue("site5000.example.test" in set)
        assertFalse("site0.example.test" in set)
        assertFalse("site5001.example.test" in set)
    }
}
