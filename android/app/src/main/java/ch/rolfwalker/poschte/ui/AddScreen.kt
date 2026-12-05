package ch.rolfwalker.poschte.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Entry
import ch.rolfwalker.poschte.poschte

/** Search or browse by category, tap several items, add them together. */
@Composable
fun AddScreen(listId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = context.poschte.store
    val cache by store.cache.collectAsState()
    val data = remember(cache) { cache.view }
    val list = data.lists.firstOrNull { it.id == listId } ?: data.lists.firstOrNull()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var ownCategory by remember { mutableStateOf("Andere") }
    val chosen = remember { mutableStateListOf<Entry>() }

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
        val found = chosen.firstOrNull { it.name.equals(entry.name, true) }
        if (found != null) chosen.remove(found) else if (entry.name.lowercase() !in onList) chosen.add(entry)
    }

    val results = Catalog.search(query).filter { query.isNotBlank() || category == null || it.category == category }
    val own = query.trim().replaceFirstChar { it.uppercase() }.take(80)
    val isNew = own.isNotEmpty() && Catalog.exact(own) == null && recent.none { it.name.equals(own, true) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
            OutlinedTextField(
                query, { query = it.take(80) }, Modifier.weight(1f).padding(end = 8.dp),
                placeholder = { Text("Artikel suchen") }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                trailingIcon = {
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-CH")
                        runCatching { speech.launch(intent) }.onFailure { store.message.value = "Keine Spracheingabe verfügbar." }
                    }) { Icon(Icons.Filled.Mic, "Spracheingabe") }
                },
            )
        }
        if (query.isBlank()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Alle") })
                Catalog.categories.dropLast(1).forEach {
                    FilterChip(selected = category == it, onClick = { category = it }, label = { Text(it) })
                }
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(108.dp),
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            fun heading(title: String) = item(span = { GridItemSpan(maxLineSpan) }) {
                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            fun tiles(prefix: String, entries: List<Entry>) = items(entries, key = { "$prefix:${it.category}:${it.name}" }) { entry ->
                Choice(entry, chosen.any { it.name.equals(entry.name, true) }, entry.name.lowercase() in onList) { toggle(entry) }
            }
            if (isNew) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Eigener Artikel", fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Catalog.categories.forEach {
                                FilterChip(selected = ownCategory == it, onClick = { ownCategory = it }, label = { Text(it) })
                            }
                        }
                        Button(onClick = { toggle(Entry(own, ownCategory, "")); query = "" }) { Text("«$own» auswählen") }
                    }
                }
            }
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
        }
        if (chosen.isNotEmpty() && list != null) {
            Button(
                onClick = {
                    chosen.forEach { store.add(list.id, it.name, it.category, it.image) }
                    onDone()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(54.dp),
            ) { Text(if (chosen.size == 1) "1 Artikel hinzufügen" else "${chosen.size} Artikel hinzufügen") }
        }
    }
}

@Composable
private fun Choice(entry: Entry, chosen: Boolean, onList: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else null,
    ) {
        Column(
            Modifier.clickable(enabled = !onList, onClick = onClick).fillMaxWidth().heightIn(min = 116.dp).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ItemImage(entry.name, entry.image, entry.category, 60.dp)
            Text(entry.name, Modifier.padding(top = 4.dp), style = tileName, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (onList) Text("✓ auf der Liste", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
