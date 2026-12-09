package com.jaryjay.defender.data

sealed interface Redirect {
    data object JustGoBack : Redirect
    data class OpenApp(val packageName: String) : Redirect
}

data class Redirects(
    val default: Redirect = Redirect.JustGoBack,
    val byTarget: Map<String, Redirect> = emptyMap(),
) {
    fun forTarget(targetId: String) = byTarget[targetId] ?: default
}
