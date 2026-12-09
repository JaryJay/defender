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
import com.jaryjay.defender.core.AppGroup
import com.jaryjay.defender.core.Conditions
import com.jaryjay.defender.core.Decider
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Meter
import com.jaryjay.defender.core.RuleKind
import com.jaryjay.defender.core.Screen
import com.jaryjay.defender.core.Target
import com.jaryjay.defender.core.UserRules
import com.jaryjay.defender.core.newAppPackage
import com.jaryjay.defender.data.InstalledApps
import com.jaryjay.defender.data.Redirects
import com.jaryjay.defender.youtube.PlayerActivity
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

data class BlockedScreen(val screen: Screen, val target: Target, val isOutOfTime: Boolean = false)

class DefenderService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val screenChanges = Channel<Unit>(Channel.CONFLATED)
    private val decider = Decider()
    private val alerts by lazy { Alerts(this) }
    private val dnsMonitor by lazy { DnsMonitor(this, alerts::setDnsProblem) }

    @Volatile private var essentialApps = emptySet<String>()
    @Volatile private var browsers = emptySet<String>()
    @Volatile private var newAppGroups = emptyMap<String, AppGroup>()
    @Volatile private var userRules = UserRules()
    private var packageChanges = 0
    @Volatile private var lastBrowserMeter: Meter? = null

    private val app get() = application as DefenderApp
    private val timeCounter by lazy {
        TimeCounter(
            context = this,
            limits = app.limits,
            warn = { meter, minutes -> alerts.warnTimeLeft(nameOf(meter), minutes) },
            onUsedUp = { screenChanges.trySend(Unit) },
        )
    }

    override fun onServiceConnected() {
        refreshApps()
        alerts.setServiceProblem(false)
        dnsMonitor.start()

        val redirects = app.redirects.redirects
            .stateIn(scope, SharingStarted.Eagerly, Redirects())
        val blocker = Blocker(
            service = this,
            findBlocked = ::findBlocked,
            isAppBlocked = ::isAppBlocked,
            redirectFor = { redirects.value.forTarget(it.id) },
        )

        scope.launch {
            app.rules.rules.collect { userRules = it }
        }
        scope.launch {
            while (true) {
                delay(1.minutes)
                refreshApps()
            }
        }
        scope.launch { timeCounter.run() }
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

    private fun nameOf(meter: Meter): String {
        val newApp = meter.newAppPackage ?: return meter.name
        return runCatching {
            packageManager.getApplicationInfo(newApp, 0).loadLabel(packageManager).toString()
        }.getOrDefault(newApp)
    }

    private fun conditions(): Conditions {
        val now = app.clock.now()
        val sortedApps = app.limits.state.value.apps.mapValues { it.value.groupAt(now) }
        return Conditions(
            essentialApps = essentialApps,
            browsers = browsers,
            trustedSites = userRules.active(RuleKind.TRUSTED_SITE, now),
            blockedSites = userRules.active(RuleKind.BLOCKED_SITE, now),
            blockedApps = userRules.active(RuleKind.BLOCKED_APP, now),
            appGroups = newAppGroups + sortedApps,
        )
    }

    private fun findBlocked(): BlockedScreen? {
        val screens = readScreens()
        val conditions = conditions()
        screens.firstNotNullOfOrNull { screen ->
            decider.findBlocked(screen, conditions)?.let { BlockedScreen(screen, it) }
        }?.let { return it }

        val meters = screens.associateWith { findMeter(it, conditions) }
        timeCounter.meters = meters.values.filterNotNull().toSet()
        val (screen, meter) = meters.entries.find { (_, meter) -> meter != null && isUsedUp(meter) } ?: return null
        // Lets Chrome's tab switcher work afterwards, as it also has no address bar.
        lastBrowserMeter = null
        return meter?.let { BlockedScreen(screen, it.target, isOutOfTime = true) }
    }

    private fun readScreens(): List<Screen> = windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode }
        .mapNotNull { window ->
            val root = window.root ?: return@mapNotNull null
            when (root.packageName) {
                packageName -> Screen(packageName, isYouTubePlayer = PlayerActivity.isOpen)
                in essentialApps -> null
                else -> ScreenReader.read(root)
            }
        }

    /** Chrome hides its address bar while scrolling, so the last site keeps counting. */
    private fun findMeter(screen: Screen, conditions: Conditions): Meter? {
        val isAddressHidden = screen.packageName in Hardcoded.supportedBrowsers &&
            screen.page?.addresses.isNullOrEmpty()
        if (isAddressHidden) return lastBrowserMeter
        val meter = decider.findMeter(screen, conditions)
        if (screen.packageName in Hardcoded.supportedBrowsers) lastBrowserMeter = meter
        return meter
    }

    private fun isUsedUp(meter: Meter) = app.limits.update { this }.isUsedUp(meter, app.clock.now())

    private fun isAppBlocked(packageName: String): Boolean {
        val screen = Screen(packageName)
        val conditions = conditions()
        return decider.findBlocked(screen, conditions) != null ||
            decider.findMeter(screen, conditions)?.let(::isUsedUp) == true
    }

    private fun refreshApps() {
        val installedApps = InstalledApps(this)
        essentialApps = installedApps.essential()
        browsers = installedApps.browsers()
        val changes = packageManager.getChangedPackages(packageChanges)
        if (newAppGroups.isEmpty() || changes != null) {
            newAppGroups = installedApps.blockable().associate { it.packageName to it.groupWhenNew }
        }
        packageChanges = changes?.sequenceNumber ?: packageChanges
    }
}

fun Context.isServiceOn(): Boolean {
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    val defender = ComponentName(this, DefenderService::class.java)
    return enabled.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == defender }
}
