package com.jaryjay.defender.core

import kotlinx.serialization.Serializable

/** Ordered from loosest to strictest. */
enum class AppGroup { ALLOWED, NEWS, NEW, GAME }

@Serializable
data class SortedApp(val group: AppGroup, val nextGroup: AppGroup? = null, val changesAt: Long = 0) {
    fun groupAt(now: Long) = if (nextGroup != null && now >= changesAt) nextGroup else group

    fun moveTo(newGroup: AppGroup, now: Long): SortedApp {
        val current = groupAt(now)
        return when {
            newGroup >= current -> SortedApp(newGroup)
            newGroup == nextGroup -> this
            else -> SortedApp(current, newGroup, now + LOOSENING_DELAY.inWholeMilliseconds)
        }
    }
}
