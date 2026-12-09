package com.jaryjay.defender.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jaryjay.defender.core.AppGroup
import com.jaryjay.defender.core.GameMeter
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.LimitState
import com.jaryjay.defender.core.Meter
import com.jaryjay.defender.core.SortedApp
import com.jaryjay.defender.core.meterFor
import com.jaryjay.defender.core.newAppPackage
import com.jaryjay.defender.data.InstalledApp
import kotlin.time.Duration

private const val SHORTEST_REASON = 10

private val AppGroup.title
    get() = when (this) {
        AppGroup.ALLOWED -> "Allowed"
        AppGroup.NEWS -> "News: 15 minutes a day, shared"
        AppGroup.NEW -> "5 minutes a day"
        AppGroup.GAME -> "Game: 1 hour every 2 weeks, shared"
    }

fun LazyListScope.limitSection(
    state: LimitState,
    now: Long,
    appName: (String) -> String,
    onOpenApps: () -> Unit,
    onSelect: (Meter) -> Unit,
) {
    item { Header("Time limits") }
    if (!state.isStarted) {
        item { Row("Set up time limits", "Off. Check which apps are games or news to start.", onClick = onOpenApps) }
        return
    }
    val always = listOf(Hardcoded.youTubeMeter, GameMeter, Hardcoded.newsMeter)
    val usedToday = state.usedToday.keys.map(::meterFor) - always.toSet()
    items(always + usedToday, key = { "limit ${it.key}" }) { meter ->
        val name = meter.newAppPackage?.let(appName) ?: meter.name
        val packages = setOfNotNull(meter.newAppPackage) + meter.target.packages
        Row(name, describe(state, meter, now), icon = { Icon(name, packages) }) { onSelect(meter) }
    }
    item { Row("Sort apps", "Choose which apps are allowed, games or news.", onClick = onOpenApps) }
}

@Composable
private fun describe(state: LimitState, meter: Meter, now: Long): String {
    val override = state.pendingOverride(meter, now)
    val left = state.remaining(meter)
    return when {
        override != null -> "Extra time from ${formatTime(override.startsAt)} to ${formatTime(override.endsAt)}"
        meter == GameMeter -> "${format(left)} left. 1 hour more on ${formatTime(state.nextGameTimeAt)}"
        left == Duration.ZERO -> "Used up. Tap if you really need more."
        else -> "${format(left)} left today"
    }
}

private fun format(time: Duration) =
    if (time.inWholeMinutes > 0) "${time.inWholeMinutes} min" else "${time.inWholeSeconds} sec"

@Composable
fun OverrideDialog(
    state: LimitState,
    meter: Meter,
    name: String,
    now: Long,
    onDismiss: () -> Unit,
    onRequest: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    val problem = when {
        meter == GameMeter -> "Games have no extra time. Unused time carries over, up to 4 hours."
        state.pendingOverride(meter, now) != null -> "You've already asked for extra time."
        state.remaining(meter) > Duration.ZERO -> "You still have time left today."
        state.overridesLeft == 0 -> "You've used both of this week's extra times."
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            if (problem != null) Text(problem)
            else Column {
                Text("Get 10 more minutes after a 2-minute wait. ${state.overridesLeft} left this week.")
                OutlinedTextField(reason, { reason = it }, label = { Text("Why do you need it?") })
            }
        },
        confirmButton = {
            if (problem == null) {
                TextButton(onClick = { onRequest(reason) }, enabled = reason.trim().length >= SHORTEST_REASON) {
                    Text("Ask")
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Close") } },
    )
}

@Composable
fun AppsScreen(
    apps: List<InstalledApp>,
    state: LimitState,
    now: Long,
    onClose: () -> Unit,
    onStart: (Map<String, AppGroup>) -> Unit,
    onMove: (String, AppGroup) -> Unit,
) {
    BackHandler(onBack = onClose)
    var choices by remember { mutableStateOf(emptyMap<String, AppGroup>()) }
    var selected by remember { mutableStateOf<InstalledApp?>(null) }

    fun sorted(app: InstalledApp) =
        if (state.isStarted) state.apps[app.packageName] ?: SortedApp(app.groupWhenNew)
        else SortedApp(choices[app.packageName] ?: app.suggestedGroup)

    Scaffold(
        bottomBar = {
            if (!state.isStarted) {
                Button(
                    onClick = { onStart(apps.associate { it.packageName to sorted(it).group }) },
                    enabled = apps.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
                ) { Text("Start time limits") }
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item { Header("Sort apps") }
            item {
                Text(
                    if (state.isStarted) "Looser changes take 24 hours."
                    else "Changes are instant until you start. After that, looser changes take 24 hours.",
                    Modifier.padding(horizontal = 16.dp),
                )
            }
            val groups = apps.groupBy { sorted(it).groupAt(now) }.toSortedMap(reverseOrder())
            groups.forEach { (group, members) ->
                item(key = group) { Header(group.title) }
                items(members, key = { it.packageName }) { app ->
                    val sorted = sorted(app)
                    val next = sorted.nextGroup?.takeIf { now < sorted.changesAt }
                    Row(
                        title = app.name,
                        detail = next?.let { "${it.title}, from ${formatTime(sorted.changesAt)}" },
                        icon = { Icon(app.name, setOf(app.packageName)) },
                    ) { selected = app }
                }
            }
        }
    }

    selected?.let { app ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(app.name) },
            text = {
                Column {
                    AppGroup.entries.forEach { group ->
                        Row(group.title) {
                            if (state.isStarted) onMove(app.packageName, group)
                            else choices += app.packageName to group
                            selected = null
                        }
                    }
                }
            },
            confirmButton = { TextButton({ selected = null }) { Text("Cancel") } },
        )
    }
}
