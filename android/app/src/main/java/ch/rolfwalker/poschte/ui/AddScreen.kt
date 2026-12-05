package ch.rolfwalker.poschte.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import ch.rolfwalker.poschte.core.Aisle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Entry
import ch.rolfwalker.poschte.poschte

/**
 * Search or browse by category. Every tap writes the item onto the list at once and the screen stays,
 * so several can be added one after the other; a second tap takes it off again.
 */
@Composable
fun AddScreen(listId: String?, write: Boolean = false, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val data = remember(cache) { cache.view }
    val list = data.lists.firstOrNull { it.id == listId } ?: data.lists.firstOrNull()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var ownCategory by remember { mutableStateOf("Andere") }
    // Written onto the list during this visit: name in lower case to item id.
    val added = remember(list?.id) { mutableStateMapOf<String, String>() }
    val focus = remember { FocusRequester() }
    // Opened to write something down: the keyboard comes with it.
    LaunchedEffect(Unit) { if (write) focus.requestFocus() }

    val onList = list?.let { l -> data.open(l.id).map { it.name.lowercase() }.toSet() }.orEmpty()
    // Items this group has used before count too, including their own ones.
    val recent = remember(data, list) {
        list?.let { l -> data.bought(l.id).distinctBy { it.name.lowercase() }.map { Entry(it.name, it.category, it.catalogKey) } }.orEmpty()
    }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { query = it.take(80) }
        }
    }

    fun toggle(entry: Entry) {
        val target = list ?: return
        val key = entry.name.lowercase()
        val written = added[key]
        if (written != null) {
            data.items.firstOrNull { it.id == written }?.let(store::delete)
            added.remove(key)
        } else if (key !in onList) {
            store.add(target.id, entry.name, entry.category, entry.image)?.let { added[key] = it }
        }
        // Ready for the next word.
        query = ""
    }

    /** The keyboard's Enter writes down what was typed. */
    fun enter() {
        val text = query.trim()
        if (text.isEmpty()) return
        val known = Catalog.exact(text) ?: recent.firstOrNull { it.name.equals(text, true) }
        val entry = known ?: Entry(text.replaceFirstChar { it.uppercase() }.take(80), ownCategory, "")
        if (entry.name.lowercase() in added) query = "" else toggle(entry)
    }

    val results = Catalog.search(query).filter { query.isNotBlank() || category == null || it.category == category }
    val own = query.trim().replaceFirstChar { it.uppercase() }.take(80)
    val isNew = own.isNotEmpty() && Catalog.exact(own) == null && recent.none { it.name.equals(own, true) }

    Column(Modifier.fillMaxSize()) {
        Header(
            onBack = onDone,
            below = {
                TextField(
                    query, { query = it.take(80) }, Modifier.fillMaxWidth().padding(end = 10.dp, top = 4.dp).focusRequester(focus),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    // Replaces the default, which would hide the keyboard.
                    keyboardActions = KeyboardActions(onSend = { enter() }),
                    placeholder = { Text("Artikel suchen") }, singleLine = true, shape = RoundedCornerShape(50),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    trailingIcon = {
                        IconButton(onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-CH")
                            runCatching { speech.launch(intent) }.onFailure { store.message.value = "Keine Spracheingabe verfügbar." }
                        }) { Icon(Icons.Filled.Mic, "Spracheingabe") }
                    },
                )
            },
        )
        Column(Modifier.weight(1f).belowHeader().imePadding()) {
        if (query.isBlank()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AisleButton("Alle", "", MaterialTheme.colorScheme.surfaceContainerHighest, category == null) { category = null }
                Aisle.all.forEach {
                    AisleButton(it.label, it.image, aisleColor(it.category), category == it.category) { category = it.category }
                }
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(tileWidth),
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(tileGap),
            verticalArrangement = Arrangement.spacedBy(tileGap),
        ) {
            fun heading(title: String) = item(span = { GridItemSpan(maxLineSpan) }) {
                // Only the aisles have a colour.
                if (title in Catalog.categories) AisleHeading(title) else Text(title, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
            }
            fun tiles(prefix: String, entries: List<Entry>) = items(entries, key = { "$prefix:${it.category}:${it.name}" }) { entry ->
                val mine = entry.name.lowercase() in added
                val here = !mine && entry.name.lowercase() in onList
                ItemTile(
                    entry.name, entry.category, entry.image, info = if (here || mine) "✓ dabei" else "",
                    chosen = mine, enabled = !here, onClick = { toggle(entry) },
                )
            }
            fun ownItem() {
                if (isNew) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Eigener Artikel", fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Catalog.categories.forEach {
                                    FilterChip(selected = ownCategory == it, onClick = { ownCategory = it }, label = { Text(it) })
                                }
                            }
                            Button(onClick = { toggle(Entry(own, ownCategory, "")) }) { Text("«$own» dazuschreiben") }
                        }
                    }
                }
            }
            // Matches come first: with the keyboard open there is room for few lines.
            if (isNew && results.isEmpty()) ownItem()
            val ownRecent = recent.filter { Catalog.exact(it.name) == null && (query.isBlank() || it.name.contains(query.trim(), true)) }
            if (query.isBlank() && category == null && recent.isNotEmpty()) {
                heading("Zuletzt gekauft")
                tiles("recent", recent.take(9))
            } else if (query.isNotBlank() && ownRecent.isNotEmpty()) {
                heading("Eure Artikel")
                tiles("own", ownRecent)
            }
            results.groupBy { it.category }.forEach { (name, entries) ->
                heading(name)
                tiles("all", entries)
            }
            if (isNew && results.isNotEmpty()) ownItem()
        }
        if (added.isNotEmpty()) {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(54.dp)) {
                val count = if (added.size == 1) "1 dazugeschrieben" else "${added.size} dazugeschrieben"
                Text("Fertig, $count", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
        }
    }
}

/** A category as a picture in its colour; the same colour as its tiles. */
@Composable
private fun AisleButton(label: String, image: String, colour: Color, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(60.dp).clip(RoundedCornerShape(18.dp)).selectable(selected, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(54.dp).background(colour, RoundedCornerShape(18.dp))
                .border(3.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (image.isEmpty()) {
                Icon(Icons.Outlined.ShoppingBasket, null, Modifier.size(28.dp))
            } else {
                Box(Modifier.background(Color.White, RoundedCornerShape(13.dp)).padding(2.dp)) { ItemImage(label, image, 38.dp) }
            }
        }
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
