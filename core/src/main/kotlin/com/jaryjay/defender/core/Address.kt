package com.jaryjay.defender.core

private val hostPattern = Regex("""([a-z0-9]([a-z0-9-]*[a-z0-9])?\.)+[a-z][a-z0-9-]*[a-z0-9]""")

fun hostOf(address: String): String? {
    // Samsung Internet prefixes addresses with an invisible text-direction mark.
    val text = address.filter { it.category != CharCategory.FORMAT }.trim().lowercase()
    if (text.any(Char::isWhitespace)) return null
    return text
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringBefore(':')
        .takeIf(hostPattern::matches)
}

fun String.isWithin(domain: String) = this == domain || endsWith(".$domain")
