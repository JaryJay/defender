package com.jaryjay.defender.act

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.content.Intent
import android.media.AudioManager
import androidx.core.net.toUri
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Target
import com.jaryjay.defender.core.parseYouTubeVideo
import com.jaryjay.defender.data.Redirect
import com.jaryjay.defender.detect.BlockedScreen
import com.jaryjay.defender.youtube.PlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

private val SETTLE_TIME = 350.milliseconds

class Blocker(
    private val service: AccessibilityService,
    private val findBlocked: () -> BlockedScreen?,
    private val isAppBlocked: (packageName: String) -> Boolean,
    private val redirectFor: (Target) -> Redirect,
) {
    private val cover = Cover(service)
    private var lastBlocked: BlockedScreen? = null

    suspend fun block(blocked: BlockedScreen) = withContext(Dispatchers.Main) {
        cover.show("Blocked: ${nameOf(blocked)}")
        try {
            leave()
            if (blocked == lastBlocked) replaceStuckTab(blocked.screen.packageName)
            lastBlocked = blocked
            if (!isInCall()) redirect(blocked)
            delay(SETTLE_TIME)
        } finally {
            cover.hide()
        }
    }

    private fun nameOf(blocked: BlockedScreen): String {
        if (blocked.target != Hardcoded.customApp) return blocked.target.name
        val packageManager = service.packageManager
        return runCatching {
            packageManager.getApplicationInfo(blocked.screen.packageName, 0).loadLabel(packageManager).toString()
        }.getOrDefault("App")
    }

    private suspend fun leave() {
        repeat(2) {
            service.performGlobalAction(GLOBAL_ACTION_BACK)
            delay(SETTLE_TIME)
            if (!isStillBlocked()) return
        }
        goHome()
    }

    private suspend fun isStillBlocked() = withContext(Dispatchers.Default) { findBlocked() != null }

    private suspend fun goHome() {
        service.performGlobalAction(GLOBAL_ACTION_HOME)
        delay(SETTLE_TIME)
    }

    /** Otherwise a browser that reopens on a blocked tab could never be used again. */
    private suspend fun replaceStuckTab(browser: String) {
        if (browser !in Hardcoded.supportedBrowsers || isAppBlocked(browser)) return
        open(Intent(Intent.ACTION_VIEW, Hardcoded.SAFE_PAGE.toUri()).setPackage(browser))
        delay(SETTLE_TIME)
    }

    private suspend fun redirect(blocked: BlockedScreen) {
        val video = blocked.screen.page?.addresses?.firstNotNullOfOrNull(::parseYouTubeVideo)
        if (video != null && open(PlayerActivity.intent(service, video))) return

        val redirect = redirectFor(blocked.target) as? Redirect.OpenApp ?: return
        val launch = redirect.packageName.takeUnless(isAppBlocked)
            ?.let(service.packageManager::getLaunchIntentForPackage)
        if (launch == null || !open(launch)) goHome()
    }

    private fun open(intent: Intent) =
        runCatching { service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    private fun isInCall() = service.getSystemService(AudioManager::class.java).mode in
        setOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)
}
