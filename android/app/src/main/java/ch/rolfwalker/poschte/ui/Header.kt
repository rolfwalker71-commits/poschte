package ch.rolfwalker.poschte.ui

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

/** The tone of an aisle: the three container colours of the scheme in turn, so the tiles follow the wallpaper. */
@Composable
fun aisleColor(category: String): Color = MaterialTheme.colorScheme.let {
    when (Aisle.all.indexOfFirst { a -> a.category == category }.let { i -> if (i < 0) -1 else i % 3 }) {
        0 -> it.primaryContainer
        1 -> it.secondaryContainer
        2 -> it.tertiaryContainer
        else -> it.surfaceContainerHighest
    }
}

/** The text colour that belongs on [aisleColor]. */
@Composable
fun aisleOn(category: String): Color = MaterialTheme.colorScheme.let {
    when (Aisle.all.indexOfFirst { a -> a.category == category }.let { i -> if (i < 0) -1 else i % 3 }) {
        0 -> it.onPrimaryContainer
        1 -> it.onSecondaryContainer
        2 -> it.onTertiaryContainer
        else -> it.onSurface
    }
}

/** For the content under a [Header], which already keeps clear of the status bar. */
@Composable
fun Modifier.belowHeader(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))

/** Logo and name, then a large title, straight on the page: the same on every screen. */
@Composable
fun Header(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    onTitle: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    beside: @Composable RowScope.() -> Unit = {},
    below: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, contentColor = colors.onBackground) {
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                    Spacer(Modifier.size(4.dp))
                }
                Image(painterResource(R.drawable.logo), null, Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
                Text(
                    buildAnnotatedString {
                        append("Poschte")
                        withStyle(SpanStyle(color = colors.primary)) { append("!") }
                    },
                    Modifier.padding(start = 10.dp), fontSize = 21.sp, fontFamily = rounded,
                )
                Spacer(Modifier.weight(1f))
                trailing()
            }
            if (title != null) {
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        title,
                        Modifier.weight(1f).then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier),
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    beside()
                }
            }
            below?.invoke()
        }
    }
}

/** A face never stands alone: the name is always written next to it. */
@Composable
fun PersonPill(name: String, avatar: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.padding(start = 3.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Avatar(name, avatar, 26.dp)
            Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A chip that gets the tonal container colour when chosen. */
@Composable
fun BrandChip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(12.dp),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    )
}
