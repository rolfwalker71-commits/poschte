package ch.rolfwalker.poschte.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.core.Person
import ch.rolfwalker.poschte.core.Photo
import ch.rolfwalker.poschte.core.Photos
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put

/**
 * Edit sheet for one person: photo from the gallery, avatar from the set, name.
 * Everyone in a group may change everyone else; the server enforces that they share a group.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonSheet(userId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val me = context.poschte.session.account.collectAsState().value?.userId
    val view = cache.view
    val person: Person = (view.groups.flatMap { it.members } + listOfNotNull(cache.server.me)).firstOrNull { it.id == userId }
        ?: Person(userId, "")
    var name by remember(userId) { mutableStateOf(person.name) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pickSet by remember { mutableStateOf(false) }

    suspend fun act(block: suspend () -> String?) {
        busy = true
        error = null
        store.message.value = null
        val ok = runCatching { block() }.getOrNull()
        // request() reports server errors through the store message and returns null; offline leaves both empty.
        if (ok == null) error = store.message.value ?: "Das hat nicht geklappt. Bist du online?"
        busy = false
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            act {
                val data = runCatching { Photos.prepare(context, uri) }.getOrNull()
                if (data == null) { store.message.value = "Dieses Bild konnte nicht gelesen werden."; null }
                else store.request("PUT", "/api/users/$userId/photo") { put("data", data) }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(person.name, person.avatar, 112.dp)
            Text(if (userId == me) "Dein Profil" else person.name, style = MaterialTheme.typography.titleLarge)
            Button(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Foto aus Galerie wählen")
            }
            OutlinedButton(onClick = { pickSet = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Avatar aus der Auswahl") }
            if (Photo.isPhoto(person.avatar)) {
                TextButton(onClick = { scope.launch { act { store.request("DELETE", "/api/users/$userId/photo") } } }, enabled = !busy) {
                    Text("Foto entfernen", color = MaterialTheme.colorScheme.error)
                }
            }
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text("Schliessen") }
                Button(
                    onClick = { scope.launch { act { store.request("PATCH", "/api/users/$userId") { put("name", name.trim()) } } } },
                    enabled = !busy && name.isNotBlank() && name.trim() != person.name,
                ) { Text("Name speichern") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Alle in der Gruppe dürfen Namen und Bild ändern.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (pickSet) AvatarDialog(person.name, person.avatar, "Avatar wählen", onDismiss = { pickSet = false }) { key ->
        pickSet = false
        scope.launch { act { store.request("PATCH", "/api/users/$userId") { put("avatar", key) } } }
    }
}
