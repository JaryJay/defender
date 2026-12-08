package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdultTextCheckerTest {
    private val checker = AdultTextChecker()

    @Test
    fun `catches searches, titles and domains`() {
        listOf(
            "google.com/search?q=sex+videos",
            "google.com/search?q=sex%20videos",
            "freeporn.example",
            "NSFW: do not open",
        ).forEach { assertTrue(checker.isAdult(it), it) }
    }

    @Test
    fun `allows ordinary and help-seeking text`() {
        listOf(
            "Essex County Council",
            "google.com/search?q=middlesex+university",
            "google.com/search?q=porn+addiction+support",
            "100% broken % encoding",
        ).forEach { assertFalse(checker.isAdult(it), it) }
    }
}
