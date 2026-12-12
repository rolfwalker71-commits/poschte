package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Aisle
import ch.rolfwalker.poschte.core.Item
import kotlin.math.ceil

/** Where the margin line of the note runs. */
private val margin = 48.dp
private val tooth = 7.dp

/** A slip torn off a pad: rounded on top, jagged below. */
private object TornSlip : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val height = with(density) { tooth.toPx() }
        val corner = with(density) { 10.dp.toPx() }
        val teeth = ceil(size.width / (height * 2)).toInt().coerceAtLeast(1)
        val step = size.width / teeth
        return Outline.Generic(
            Path().apply {
                moveTo(0f, corner)
                quadraticTo(0f, 0f, corner, 0f)
                lineTo(size.width - corner, 0f)
                quadraticTo(size.width, 0f, size.width, corner)
                lineTo(size.width, size.height - height)
                for (i in teeth - 1 downTo 0) {
                    lineTo(step * i + step / 2, size.height)
                    lineTo(step * i, size.height - height)
                }
                close()
            },
        )
    }
}

/** The ruled line under a row and the margin line through it. */
@Composable
private fun Modifier.ruled(): Modifier {
    val rule = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val edge = Color(0xFFC0476B).copy(alpha = 0.45f)
    return drawBehind {
        drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        drawLine(edge, Offset(margin.toPx(), 0f), Offset(margin.toPx(), size.height), 1.5.dp.toPx())
    }
}

/**
 * What is still to fetch, written on a shopping note: aisle after aisle, a circle to tick off
 * and at the end a free line to write the next thing on.
 */
@Composable
fun ShoppingNote(
    items: List<Item>,
    info: (Item) -> String,
    onBuy: (Item) -> Unit,
    onEdit: (Item) -> Unit,
    onWrite: () -> Unit,
    modifier: Modifier = Modifier,
    above: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        // Scrolls away with the note, so that the note gets the room.
        above()
        Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.surfaceContainer, shape = TornSlip, shadowElevation = 3.dp) {
            Column(Modifier.padding(bottom = tooth + 6.dp)) {
                items.groupBy { it.category.ifBlank { "Andere" } }.forEach { (category, entries) ->
                    Row(Modifier.fillMaxWidth().ruled().heightIn(min = 36.dp), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.width(margin).padding(bottom = 7.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(12.dp).background(Color(Aisle.of(category).light), CircleShape))
                        }
                        Text(
                            category, Modifier.padding(start = 12.dp, bottom = 4.dp), fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    entries.forEach { item -> NoteLine(item, info(item), { onBuy(item) }, { onEdit(item) }) }
                }
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Artikel schreiben", onClick = onWrite).ruled().heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(margin), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Edit, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        "Dazuschreiben …", Modifier.padding(start = 12.dp), fontFamily = rounded, fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteLine(item: Item, info: String, onBuy: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClickLabel = "Gekauft", onLongClickLabel = "Bearbeiten", onClick = onBuy, onLongClick = onEdit)
            .ruled().heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(margin), contentAlignment = Alignment.Center) {
            Box(Modifier.size(22.dp).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 5.dp, bottom = 5.dp)) {
            Text(item.name, fontFamily = rounded, fontSize = 18.sp, lineHeight = 22.sp)
            if (item.missingAt != null) {
                Text("nicht gefunden", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
            if (info.isNotEmpty()) Text(info, fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.urgent) {
                Box(
                    Modifier.size(19.dp).background(Color(0xFFD9362A), CircleShape).semantics { contentDescription = "dringend" },
                    contentAlignment = Alignment.Center,
                ) { Text("!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 12.sp) }
            }
            if (item.quantity.isNotBlank()) {
                Text(item.quantity, Modifier.widthIn(max = 110.dp), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
            }
            ItemImage(item.name, item.catalogKey, 34.dp)
        }
    }
}
