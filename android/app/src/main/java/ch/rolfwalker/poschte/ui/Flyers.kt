package ch.rolfwalker.poschte.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * The shops' own pages for the current leaflets and offers. The PDFs change every week and the shops publish
 * them under no fixed address, so the app only opens their pages in the browser.
 */
private val flyers = listOf(
    "Migros" to "https://www.migros.ch/de/angebote",
    "Coop" to "https://www.coop.ch/de/aktionen.html",
    "Denner" to "https://www.denner.ch/de/aktionen/aktuelle-aktionen",
    "Aldi Suisse" to "https://www.aldi-suisse.ch/de/aktuelle-angebote/",
    "Lidl" to "https://www.lidl.ch/c/de-CH/online-prospekte/s10019683",
    "Volg" to "https://www.volg.ch/sortiment/wochenaktionen/",
)

@Composable
fun FlyerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prospekte und Aktionen") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                flyers.forEach { (name, url) ->
                    Text(
                        name,
                        Modifier.fillMaxWidth().clickable {
                            onDismiss()
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: ActivityNotFoundException) { /* no browser installed */ }
                        }.padding(vertical = 14.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Schliessen") } },
    )
}
