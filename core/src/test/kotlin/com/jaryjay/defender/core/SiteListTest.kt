package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SiteListTest {
    private val day = LOOSENING_DELAY.inWholeMilliseconds
    private val now = 1_000_000L
    private val empty = SiteList(emptyList())

    private fun SiteList.trusted(at: Long) = active(SiteKind.TRUSTED, at)
    private fun SiteList.blocked(at: Long) = active(SiteKind.BLOCKED, at)

    @Test
    fun `trusting waits a day and untrusting is instant`() {
        val added = empty.add("a.com", SiteKind.TRUSTED, now)
        assertEquals(emptySet(), added.trusted(now + day - 1))
        assertEquals(setOf("a.com"), added.trusted(now + day))
        assertEquals(added, added.add("a.com", SiteKind.TRUSTED, now + 5))
        assertEquals(empty, added.remove(added.sites.single(), now + day))
    }

    @Test
    fun `blocking is instant and unblocking waits a day`() {
        val added = empty.add("a.com", SiteKind.BLOCKED, now)
        assertEquals(setOf("a.com"), added.blocked(now))

        val removed = added.remove(added.sites.single(), now)
        assertEquals(setOf("a.com"), removed.blocked(now + day - 1))
        assertEquals(emptySet(), removed.blocked(now + day))
        assertEquals(removed, removed.remove(removed.sites.single(), now + 5))
        assertEquals(added, removed.add("a.com", SiteKind.BLOCKED, now + 5))
    }

    @Test
    fun `parses sites and refuses search engines`() {
        assertEquals("example.com", parseSite(" https://www.Example.com/page "))
        listOf("", "example", "www.com", "google.com", "images.google.com", "www.bing.com")
            .forEach { assertNull(parseSite(it), it) }
    }
}
