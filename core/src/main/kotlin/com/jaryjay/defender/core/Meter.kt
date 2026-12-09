package com.jaryjay.defender.core

import kotlin.time.Duration

/** Something whose screen time is counted. */
sealed interface Meter {
    val key: String
    val name: String
    val target: Target
}

data class DailyMeter(
    override val key: String,
    override val name: String,
    override val target: Target,
    val limit: Duration,
) : Meter

data object GameMeter : Meter {
    override val key = "games"
    override val target = Hardcoded.games
    override val name = target.name
}

private const val APP_PREFIX = "app:"
private const val SITE_PREFIX = "site:"

fun newAppMeter(packageName: String) =
    DailyMeter(APP_PREFIX + packageName, packageName, Hardcoded.unfamiliar, Hardcoded.UNFAMILIAR_LIMIT)

fun siteMeter(site: String) =
    DailyMeter(SITE_PREFIX + site, site, Hardcoded.unfamiliar, Hardcoded.UNFAMILIAR_LIMIT)

fun meterFor(key: String): Meter = when {
    key == GameMeter.key -> GameMeter
    key == Hardcoded.youTubeMeter.key -> Hardcoded.youTubeMeter
    key == Hardcoded.newsMeter.key -> Hardcoded.newsMeter
    key.startsWith(APP_PREFIX) -> newAppMeter(key.removePrefix(APP_PREFIX))
    else -> siteMeter(key.removePrefix(SITE_PREFIX))
}

val Meter.newAppPackage get() = key.takeIf { it.startsWith(APP_PREFIX) }?.removePrefix(APP_PREFIX)
