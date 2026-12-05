package ch.rolfwalker.poschte.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import ch.rolfwalker.poschte.core.Frequent
import ch.rolfwalker.poschte.core.Often
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val listParameter = ActionParameters.Key<String>("list")
private val nameParameter = ActionParameters.Key<String>("name")
private val categoryParameter = ActionParameters.Key<String>("category")
private val imageParameter = ActionParameters.Key<String>("image")

/** Tiles of what a list buys most. One tap puts the item on the list. */
class FrequentWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.poschte
        provideContent {
            val account by app.session.account.collectAsState()
            val cache by app.store.cache.collectAsState()
            val prefs = currentState<Preferences>()
            val data = cache.view
            val list = Widgets.list(data, prefs)
            val size = LocalSize.current
            val columns = (size.width.value / 76).toInt().coerceIn(2, 5)
            val rows = ((size.height.value - 40) / 80).toInt().coerceIn(1, 3)
            WidgetFrame {
                when {
                    account == null -> Notice(context, "In Poschte! anmelden")
                    list == null -> Notice(context, "Noch keine Liste")
                    else -> Column(GlanceModifier.fillMaxSize()) {
                        Text(
                            "Auf die Liste: ${Widgets.title(data, list)}",
                            GlanceModifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp).clickable(Widgets.open(context, list.id)),
                            maxLines = 1,
                            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        )
                        Frequent.of(data, list.id, columns * rows).chunked(columns).forEach { row ->
                            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                                row.forEach { Tile(context, list.id, it, GlanceModifier.defaultWeight()) }
                                repeat(columns - row.size) { Spacer(GlanceModifier.defaultWeight()) }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Tile(context: Context, listId: String, often: Often, modifier: GlanceModifier) {
        val entry = often.entry
        // Already on the list: green and without effect, so nothing lands there twice.
        val tap = if (often.onList) Widgets.open(context, listId) else actionRunCallback<AddAction>(
            actionParametersOf(
                listParameter to listId, nameParameter to entry.name,
                categoryParameter to entry.category, imageParameter to entry.image,
            ),
        )
        Box(modifier.padding(2.dp)) {
            Column(
                GlanceModifier.fillMaxSize().cornerRadius(16.dp)
                    .background(aisle(entry.category))
                    .padding(3.dp).clickable(tap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WidgetPicture(context, entry.name, entry.image, 40.dp)
                Text(
                    if (often.onList) "✓ ${entry.name}" else entry.name,
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp, textAlign = TextAlign.Center),
                )
            }
        }
    }
}

class AddAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val listId = parameters[listParameter] ?: return
        val name = parameters[nameParameter] ?: return
        val store = context.poschte.store
        withContext(Dispatchers.Main) {
            val data = store.cache.value.view
            // A double tap must not add it twice.
            if (data.lists.any { it.id == listId } && data.open(listId).none { it.name.equals(name, true) }) {
                store.add(listId, name, parameters[categoryParameter].orEmpty(), parameters[imageParameter].orEmpty())
            }
        }
        FrequentWidget().update(context, glanceId)
        Widgets.send(context)
    }
}

class FrequentWidgetReceiver : PoschteWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FrequentWidget()
}
