package com.jaryjay.defender.core

import java.net.URLDecoder

class AdultTextChecker(
    private val fragments: Set<String> = Hardcoded.adultFragments,
    private val phrases: Set<String> = Hardcoded.adultPhrases,
    private val helpWords: Set<String> = Hardcoded.helpWords,
) {
    fun isAdult(text: String): Boolean {
        val words = " " + decode(text).lowercase().replace(notAlphanumeric, " ") + " "
        if (helpWords.any { " $it " in words }) return false
        return fragments.any { it in words } || phrases.any { " $it " in words }
    }

    private fun decode(text: String) =
        runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)

    private companion object {
        val notAlphanumeric = Regex("[^a-z0-9]+")
    }
}
