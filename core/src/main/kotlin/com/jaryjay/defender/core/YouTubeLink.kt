package com.jaryjay.defender.core

data class YouTubeVideo(val id: String, val startSeconds: Int = 0)

private val videoId = Regex("[A-Za-z0-9_-]{11}")
private val timestamp = Regex("""(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s?)?""")
private val link = Regex("""(?:https?://)?\S*youtu\S+""")

fun findYouTubeVideo(text: String): YouTubeVideo? =
    link.findAll(text).firstNotNullOfOrNull { parseYouTubeVideo(it.value) }

/** Returns null for Shorts, channels, feeds and anything else that isn't a single video. */
fun parseYouTubeVideo(address: String): YouTubeVideo? {
    val host = hostOf(address) ?: return null
    val afterHost = address.removePrefix("https://").removePrefix("http://").substringAfter('/', "")
    val path = afterHost.substringBefore('?').substringBefore('#').split('/')
    val query = afterHost.substringAfter('?', "").substringBefore('#').split('&')
        .associate { it.substringBefore('=') to it.substringAfter('=', "") }

    val id = when {
        host == "youtu.be" -> path.first()
        !host.isWithin("youtube.com") -> null
        path.first() == "watch" -> query["v"]
        path.first() in setOf("live", "embed") -> path.getOrNull(1)
        else -> null
    }
    return id?.takeIf(videoId::matches)?.let { YouTubeVideo(it, seconds(query["t"].orEmpty())) }
}

private fun seconds(text: String): Int {
    val parts = timestamp.matchEntire(text)?.groupValues ?: return 0
    val (hours, minutes, seconds) = parts.drop(1).map { it.toIntOrNull() ?: 0 }
    return hours * 3600 + minutes * 60 + seconds
}
