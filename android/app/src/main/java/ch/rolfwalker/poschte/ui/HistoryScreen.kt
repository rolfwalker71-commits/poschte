package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.History
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@Serializable private data class Past(val items: List<Item> = emptyList())

/** What was bought on this list, when and by whom. Tapping a line puts the item on the list again. */
@Composable
fun HistoryScreen(listId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = context.poschte.store
    val account = context.poschte.session.account.collectAsState().value
    val cache by store.cache.collectAsState()
    val data = remember(cache) { cache.view }
    val list = data.lists.firstOrNull { it.id == listId } ?: data.lists.firstOrNull()
    var query by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf<List<Item>?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(list?.id, account) {
        if (account == null || list == null) return@LaunchedEffect
        try {
            val answer = Api.call(account.server, account.token, "GET", "/api/lists/${list.id}/history")
            loaded = Api.json.decodeFromString<Past>(answer).items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    // Without an answer the device still knows the latest purchases.
    val items = loaded ?: list?.let { data.bought(it.id) }.orEmpty()
    val days = remember(items, query) { History.days(items, query) }
    val onList = list?.let { l -> data.open(l.id).map { it.name.lowercase() }.toSet() }.orEmpty()

    Column(Modifier.fillMaxSize()) {
        Header(
            title = "Verlauf",
            onBack = onBack,
            below = {
                TextField(
                    query, { query = it },
                    Modifier.fillMaxWidth().padding(top = 6.dp, end = 10.dp),
                    placeholder = { Text("Wann haben wir … gekauft?") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                )
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().belowHeader(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (list != null) {
                item { Text("Liste «${list.name}»", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
            }
            if (failed) {
                item { Text("Keine Verbindung: hier stehen nur die letzten Einkäufe.", color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
            if (days.isEmpty() && (loaded != null || failed)) {
                item { Text(if (query.isBlank()) "Noch nichts gekauft." else "Dazu steht nichts im Verlauf.") }
            }
            days.forEach { (day, entries) ->
                item(key = day) { Text(day, Modifier.padding(top = 8.dp), fontWeight = FontWeight.ExtraBold) }
                items(entries, key = { it.id }) { item ->
                    val there = item.name.lowercase() in onList
                    val buyer = data.name(item.boughtBy)
                    Surface(color = aisleColor(item.category), contentColor = aisleOn(item.category), shape = MaterialTheme.shapes.large) {
                        Row(
                            Modifier.clickable(enabled = !there && list != null, onClickLabel = "Wieder auf die Liste") {
                                store.add(list!!.id, item.name, item.category, item.catalogKey, item.quantity)
                            }.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ItemImage(item.name, item.catalogKey, 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(if (item.quantity.isBlank()) item.name else "${item.name}, ${item.quantity}", fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Avatar(buyer, data.person(item.boughtBy)?.avatar.orEmpty(), 20.dp)
                                    Text("$buyer, ${Format.time(item.boughtAt.orEmpty())}", fontSize = 13.sp)
                                }
                            }
                            Icon(
                                if (there) Icons.Filled.Check else Icons.Filled.Add,
                                if (there) "Steht auf der Liste" else null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
