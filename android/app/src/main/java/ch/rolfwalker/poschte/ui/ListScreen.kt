package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Entry
import ch.rolfwalker.poschte.core.Frequent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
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
fun ListScreen(
    selected: String?, onSelect: (String) -> Unit, onAdd: () -> Unit, onGroup: () -> Unit, onSettings: () -> Unit, onHistory: () -> Unit,
    onWrite: () -> Unit,
) {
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
    // The shopping note is the normal view; tiles are a choice in the settings.
    val tiles = prefs.getBoolean("kacheln", false)
    var editing by remember { mutableStateOf<String?>(null) }
    var announcing by remember { mutableStateOf(false) }

    val list = data.lists.firstOrNull { it.id == selected } ?: data.lists.firstOrNull()
    val group = data.groups.firstOrNull { it.id == list?.groupId }

    fun buy(item: Item, bought: Boolean) {
        if (prefs.getBoolean("vibration", true)) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        store.setBought(item, bought)
    }

    val others = data.shopping.filter { it.listId == list?.id && it.userId != me }
    val iAmThere = data.shopping.any { it.listId == list?.id && it.userId == me }
    val plans = list?.let { data.plans(it.id) }.orEmpty()
    val myPlan = plans.firstOrNull { it.userId == me }

    Column(Modifier.fillMaxSize()) {
        Header(
            title = group?.name ?: if (list == null) "Poschte!" else "Privat",
            onTitle = onGroup,
            trailing = {
                if (group == null) TextButton(onClick = onGroup) { Text("Gruppen") }
                if (list != null) IconButton(onClick = onHistory) { Icon(Icons.Filled.History, "Verlauf") }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Einstellungen") }
            },
            beside = {
                if (list?.groupId != null) {
                    // The button for the person standing in the shop right now.
                    HeaderPill(if (iAmThere) "Ich bin im Laden ✓" else "Ich bin im Laden", iAmThere, Modifier.padding(end = 8.dp)) {
                        scope.launch {
                            if (iAmThere) store.request("DELETE", "/api/shopping")
                            else store.request("PUT", "/api/shopping") { put("listId", list.id) }
                        }
                    }
                }
            },
            below = group?.let {
                {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()).clickable(onClickLabel = "Gruppen", onClick = onGroup),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) { it.members.forEach { member -> PersonPill(member.name, member.avatar) } }
                        if (list != null && !iAmThere) {
                            // Says beforehand when one will go, so the others can still add things.
                            HeaderPill(
                                myPlan?.let { plan -> "Ich gehe ${Format.planned(plan.at)} ✓" } ?: "Ich gehe um …",
                                on = myPlan != null,
                                modifier = Modifier.padding(end = 8.dp),
                            ) { announcing = true }
                        }
                    }
                }
            },
        )
        Column(Modifier.weight(1f).belowHeader()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.lists.forEach { entry ->
                val owner = data.groups.firstOrNull { it.id == entry.groupId }?.name ?: "privat"
                val ambiguous = data.groups.size > 1 || entry.groupId == null
                BrandChip(entry.id == list?.id, if (ambiguous) "${entry.name} ($owner)" else entry.name) { onSelect(entry.id) }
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
        } else {
            val banners: @Composable () -> Unit = {
                others.forEach {
                    val person = data.person(it.userId)
                    Banner(data.name(it.userId), person?.avatar.orEmpty(), "${data.name(it.userId)} ist seit ${Format.moment(it.since)} im Laden")
                }

                plans.filter { it.userId != me }.forEach {
                    val person = data.person(it.userId)
                    Banner(data.name(it.userId), person?.avatar.orEmpty(), "${data.name(it.userId)} geht ${planWords(it.at)} poschte")
                }
            }

            val open = data.open(list.id)
            val justBought = data.bought(list.id).filter { Format.recent(it.boughtAt, 12) }
            // On the note the banners and the progress scroll along; otherwise they stay on top.
            if (open.isEmpty() || tiles) banners()
            if (open.isEmpty()) {
                Done(data, list.id, justBought.isNotEmpty(), Modifier.weight(1f)) { entry ->
                    store.add(list.id, entry.name, entry.category, entry.image)
                }
            } else {
                if (tiles) Progress(open.size, justBought.size)
                // Categories give the order of the aisles; urgent items first within them.
                val sorted = open.sortedWith(
                    compareBy<Item> { Catalog.categories.indexOf(it.category).let { i -> if (i < 0) 99 else i } }
                        .thenByDescending { it.urgent }.thenBy { it.addedAt },
                )
                if (tiles) {
                    LazyVerticalGrid(
                        GridCells.Adaptive(tileWidth),
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(tileGap),
                        verticalArrangement = Arrangement.spacedBy(tileGap),
                    ) {
                        items(sorted, key = { it.id }) { item ->
                            ItemTile(
                                item.name, item.category, item.catalogKey, info = details(item.copy(urgent = false)), urgent = item.urgent,
                                missing = item.missingAt != null,
                                clickLabel = "Gekauft", onLong = { editing = item.id }, onClick = { buy(item, true) },
                            )
                        }
                    }
                } else {
                    ShoppingNote(
                        sorted,
                        // Quantity and urgency have their own place on the line.
                        info = { details(it.copy(quantity = "", urgent = false)) },
                        onBuy = { buy(it, true) },
                        onEdit = { editing = it.id },
                        onWrite = { onSelect(list.id); onWrite() },
                        modifier = Modifier.weight(1f),
                        above = {
                            banners()
                            Progress(open.size, justBought.size)
                        },
                    )
                }
            }

            Receipt(data, justBought) { buy(it, false) }

            Button(
                onClick = { onSelect(list.id); onAdd() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(54.dp),
            ) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Artikel hinzufügen", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
        }
    }

    data.items.firstOrNull { it.id == editing }?.let { item ->
        EditSheet(
            item,
            missingNote = item.missingAt?.let { "${data.name(item.missingBy)} hat das nicht gefunden, ${Format.moment(it)}" },
            onClose = { editing = null },
            onSave = { store.change(it); editing = null },
            onDelete = { store.delete(item); editing = null },
            onMissing = { changed ->
                if (changed != item) store.change(changed)
                store.setMissing(item, item.missingAt == null)
                editing = null
            },
        )
    }

    if (announcing && list != null) {
        PlanDialog(
            planned = myPlan?.at,
            onDismiss = { announcing = false },
            onCancelPlan = { announcing = false; scope.launch { store.request("DELETE", "/api/plan") } },
            onPlan = { at ->
                announcing = false
                scope.launch { store.request("PUT", "/api/plan") { put("listId", list.id); put("at", at.toString()) } }
            },
        )
    }
}

private fun planWords(iso: String) = Format.planned(iso).let { if (it.startsWith("morgen ")) "morgen um ${it.removePrefix("morgen ")}" else "um $it" }

/** The small outlined buttons in the header; filled while what they say is true. */
@Composable
private fun HeaderPill(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier,
    ) {
        Text(label, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Banner(name: String, avatar: String, text: String) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(50),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(name, avatar, 28.dp)
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** When will you go? A time that has passed today means tomorrow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDialog(planned: String?, onDismiss: () -> Unit, onCancelPlan: () -> Unit, onPlan: (Instant) -> Unit) {
    // Suggest what is already announced, otherwise the next but one half hour.
    val start = remember {
        planned?.let { runCatching { Instant.parse(it) }.getOrNull() }?.atZone(ZoneId.systemDefault())
            ?: ZonedDateTime.now().plusMinutes(30).let { it.withMinute(if (it.minute < 30) 30 else 0).plusHours(if (it.minute < 30) 0 else 1) }
    }
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    val at = Format.next(state.hour, state.minute)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wann gehst du poschte?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimeInput(state)
                Text("${planWords(at.toString()).replaceFirstChar { it.uppercase() }}. Die anderen bekommen Bescheid und können noch etwas ergänzen.")
                if (planned != null) TextButton(onClick = onCancelPlan) { Text("Ankündigung zurücknehmen", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onPlan(at) }) { Text("Ankündigen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** How much of the shopping is done: the trolley moves along as things land in it. */
@Composable
private fun Progress(open: Int, bought: Int) {
    val share = bought.toFloat() / (open + bought)
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$open noch zu holen", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (bought > 0) Text("$bought von ${open + bought} im Wägeli", fontSize = 13.sp)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.CenterStart) {
                val track = Modifier.height(5.dp).clip(CircleShape)
                Box(track.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest))
                Box(track.width(maxWidth * share).background(MaterialTheme.colorScheme.secondary))
                Image(
                    painterResource(R.drawable.wagen), null,
                    Modifier.offset(x = (maxWidth - 32.dp) * share).size(32.dp),
                )
            }
        }
    }
}

/** Nothing left to fetch: a picture instead of an empty page, and the usual things one tap away. */
@Composable
private fun Done(data: Snapshot, listId: String, shopped: Boolean, modifier: Modifier, add: (Entry) -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Only a strip of the picture, so that the usual items stay in reach above the receipt.
        Image(
            painterResource(R.drawable.art_laden), null,
            Modifier.widthIn(max = 420.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(26.dp)),
            contentScale = ContentScale.Crop,
        )
        Text(
            if (shopped) "Alles im Wägeli!" else "Noch ist die Liste leer",
            Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        )
        Text("Was fehlt als Nächstes?", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Oft gebraucht", Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(tileGap)) {
            Frequent.of(data, listId, 4).forEach { often ->
                ItemTile(
                    often.entry.name, often.entry.category, often.entry.image, Modifier.weight(1f),
                    clickLabel = "Auf die Liste", onClick = { add(often.entry) },
                )
            }
        }
    }
}

@Composable
fun AisleHeading(category: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(14.dp).background(aisleColor(category), RoundedCornerShape(5.dp)))
        Text(category, fontWeight = FontWeight.ExtraBold)
    }
}

/** What was just bought, by whom and when. Tapping a line puts it back on the list. */
@Composable
private fun Receipt(data: Snapshot, bought: List<Item>, onUndo: (Item) -> Unit) {
    if (bought.isEmpty()) return
    Surface(
        Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(Modifier.heightIn(max = 132.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Gerade gekauft", fontWeight = FontWeight.Bold)
            bought.forEach { item ->
                val buyer = data.name(item.boughtBy)
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Zurück auf die Liste") { onUndo(item) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(item.name, Modifier.weight(1f), textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Avatar(buyer, data.person(item.boughtBy)?.avatar.orEmpty(), 24.dp)
                    Text("$buyer, ${Format.moment(item.boughtAt.orEmpty())}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(
    item: Item, missingNote: String?, onClose: () -> Unit, onSave: (Item) -> Unit, onDelete: () -> Unit, onMissing: (Item) -> Unit,
) {
    var quantity by remember(item.id) { mutableStateOf(item.quantity) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var urgent by remember(item.id) { mutableStateOf(item.urgent) }
    var offer by remember(item.id) { mutableStateOf(item.offer) }
    var optional by remember(item.id) { mutableStateOf(item.optional) }
    // Open at full height right away: a half expanded sheet has to be dragged up to reach "Speichern".
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun edited() = item.copy(quantity = quantity.trim(), note = note.trim(), urgent = urgent, offer = offer, optional = optional)
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = sheet,
        dragHandle = {
            Box(Modifier.padding(vertical = 10.dp).size(32.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ItemImage(item.name, item.catalogKey, 40.dp)
                Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                // For the person in front of the empty shelf.
                OutlinedButton(onClick = { onMissing(edited()) }) { Text(if (missingNote == null) "Nicht gefunden" else "Doch da") }
            }
            missingNote?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            OutlinedTextField(quantity, { quantity = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Menge") }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1", "2", "4", "500 g", "1 kg", "1 l").forEach {
                    FilterChip(selected = quantity == it, onClick = { quantity = it }, label = { Text(it) })
                }
            }
            OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("Beschreibung") }, maxLines = 3)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = urgent, onClick = { urgent = !urgent }, label = { Text("Dringend") })
                FilterChip(selected = offer, onClick = { offer = !offer }, label = { Text("Aktion") })
                FilterChip(selected = optional, onClick = { optional = !optional }, label = { Text("Wenn’s passt") })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDelete) { Text("Entfernen", color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { onSave(edited()) },
                    modifier = Modifier.weight(1f),
                ) { Text("Speichern") }
            }
        }
    }
}
