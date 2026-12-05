package ch.rolfwalker.poschte.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import ch.rolfwalker.poschte.core.ShopList
import ch.rolfwalker.poschte.poschte
import ch.rolfwalker.poschte.ui.PoschteTheme
import kotlinx.coroutines.launch

/** Asks which list a new (or reconfigured) widget shows. With only one list there is nothing to ask. */
class WidgetConfigActivity : ComponentActivity() {
    private var widget = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Leaving without a choice removes the widget again.
        setResult(RESULT_CANCELED, result())
        if (widget == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        val data = poschte.store.cache.value.view
        val signedIn = poschte.session.account.value != null
        if (signedIn && data.lists.size == 1) return choose(data.lists.first())

        setContent {
            PoschteTheme {
                Surface(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.safeDrawingPadding()) {
                        item { Text("Welche Liste soll das Widget zeigen?", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge) }
                        if (!signedIn || data.lists.isEmpty()) {
                            item { Text("Bitte zuerst in Poschte! anmelden.", Modifier.padding(16.dp)) }
                        }
                        items(if (signedIn) data.lists else emptyList(), key = { it.id }) { list ->
                            ListItem(
                                modifier = Modifier.clickable { choose(list) },
                                headlineContent = { Text(list.name) },
                                supportingContent = { Text(data.groups.firstOrNull { it.id == list.groupId }?.name ?: "Privat") },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)

    private fun choose(list: ShopList) {
        lifecycleScope.launch {
            val context = applicationContext
            val id = GlanceAppWidgetManager(context).getGlanceIdBy(widget)
            updateAppWidgetState(context, id) { it[Widgets.listKey] = list.id }
            val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(widget)?.provider?.className
            val kind = if (provider == FrequentWidgetReceiver::class.java.name) FrequentWidget() else ListWidget()
            kind.update(context, id)
            setResult(RESULT_OK, result())
            finish()
        }
    }
}
