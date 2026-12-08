package com.jaryjay.defender.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.jaryjay.defender.data.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ICON_SIZE = 40.dp
private const val ICON_PIXELS = 144

@Composable
fun Header(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
fun Row(title: String, detail: String? = null, icon: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = icon,
        supportingContent = detail?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}

/** Shows the icon of the first installed package, or the first letter of [name]. */
@Composable
fun Icon(name: String, packages: Set<String> = emptySet()) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packages) {
        value = withContext(Dispatchers.IO) { packages.firstNotNullOfOrNull(context::loadIcon) }
    }
    icon?.let { Image(it, contentDescription = null, Modifier.size(ICON_SIZE)) } ?: Letter(name)
}

@Composable
private fun Letter(name: String) {
    Box(
        Modifier.size(ICON_SIZE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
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
                    Row(app.name, icon = { Icon(app.name, setOf(app.packageName)) }) { onChoose(app) }
                }
            }
        },
    )
}

private fun Context.loadIcon(packageName: String) = runCatching {
    packageManager.getApplicationIcon(packageName).toBitmap(ICON_PIXELS, ICON_PIXELS).asImageBitmap()
}.getOrNull()
