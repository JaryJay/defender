package com.jaryjay.defender.core

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

data class BrowserLayout(val addressIds: List<String>, val incognitoIds: List<String>)

object Hardcoded {
    val targets = listOf(
        Target(
            id = "youtube",
            name = "YouTube",
            packages = setOf("com.google.android.youtube", "app.revanced.android.youtube"),
            domains = setOf("youtube.com", "youtu.be"),
            // Google sign-in passes through this host.
            exceptDomains = setOf("accounts.youtube.com"),
            titleEndings = setOf("- youtube"),
        ),
        Target(
            id = "instagram",
            name = "Instagram",
            packages = setOf("com.instagram.android", "com.instagram.lite"),
            domains = setOf("instagram.com", "instagr.am"),
            titleEndings = setOf("• instagram", "| instagram", "instagram photos and videos"),
        ),
        Target(
            id = "tiktok",
            name = "TikTok",
            packages = setOf(
                "com.zhiliaoapp.musically",
                "com.zhiliaoapp.musically.go",
                "com.ss.android.ugc.trill",
            ),
            domains = setOf("tiktok.com"),
            titleEndings = setOf("| tiktok", "tiktok - make your day"),
        ),
        Target(
            id = "facebook",
            name = "Facebook",
            packages = setOf("com.facebook.katana", "com.facebook.lite"),
            domains = setOf("facebook.com", "fb.watch"),
            titleEndings = setOf("| facebook"),
        ),
        Target(
            id = "reddit",
            name = "Reddit",
            packages = setOf("com.reddit.frontpage"),
            domains = setOf("reddit.com", "redd.it"),
            titleEndings = setOf("- reddit"),
        ),
        Target(
            id = "x",
            name = "X",
            packages = setOf("com.twitter.android", "com.twitter.android.lite"),
            domains = setOf("x.com", "twitter.com"),
            titleEndings = setOf("/ x"),
        ),
    )

    val adultContent = Target(id = "adult", name = "Sexual content")
    val incognito = Target(id = "incognito", name = "Incognito")
    val unsupportedBrowser = Target(id = "browser", name = "Unsupported browser")

    val customApp = Target(id = "app", name = "Your blocked apps")
    val customSite = Target(id = "site", name = "Your blocked sites")

    val games = Target(id = "games", name = "Games")
    val news = Target(id = "news", name = "News")
    val unfamiliar = Target(id = "unfamiliar", name = "New apps and sites")

    val allTargets = targets + games + news + unfamiliar + customApp + customSite +
        adultContent + incognito + unsupportedBrowser

    val UNFAMILIAR_LIMIT = 5.minutes
    val youTubeMeter = DailyMeter("youtube", "YouTube", targets.first { it.id == "youtube" }, 30.minutes)
    val newsMeter = DailyMeter("news", "News", news, 15.minutes)

    val GAME_TIME = 1.hours
    val GAME_PERIOD = 14.days
    val GAME_TIME_CAP = 4.hours

    const val OVERRIDES_PER_WEEK = 2
    val OVERRIDE_WAIT = 2.minutes
    val OVERRIDE_LENGTH = 10.minutes

    val newsSites = setOf(
        "news.google.com", "news.yahoo.com", "msn.com", "cnn.com", "bbc.com", "bbc.co.uk", "nytimes.com",
        "washingtonpost.com", "theguardian.com", "reuters.com", "apnews.com", "foxnews.com", "cbc.ca",
        "ctvnews.ca", "globalnews.ca", "cp24.com", "citynews.ca", "thestar.com", "theglobeandmail.com",
        "nationalpost.com",
    )

    val supportedBrowsers = mapOf(
        "com.android.chrome" to BrowserLayout(
            addressIds = listOf("url_bar"),
            incognitoIds = listOf("location_bar_incognito_badge", "new_tab_incognito_container"),
        ),
    )

    val systemApps = setOf("com.android.systemui", "com.android.settings")

    const val SAFE_PAGE = "https://www.google.com"

    val defaultRules = listOf(UserRule("desiringgod.org", RuleKind.TRUSTED_SITE))

    val searchEngines = setOf("google", "bing", "duckduckgo", "yahoo")

    val adultFragments = setOf(
        "porn", "hentai", "xvideos", "xnxx", "xhamster", "onlyfans", "chaturbate", "redgifs", "rule34",
    )

    val adultPhrases = setOf(
        "xxx", "nsfw", "nude", "nudes", "sexy", "erotic", "erotica", "boobs", "milf", "camgirl",
        "camgirls", "fansly", "lingerie", "bikini", "sex video", "sex videos", "sex tape",
        "naked girls", "naked women", "naked men", "strip club",
    )

    val helpWords = setOf("addiction", "recovery", "quit", "quitting", "therapy", "therapist")
}
