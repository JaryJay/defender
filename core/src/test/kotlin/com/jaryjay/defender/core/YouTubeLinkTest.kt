package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YouTubeLinkTest {
    private val id = "aqz-KE-bpKQ"

    @Test
    fun `recognises single videos`() {
        listOf(
            "https://www.youtube.com/watch?v=$id",
            "m.youtube.com/watch?app=desktop&v=$id&list=PL123",
            "https://youtu.be/$id?si=abc",
            "youtube.com/live/$id",
            "https://www.youtube.com/embed/$id",
        ).forEach { assertEquals(YouTubeVideo(id), parseYouTubeVideo(it), it) }
    }

    @Test
    fun `reads start times`() {
        assertEquals(YouTubeVideo(id, 90), parseYouTubeVideo("https://youtu.be/$id?t=90"))
        assertEquals(YouTubeVideo(id, 3723), parseYouTubeVideo("https://youtu.be/$id?t=1h2m3s"))
    }

    @Test
    fun `refuses everything else`() {
        listOf(
            "https://www.youtube.com",
            "https://www.youtube.com/shorts/$id",
            "https://www.youtube.com/@channel",
            "https://www.youtube.com/results?search_query=$id",
            "https://www.youtube.com/watch?v=\"><script>",
            "https://notyoutube.com/watch?v=$id",
        ).forEach { assertNull(parseYouTubeVideo(it), it) }
    }

    @Test
    fun `finds links in shared text`() {
        assertEquals(YouTubeVideo(id), findYouTubeVideo("Watch this! https://youtu.be/$id?si=x thanks"))
        assertNull(findYouTubeVideo("I like youtube"))
    }
}
