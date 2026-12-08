package com.jaryjay.defender.core

data class Target(
    val id: String,
    val name: String,
    val packages: Set<String> = emptySet(),
    val domains: Set<String> = emptySet(),
    val exceptDomains: Set<String> = emptySet(),
    val titleEndings: Set<String> = emptySet(),
) {
    fun ownsHost(host: String) =
        domains.any { host.isWithin(it) } && exceptDomains.none { host.isWithin(it) }

    fun ownsTitle(title: String): Boolean {
        val normalized = title.trim().lowercase()
        return normalized == name.lowercase() || titleEndings.any(normalized::endsWith)
    }
}
