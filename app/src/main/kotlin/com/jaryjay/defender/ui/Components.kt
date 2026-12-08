package com.jaryjay.defender.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jaryjay.defender.data.InstalledApp

@Composable
fun Header(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
fun Row(title: String, detail: String? = null, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = detail?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}

@Composable
fun AppPicker(
    title: String,
    apps: List<InstalledApp>,
    onDismiss: () -> Unit,
    extraChoices: LazyListScope.() -> Unit = {},
    onChoose: (InstalledApp) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text(title) },
        text = {
            LazyColumn {
                extraChoices()
                items(apps, key = { it.packageName }) { app ->
                    Row(app.name) { onChoose(app) }
                }
            }
        },
    )
}
