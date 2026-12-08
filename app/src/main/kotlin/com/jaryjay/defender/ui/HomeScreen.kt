package com.jaryjay.defender.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Site
import com.jaryjay.defender.core.SiteKind
import com.jaryjay.defender.core.SiteList
import com.jaryjay.defender.core.Target
import com.jaryjay.defender.data.InstalledApp
import com.jaryjay.defender.data.InstalledApps
import com.jaryjay.defender.data.Redirect
import com.jaryjay.defender.data.RedirectStore
import com.jaryjay.defender.data.Redirects
import com.jaryjay.defender.data.SiteStore
import com.jaryjay.defender.detect.isServiceOn
import com.jaryjay.defender.detect.privateDnsHost
import com.jaryjay.defender.youtube.openLinkSettings
import com.jaryjay.defender.youtube.opensYouTubeLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Editing {
    data object Default : Editing
    data class ForTarget(val target: Target) : Editing
    data class NewSite(val kind: SiteKind) : Editing
    data class ExistingSite(val site: Site) : Editing
}

@Composable
fun HomeScreen(store: RedirectStore, siteStore: SiteStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val redirects by store.redirects.collectAsState(Redirects())
    val siteList by siteStore.sites.collectAsState(SiteList(emptyList()))
    val apps by produceState(emptyList<InstalledApp>()) {
        value = withContext(Dispatchers.IO) { InstalledApps(context).redirectChoices() }
    }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var isServiceOn by remember { mutableStateOf(false) }
    var dnsHost by remember { mutableStateOf<String?>(null) }
    var opensYouTubeLinks by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        isServiceOn = context.isServiceOn()
        dnsHost = context.privateDnsHost()
        opensYouTubeLinks = context.opensYouTubeLinks()
        onPauseOrDispose {}
    }

    fun describe(redirect: Redirect) = when (redirect) {
        Redirect.JustGoBack -> "Just go back"
        is Redirect.OpenApp ->
            "Open " + (apps.find { it.packageName == redirect.packageName }?.name ?: redirect.packageName)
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
            SiteKind.entries.forEach { kind ->
                siteSection(
                    kind = kind,
                    siteList = siteList,
                    onAdd = { editing = Editing.NewSite(kind) },
                    onSelect = { editing = Editing.ExistingSite(it) },
                )
            }
            item { Header("After a block") }
            item { Row("Default", describe(redirects.default)) { editing = Editing.Default } }
            items(Hardcoded.allTargets, key = { it.id }) { target ->
                val redirect = redirects.byTarget[target.id]
                Row(target.name, redirect?.let(::describe) ?: "Use default") {
                    editing = Editing.ForTarget(target)
                }
            }
        }
    }

    fun save(change: suspend () -> Unit) {
        editing = null
        scope.launch { change() }
    }

    val close = { editing = null }
    when (val current = editing) {
        null -> Unit
        Editing.Default -> RedirectDialog(apps, canUseDefault = false, onDismiss = close) { redirect ->
            save { store.setDefault(redirect ?: Redirect.JustGoBack) }
        }
        is Editing.ForTarget -> RedirectDialog(apps, canUseDefault = true, onDismiss = close) { redirect ->
            save { store.setForTarget(current.target.id, redirect) }
        }
        is Editing.NewSite -> AddSiteDialog(current.kind, onDismiss = close) { domain ->
            save { siteStore.add(domain, current.kind) }
        }
        is Editing.ExistingSite -> EditSiteDialog(
            site = current.site,
            onDismiss = close,
            onRemove = { save { siteStore.remove(current.site) } },
            onKeepBlocked = { save { siteStore.add(current.site.domain, current.site.kind) } },
        )
    }
}

@Composable
fun Header(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
fun Row(title: String, detail: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun RedirectDialog(
    apps: List<InstalledApp>,
    canUseDefault: Boolean,
    onDismiss: () -> Unit,
    onChoose: (Redirect?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text("After a block") },
        text = {
            LazyColumn {
                if (canUseDefault) item { Choice("Use default") { onChoose(null) } }
                item { Choice("Just go back") { onChoose(Redirect.JustGoBack) } }
                items(apps, key = { it.packageName }) { app ->
                    Choice(app.name) { onChoose(Redirect.OpenApp(app.packageName)) }
                }
            }
        },
    )
}

@Composable
private fun Choice(text: String, onClick: () -> Unit) {
    TextButton(onClick) { Text(text) }
}
