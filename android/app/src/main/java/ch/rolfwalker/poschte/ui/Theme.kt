package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The rounded face for the name, headings and buttons; running text stays in the system font. */
@OptIn(ExperimentalTextApi::class)
val rounded = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.fredoka, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

private val typography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontFamily = rounded),
        headlineMedium = headlineMedium.copy(fontFamily = rounded),
        headlineSmall = headlineSmall.copy(fontFamily = rounded),
        titleLarge = titleLarge.copy(fontFamily = rounded),
        titleMedium = titleMedium.copy(fontFamily = rounded),
        labelLarge = labelLarge.copy(fontFamily = rounded, fontSize = 15.sp),
    )
}

/** Brand palette from the mockups: aubergine, carrot, leaf green and lemon on pale mint. */
object Brand {
    val aubergine = Color(0xFF2E1A47)
    val carrot = Color(0xFFF4701B)
    val leaf = Color(0xFF1F7A50)
    val lemon = Color(0xFFFFD84D)
    val mint = Color(0xFFE6F5E9)
    /** The header on every screen, the same colour as the app icon. */
    val night = Color(0xFF3A2A45)
}

internal val light = lightColorScheme(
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
    background = Color(0xFFFFF9EF),
    surface = Color(0xFFFFF9EF),
    onSurface = Brand.aubergine,
    onSurfaceVariant = Color(0xFF6B6478),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF8F1E6),
    surfaceContainerHighest = Color(0xFFF1E9F5),
    outline = Color(0xFF8E7FA6),
    outlineVariant = Color(0xFFD3CCDC),
)

internal val dark = darkColorScheme(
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
        typography = typography,
        content = content,
    )
}
