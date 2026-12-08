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
import com.jaryjay.defender.core.RuleKind
import com.jaryjay.defender.core.UserRule
import com.jaryjay.defender.core.UserRules
import com.jaryjay.defender.core.parseSite

private val RuleKind.title
    get() = when (this) {
        RuleKind.TRUSTED_SITE -> "Trusted sites"
        RuleKind.BLOCKED_SITE -> "Blocked sites"
        RuleKind.BLOCKED_APP -> "Blocked apps"
    }

fun LazyListScope.ruleSection(
    kind: RuleKind,
    userRules: UserRules,
    nameOf: (UserRule) -> String,
    onAdd: () -> Unit,
    onSelect: (UserRule) -> Unit,
) {
    val now = System.currentTimeMillis()
    item { Header(kind.title) }
    items(userRules.visible(kind, now), key = { "$kind ${it.value}" }) { rule ->
        val endsAt = rule.endsAt
        val status = when {
            endsAt != null -> "Blocked until ${formatTime(endsAt)}"
            !rule.isActive(now) -> "Trusted from ${formatTime(rule.startsAt)}"
            else -> "Active"
        }
        val name = nameOf(rule)
        val packages = if (kind == RuleKind.BLOCKED_APP) setOf(rule.value) else emptySet()
        Row(name, status, icon = { Icon(name, packages) }) { onSelect(rule) }
    }
    item {
        Row(
            title = if (kind == RuleKind.BLOCKED_APP) "Add an app" else "Add a site",
            detail = if (kind.isStrict) {
                "Starts now. Removing it takes 24 hours."
            } else {
                "Skips the adult word check. Starts after 24 hours."
            },
            icon = { Icon("+") },
            onClick = onAdd,
        )
    }
}

@Composable
private fun formatTime(time: Long): String = DateUtils.formatDateTime(
    LocalContext.current,
    time,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
)

@Composable
fun AddSiteDialog(kind: RuleKind, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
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
fun ConfirmAppDialog(name: String, onDismiss: () -> Unit, onBlock: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block $name?") },
        text = { Text("It starts now, and unblocking takes 24 hours. Don't block apps you may need urgently.") },
        confirmButton = { TextButton(onBlock) { Text("Block") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EditRuleDialog(
    rule: UserRule,
    name: String,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onKeepBlocked: () -> Unit,
) {
    val isEnding = rule.endsAt != null
    val explanation = when {
        isEnding -> "This is due to be unblocked."
        rule.kind.isStrict -> "It will stay blocked for another 24 hours."
        else -> "The adult word check will apply again straight away."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = { Text(explanation) },
        confirmButton = {
            if (isEnding) TextButton(onKeepBlocked) { Text("Keep blocked") }
            else TextButton(onRemove) { Text("Remove") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
