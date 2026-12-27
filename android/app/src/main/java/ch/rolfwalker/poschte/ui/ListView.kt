package ch.rolfwalker.poschte.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.Item

private val rowShape = RoundedCornerShape(20.dp)

/**
 * The list view: rows grouped by category, each in the colour of its family, with a check circle at the right;
 * what is already in the trolley sits at the bottom, greyed out.
 */
@Composable
fun ListRows(
    open: List<Item>,
    inTrolley: List<Item>,
    leaving: Set<String>,
    onCheck: (Item) -> Unit,
    onUncheck: (Item) -> Unit,
    onEdit: (Item) -> Unit,
    onSwipeBought: (Item) -> Unit,
    onSwipeDelete: (Item) -> Unit,
    modifier: Modifier = Modifier,
    above: @Composable () -> Unit = {},
) {
    LazyColumn(
        modifier.fillMaxWidth(), state = rememberLazyListState(),
        contentPadding = PaddingValues(bottom = 104.dp),
    ) {
        item(key = "above") { Column { above() } }
        open.groupBy { it.category.ifBlank { "Andere" } }.forEach { (category, entries) ->
            item(key = "head-$category") { SectionHeader(category, entries.size, Modifier.animateItem()) }
            items(entries, key = { it.id }) { item ->
                SwipeActions(rowShape, onBought = { onSwipeBought(item) }, onDelete = { onSwipeDelete(item) }, Modifier.animateItem().padding(start = 14.dp, end = 14.dp, bottom = 5.dp)) {
                    ItemRow(item, leaving = item.id in leaving, onCheck = { onCheck(item) }, onEdit = { onEdit(item) })
                }
            }
        }
        if (inTrolley.isNotEmpty()) {
            item(key = "head-trolley") { SectionHeader(null, inTrolley.size, Modifier.animateItem()) }
            items(inTrolley, key = { "done-${it.id}" }) { item ->
                ItemRow(item, done = true, leaving = false, onCheck = { onUncheck(item) }, onEdit = { onEdit(item) }, modifier = Modifier.animateItem().padding(start = 14.dp, end = 14.dp, bottom = 5.dp))
            }
        }
    }
}

/** Coloured dot, category name, count. A null category is the trolley section. */
@Composable
private fun SectionHeader(category: String?, count: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).background(if (category == null) colors.onSurfaceVariant else aisleOn(category), CircleShape))
        Text(category ?: "Im Wägeli", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(count.toString(), fontSize = 13.sp, color = colors.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(item: Item, leaving: Boolean, onCheck: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier, done: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val reduced = reducedMotion()
    val gone by animateFloatAsState(if (leaving) 1f else 0f, tween(if (reduced) 0 else 600, easing = FastOutSlowInEasing), label = "gone")
    val slide = with(LocalDensity.current) { 80.dp.toPx() }
    val container = if (done) colors.surfaceContainerHigh else aisleColor(item.category)
    val content = if (done) colors.onSurfaceVariant else aisleOn(item.category)
    // The circle fills with the tick in the first 150 ms of the leaving animation.
    val tick = leaving || done
    Surface(
        modifier.fillMaxWidth().graphicsLayer {
            val t = ((gone - 0.25f) / 0.75f).coerceIn(0f, 1f)
            scaleX = 1f - 0.2f * t; scaleY = scaleX; alpha = 1f - 0.85f * t; translationY = slide * t
        },
        color = container, contentColor = content, shape = rowShape,
    ) {
        Row(
            Modifier.heightIn(min = 58.dp).combinedClickable(onClickLabel = "Bearbeiten", onClick = onEdit).padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = if (done) 0.25f else 0.5f)).alpha(if (done || item.missingAt != null) 0.5f else 1f),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { ItemImage(item.name, item.catalogKey, 44.dp) } }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    item.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                val info = if (item.missingAt != null) "nicht gefunden" else Format.details(item.copy(price = 0, urgent = false))
                if (info.isNotEmpty()) {
                    Text(
                        info, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (item.missingAt != null) colors.error else LocalContentColor.current.copy(alpha = 0.88f),
                    )
                }
            }
            if (item.urgent && !done) {
                Box(Modifier.size(19.dp).background(colors.error, CircleShape), contentAlignment = Alignment.Center) {
                    Text("!", color = colors.onError, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 12.sp)
                }
            }
            if (item.price > 0) Text(Format.priceShort(item.price), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LocalContentColor.current.copy(alpha = 0.88f))
            // The check circle has the full touch target; tapping it buys (or, in the trolley, puts the item back).
            Box(
                Modifier.size(52.dp).clickable(role = Role.Button, onClickLabel = if (done) "Zurück auf die Liste" else "Gekauft", onClick = onCheck),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(if (tick) Color(0xFF2E7D32) else Color.Transparent)
                        .border(2.dp, if (tick) Color(0xFF2E7D32) else content.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (tick) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Color.White) }
            }
        }
    }
}
