package com.jaryjay.defender.core

data class Conditions(
    val essentialApps: Set<String> = emptySet(),
    val browsers: Set<String> = emptySet(),
    val trustedSites: Set<String> = emptySet(),
    val blockedSites: Set<String> = emptySet(),
    val blockedApps: Set<String> = emptySet(),
    val appGroups: Map<String, AppGroup> = emptyMap(),
)

class Decider(
    private val targets: List<Target> = Hardcoded.targets,
    private val textChecker: AdultTextChecker = AdultTextChecker(),
) {
    /** Returns the target to block, or null if the screen is allowed. */
    fun findBlocked(screen: Screen, conditions: Conditions): Target? {
        val app = screen.packageName
        if (app in conditions.essentialApps) return null
        return targets.find { app in it.packages }
            ?: Hardcoded.customApp.takeIf { app in conditions.blockedApps }
            ?: Hardcoded.unsupportedBrowser.takeIf {
                app in conditions.browsers && app !in Hardcoded.supportedBrowsers
            }
            ?: screen.page?.let { findBlocked(it, conditions) }
    }

    /** Returns what this screen's time counts towards, or null if it is unlimited. */
    fun findMeter(screen: Screen, conditions: Conditions): Meter? {
        val app = screen.packageName
        return when {
            screen.isYouTubePlayer -> Hardcoded.youTubeMeter
            app in conditions.essentialApps -> null
            else -> when (conditions.appGroups[app]) {
                AppGroup.GAME -> GameMeter
                AppGroup.NEWS -> Hardcoded.newsMeter
                AppGroup.NEW -> newAppMeter(app)
                AppGroup.ALLOWED, null -> screen.page?.let { findMeter(it, conditions) }
            }
        }
    }

    private fun findMeter(page: WebPage, conditions: Conditions): Meter? {
        val host = page.addresses.firstNotNullOfOrNull(::hostOf) ?: return null
        return when {
            conditions.trustedSites.any(host::isWithin) -> null
            Hardcoded.newsSites.any(host::isWithin) -> Hardcoded.newsMeter
            isSearchEngine(host) -> null
            else -> siteMeter(siteOf(host))
        }
    }

    private fun findBlocked(page: WebPage, conditions: Conditions): Target? {
        if (page.isIncognito) return Hardcoded.incognito

        val hosts = page.addresses.mapNotNull(::hostOf)
        if (hosts.isEmpty()) {
            targets.find { it.ownsTitle(page.title) }?.let { return it }
        }
        targets.find { target -> hosts.any(target::ownsHost) }?.let { return it }
        conditions.blockedSites.find { site -> hosts.any { it.isWithin(site) } }
            ?.let { return Hardcoded.customSite.copy(name = it) }

        val isTrusted = hosts.isNotEmpty() && hosts.all { conditions.trustedSites.any(it::isWithin) }
        val text = page.addresses + page.title + page.heading
        return Hardcoded.adultContent.takeIf { !isTrusted && text.any(textChecker::isAdult) }
    }
}
