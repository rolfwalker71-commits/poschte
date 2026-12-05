package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.R
import kotlinx.coroutines.launch

private data class Slide(val picture: Int, val title: String, val text: String)

private val pages = listOf(
    Slide(R.drawable.art_willkommen, "Gemeinsam poschte", "Eine Liste für alle. Ihr seht sofort, was fehlt und was schon im Wägeli liegt."),
    Slide(R.drawable.art_gruppe, "Deine Gruppen", "Familie, WG, Ferienhaus: Jede Gruppe hat eigene Listen. Andere Haushalte sehen davon nichts."),
    Slide(R.drawable.art_qr, "Einmal scannen", "Du brauchst eine Einladung, aber kein Passwort."),
)

@Composable
fun Onboarding(onDone: () -> Unit) {
    val state = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = state.currentPage == pages.lastIndex
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Header()
        Column(Modifier.weight(1f).belowHeader(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state, Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            ) {
                Illustration(page.picture, Modifier.widthIn(max = 420.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text(page.text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(pages.size) {
                Box(
                    Modifier.size(width = if (it == state.currentPage) 26.dp else 8.dp, height = 8.dp).background(
                        if (it == state.currentPage) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
                )
            }
        }
        Button(
            onClick = { if (last) onDone() else scope.launch { state.animateScrollToPage(state.currentPage + 1) } },
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 20.dp).height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand.carrot, contentColor = Color.White),
        ) { Text(if (last) "Los geht’s" else "Weiter") }
    }
    }
}
