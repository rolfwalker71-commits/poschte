package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * An item as a tile in the tone of its aisle. The picture is cut free and sits straight on the colour;
 * a [large] tile (the cards on the list) shows it half as large again and is taller for it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemTile(
    name: String,
    category: String,
    catalogKey: String,
    modifier: Modifier = Modifier,
    info: String = "",
    urgent: Boolean = false,
    shop: String = "",
    missing: Boolean = false,
    chosen: Boolean = false,
    enabled: Boolean = true,
    large: Boolean = false,
    compact: Boolean = false,
    clickLabel: String? = null,
    onLong: (() -> Unit)? = null,
    onDouble: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        modifier,
        color = aisleColor(category),
        contentColor = aisleOn(category),
        shape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        // With onDouble a single tap does nothing (a stray touch while scrolling must not buy the item);
        // screen readers still activate it with their own double tap through the custom click action.
        Box(
            Modifier.combinedClickable(enabled = enabled, onClickLabel = clickLabel, onLongClick = onLong, onDoubleClick = onDouble, onClick = onClick)
                .then(if (onDouble != null) Modifier.semantics { onClick(clickLabel) { onDouble(); true } } else Modifier)
                .fillMaxWidth(),
        ) {
            // The cards of the list ("tight") have a fixed height: the picture, then room for exactly the name
            // and the info lines, which is reserved whether or not they are used, so that all cards stay equally tall.
            val tight = large && !compact
            val textRoom = with(LocalDensity.current) { 44.sp.toDp() }
            Column(
                Modifier.fillMaxWidth()
                    .then(if (tight) Modifier else Modifier.heightIn(min = if (compact) 118.dp else 148.dp))
                    .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (tight) 8.dp else if (compact) 8.dp else 10.dp),
                verticalArrangement = if (tight) Arrangement.Top else Arrangement.SpaceBetween,
            ) {
                if (tight) {
                    // The picture is drawn larger than its slot: cut-free pictures carry a margin of their own.
                    Box(Modifier.size(80.dp).alpha(if (missing) 0.4f else 1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.requiredSize(90.dp)) { ItemImage(name, catalogKey, 90.dp) }
                    }
                } else {
                    Box(Modifier.alpha(if (missing) 0.4f else 1f)) { ItemImage(name, catalogKey, if (compact) 52.dp else 58.dp) }
                }
                Column(Modifier.padding(top = if (tight) 2.dp else 6.dp).then(if (tight) Modifier.height(textRoom) else Modifier)) {
                    // Three lines below the picture at most, so that all cards stay equally tall: a name that
                    // wraps leaves one line for the info, a short one leaves two.
                    var nameLines by remember(name) { mutableIntStateOf(1) }
                    Text(
                        name, style = tileName, fontWeight = FontWeight.Medium, fontSize = if (compact) 12.sp else 14.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, onTextLayout = { nameLines = it.lineCount },
                    )
                    if (missing) {
                        Text("nicht gefunden", fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                    val infoLines = 3 - nameLines - if (missing) 1 else 0
                    if (info.isNotEmpty() && infoLines > 0) {
                        Text(info, fontSize = if (compact) 10.sp else 12.sp, lineHeight = if (compact) 12.sp else 14.sp, color = LocalContentColor.current.copy(alpha = 0.72f), maxLines = infoLines, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (urgent) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(6.dp).size(if (compact) 16.dp else 20.dp).background(MaterialTheme.colorScheme.error, CircleShape)
                        .semantics { contentDescription = "dringend" },
                    contentAlignment = Alignment.Center,
                ) { Text("!", color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 12.sp) }
            }
            if (shop.isNotEmpty()) ShopMark(shop, Modifier.align(Alignment.TopEnd).padding(if (compact) 5.dp else 8.dp), if (compact) 18 else 24)
        }
    }
}
