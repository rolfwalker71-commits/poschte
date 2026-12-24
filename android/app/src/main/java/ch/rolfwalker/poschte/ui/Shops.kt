package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A shop an item is meant to be bought at: its name and a small mark of its own in the brand colour. */
class ShopBrand(val name: String, val label: String, val color: Color, val round: Boolean = false, val ring: Color? = null)

object Shops {
    val all = listOf(
        ShopBrand("Migros", "M", Color(0xFFFF6600)),
        ShopBrand("Coop", "coop", Color(0xFFE3000F)),
        ShopBrand("Aldi", "ALDI", Color(0xFF00005F)),
        ShopBrand("Lidl", "Lidl", Color(0xFF0050AA), round = true, ring = Color(0xFFFFF000)),
        ShopBrand("Denner", "D", Color(0xFFE30613)),
        ShopBrand("Volg", "V", Color(0xFF00843D)),
        ShopBrand("Landi", "L", Color(0xFF00A650)),
    )

    fun of(name: String): ShopBrand? = all.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
}

/** The mark of a shop; a shop of one's own that has no mark shows its first letter. */
@Composable
fun ShopMark(name: String, modifier: Modifier = Modifier, size: Int = 24) {
    val brand = Shops.of(name) ?: ShopBrand(name, name.trim().take(1).uppercase(), Color(0xFF5E5E5E))
    val text = if (brand.label.length > 2) (size * 0.36f).sp else (size * 0.54f).sp
    Surface(
        modifier.size(size.dp).semantics { contentDescription = name },
        shape = if (brand.round) CircleShape else RoundedCornerShape((size * 0.28f).dp),
        color = brand.color, contentColor = Color.White,
        border = brand.ring?.let { BorderStroke(2.dp, it) },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(brand.label, fontSize = text, lineHeight = text, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}
