package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    missing: Boolean = false,
    chosen: Boolean = false,
    enabled: Boolean = true,
    large: Boolean = false,
    clickLabel: String? = null,
    onLong: (() -> Unit)? = null,
    onDouble: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        modifier,
        color = aisleColor(category),
        contentColor = aisleOn(category),
        shape = RoundedCornerShape(24.dp),
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        // With onDouble a single tap does nothing (a stray touch while scrolling must not buy the item);
        // screen readers still activate it with their own double tap through the custom click action.
        Box(
            Modifier.combinedClickable(enabled = enabled, onClickLabel = clickLabel, onLongClick = onLong, onDoubleClick = onDouble, onClick = onClick)
                .then(if (onDouble != null) Modifier.semantics { onClick(clickLabel) { onDouble(); true } } else Modifier)
                .fillMaxWidth(),
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = if (large) 162.dp else 148.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(Modifier.alpha(if (missing) 0.4f else 1f)) { ItemImage(name, catalogKey, if (large) 87.dp else 58.dp) }
                Column(Modifier.padding(top = 6.dp)) {
                    // Three lines below the picture at most, so that all cards stay equally tall: a name that
                    // wraps leaves one line for the info, a short one leaves two.
                    var nameLines by remember(name) { mutableIntStateOf(1) }
                    Text(
                        name, style = tileName, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, onTextLayout = { nameLines = it.lineCount },
                    )
                    if (missing) {
                        Text("nicht gefunden", fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                    val infoLines = 3 - nameLines - if (missing) 1 else 0
                    if (info.isNotEmpty() && infoLines > 0) {
                        Text(info, fontSize = 12.sp, lineHeight = 14.sp, color = LocalContentColor.current.copy(alpha = 0.72f), maxLines = infoLines, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (urgent) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp).background(MaterialTheme.colorScheme.error, CircleShape)
                        .semantics { contentDescription = "dringend" },
                    contentAlignment = Alignment.Center,
                ) { Text("!", color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 12.sp) }
            }
        }
    }
}
