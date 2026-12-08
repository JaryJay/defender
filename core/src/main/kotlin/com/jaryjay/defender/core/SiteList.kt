package com.jaryjay.defender.core

import kotlin.time.Duration.Companion.hours

val LOOSENING_DELAY = 24.hours

enum class SiteKind { TRUSTED, BLOCKED }

data class Site(
    val domain: String,
    val kind: SiteKind,
    val startsAt: Long = 0,
    val endsAt: Long? = null,
) {
    fun isActive(now: Long) = now >= startsAt && !hasEnded(now)
    fun hasEnded(now: Long) = endsAt != null && now >= endsAt
}

data class SiteList(val sites: List<Site> = Hardcoded.defaultSites) {
    fun active(kind: SiteKind, now: Long) =
        sites.filter { it.kind == kind && it.isActive(now) }.map { it.domain }.toSet()

    fun visible(kind: SiteKind, now: Long) =
        sites.filter { it.kind == kind && !it.hasEnded(now) }.sortedBy { it.domain }

    fun add(domain: String, kind: SiteKind, now: Long): SiteList = when (kind) {
        SiteKind.BLOCKED -> SiteList(without(domain, kind) + Site(domain, kind))
        SiteKind.TRUSTED ->
            if (sites.any { it.domain == domain && it.kind == kind }) this
            else SiteList(sites + Site(domain, kind, startsAt = now + LOOSENING_DELAY.inWholeMilliseconds))
    }

    fun remove(site: Site, now: Long): SiteList = when (site.kind) {
        SiteKind.TRUSTED -> SiteList(without(site.domain, site.kind))
        SiteKind.BLOCKED ->
            if (site.endsAt != null) this
            else SiteList(
                without(site.domain, site.kind) +
                    site.copy(endsAt = now + LOOSENING_DELAY.inWholeMilliseconds),
            )
    }

    private fun without(domain: String, kind: SiteKind) =
        sites.filterNot { it.domain == domain && it.kind == kind }
}

/** Returns null for invalid input and for search engines, which can't be trusted or blocked. */
fun parseSite(input: String): String? = hostOf(input)
    ?.removePrefix("www.")
    ?.takeIf { '.' in it }
    ?.takeIf { domain -> Hardcoded.searchEngines.none(domain::isWithin) }
