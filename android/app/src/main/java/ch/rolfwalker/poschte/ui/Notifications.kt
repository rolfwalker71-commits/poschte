package ch.rolfwalker.poschte.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleResumeEffect
import ch.rolfwalker.poschte.poschte
import ch.rolfwalker.poschte.push.Choice
import ch.rolfwalker.poschte.push.Push
import kotlinx.coroutines.launch

private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

/** Asks once, as soon as it is clear that the server can send anything at all. */
@Composable
fun AskForNotifications() {
    val context = LocalContext.current
    val available by Push.available.collectAsState()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        context.poschte.scope.launch { Push.sync(context.applicationContext) }
    }
    LaunchedEffect(available) {
        if (Build.VERSION.SDK_INT < 33 || available != true || Push.allowed(context)) return@LaunchedEffect
        if (prefs(context).getBoolean("notify_asked", false) || !Push.choice(context).on) return@LaunchedEffect
        prefs(context).edit().putBoolean("notify_asked", true).apply()
        ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** The one place for everything about notifications, including their sound and vibration. */
@Composable
fun NotificationSettings() {
    val context = LocalContext.current
    val available by Push.available.collectAsState()
    var choice by remember { mutableStateOf(Push.choice(context)) }
    var allowed by remember { mutableStateOf(Push.allowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Push.allowed(context)
        onPauseOrDispose { }
    }
    fun apply(next: Choice) {
        choice = next
        Push.save(context, next)
        context.poschte.scope.launch { Push.sync(context.applicationContext) }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        apply(choice)
    }
    LaunchedEffect(Unit) { Push.sync(context.applicationContext) }

    Text("Benachrichtigungen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (available == false) {
        Text("Der Server ist dafür noch nicht eingerichtet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Toggle("Meldungen erhalten", choice.on) {
        apply(choice.copy(on = it))
        if (it && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (!choice.on) return
    if (!allowed) {
        Text("Android lässt Meldungen von Poschte! noch nicht zu.", color = MaterialTheme.colorScheme.error)
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
        ) { Text("In den Android-Einstellungen erlauben") }
    }
    Toggle("Jemand geht oder ist am Poschte", choice.shopping) { apply(choice.copy(shopping = it)) }
    Toggle("Dringende Artikel", choice.urgent) { apply(choice.copy(urgent = it)) }
    Toggle("Etwas nicht gefunden", choice.missing) { apply(choice.copy(missing = it)) }
    Toggle("Neue Artikel (gesammelt)", choice.added) { apply(choice.copy(added = it)) }
    Toggle("Einkauf erledigt", choice.done) { apply(choice.copy(done = it)) }
    Toggle("Ton", choice.sound) { apply(choice.copy(sound = it)) }
    Toggle("Vibration", choice.vibration) { apply(choice.copy(vibration = it)) }
}
