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
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Catalog
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import ch.rolfwalker.poschte.core.Family
import ch.rolfwalker.poschte.core.Progress
import ch.rolfwalker.poschte.core.ViewMode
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
    val scope = rememberCoroutineScope()
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val online by store.online.collectAsState()
    val message by store.message.collectAsState()
    val data = remember(cache) { cache.view }
    val me = data.me?.id ?: context.poschte.session.account.collectAsState().value?.userId
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    // Tiles are the normal view; the list and the shopping note are choices in the settings.
    val mode = viewMode(prefs)
    val tiles = mode == ViewMode.TILES
    val compact = prefs.getBoolean("kompakt", false)
    val gridState = rememberLazyStaggeredGridState()
    // True once the progress line has scrolled out of sight: the slim top bar then shows the count instead.
    val scrolled by remember { derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
    var editing by remember { mutableStateOf<String?>(null) }
    var announcing by remember { mutableStateOf(false) }
    var showBought by remember { mutableStateOf(false) }
    var shopFilter by remember { mutableStateOf("") }

    val list = data.lists.firstOrNull { it.id == selected } ?: data.lists.firstOrNull()
    val group = data.groups.firstOrNull { it.id == list?.groupId }

    val haptics = rememberHaptics()
    val reduced = reducedMotion()
    val snackbar = remember { SnackbarHostState() }
    // Items that were just ticked off and are playing the 600 ms leaving animation before they really move to the trolley.
    val leaving = remember { mutableStateListOf<String>() }

    fun buy(item: Item, bought: Boolean) = store.setBought(item, bought)

    /** Tick off with the animation: tick badge, shrink, slide to the trolley, then the real change. */
    fun check(item: Item) {
        if (item.id in leaving) return
        haptics.tick()
        if (reduced) { buy(item, true); return }
        leaving.add(item.id)
        scope.launch {
            delay(600)
            buy(item, true)
            leaving.remove(item.id)
        }
    }

    fun uncheck(item: Item) { haptics.tap(); buy(item, false) }

    /** A short message with "Rückgängig" below the list; a newer one replaces the older. */
    fun announce(text: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(text, "Rückgängig", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun swipeBought(item: Item) {
        haptics.tick()
        buy(item, true)
        announce("${item.name} gekauft") { buy(item, false) }
    }

    fun swipeDelete(item: Item) {
        haptics.tap()
        store.delete(item)
        // The same id is written again, so the server creates the item anew with all its fields.
        announce("${item.name} gelöscht") { store.change(item) }
    }

    val shopsOnList = list?.let { l -> data.open(l.id).map { it.shop }.filter { it.isNotEmpty() }.distinct() }.orEmpty()
    // A filter whose shop has nothing left on the list no longer applies.
    val activeShop = shopFilter.takeIf { it in shopsOnList }.orEmpty()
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
            openCount = if (scrolled && tiles && !showBought && list != null) data.open(list.id).size else null,
            members = group?.members.orEmpty().map { it.name to it.avatar },
        )
        Box(Modifier.weight(1f).belowHeader()) {
        Column(Modifier.fillMaxSize()) {
        // Everything above the items. On the tile view it is the first row of the grid and scrolls away with it,
        // so that only the slim top bar stays.
        val chrome: @Composable () -> Unit = {
            // The list chips only matter when there is more than one list.
            if (data.lists.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.lists.forEach { entry ->
                        val owner = data.groups.firstOrNull { it.id == entry.groupId }?.name ?: "privat"
                        val ambiguous = data.groups.size > 1 || entry.groupId == null
                        BrandChip(entry.id == list?.id, if (ambiguous) "${entry.name} ($owner)" else entry.name) { onSelect(entry.id) }
                    }
                }
            }
            if (shopsOnList.isNotEmpty()) {
                // Whoever stands in a shop sees what belongs there (and what may be bought anywhere).
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = activeShop.isEmpty(), onClick = { shopFilter = "" }, label = { Text("Alle") })
                    shopsOnList.forEach { name ->
                        FilterChip(
                            selected = activeShop == name, onClick = { shopFilter = if (activeShop == name) "" else name },
                            label = { Text(name) }, leadingIcon = { ShopMark(name, size = 18) },
                        )
                    }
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
        }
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
        val gridHeader = list != null && tiles && !showBought && data.open(list.id).isNotEmpty()
        if (!gridHeader) chrome()

        if (list == null) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center) {
                Text("Noch keine Liste. Lege eine Gruppe an oder tritt mit einer Einladung bei.", textAlign = TextAlign.Center)
                Button(onClick = onGroup, Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)) { Text("Gruppen") }
            }
        } else {
            val open = data.open(list.id)
            val justBought = data.bought(list.id).filter { Format.recent(it.boughtAt, 12) }
            // On the note the banners and the progress scroll along; otherwise they stay on top.
            if (!gridHeader && (open.isEmpty() || tiles)) banners()
            if (showBought) {
                BoughtList(data, justBought, Modifier.weight(1f)) { uncheck(it) }
            } else if (open.isEmpty()) {
                Done(data, list.id, justBought.isNotEmpty(), Modifier.weight(1f)) { entry ->
                    store.add(list.id, entry.name, entry.category, entry.image)
                }
            } else {
                // Categories give the order of the aisles; urgent items first within them.
                val visible = if (activeShop.isEmpty()) open else open.filter { it.shop.isEmpty() || it.shop == activeShop }
                val sorted = visible.sortedWith(
                    compareBy<Item> { Catalog.categories.indexOf(it.category).let { i -> if (i < 0) 99 else i } }
                        .thenByDescending { it.urgent }.thenBy { it.addedAt },
                )
                if (tiles) {
                    // Three columns (four when compact); the grid fills the gaps.
                    LazyVerticalStaggeredGrid(
                        StaggeredGridCells.Fixed(if (compact) 4 else 3),
                        Modifier.weight(1f).fillMaxWidth(),
                        state = gridState,
                        contentPadding = PaddingValues(start = if (compact) 10.dp else 14.dp, end = if (compact) 10.dp else 14.dp, top = 6.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else tileGap + 2.dp),
                        verticalItemSpacing = if (compact) 8.dp else tileGap + 2.dp,
                    ) {
                        item(key = "header", span = StaggeredGridItemSpan.FullLine) {
                            // The grid pads its content; this row spans the full width again so the cards line up with the tiles.
                            val pad = if (compact) 10.dp else 14.dp
                            Column(
                                Modifier.layout { measurable, constraints ->
                                    val extra = pad.roundToPx() * 2
                                    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                                    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                                },
                            ) {
                                chrome()
                                banners()
                                ListHero(open, justBought, others.firstOrNull()?.let { "${data.name(it.userId)} ist im Laden" })
                                OfferNotice(open) { editing = it.id }
                            }
                        }
                        itemsIndexed(sorted, key = { _, item -> item.id }) { _, item ->
                            SwipeActions(
                                RoundedCornerShape(if (compact) 18.dp else 24.dp), onBought = { swipeBought(item) }, onDelete = { swipeDelete(item) },
                                Modifier.animateItem(), labels = false,
                            ) {
                                ItemTile(
                                    item.name, item.category, item.catalogKey, info = details(item.copy(urgent = false, price = 0)), urgent = item.urgent, shop = item.shop,
                                    missing = item.missingAt != null, large = true, compact = compact,
                                    price = if (item.price > 0) Format.priceShort(item.price) else "", leaving = item.id in leaving,
                                    clickLabel = "Gekauft", onLong = { editing = item.id }, onDouble = { check(item) }, onClick = {},
                                )
                            }
                        }
                    }
                } else if (mode == ViewMode.LIST) {
                    ListRows(
                        sorted, justBought, leaving.toSet(),
                        onCheck = { check(it) }, onUncheck = { uncheck(it) }, onEdit = { editing = it.id },
                        onSwipeBought = { swipeBought(it) }, onSwipeDelete = { swipeDelete(it) },
                        modifier = Modifier.weight(1f),
                        above = {
                            banners()
                            ListHero(open, justBought, others.firstOrNull()?.let { "${data.name(it.userId)} ist im Laden" })
                            OfferNotice(open) { editing = it.id }
                        },
                    )
                } else {
                    ShoppingNote(
                        sorted,
                        // Quantity and urgency have their own place on the line.
                        info = { details(it.copy(quantity = "", urgent = false)) },
                        onBuy = { haptics.tick(); buy(it, true) },
                        onEdit = { editing = it.id },
                        onWrite = { onSelect(list.id); onWrite() },
                        modifier = Modifier.weight(1f),
                        above = {
                            banners()
                            ListHero(open, justBought, others.firstOrNull()?.let { "${data.name(it.userId)} ist im Laden" })
                            OfferNotice(open) { editing = it.id }
                        },
                    )
                }
            }

        }
        }
        if (list != null) {
            val bought = data.bought(list.id).count { Format.recent(it.boughtAt, 12) }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 96.dp))
            FloatingBar(
                showBought, bought, { showBought = it }, onHistory,
                { onSelect(list.id); onAdd() }, Modifier.align(Alignment.BottomCenter),
                shop = if (list.groupId != null) ShopState(
                    iAmThere = iAmThere, planned = myPlan?.let { Format.planned(it.at) },
                    onThere = {
                        scope.launch {
                            if (iAmThere) store.request("DELETE", "/api/shopping")
                            else store.request("PUT", "/api/shopping") { put("listId", list.id) }
                        }
                    },
                    onPlan = { announcing = true },
                ) else null,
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

/**
 * The header of the list: "12 von 20 erledigt", a second line (who is in the shop, otherwise what is left),
 * on the right the estimated total, and below a bar with one segment per colour family.
 */
@Composable
private fun ListHero(open: List<Item>, bought: List<Item>, subtitle: String?) {
    val colors = MaterialTheme.colorScheme
    val night = isSystemInDarkTheme()
    val estimate = Progress.estimate(open)
    val total = open.size + bought.size
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
        // One corner stays tight: the shape is expressive, not a plain rounded rectangle.
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomEnd = 30.dp, bottomStart = 10.dp),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${bought.size} von $total erledigt", fontSize = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle ?: if (open.isEmpty()) "Alles im Wägeli" else "${open.size} noch zu holen",
                        fontSize = 12.sp, color = LocalContentColor.current.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (estimate != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("geschätzt", fontSize = 12.sp, color = LocalContentColor.current.copy(alpha = 0.88f))
                        Text(estimate, fontSize = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            if (total > 0) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Progress.segments(open, bought).forEach { seg ->
                        // Done share solid, the rest faded; the colour is the stronger tone of the family.
                        val tone = seg.family?.let { f -> lerp(Color(f.background(night)), Color(f.content(night)), 0.7f) } ?: colors.onPrimaryContainer.copy(alpha = 0.5f)
                        Row(Modifier.weight(seg.total.toFloat()).fillMaxHeight().clip(RoundedCornerShape(4.dp))) {
                            if (seg.done > 0) Box(Modifier.weight(seg.done.toFloat()).fillMaxHeight().background(tone))
                            if (seg.total > seg.done) Box(Modifier.weight((seg.total - seg.done).toFloat()).fillMaxHeight().background(tone.copy(alpha = 0.4f)))
                        }
                    }
                }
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

/** What the shop button in the bar needs: whether I am in the shop, my announcement, and the two actions. */
private class ShopState(val iAmThere: Boolean, val planned: String?, val onThere: () -> Unit, val onPlan: () -> Unit)

/** The bar that floats above the list: what to look at, the history, the shop menu, and the round button to add things. */
@Composable
private fun FloatingBar(
    showBought: Boolean, bought: Int, onShowBought: (Boolean) -> Unit, onHistory: () -> Unit, onAdd: () -> Unit, modifier: Modifier,
    shop: ShopState? = null,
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
            if (shop != null) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    val active = shop.iAmThere || shop.planned != null
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.Storefront, "Laden", tint = if (active) colors.primary else LocalContentColor.current)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Ich bin im Laden") },
                            trailingIcon = { if (shop.iAmThere) Icon(Icons.Filled.Check, null) },
                            onClick = { menu = false; shop.onThere() },
                        )
                        if (!shop.iAmThere) {
                            // Says beforehand when one will go, so the others can still add things.
                            DropdownMenuItem(
                                text = { Text(shop.planned?.let { "Ich gehe $it" } ?: "Ich gehe um …") },
                                trailingIcon = { if (shop.planned != null) Icon(Icons.Filled.Check, null) },
                                onClick = { menu = false; shop.onPlan() },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(onClick = onAdd, shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, "Artikel hinzufügen") }
            }
        }
    }
}

/** The slim bar that stays on top: the title, the faces of the group, the count once the progress line is gone, the settings. */
@Composable
private fun ListTop(
    title: String, onTitle: () -> Unit, onSettings: () -> Unit, showGroups: Boolean, onGroup: () -> Unit,
    openCount: Int?, members: List<Pair<String, String>>,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, contentColor = colors.onBackground) {
        Row(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title, Modifier.weight(1f).clickable(onClick = onTitle),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, lineHeight = 34.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            openCount?.let { Text("$it offen", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, maxLines = 1) }
            if (members.isNotEmpty()) {
                // Overlapping faces; the names are read out for screen readers, a tap opens the group.
                Row(
                    Modifier.clickable(onClickLabel = "Gruppen", onClick = onGroup)
                        .semantics { contentDescription = members.joinToString(", ") { it.first } },
                    horizontalArrangement = Arrangement.spacedBy((-8).dp),
                ) {
                    members.forEach { (name, avatar) ->
                        Box(Modifier.background(colors.background, CircleShape).padding(2.dp)) { Avatar(name, avatar, 28.dp) }
                    }
                }
            }
            if (showGroups) TextButton(onClick = onGroup) { Text("Gruppen") }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Einstellungen") }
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
    var buyAt by remember(item.id) { mutableStateOf(item.shop) }
    var until by remember(item.id) { mutableStateOf(item.offerUntil) }
    var pickDate by remember { mutableStateOf(false) }
    // Open at full height right away: a half expanded sheet has to be dragged up to reach "Speichern".
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun edited() = item.copy(
        quantity = quantity.trim(), note = note.trim(), urgent = urgent, offer = offer, optional = optional,
        price = Format.parsePrice(price) ?: item.price, repeatDays = repeatDays,
        offerShop = if (offer) shop.trim() else "", offerUntil = if (offer) until else "", shop = buyAt,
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
            Text("Kaufen bei", Modifier.padding(top = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = buyAt.isEmpty(), onClick = { buyAt = "" }, label = { Text("Egal") })
                Shops.all.forEach {
                    FilterChip(
                        selected = buyAt == it.name, onClick = { buyAt = if (buyAt == it.name) "" else it.name },
                        label = { Text(it.name) }, leadingIcon = { ShopMark(it.name, size = 18) },
                    )
                }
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
