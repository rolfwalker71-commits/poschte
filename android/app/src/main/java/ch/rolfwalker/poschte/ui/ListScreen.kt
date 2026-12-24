package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put

private fun details(item: Item) = Format.details(item)

@OptIn(ExperimentalLayoutApi::class)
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
    // Tiles are the normal view; the shopping note is a choice in the settings.
    val tiles = prefs.getBoolean("kacheln", true)
    var editing by remember { mutableStateOf<String?>(null) }
    var announcing by remember { mutableStateOf(false) }
    var showBought by remember { mutableStateOf(false) }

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
        ListTop(
            title = group?.name ?: if (list == null) "Poschte!" else "Privat",
            onTitle = onGroup,
            onSettings = onSettings,
            showGroups = group == null,
            onGroup = onGroup,
        ) {
            group?.let {
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth().horizontalScroll(rememberScrollState()).clickable(onClickLabel = "Gruppen", onClick = onGroup),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) { it.members.forEach { member -> PersonPill(member.name, member.avatar) } }
            }
            if (list != null && list.groupId != null) {
                // Two buttons that never get squeezed: when the screen is narrow the second moves to the next line.
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // The button for the person standing in the shop right now.
                    HeaderPill(if (iAmThere) "Ich bin im Laden ✓" else "Ich bin im Laden", iAmThere) {
                        scope.launch {
                            if (iAmThere) store.request("DELETE", "/api/shopping")
                            else store.request("PUT", "/api/shopping") { put("listId", list.id) }
                        }
                    }
                    if (!iAmThere) {
                        // Says beforehand when one will go, so the others can still add things.
                        HeaderPill(myPlan?.let { plan -> "Ich gehe ${Format.planned(plan.at)} ✓" } ?: "Ich gehe um …", on = myPlan != null) { announcing = true }
                    }
                }
            }
        }
        Box(Modifier.weight(1f).belowHeader()) {
        Column(Modifier.fillMaxSize()) {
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
            if (showBought) {
                BoughtList(data, justBought, Modifier.weight(1f)) { buy(it, false) }
            } else if (open.isEmpty()) {
                Done(data, list.id, justBought.isNotEmpty(), Modifier.weight(1f)) { entry ->
                    store.add(list.id, entry.name, entry.category, entry.image)
                }
            } else {
                if (tiles) {
                    Progress(open.size, justBought.size, others.firstOrNull()?.let { "${data.name(it.userId)} ist im Laden" }, Format.totalText(open))
                    OfferNotice(open) { editing = it.id }
                }
                // Categories give the order of the aisles; urgent items first within them.
                val sorted = open.sortedWith(
                    compareBy<Item> { Catalog.categories.indexOf(it.category).let { i -> if (i < 0) 99 else i } }
                        .thenByDescending { it.urgent }.thenBy { it.addedAt },
                )
                if (tiles) {
                    // Three columns; every fifth tile is a tall one, the grid fills the gaps beside it.
                    LazyVerticalStaggeredGrid(
                        StaggeredGridCells.Fixed(3),
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(tileGap + 2.dp),
                        verticalItemSpacing = tileGap + 2.dp,
                    ) {
                        itemsIndexed(sorted, key = { _, item -> item.id }) { _, item ->
                            ItemTile(
                                item.name, item.category, item.catalogKey, info = details(item.copy(urgent = false)), urgent = item.urgent,
                                missing = item.missingAt != null, large = true,
                                clickLabel = "Gekauft", onLong = { editing = item.id }, onDouble = { buy(item, true) }, onClick = {},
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
                            Progress(open.size, justBought.size, others.firstOrNull()?.let { "${data.name(it.userId)} ist im Laden" }, Format.totalText(open))
                            OfferNotice(open) { editing = it.id }
                        },
                    )
                }
            }

        }
        }
        if (list != null) {
            val bought = data.bought(list.id).count { Format.recent(it.boughtAt, 12) }
            FloatingBar(
                showBought, bought, { showBought = it }, onHistory,
                { onSelect(list.id); onAdd() }, Modifier.align(Alignment.BottomCenter),
            )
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
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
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

/** The big card on top: what is left to fetch, and a ring that fills as things land in the trolley. */
@Composable
private fun Progress(open: Int, bought: Int, subtitle: String?, total: String? = null) {
    val share = bought.toFloat() / (open + bought)
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
        // One corner stays tight: the shape is expressive, not a plain rounded rectangle.
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomEnd = 32.dp, bottomStart = 10.dp),
    ) {
        Row(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$open noch zu holen", style = MaterialTheme.typography.titleLarge, fontSize = 22.sp)
                Text(subtitle ?: if (bought > 0) "$bought im Wägeli" else "Noch nichts im Wägeli", fontSize = 13.sp, color = LocalContentColor.current.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Estimated total of the open items on its own line, so the card never overflows.
                total?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LocalContentColor.current.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            val track = colors.onPrimaryContainer.copy(alpha = 0.16f)
            val fill = colors.primary
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(64.dp)) {
                    val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
                    val inset = 3.dp.toPx()
                    val arc = Size(size.width - 2 * inset, size.height - 2 * inset)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = stroke)
                    if (share > 0f) drawArc(fill, -90f, 360f * share, false, Offset(inset, inset), arc, style = stroke)
                }
                Text("$bought/${open + bought}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Offers that end today or tomorrow, one tonal line per item (three at most); a tap opens the item. */
@Composable
private fun OfferNotice(open: List<Item>, onOpen: (Item) -> Unit) {
    Format.endingSoon(open).take(3).forEach { item ->
        Surface(
            onClick = { onOpen(item) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(
                Format.endingNotice(item), Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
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
private fun BoughtList(data: Snapshot, bought: List<Item>, modifier: Modifier, onUndo: (Item) -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp).padding(bottom = 96.dp)) {
        if (bought.isEmpty()) {
            Text("Noch nichts im Wägeli.", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        bought.forEachIndexed { index, item ->
            val buyer = data.name(item.boughtBy)
            // Rounded outside, tight inside: the lines read as one list.
            val tight = 6.dp
            val round = 24.dp
            Surface(
                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(
                    topStart = if (index == 0) round else tight, topEnd = if (index == 0) round else tight,
                    bottomStart = if (index == bought.lastIndex) round else tight, bottomEnd = if (index == bought.lastIndex) round else tight,
                ),
            ) {
                Row(
                    Modifier.clickable(onClickLabel = "Zurück auf die Liste") { onUndo(item) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ItemImage(item.name, item.catalogKey, 40.dp)
                    Text(item.name, Modifier.weight(1f), textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Avatar(buyer, data.person(item.boughtBy)?.avatar.orEmpty(), 24.dp)
                    Text("$buyer, ${Format.moment(item.boughtAt.orEmpty())}", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
    }
}

/** The bar that floats above the list: what to look at, the history, and the round button to add things. */
@Composable
private fun FloatingBar(
    showBought: Boolean, bought: Int, onShowBought: (Boolean) -> Unit, onHistory: () -> Unit, onAdd: () -> Unit, modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    @Composable
    fun Segment(label: String, on: Boolean, onClick: () -> Unit) = Surface(
        onClick = onClick, shape = RoundedCornerShape(50),
        color = if (on) colors.secondaryContainer else Color.Transparent,
        contentColor = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant,
    ) { Text(label, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1) }
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        color = colors.surfaceContainerHigh, shape = RoundedCornerShape(50), shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Segment("Offen", !showBought) { onShowBought(false) }
            Segment(if (bought > 0) "Im Wägeli · $bought" else "Im Wägeli", showBought) { onShowBought(true) }
            IconButton(onClick = onHistory) { Icon(Icons.Filled.History, "Verlauf") }
            Spacer(Modifier.weight(1f))
            Surface(onClick = onAdd, shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, "Artikel hinzufügen") }
            }
        }
    }
}

/** Small name, the large title, then what belongs under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListTop(
    title: String, onTitle: () -> Unit, onSettings: () -> Unit, showGroups: Boolean, onGroup: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, contentColor = colors.onBackground) {
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        buildAnnotatedString {
                            append("Poschte")
                            withStyle(SpanStyle(color = colors.primary)) { append("!") }
                        },
                        fontFamily = rounded, fontSize = 15.sp, color = colors.onSurfaceVariant,
                    )
                    Text(
                        title, Modifier.clickable(onClick = onTitle),
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp, lineHeight = 44.sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showGroups) TextButton(onClick = onGroup) { Text("Gruppen") }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Einstellungen") }
            }
            content()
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
    var price by remember(item.id) { mutableStateOf(Format.priceField(item.price)) }
    var repeatDays by remember(item.id) { mutableStateOf(item.repeatDays) }
    var shop by remember(item.id) { mutableStateOf(item.offerShop) }
    var until by remember(item.id) { mutableStateOf(item.offerUntil) }
    var pickDate by remember { mutableStateOf(false) }
    // Open at full height right away: a half expanded sheet has to be dragged up to reach "Speichern".
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun edited() = item.copy(
        quantity = quantity.trim(), note = note.trim(), urgent = urgent, offer = offer, optional = optional,
        price = Format.parsePrice(price) ?: item.price, repeatDays = repeatDays,
        offerShop = if (offer) shop.trim() else "", offerUntil = if (offer) until else "",
    )
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = sheet,
        dragHandle = {
            Box(Modifier.padding(vertical = 10.dp).size(32.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(color = aisleColor(item.category), contentColor = aisleOn(item.category), shape = RoundedCornerShape(28.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ItemImage(item.name, item.catalogKey, 64.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.name, style = MaterialTheme.typography.headlineSmall)
                        // For the person in front of the empty shelf.
                        FilledTonalButton(onClick = { onMissing(edited()) }, contentPadding = PaddingValues(horizontal = 16.dp)) {
                            Text(if (missingNote == null) "Nicht gefunden" else "Doch da")
                        }
                    }
                }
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
            if (offer) {
                OutlinedTextField(shop, { shop = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Laden") }, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Migros", "Coop", "Denner", "Aldi", "Lidl", "Volg").forEach {
                        FilterChip(selected = shop == it, onClick = { shop = if (shop == it) "" else it }, label = { Text(it) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate = true }) {
                        Text(if (until.isEmpty()) "Gültig bis …" else "Gültig bis ${Format.offerDate(until)}")
                    }
                    if (until.isNotEmpty()) TextButton(onClick = { until = "" }) { Text("Datum löschen") }
                }
            }
            OutlinedTextField(
                price, { if (Format.priceTyping(it)) price = it }, Modifier.fillMaxWidth(), label = { Text("Preis (CHF)") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Text("Wiederholen", Modifier.padding(top = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val choices = listOf(0 to "Nie", 7 to "Jede Woche", 14 to "Alle 2 Wochen", 28 to "Jeden Monat")
                // A value set elsewhere (for example in the web app) stays visible and selected.
                val shown = if (choices.any { it.first == repeatDays }) choices else choices + (repeatDays to "Alle $repeatDays Tage")
                shown.forEach { (days, label) ->
                    FilterChip(selected = repeatDays == days, onClick = { repeatDays = days }, label = { Text(label) })
                }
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
    if (pickDate) UntilDialog(until, { pickDate = false }) { until = it; pickDate = false }
}

/** Date picker for the end of an offer; the stored value is yyyy-mm-dd. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UntilDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val start = runCatching { LocalDate.parse(current) }.getOrNull() ?: LocalDate.now()
    // The picker works in UTC milliseconds of the day.
    val state = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()) } ?: onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    ) { DatePicker(state) }
}
