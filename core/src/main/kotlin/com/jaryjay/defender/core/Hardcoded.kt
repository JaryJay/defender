package com.jaryjay.defender.core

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

    val allTargets = targets + customApp + customSite + adultContent + incognito + unsupportedBrowser

    val supportedBrowsers = mapOf(
        "com.android.chrome" to BrowserLayout(
            addressIds = listOf("url_bar"),
            incognitoIds = listOf("location_bar_incognito_badge", "new_tab_incognito_container"),
        ),
    )

    val systemApps = setOf("com.android.systemui", "com.android.settings")

    const val SAFE_PAGE = "https://www.google.com"

    val defaultRules = listOf(UserRule("desiringgod.org", RuleKind.TRUSTED_SITE))

    val searchEngines = setOf("google.com", "bing.com", "duckduckgo.com", "yahoo.com")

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
