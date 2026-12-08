package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AddressTest {
    @Test
    fun `extracts host from addresses`() {
        assertEquals("m.youtube.com", hostOf("https://m.youtube.com/watch?v=abc"))
        assertEquals("youtu.be", hostOf("youtu.be/abc"))
        assertEquals("example.com", hostOf("Example.com:8080?q=1"))
        assertEquals("x.com", hostOf("x.com"))
        assertEquals("example.com", hostOf("\u200Eexample.com"))
    }

    @Test
    fun `ignores text that is not an address`() {
        listOf("", "youtube", "see youtube.com", "info@youtube.com", "12.30", "Search or type URL")
            .forEach { assertNull(hostOf(it), it) }
    }
}
