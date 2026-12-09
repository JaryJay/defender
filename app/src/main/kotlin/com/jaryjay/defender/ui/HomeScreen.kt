package com.jaryjay.defender.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Meter
import com.jaryjay.defender.core.RuleKind
import com.jaryjay.defender.core.Target
import com.jaryjay.defender.core.UserRule
import com.jaryjay.defender.core.UserRules
import com.jaryjay.defender.core.newAppPackage
import com.jaryjay.defender.data.InstalledApp
import com.jaryjay.defender.data.InstalledApps
import com.jaryjay.defender.data.LimitStore
import com.jaryjay.defender.data.Redirect
import com.jaryjay.defender.data.RedirectStore
import com.jaryjay.defender.data.Redirects
import com.jaryjay.defender.data.RuleStore
import com.jaryjay.defender.data.TrustedClock
import com.jaryjay.defender.detect.isServiceOn
import com.jaryjay.defender.detect.privateDnsHost
import com.jaryjay.defender.youtube.openLinkSettings
import com.jaryjay.defender.youtube.opensYouTubeLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Editing {
    data object DefaultRedirect : Editing
    data class TargetRedirect(val target: Target) : Editing
    data class NewRule(val kind: RuleKind) : Editing
    data class ConfirmApp(val app: InstalledApp) : Editing
    data class ExistingRule(val rule: UserRule) : Editing
    data class ExtraTime(val meter: Meter) : Editing
}

@Composable
fun HomeScreen(
    redirectStore: RedirectStore,
    ruleStore: RuleStore,
    limitStore: LimitStore,
    clock: TrustedClock,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val redirects by redirectStore.redirects.collectAsState(Redirects())
    val userRules by ruleStore.rules.collectAsState(UserRules(emptyList()))
    val limits by limitStore.state.collectAsState()
    val now = clock.now()
    val apps by produceState(emptyList<InstalledApp>()) {
        value = withContext(Dispatchers.IO) { InstalledApps(context).blockable() }
    }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var isSortingApps by remember { mutableStateOf(false) }
    var isServiceOn by remember { mutableStateOf(false) }
    var dnsHost by remember { mutableStateOf<String?>(null) }
    var opensYouTubeLinks by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        isServiceOn = context.isServiceOn()
        dnsHost = context.privateDnsHost()
        opensYouTubeLinks = context.opensYouTubeLinks()
        limitStore.update { this }
        onPauseOrDispose {}
    }

    fun appName(packageName: String) = apps.find { it.packageName == packageName }?.name ?: packageName
    fun nameOf(rule: UserRule) = if (rule.kind == RuleKind.BLOCKED_APP) appName(rule.value) else rule.value
    fun describe(redirect: Redirect) = when (redirect) {
        Redirect.JustGoBack -> "Just go back"
        is Redirect.OpenApp -> "Open ${appName(redirect.packageName)}"
    }

    if (isSortingApps) {
        AppsScreen(
            apps = apps,
            state = limits,
            now = now,
            onClose = { isSortingApps = false },
            onStart = { groups ->
                limitStore.update { start(groups, it) }
                isSortingApps = false
            },
            onMove = { packageName, group ->
                val groupWhenNew = apps.first { it.packageName == packageName }.groupWhenNew
                limitStore.update { moveApp(packageName, groupWhenNew, group, it) }
            },
        )
        return
    }

    Scaffold { padding ->
        LazyColumn(contentPadding = padding) {
            item { Header("Protection") }
            item {
                Row("Blocking", if (isServiceOn) "On" else "Off. Tap to turn on.") {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
            item {
                Row("Private DNS", dnsHost ?: "Off. Tap, then search settings for Private DNS.") {
                    context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
            }
            item {
                val status = if (opensYouTubeLinks) "Open in Defender" else "Tap, then add all the web addresses."
                Row("YouTube links", status) { context.openLinkSettings() }
            }
            limitSection(
                state = limits,
                now = now,
                appName = ::appName,
                onOpenApps = { isSortingApps = true },
                onSelect = { editing = Editing.ExtraTime(it) },
            )
            RuleKind.entries.reversed().forEach { kind ->
                ruleSection(
                    kind = kind,
                    userRules = userRules,
                    now = now,
                    nameOf = ::nameOf,
                    onAdd = { editing = Editing.NewRule(kind) },
                    onSelect = { editing = Editing.ExistingRule(it) },
                )
            }
            item { Header("After a block") }
            item {
                val packages = setOfNotNull((redirects.default as? Redirect.OpenApp)?.packageName)
                Row("Default", describe(redirects.default), icon = { Icon("Default", packages) }) {
                    editing = Editing.DefaultRedirect
                }
            }
            items(Hardcoded.allTargets, key = { it.id }) { target ->
                val redirect = redirects.byTarget[target.id]
                Row(
                    title = target.name,
                    detail = redirect?.let(::describe) ?: "Use default",
                    icon = { Icon(target.name, target.packages) },
                ) { editing = Editing.TargetRedirect(target) }
            }
        }
    }

    fun save(change: suspend () -> Unit) {
        editing = null
        scope.launch { change() }
    }

    val close = { editing = null }
    val blockedApps = userRules.visible(RuleKind.BLOCKED_APP, now).map { it.value }
    val allowedApps = apps.filter { it.packageName !in blockedApps }
    when (val current = editing) {
        null -> Unit
        Editing.DefaultRedirect -> RedirectPicker(allowedApps, canUseDefault = false, onDismiss = close) {
            save { redirectStore.setDefault(it ?: Redirect.JustGoBack) }
        }
        is Editing.TargetRedirect -> RedirectPicker(allowedApps, canUseDefault = true, onDismiss = close) {
            save { redirectStore.setForTarget(current.target.id, it) }
        }
        is Editing.NewRule -> if (current.kind == RuleKind.BLOCKED_APP) {
            AppPicker("Block an app", allowedApps, onDismiss = close) { editing = Editing.ConfirmApp(it) }
        } else {
            AddSiteDialog(current.kind, onDismiss = close) { save { ruleStore.add(it, current.kind) } }
        }
        is Editing.ConfirmApp -> ConfirmAppDialog(current.app.name, onDismiss = close) {
            save { ruleStore.add(current.app.packageName, RuleKind.BLOCKED_APP) }
        }
        is Editing.ExistingRule -> EditRuleDialog(
            rule = current.rule,
            name = nameOf(current.rule),
            onDismiss = close,
            onRemove = { save { ruleStore.remove(current.rule) } },
            onKeepBlocked = { save { ruleStore.add(current.rule.value, current.rule.kind) } },
        )
        is Editing.ExtraTime -> OverrideDialog(
            state = limits,
            meter = current.meter,
            name = current.meter.newAppPackage?.let(::appName) ?: current.meter.name,
            now = now,
            onDismiss = close,
            onRequest = { reason ->
                save { limitStore.update { requestOverride(current.meter, reason, it) } }
            },
        )
    }
}

@Composable
private fun RedirectPicker(
    apps: List<InstalledApp>,
    canUseDefault: Boolean,
    onDismiss: () -> Unit,
    onChoose: (Redirect?) -> Unit,
) {
    AppPicker(
        title = "After a block",
        apps = apps,
        onDismiss = onDismiss,
        extraChoices = {
            if (canUseDefault) item { Row("Use default") { onChoose(null) } }
            item { Row("Just go back") { onChoose(Redirect.JustGoBack) } }
        },
    ) { onChoose(Redirect.OpenApp(it.packageName)) }
}
