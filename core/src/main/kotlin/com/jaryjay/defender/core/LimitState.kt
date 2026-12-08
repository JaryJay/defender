package com.jaryjay.defender.core

import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.days

@Serializable
data class Override(val meterKey: String, val reason: String, val startsAt: Long, val endsAt: Long) {
    fun isActive(now: Long) = now in startsAt until endsAt
}

@Serializable
data class LimitState(
    val isStarted: Boolean = false,
    val apps: Map<String, SortedApp> = emptyMap(),
    val day: Long = 0,
    val usedToday: Map<String, Long> = emptyMap(),
    val gameTime: Long = 0,
    val nextGameTimeAt: Long = 0,
    val overrides: List<Override> = emptyList(),
) {
    fun start(groups: Map<String, AppGroup>, now: Long) = copy(
        isStarted = true,
        apps = groups.mapValues { SortedApp(it.value) },
        gameTime = Hardcoded.GAME_TIME.inWholeMilliseconds,
        nextGameTimeAt = now + Hardcoded.GAME_PERIOD.inWholeMilliseconds,
    )

    fun moveApp(packageName: String, groupWhenNew: AppGroup, group: AppGroup, now: Long): LimitState {
        val app = apps[packageName] ?: SortedApp(groupWhenNew)
        return copy(apps = apps + (packageName to app.moveTo(group, now)))
    }

    /** Resets daily time, adds game time that is due and forgets old overrides. */
    fun advanceTo(now: Long, today: Long): LimitState {
        if (!isStarted) return this
        val period = Hardcoded.GAME_PERIOD.inWholeMilliseconds
        val periods = if (now < nextGameTimeAt) 0 else (now - nextGameTimeAt) / period + 1
        val earned = gameTime + periods * Hardcoded.GAME_TIME.inWholeMilliseconds
        return copy(
            day = maxOf(day, today),
            usedToday = if (today > day) emptyMap() else usedToday,
            gameTime = earned.coerceAtMost(Hardcoded.GAME_TIME_CAP.inWholeMilliseconds),
            nextGameTimeAt = nextGameTimeAt + periods * period,
            overrides = overrides.filter { it.startsAt > now - 7.days.inWholeMilliseconds },
        )
    }

    fun spend(meter: Meter, time: Duration): LimitState = when (meter) {
        GameMeter -> copy(gameTime = (gameTime - time.inWholeMilliseconds).coerceAtLeast(0))
        is DailyMeter -> copy(
            usedToday = usedToday + (meter.key to (usedToday[meter.key] ?: 0) + time.inWholeMilliseconds),
        )
    }

    fun remaining(meter: Meter): Duration = when (meter) {
        GameMeter -> gameTime.milliseconds
        is DailyMeter -> (meter.limit - (usedToday[meter.key] ?: 0).milliseconds).coerceAtLeast(Duration.ZERO)
    }

    fun isUsedUp(meter: Meter, now: Long) =
        isStarted && remaining(meter) == Duration.ZERO && overrides.none { it.meterKey == meter.key && it.isActive(now) }

    fun pendingOverride(meter: Meter, now: Long) = overrides.find { it.meterKey == meter.key && now < it.endsAt }

    val overridesLeft get() = (Hardcoded.OVERRIDES_PER_WEEK - overrides.size).coerceAtLeast(0)

    fun requestOverride(meter: Meter, reason: String, now: Long): LimitState {
        if (meter == GameMeter || overridesLeft == 0 || pendingOverride(meter, now) != null) return this
        val startsAt = now + Hardcoded.OVERRIDE_WAIT.inWholeMilliseconds
        val endsAt = startsAt + Hardcoded.OVERRIDE_LENGTH.inWholeMilliseconds
        return copy(overrides = overrides + Override(meter.key, reason, startsAt, endsAt))
    }
}
