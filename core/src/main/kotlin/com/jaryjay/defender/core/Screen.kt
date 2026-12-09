package com.jaryjay.defender.core

data class Screen(
    val packageName: String,
    val page: WebPage? = null,
    val isYouTubePlayer: Boolean = false,
)

data class WebPage(
    val addresses: List<String> = emptyList(),
    val title: String = "",
    val heading: String = "",
    val isIncognito: Boolean = false,
)
