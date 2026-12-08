package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserRulesTest {
    private val day = LOOSENING_DELAY.inWholeMilliseconds
    private val now = 1_000_000L
    private val empty = UserRules(emptyList())

    private fun UserRules.trusted(at: Long) = active(RuleKind.TRUSTED_SITE, at)
    private fun UserRules.blocked(at: Long) = active(RuleKind.BLOCKED_SITE, at)

    @Test
    fun `trusting waits a day and untrusting is instant`() {
        val added = empty.add("a.com", RuleKind.TRUSTED_SITE, now)
        assertEquals(emptySet(), added.trusted(now + day - 1))
        assertEquals(setOf("a.com"), added.trusted(now + day))
        assertEquals(added, added.add("a.com", RuleKind.TRUSTED_SITE, now + 5))
        assertEquals(empty, added.remove(added.rules.single(), now + day))
    }

    @Test
    fun `blocking is instant and unblocking waits a day`() {
        val added = empty.add("a.com", RuleKind.BLOCKED_SITE, now)
        assertEquals(setOf("a.com"), added.blocked(now))

        val removed = added.remove(added.rules.single(), now)
        assertEquals(setOf("a.com"), removed.blocked(now + day - 1))
        assertEquals(emptySet(), removed.blocked(now + day))
        assertEquals(removed, removed.remove(removed.rules.single(), now + 5))
        assertEquals(added, removed.add("a.com", RuleKind.BLOCKED_SITE, now + 5))
    }

    @Test
    fun `parses sites and refuses search engines`() {
        assertEquals("example.com", parseSite(" https://www.Example.com/page "))
        listOf("", "example", "www.com", "google.com", "images.google.com", "google.ca", "www.google.co.uk", "www.bing.com")
            .forEach { assertNull(parseSite(it), it) }
    }
}
