package ch.rolfwalker.poschte.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val itemKey = ActionParameters.Key<String>("item")
private val boughtKey = ActionParameters.Key<Boolean>("bought")

/** The open items of one list. A tap on an item marks it as bought. */
class ListWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.poschte
        provideContent {
            val account by app.session.account.collectAsState()
            val cache by app.store.cache.collectAsState()
            val prefs = currentState<Preferences>()
            val data = cache.view
            val list = Widgets.list(data, prefs)
            WidgetFrame {
                when {
                    account == null -> Notice(context, "In Poschte! anmelden")
                    list == null -> Notice(context, "Noch keine Liste")
                    else -> Column {
                        val open = data.open(list.id).sortedWith(
                            compareBy<Item> { Catalog.categories.indexOf(it.category).let { i -> if (i < 0) 99 else i } }
                                .thenByDescending { it.urgent }.thenBy { it.addedAt },
                        )
                        Header(context, Widgets.title(data, list), open.size, list.id)
                        // The last own purchase of the past minutes, in case a tap went wrong.
                        val undo = data.bought(list.id)
                            .firstOrNull { it.boughtBy == account?.userId && Format.recent(it.boughtAt, 1) }
                        if (open.isEmpty()) {
                            Box(GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Alles erledigt.", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp))
                            }
                        } else {
                            LazyColumn(GlanceModifier.defaultWeight().fillMaxWidth()) {
                                // 40 rows are plenty for a home screen and keep the update small.
                                items(open.take(40), itemId = { it.id.hashCode().toLong() }) { Line(context, it) }
                            }
                        }
                        if (undo != null) Undo(undo)
                    }
                }
            }
        }
    }

    @Composable
    private fun Header(context: Context, title: String, open: Int, listId: String) {
        Row(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$title ($open)",
                GlanceModifier.defaultWeight().padding(start = 4.dp).clickable(Widgets.open(context, listId)),
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            Box(
                GlanceModifier.size(36.dp).cornerRadius(18.dp).background(GlanceTheme.colors.tertiary)
                    .clickable(Widgets.open(context, listId, add = true)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_add), "Artikel hinzufügen", GlanceModifier.size(22.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiary),
                )
            }
        }
    }

    @Composable
    private fun Line(context: Context, item: Item) {
        Box(GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Row(
                GlanceModifier.fillMaxWidth().cornerRadius(16.dp).background(aisle(item.category)).padding(6.dp)
                    .clickable(actionRunCallback<BoughtAction>(actionParametersOf(itemKey to item.id, boughtKey to true))),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WidgetPicture(context, item.name, item.catalogKey, 36.dp)
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(item.name, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    val info = listOfNotNull(item.quantity.ifBlank { null }, item.note.ifBlank { null }, "dringend".takeIf { item.urgent })
                        .joinToString(", ")
                    if (info.isNotEmpty()) {
                        Text(info, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
                    }
                }
                Image(
                    ImageProvider(R.drawable.ic_circle), "${item.name} als gekauft markieren", GlanceModifier.size(24.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.secondary),
                )
            }
        }
    }

    @Composable
    private fun Undo(item: Item) {
        Text(
            "«${item.name}» zurück auf die Liste",
            GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)
                .clickable(actionRunCallback<BoughtAction>(actionParametersOf(itemKey to item.id, boughtKey to false))),
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
    }
}

class BoughtAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[itemKey] ?: return
        val bought = parameters[boughtKey] ?: return
        val store = context.poschte.store
        withContext(Dispatchers.Main) {
            store.cache.value.view.items.firstOrNull { it.id == id }?.let { store.setBought(it, bought) }
        }
        ListWidget().update(context, glanceId)
        Widgets.send(context)
    }
}

class ListWidgetReceiver : PoschteWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ListWidget()
}
