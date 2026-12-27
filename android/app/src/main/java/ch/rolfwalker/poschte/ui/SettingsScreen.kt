package ch.rolfwalker.poschte.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.FilterChip
import ch.rolfwalker.poschte.core.ViewMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.BuildConfig
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.Release
import ch.rolfwalker.poschte.poschte
import ch.rolfwalker.poschte.update.Updates
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val account by context.poschte.session.account.collectAsState()
    val message by store.message.collectAsState()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var vibration by remember { mutableStateOf(prefs.getBoolean("vibration", true)) }
    var mode by remember { mutableStateOf(viewMode(prefs)) }
    var compact by remember { mutableStateOf(prefs.getBoolean("kompakt", false)) }
    var invite by remember { mutableStateOf<Invite?>(null) }
    var rename by remember { mutableStateOf(false) }
    var pickAvatar by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val name = cache.server.me?.name.orEmpty()

    Column(Modifier.fillMaxSize()) {
        Header(title = "Einstellungen", onBack = onBack)
        Column(
            Modifier.weight(1f).belowHeader().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val avatar = cache.server.me?.avatar.orEmpty()
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Bild wählen") { pickAvatar = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(name, avatar, 64.dp)
                Text(name, Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { pickAvatar = true }) { Text("Bild wählen") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Dein Name", Modifier.weight(1f))
                TextButton(onClick = { rename = true }) { Text("Ändern") }
            }
            Text("Ansicht der Liste", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewMode.entries.forEach { entry ->
                    FilterChip(
                        selected = mode == entry,
                        onClick = { mode = entry; prefs.edit().putString("ansicht", entry.key).apply() },
                        label = { Text(entry.label) },
                    )
                }
            }
            if (mode == ViewMode.TILES) {
                Toggle("Kompakte Ansicht (vier Spalten, kleinere Karten)", compact) {
                    compact = it
                    prefs.edit().putBoolean("kompakt", it).apply()
                }
            }
            Toggle("Vibration (Abhaken, Hinzufügen)", vibration) {
                vibration = it
                prefs.edit().putBoolean("vibration", it).apply()
            }
            NotificationSettings()
            OutlinedButton(
                onClick = { scope.launch { store.request("POST", "/api/devices/invite")?.let { invite = Api.json.decodeFromString<Invite>(it) } } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Weiteres Gerät anmelden") }

            Text("App-Update", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Update(context)

            Text("Server: ${Uri.parse(account?.server.orEmpty()).host.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { confirmLeave = true }) { Text("Abmelden", color = MaterialTheme.colorScheme.error) }
        }
    }

    invite?.let { InviteDialog(it, "Weiteres Gerät") { invite = null } }
    if (pickAvatar) AvatarDialog(name, cache.server.me?.avatar.orEmpty(), onDismiss = { pickAvatar = false }) { key ->
        pickAvatar = false
        scope.launch { store.request("PATCH", "/api/me") { put("avatar", key) } }
    }
    if (rename) NameDialog("Dein Name", name, onDismiss = { rename = false }) { value ->
        rename = false
        scope.launch { store.request("PATCH", "/api/me") { put("name", value) } }
    }
    if (confirmLeave) ConfirmDialog(
        "Wirklich abmelden?",
        "Nicht übertragene Änderungen gehen verloren. Zum Wiederanmelden braucht es eine neue Einladung.",
        "Abmelden", { confirmLeave = false },
    ) {
        confirmLeave = false
        onBack()
        store.logout()
    }
}

@Composable
fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}

private sealed interface UpdateState {
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Loading(val release: Release) : UpdateState
    data class Ready(val release: Release, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

@Composable
private fun Update(context: Context) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Checking) }
    var progress by remember { mutableFloatStateOf(0f) }

    suspend fun attempt(failure: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state = UpdateState.Failed("$failure ${e.message.orEmpty()}".trim())
        }
    }

    suspend fun check() = attempt("Keine Auskunft über neue Versionen.") {
        state = UpdateState.Checking
        state = Updates.newer()?.let { UpdateState.Available(it) } ?: UpdateState.Current
    }

    fun install(file: File) {
        if (Updates.mayInstall(context)) Updates.install(context, file) else Updates.allowInstall(context)
    }

    LaunchedEffect(Unit) { check() }

    Text("Installiert: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    when (val current = state) {
        UpdateState.Checking -> Text("Suche nach einer neuen Version …")
        UpdateState.Current -> Text("Du hast die neuste Version.")
        is UpdateState.Available -> Button(onClick = {
            scope.launch {
                attempt("Laden fehlgeschlagen.") {
                    state = UpdateState.Loading(current.release)
                    val file = Updates.download(context, current.release) { progress = it }
                    state = UpdateState.Ready(current.release, file)
                    install(file)
                }
            }
        }) { Text("Version ${current.release.name} (${current.release.code}) installieren") }
        is UpdateState.Loading -> LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        is UpdateState.Ready -> Button(onClick = { install(current.file) }) { Text("Jetzt installieren") }
        is UpdateState.Failed -> {
            Text(current.message, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { scope.launch { check() } }) { Text("Erneut versuchen") }
        }
    }
}
