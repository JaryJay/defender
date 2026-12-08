package com.jaryjay.defender.ui

import android.text.format.DateUtils
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.jaryjay.defender.core.Site
import com.jaryjay.defender.core.SiteKind
import com.jaryjay.defender.core.SiteList
import com.jaryjay.defender.core.parseSite

private val SiteKind.title
    get() = when (this) {
        SiteKind.TRUSTED -> "Trusted sites"
        SiteKind.BLOCKED -> "Blocked sites"
    }

fun LazyListScope.siteSection(
    kind: SiteKind,
    siteList: SiteList,
    onAdd: () -> Unit,
    onSelect: (Site) -> Unit,
) {
    val now = System.currentTimeMillis()
    item { Header(kind.title) }
    items(siteList.visible(kind, now), key = { "$kind ${it.domain}" }) { site ->
        val endsAt = site.endsAt
        val status = when {
            endsAt != null -> "Blocked until ${formatTime(endsAt)}"
            !site.isActive(now) -> "Trusted from ${formatTime(site.startsAt)}"
            else -> "Active"
        }
        Row(site.domain, status) { onSelect(site) }
    }
    item {
        val detail = when (kind) {
            SiteKind.TRUSTED -> "Skips the adult word check. Starts after 24 hours."
            SiteKind.BLOCKED -> "Starts now. Removing it takes 24 hours."
        }
        Row("Add a site", detail, onAdd)
    }
}

@Composable
private fun formatTime(time: Long): String = DateUtils.formatDateTime(
    LocalContext.current,
    time,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
)

@Composable
fun AddSiteDialog(kind: SiteKind, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    val domain = parseSite(input)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(kind.title) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Address, like example.com") },
                supportingText = { Text(domain ?: "Search engines can't be added.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { domain?.let(onAdd) }, enabled = domain != null) { Text("Add") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EditSiteDialog(site: Site, onDismiss: () -> Unit, onRemove: () -> Unit, onKeepBlocked: () -> Unit) {
    val isEnding = site.endsAt != null
    val explanation = when {
        isEnding -> "This site is due to be unblocked."
        site.kind == SiteKind.BLOCKED -> "It will stay blocked for another 24 hours."
        else -> "The adult word check will apply again straight away."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(site.domain) },
        text = { Text(explanation) },
        confirmButton = {
            if (isEnding) TextButton(onKeepBlocked) { Text("Keep blocked") }
            else TextButton(onRemove) { Text("Remove") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
