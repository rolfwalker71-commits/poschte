package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Brand palette from the mockups: aubergine, carrot, leaf green and lemon on pale mint. */
object Brand {
    val aubergine = Color(0xFF2E1A47)
    val carrot = Color(0xFFF4701B)
    val leaf = Color(0xFF1F7A50)
    val lemon = Color(0xFFFFD84D)
    val mint = Color(0xFFE6F5E9)
}

private val light = lightColorScheme(
    primary = Brand.aubergine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8DEF3),
    onPrimaryContainer = Brand.aubergine,
    secondary = Brand.leaf,
    secondaryContainer = Brand.mint,
    onSecondaryContainer = Color(0xFF0C3B26),
    tertiary = Brand.carrot,
    onTertiary = Color.White,
    tertiaryContainer = Brand.lemon,
    onTertiaryContainer = Brand.aubergine,
    background = Color(0xFFF5F9F4),
    surface = Color(0xFFF5F9F4),
    onSurface = Brand.aubergine,
    onSurfaceVariant = Color(0xFF6B6478),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF3EE),
    surfaceContainerHighest = Color(0xFFE7EEE8),
    outline = Color(0xFF8E7FA6),
    outlineVariant = Color(0xFFD3CCDC),
)

private val dark = darkColorScheme(
    primary = Color(0xFFD3BCF2),
    onPrimary = Brand.aubergine,
    primaryContainer = Color(0xFF473060),
    onPrimaryContainer = Color(0xFFEEDCFF),
    secondary = Color(0xFF7FD1A6),
    secondaryContainer = Color(0xFF1C3D2C),
    onSecondaryContainer = Color(0xFFCDF0DB),
    tertiary = Brand.carrot,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF5A4A0E),
    onTertiaryContainer = Color(0xFFFFEFB0),
    background = Color(0xFF17101F),
    surface = Color(0xFF17101F),
    onSurface = Color(0xFFF3EEF8),
    onSurfaceVariant = Color(0xFFC9BEDA),
    surfaceContainerLowest = Color(0xFF100A17),
    surfaceContainerLow = Color(0xFF261B33),
    surfaceContainer = Color(0xFF261B33),
    surfaceContainerHigh = Color(0xFF30233F),
    surfaceContainerHighest = Color(0xFF3A2C4B),
    outline = Color(0xFF8E7FA6),
    outlineVariant = Color(0xFF45365A),
)

@Composable
fun PoschteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
        content = content,
    )
}
