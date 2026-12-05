package com.example.focuslock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

data class AppItem(val label: String, val pkg: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface { FocusScreen() } } }
    }
}

private fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
        .filter { it.pkg != ctx.packageName && it.pkg !in FocusService.HARD_BLOCKED }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

private fun serviceEnabled(ctx: Context): Boolean {
    val enabled = Settings.Secure.getString(
        ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.contains("${ctx.packageName}/${FocusService::class.java.name}")
}

@Composable
fun FocusScreen() {
    val ctx = LocalContext.current
    val apps = remember { loadApps(ctx) }
    var selected by remember { mutableStateOf(FocusStore.allowed(ctx)) }
    var minutes by remember { mutableFloatStateOf(30f) }
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    val left = FocusStore.endTime(ctx) - now
    val locked = left > 0
    val enabled = serviceEnabled(ctx)

    Column(Modifier.fillMaxSize().padding(16.dp).statusBarsPadding()) {
        Text("Focus Lock", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        if (locked) {
            val s = left / 1000
            Text(
                "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60),
                style = MaterialTheme.typography.displayMedium
            )
            Text("Only your selected apps are available. This session cannot be cancelled.")
        } else {
            if (!enabled) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Turn on the Focus Lock accessibility service so it can block other apps.")
                        Button(onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }) { Text("Open settings") }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Text("Duration: ${minutes.toInt()} min")
            Slider(value = minutes, onValueChange = { minutes = it }, valueRange = 5f..240f)
            Button(
                onClick = { confirm = true },
                enabled = enabled && selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start focus session") }
            if (selected.isEmpty()) Text("Select at least one allowed app first.")
            if (confirm) {
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text("Lock for ${minutes.toInt()} minutes?") },
                    text = { Text("This cannot be cancelled. Settings stays blocked until the timer ends.") },
                    confirmButton = {
                        TextButton(onClick = {
                            FocusStore.start(ctx, minutes.toInt())
                            now = System.currentTimeMillis()
                            confirm = false
                        }) { Text("Lock now") }
                    },
                    dismissButton = { TextButton(onClick = { confirm = false }) { Text("Not yet") } }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Apps allowed during focus", style = MaterialTheme.typography.titleMedium)
        LazyColumn {
            items(apps, key = { it.pkg }) { app ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = app.pkg in selected,
                        enabled = !locked, // can't loosen the list mid-session
                        onCheckedChange = { on ->
                            selected = if (on) selected + app.pkg else selected - app.pkg
                            FocusStore.setAllowed(ctx, selected)
                        }
                    )
                    Text(app.label)
                }
            }
        }
    }
}
