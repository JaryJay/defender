package com.jaryjay.defender.core

import kotlin.time.Duration.Companion.hours

val LOOSENING_DELAY = 24.hours

enum class RuleKind(val isStrict: Boolean) {
    TRUSTED_SITE(isStrict = false),
    BLOCKED_SITE(isStrict = true),
    BLOCKED_APP(isStrict = true),
}

/** [value] is a domain for sites and a package name for apps. */
data class UserRule(
    val value: String,
    val kind: RuleKind,
    val startsAt: Long = 0,
    val endsAt: Long? = null,
) {
    fun isActive(now: Long) = now >= startsAt && !hasEnded(now)
    fun hasEnded(now: Long) = endsAt != null && now >= endsAt
}

data class UserRules(val rules: List<UserRule> = Hardcoded.defaultRules) {
    fun active(kind: RuleKind, now: Long) =
        rules.filter { it.kind == kind && it.isActive(now) }.map { it.value }.toSet()

    fun visible(kind: RuleKind, now: Long) =
        rules.filter { it.kind == kind && !it.hasEnded(now) }.sortedBy { it.value }

    fun add(value: String, kind: RuleKind, now: Long): UserRules = when {
        kind.isStrict -> UserRules(without(value, kind) + UserRule(value, kind))
        rules.any { it.value == value && it.kind == kind } -> this
        else -> UserRules(rules + UserRule(value, kind, startsAt = now + LOOSENING_DELAY.inWholeMilliseconds))
    }

    fun remove(rule: UserRule, now: Long): UserRules {
        val others = without(rule.value, rule.kind)
        return when {
            !rule.kind.isStrict -> UserRules(others)
            rule.endsAt != null -> this
            else -> UserRules(others + rule.copy(endsAt = now + LOOSENING_DELAY.inWholeMilliseconds))
        }
    }

    private fun without(value: String, kind: RuleKind) =
        rules.filterNot { it.value == value && it.kind == kind }
}

/** Returns null for invalid input and for search engines, which can't be trusted or blocked. */
fun parseSite(input: String): String? = hostOf(input)
    ?.removePrefix("www.")
    ?.takeIf { '.' in it }
    ?.takeIf { domain -> Hardcoded.searchEngines.none(domain::isWithin) }
