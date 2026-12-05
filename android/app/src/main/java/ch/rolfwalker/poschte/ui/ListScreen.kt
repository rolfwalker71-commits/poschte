package ch.rolfwalker.poschte.ui

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.core.Snapshot
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put

private fun details(item: Item) = listOfNotNull(
    item.quantity.ifBlank { null },
    item.note.ifBlank { null },
    "dringend".takeIf { item.urgent },
    "Aktion".takeIf { item.offer },
    "wenn’s passt".takeIf { item.optional },
).joinToString(", ")

@Composable
fun ListScreen(selected: String?, onSelect: (String) -> Unit, onAdd: () -> Unit, onGroup: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val online by store.online.collectAsState()
    val message by store.message.collectAsState()
    val data = remember(cache) { cache.view }
    val me = data.me?.id ?: context.poschte.session.account.collectAsState().value?.userId
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val tiles = prefs.getBoolean("tiles", true)
    var editing by remember { mutableStateOf<String?>(null) }

    val list = data.lists.firstOrNull { it.id == selected } ?: data.lists.firstOrNull()
    val group = data.groups.firstOrNull { it.id == list?.groupId }

    fun buy(item: Item, bought: Boolean) {
        if (prefs.getBoolean("vibration", true)) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        store.setBought(item, bought)
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                group?.name ?: if (list == null) "Poschte!" else "Privat",
                Modifier.weight(1f).clickable(onClick = onGroup),
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.clickable(onClick = onGroup), horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                group?.members?.take(4)?.forEach { Avatar(it.name, 34.dp) }
                if (group == null) TextButton(onClick = onGroup) { Text("Gruppen") }
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Einstellungen") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.lists.forEach { entry ->
                val owner = data.groups.firstOrNull { it.id == entry.groupId }?.name ?: "privat"
                val ambiguous = data.groups.size > 1 || entry.groupId == null
                FilterChip(
                    selected = entry.id == list?.id,
                    onClick = { onSelect(entry.id) },
                    label = { Text(if (ambiguous) "${entry.name} ($owner)" else entry.name) },
                )
            }
        }
        if (!online) {
            val waiting = cache.pending.size
            Text(
                "Keine Verbindung. " + when (waiting) {
                    0 -> "Du siehst den letzten Stand."
                    1 -> "1 Änderung wartet."
                    else -> "$waiting Änderungen warten."
                },
                Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
            )
        }
        message?.let {
            Text(it, Modifier.padding(horizontal = 20.dp).clickable { store.message.value = null }, color = MaterialTheme.colorScheme.error)
        }

        if (list == null) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center) {
                Text("Noch keine Liste. Lege eine Gruppe an oder tritt mit einer Einladung bei.", textAlign = TextAlign.Center)
                Button(onClick = onGroup, Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)) { Text("Gruppen") }
            }
            return@Column
        }

        val others = data.shopping.filter { it.listId == list.id && it.userId != me }
        val iAmThere = data.shopping.any { it.listId == list.id && it.userId == me }
        if (others.isNotEmpty()) {
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(12.dp)) {
                    others.forEach { Text("${data.name(it.userId)} ist seit ${Format.moment(it.since)} im Laden", fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        val open = data.open(list.id)
        Row(Modifier.padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Noch zu holen (${open.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (list.groupId != null) {
                FilterChip(
                    selected = iAmThere,
                    onClick = {
                        scope.launch {
                            if (iAmThere) store.request("DELETE", "/api/shopping")
                            else store.request("PUT", "/api/shopping") { put("listId", list.id) }
                        }
                    },
                    label = { Text(if (iAmThere) "Ich bin im Laden ✓" else "Ich bin im Laden") },
                )
            }
        }

        // Categories give the order of the aisles; urgent items first within them.
        val sorted = open.sortedWith(
            compareBy<Item> { Catalog.categories.indexOf(it.category).let { i -> if (i < 0) 99 else i } }
                .thenByDescending { it.urgent }.thenBy { it.addedAt },
        )
        LazyVerticalGrid(
            GridCells.Adaptive(if (tiles) 108.dp else 360.dp),
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (open.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Alles erledigt. Füge Artikel hinzu, sobald etwas fehlt.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (tiles) {
                items(sorted, key = { it.id }) { Tile(it, { buy(it, true) }, { editing = it.id }) }
            } else {
                sorted.groupBy { it.category.ifBlank { "Andere" } }.forEach { (category, entries) ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = category) {
                        Text(category, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    }
                    items(entries, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) {
                        Line(it, { buy(it, true) }, { editing = it.id })
                    }
                }
            }
        }

        Receipt(data, data.bought(list.id).filter { Format.recent(it.boughtAt, 12) }) { buy(it, false) }

        Button(
            onClick = { onSelect(list.id); onAdd() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary),
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Artikel hinzufügen", fontWeight = FontWeight.Bold)
        }
    }

    data.items.firstOrNull { it.id == editing }?.let { item ->
        EditSheet(item, onClose = { editing = null }, onSave = { store.change(it); editing = null }, onDelete = { store.delete(item); editing = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(item: Item, onTap: () -> Unit, onLong: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = if (item.urgent) BorderStroke(3.dp, MaterialTheme.colorScheme.tertiary) else null,
    ) {
        Column(
            Modifier.combinedClickable(onClickLabel = "Gekauft", onLongClickLabel = "Bearbeiten", onClick = onTap, onLongClick = onLong)
                .fillMaxWidth().heightIn(min = 128.dp).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ItemImage(item.name, item.catalogKey, item.category, 66.dp)
            Text(item.name, Modifier.padding(top = 4.dp), style = tileName, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val info = details(item)
            if (info.isNotEmpty()) {
                Text(info, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Line(item: Item, onTap: () -> Unit, onLong: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.combinedClickable(onClickLabel = "Gekauft", onLongClickLabel = "Bearbeiten", onClick = onTap, onLongClick = onLong)
                .fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ItemImage(item.name, item.catalogKey, item.category, 46.dp)
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.Bold)
                val info = details(item)
                if (info.isNotEmpty()) Text(info, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** What was just bought, by whom and when. Tapping a line puts it back on the list. */
@Composable
private fun Receipt(data: Snapshot, bought: List<Item>, onUndo: (Item) -> Unit) {
    if (bought.isEmpty()) return
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
        Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Gerade gekauft", fontWeight = FontWeight.Bold)
            bought.forEach { item ->
                Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Zurück auf die Liste") { onUndo(item) }.padding(vertical = 5.dp)) {
                    Text(item.name, Modifier.weight(1f), textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Text("${data.name(item.boughtBy)}, ${Format.moment(item.boughtAt.orEmpty())}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(item: Item, onClose: () -> Unit, onSave: (Item) -> Unit, onDelete: () -> Unit) {
    var quantity by remember(item.id) { mutableStateOf(item.quantity) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var urgent by remember(item.id) { mutableStateOf(item.urgent) }
    var offer by remember(item.id) { mutableStateOf(item.offer) }
    var optional by remember(item.id) { mutableStateOf(item.optional) }
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ItemImage(item.name, item.catalogKey, item.category, 52.dp)
                Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(quantity, { quantity = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Menge") }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1", "2", "4", "500 g", "1 kg", "1 l").forEach {
                    FilterChip(selected = quantity == it, onClick = { quantity = it }, label = { Text(it) })
                }
            }
            OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("Beschreibung") })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = urgent, onClick = { urgent = !urgent }, label = { Text("Dringend") })
                FilterChip(selected = offer, onClick = { offer = !offer }, label = { Text("Aktion") })
                FilterChip(selected = optional, onClick = { optional = !optional }, label = { Text("Wenn’s passt") })
            }
            Button(
                onClick = { onSave(item.copy(quantity = quantity.trim(), note = note.trim(), urgent = urgent, offer = offer, optional = optional)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Speichern") }
            TextButton(onClick = onDelete) { Text("Von der Liste entfernen", color = MaterialTheme.colorScheme.error) }
        }
    }
}
