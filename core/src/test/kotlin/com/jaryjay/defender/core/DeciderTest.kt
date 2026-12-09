package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeciderTest {
    private val messenger = "com.facebook.orca"
    private val chrome = "com.android.chrome"
    private val firefox = "org.mozilla.firefox"

    private fun blocked(app: String, page: WebPage? = null, essential: Set<String> = emptySet()) =
        Decider().findBlocked(
            Screen(app, page),
            Conditions(
                essentialApps = essential,
                browsers = setOf(chrome, firefox),
                trustedSites = setOf("desiringgod.org", "both.com", "youtube.com"),
                blockedSites = setOf("both.com"),
                blockedApps = setOf("com.example.game"),
            ),
        )?.id

    @Test
    fun `blocks apps but not messengers`() {
        assertEquals("instagram", blocked("com.instagram.android"))
        assertEquals("app", blocked("com.example.game"))
        assertNull(blocked("com.example.game", essential = setOf("com.example.game")))
        assertNull(blocked(messenger))
    }

    @Test
    fun `blocks sites in any app`() {
        val page = WebPage(addresses = listOf("m.youtube.com"))
        assertEquals("youtube", blocked(messenger, page))
        assertEquals("youtube", blocked(chrome, page))
    }

    @Test
    fun `ignores lookalike and sign-in hosts`() {
        listOf("notyoutube.com", "netflix.com", "youtube.com.example.org", "accounts.youtube.com")
            .forEach { assertNull(blocked(chrome, WebPage(listOf(it))), it) }
    }

    @Test
    fun `uses the title only when there is no address`() {
        assertEquals("youtube", blocked(messenger, WebPage(title = "Some video - YouTube")))
        assertNull(blocked(chrome, WebPage(listOf("example.com"), "Some video - YouTube")))
        assertNull(blocked(messenger, WebPage(title = "youtube - Google Search")))
    }

    @Test
    fun `skips the word check on trusted sites only`() {
        val path = "articles/fighting-pornography"
        assertNull(blocked(chrome, WebPage(listOf("www.desiringgod.org/$path"), heading = "Pornography")))
        assertEquals("adult", blocked(chrome, WebPage(listOf("example.com/$path"))))
        assertEquals("adult", blocked(chrome, WebPage(listOf("example.com/desiringgod.org/$path"))))
        assertEquals("adult", blocked(chrome, WebPage(listOf("example.com"), heading = "NSFW pictures")))
        assertNull(blocked(chrome, WebPage(listOf("example.com"), heading = "What the Bible says about sex")))
    }

    @Test
    fun `blocked wins over trusted`() {
        assertEquals("site", blocked(messenger, WebPage(listOf("news.both.com/story"))))
        assertEquals("youtube", blocked(chrome, WebPage(listOf("youtube.com"))))
    }

    private fun meter(app: String, host: String? = null, isPlayer: Boolean = false) = Decider().findMeter(
        Screen(app, host?.let { WebPage(listOf(it)) }, isPlayer),
        Conditions(
            essentialApps = setOf("com.defender"),
            trustedSites = setOf("desiringgod.org"),
            appGroups = mapOf("game" to AppGroup.GAME, "paper" to AppGroup.NEWS, "new" to AppGroup.NEW),
        ),
    )?.key

    @Test
    fun `counts time towards the right limit`() {
        assertEquals("games", meter("game"))
        assertEquals("news", meter("paper"))
        assertEquals("app:new", meter("new"))
        assertEquals("youtube", meter("com.defender", isPlayer = true))
        assertEquals("news", meter(chrome, "www.cbc.ca/news"))
        assertEquals("news", meter(chrome, "news.google.com"))
        assertEquals("site:wikipedia.org", meter(messenger, "en.m.wikipedia.org/wiki/Cat"))
        assertEquals("site:example.co.uk", meter(chrome, "shop.example.co.uk"))
        listOf("docs.google.com", "google.ca/search?q=a", "www.desiringgod.org", "localhost")
            .forEach { assertNull(meter(chrome, it), it) }
        assertNull(meter(messenger))
        assertNull(meter("com.defender"))
    }

    @Test
    fun `blocks incognito and unsupported browsers`() {
        assertEquals("incognito", blocked(chrome, WebPage(isIncognito = true)))
        assertEquals("browser", blocked(firefox))
        assertNull(blocked(chrome))
    }

    @Test
    fun `essential apps win over every rule`() {
        val everythingWrong = WebPage(listOf("youtube.com"), "porn", isIncognito = true)
        assertNull(blocked("com.instagram.android", everythingWrong, setOf("com.instagram.android")))
        assertNull(blocked(firefox, everythingWrong, setOf(firefox)))
    }
}
