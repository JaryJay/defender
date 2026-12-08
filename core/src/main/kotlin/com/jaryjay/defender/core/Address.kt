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

/** Groups subdomains together: "en.m.wikipedia.org" and "wikipedia.org" are one site. */
fun siteOf(host: String): String {
    val labels = host.split('.')
    val hasTwoPartEnding = labels.size > 2 && labels.last().length == 2 && labels[labels.size - 2].length <= 3
    return labels.takeLast(if (hasTwoPartEnding) 3 else 2).joinToString(".")
}

fun isSearchEngine(host: String) = siteOf(host).substringBefore('.') in Hardcoded.searchEngines

fun String.isWithin(domain: String) = this == domain || endsWith(".$domain")
