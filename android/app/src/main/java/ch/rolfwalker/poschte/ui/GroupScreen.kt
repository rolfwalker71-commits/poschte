package ch.rolfwalker.poschte.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.ShopList
import ch.rolfwalker.poschte.poschte
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.put

@Serializable data class Invite(val link: String, val expiresAt: String)

private fun qr(text: String): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    val pixels = IntArray(matrix.width * matrix.height) {
        if (matrix[it % matrix.width, it / matrix.width]) -0x1000000 else -0x1
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

@Composable
fun InviteDialog(invite: Invite, title: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val image = remember(invite) { qr(invite.link).asImageBitmap() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(image, "QR-Code der Einladung", Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f), filterQuality = FilterQuality.None)
                Text("Gültig bis ${Format.dateTime(invite.expiresAt)}, einmal einlösbar")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, invite.link)
                context.startActivity(Intent.createChooser(send, null))
            }) { Text("Link teilen") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Fertig") } },
    )
}

private sealed interface Ask {
    data object NewGroup : Ask
    data class NewList(val groupId: String?) : Ask
    data class Rename(val list: ShopList) : Ask
    data class DeleteList(val list: ShopList) : Ask
    data class Remove(val groupId: String, val userId: String, val name: String) : Ask
}

@Composable
fun GroupScreen(selected: String?, onSelect: (String) -> Unit, onJoin: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val message by store.message.collectAsState()
    val data = remember(cache) { cache.view }
    val me = context.poschte.session.account.collectAsState().value?.userId
    var ask by remember { mutableStateOf<Ask?>(null) }
    var invite by remember { mutableStateOf<Invite?>(null) }
    var pickAvatar by remember { mutableStateOf(false) }
    val list = data.lists.firstOrNull { it.id == selected } ?: data.lists.firstOrNull()

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
            Text("Gruppen und Listen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            data.groups.forEach { group ->
                Text(group.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                group.members.forEach { member ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (member.id == me) {
                                Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Bild wählen") { pickAvatar = true }) {
                                    Avatar(member.name, member.avatar, 44.dp)
                                }
                            } else {
                                Avatar(member.name, member.avatar, 44.dp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (member.id == me) "${member.name} (du)" else member.name, fontWeight = FontWeight.Bold)
                                if (member.id == group.ownerId) Text("Gruppe erstellt", style = MaterialTheme.typography.bodySmall)
                            }
                            if (member.id == me || group.ownerId == me) {
                                TextButton(onClick = { ask = Ask.Remove(group.id, member.id, member.name) }) {
                                    Text(if (member.id == me) "Austreten" else "Entfernen")
                                }
                            }
                        }
                    }
                }
                ListChips(data.lists.filter { it.groupId == group.id }, list?.id, onSelect) { ask = Ask.NewList(group.id) }
                Button(
                    onClick = {
                        scope.launch {
                            store.request("POST", "/api/groups/${group.id}/invites")?.let { invite = Api.json.decodeFromString<Invite>(it) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Jemanden einladen") }
            }
            Text("Private Listen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("Nur du siehst sie.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            ListChips(data.lists.filter { it.groupId == null }, list?.id, onSelect) { ask = Ask.NewList(null) }
            list?.let {
                Text("Ausgewählte Liste: ${it.name}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { ask = Ask.Rename(it) }) { Text("Umbenennen") }
                    TextButton(onClick = { ask = Ask.DeleteList(it) }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                }
            }
            OutlinedButton(onClick = { ask = Ask.NewGroup }, Modifier.fillMaxWidth()) { Text("Neue Gruppe") }
            OutlinedButton(onClick = onJoin, Modifier.fillMaxWidth()) { Text("Mit Einladung beitreten") }
        }
    }

    fun run(block: suspend () -> Unit) {
        ask = null
        scope.launch { block() }
    }
    when (val current = ask) {
        null -> {}
        Ask.NewGroup -> NameDialog("Neue Gruppe", confirm = "Anlegen", onDismiss = { ask = null }) { name ->
            run { store.request("POST", "/api/groups") { put("name", name) } }
        }
        is Ask.NewList -> NameDialog("Neue Liste", confirm = "Anlegen", onDismiss = { ask = null }) { name ->
            run {
                store.request("POST", "/api/lists") {
                    put("name", name)
                    current.groupId?.let { put("groupId", it) }
                }?.let { onSelect(Api.json.decodeFromString<ShopList>(it).id) }
            }
        }
        is Ask.Rename -> NameDialog("Liste umbenennen", current.list.name, onDismiss = { ask = null }) { name ->
            run { store.request("PATCH", "/api/lists/${current.list.id}") { put("name", name) } }
        }
        is Ask.DeleteList -> ConfirmDialog(
            "Liste «${current.list.name}» löschen?", "Alle Artikel darauf gehen verloren.", "Löschen", { ask = null },
        ) { run { store.request("DELETE", "/api/lists/${current.list.id}") } }
        is Ask.Remove -> ConfirmDialog(
            if (current.userId == me) "Gruppe verlassen?" else "${current.name} entfernen?",
            "Zum Wiederbeitreten braucht es eine neue Einladung. Verlässt die letzte Person die Gruppe, wird sie gelöscht.",
            if (current.userId == me) "Austreten" else "Entfernen", { ask = null },
        ) { run { store.request("DELETE", "/api/groups/${current.groupId}/members/${current.userId}") } }
    }
    invite?.let { InviteDialog(it, "Jemanden einladen") { invite = null } }
    if (pickAvatar) {
        val own = data.groups.flatMap { it.members }.firstOrNull { it.id == me }
        AvatarDialog(own?.name.orEmpty(), own?.avatar.orEmpty(), onDismiss = { pickAvatar = false }) { key ->
            pickAvatar = false
            scope.launch { store.request("PATCH", "/api/me") { put("avatar", key) } }
        }
    }
}

@Composable
private fun ListChips(lists: List<ShopList>, selected: String?, onSelect: (String) -> Unit, onNew: () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        lists.forEach { FilterChip(selected = it.id == selected, onClick = { onSelect(it.id) }, label = { Text(it.name) }) }
        TextButton(onClick = onNew) { Text("+ Liste") }
    }
}
