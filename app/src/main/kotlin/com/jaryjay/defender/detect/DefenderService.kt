package com.jaryjay.defender.detect

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.jaryjay.defender.DefenderApp
import com.jaryjay.defender.act.Alerts
import com.jaryjay.defender.act.Blocker
import com.jaryjay.defender.core.Conditions
import com.jaryjay.defender.core.Decider
import com.jaryjay.defender.core.RuleKind
import com.jaryjay.defender.core.Screen
import com.jaryjay.defender.core.Target
import com.jaryjay.defender.core.UserRules
import com.jaryjay.defender.data.InstalledApps
import com.jaryjay.defender.data.Redirects
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

data class BlockedScreen(val screen: Screen, val target: Target)

class DefenderService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val screenChanges = Channel<Unit>(Channel.CONFLATED)
    private val decider = Decider()
    private val alerts by lazy { Alerts(this) }
    private val dnsMonitor by lazy { DnsMonitor(this, alerts::setDnsProblem) }

    @Volatile private var essentialApps = emptySet<String>()
    @Volatile private var browsers = emptySet<String>()
    @Volatile private var userRules = UserRules()

    override fun onServiceConnected() {
        val installedApps = InstalledApps(this)
        essentialApps = installedApps.essential()
        browsers = installedApps.browsers()
        alerts.setServiceProblem(false)
        dnsMonitor.start()

        val redirects = (application as DefenderApp).redirects.redirects
            .stateIn(scope, SharingStarted.Eagerly, Redirects())
        val blocker = Blocker(
            service = this,
            findBlocked = ::findBlocked,
            isAppBlocked = { decider.findBlocked(Screen(it), conditions()) != null },
            redirectFor = { redirects.value.forTarget(it.id) },
        )

        scope.launch {
            (application as DefenderApp).rules.rules.collect { userRules = it }
        }
        scope.launch {
            while (true) {
                delay(1.minutes)
                essentialApps = installedApps.essential()
                browsers = installedApps.browsers()
            }
        }
        scope.launch {
            for (change in screenChanges) {
                findBlocked()?.let { blocker.block(it) }
                delay(200.milliseconds)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        screenChanges.trySend(Unit)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        dnsMonitor.stop()
        // Android also unbinds the service briefly during app updates and UI automation.
        if (!isServiceOn()) alerts.setServiceProblem(true)
        scope.cancel()
        return super.onUnbind(intent)
    }

    private fun conditions(): Conditions {
        val now = System.currentTimeMillis()
        return Conditions(
            essentialApps = essentialApps,
            browsers = browsers,
            trustedSites = userRules.active(RuleKind.TRUSTED_SITE, now),
            blockedSites = userRules.active(RuleKind.BLOCKED_SITE, now),
            blockedApps = userRules.active(RuleKind.BLOCKED_APP, now),
        )
    }

    private fun findBlocked(): BlockedScreen? = windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode }
        .firstNotNullOfOrNull { window ->
            val root = window.root ?: return@firstNotNullOfOrNull null
            if (root.packageName in essentialApps) return@firstNotNullOfOrNull null
            val screen = ScreenReader.read(root) ?: return@firstNotNullOfOrNull null
            decider.findBlocked(screen, conditions())?.let { BlockedScreen(screen, it) }
        }
}

fun Context.isServiceOn(): Boolean {
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    val defender = ComponentName(this, DefenderService::class.java)
    return enabled.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == defender }
}
