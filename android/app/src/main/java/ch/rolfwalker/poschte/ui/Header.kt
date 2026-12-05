package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Aisle

/** The colour of a category in the current theme. */
@Composable
fun aisleColor(category: String): Color = Aisle.of(category).let { Color(if (isSystemInDarkTheme()) it.dark else it.light) }

/** For the content under a [Header], which already keeps clear of the status bar. */
@Composable
fun Modifier.belowHeader(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))

/** Logo and name on aubergine with the market stall awning below: the same on every screen. */
@Composable
fun Header(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    onTitle: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    beside: @Composable RowScope.() -> Unit = {},
    below: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().background(Brand.night)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück", tint = Color.White) }
                    Spacer(Modifier.size(4.dp))
                }
                Image(
                    painterResource(R.drawable.logo), null,
                    Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).border(2.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(11.dp)),
                )
                Text(
                    buildAnnotatedString {
                        append("Poschte")
                        withStyle(SpanStyle(color = Brand.carrot)) { append("!") }
                    },
                    Modifier.padding(start = 10.dp), color = Color.White, fontSize = 26.sp,
                    fontFamily = rounded, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                trailing()
            }
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        title,
                        Modifier.weight(1f).then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier),
                        color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    beside()
                }
            }
            below?.invoke()
        }
        Awning()
    }
}

@Composable
private fun Awning() {
    Canvas(Modifier.fillMaxWidth().height(14.dp).clipToBounds()) {
        val radius = size.height
        var x = radius
        var orange = true
        while (x - radius < size.width) {
            drawCircle(if (orange) Brand.carrot else Brand.lemon, radius, Offset(x, 0f))
            x += radius * 2
            orange = !orange
        }
    }
}

/** A face never stands alone: the name is always written next to it. */
@Composable
fun PersonPill(name: String, avatar: String) {
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f), contentColor = Color.White) {
        Row(
            Modifier.padding(start = 3.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Avatar(name, avatar, 26.dp)
            Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A chip that turns carrot orange when chosen. */
@Composable
fun BrandChip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(50),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            selectedContainerColor = Brand.carrot,
            selectedLabelColor = Color.White,
        ),
    )
}
