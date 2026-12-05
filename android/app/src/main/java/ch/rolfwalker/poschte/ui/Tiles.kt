package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** An item as a tile in the colour of its aisle, the picture on a white plate. */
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
    clickLabel: String? = null,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        modifier,
        color = aisleColor(category),
        shape = RoundedCornerShape(18.dp),
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else null,
    ) {
        Box(
            Modifier.combinedClickable(enabled = enabled, onClickLabel = clickLabel, onLongClick = onLong, onClick = onClick)
                .fillMaxWidth().heightIn(min = 104.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.background(Color.White, RoundedCornerShape(18.dp)).padding(3.dp).alpha(if (missing) 0.4f else 1f)) {
                    ItemImage(name, catalogKey, 52.dp)
                }
                Text(
                    name, Modifier.padding(top = 4.dp), style = tileName, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (missing) {
                    Text("nicht gefunden", fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                if (info.isNotEmpty()) {
                    Text(
                        info, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (urgent) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp).size(19.dp).background(Color(0xFFD9362A), CircleShape)
                        .semantics { contentDescription = "dringend" },
                    contentAlignment = Alignment.Center,
                ) { Text("!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 12.sp) }
            }
        }
    }
}
