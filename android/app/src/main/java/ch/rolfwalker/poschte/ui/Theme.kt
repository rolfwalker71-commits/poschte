package ch.rolfwalker.poschte.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The rounded face for the name, headings and buttons; running text stays in the system font. */
val rounded = FontFamily(Font(R.font.varela_round))

/** Varela Round has one weight only; without this Android would smear it into a fake bold. */
private fun TextStyle.inRounded() = copy(fontFamily = rounded, fontSynthesis = FontSynthesis.None)

private val typography = Typography().run {
    copy(
        headlineLarge = headlineLarge.inRounded(),
        headlineMedium = headlineMedium.inRounded(),
        headlineSmall = headlineSmall.inRounded(),
        titleLarge = titleLarge.inRounded(),
        titleMedium = titleMedium.inRounded(),
        labelLarge = labelLarge.inRounded().copy(fontSize = 15.sp),
    )
}

/** Fallback palette "bright and petrol" (Android 11 and widgets): white pages, petrol carries the actions. No orange: too close to Migros. */
object Brand {
    val petrol = Color(0xFF0E7C7B)
    /** Background of the app icon. */
    val deep = Color(0xFF0F5F63)
    val mint = Color(0xFF8FD9C4)
    val leaf = Color(0xFF1F7A50)
}

private val ink = Color(0xFF10302F)

internal val light = lightColorScheme(
    primary = Brand.petrol,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBE8),
    onPrimaryContainer = Color(0xFF08403F),
    secondary = Brand.petrol,
    secondaryContainer = Color(0xFFDDF0EC),
    onSecondaryContainer = Color(0xFF08403F),
    tertiary = Brand.petrol,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEBE8),
    onTertiaryContainer = Color(0xFF08403F),
    background = Color(0xFFF4F8F7),
    onBackground = ink,
    surface = Color(0xFFF4F8F7),
    onSurface = ink,
    onSurfaceVariant = Color(0xFF53706E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEAF2F1),
    surfaceContainerHighest = Color(0xFFE2EDEB),
    outline = Color(0xFF6F8F8C),
    outlineVariant = Color(0xFFC6D9D6),
)

internal val dark = darkColorScheme(
    primary = Color(0xFF7FD8CF),
    onPrimary = Color(0xFF00322F),
    primaryContainer = Color(0xFF14504E),
    onPrimaryContainer = Color(0xFFC6F2EC),
    secondary = Color(0xFF7FD8CF),
    secondaryContainer = Color(0xFF14504E),
    onSecondaryContainer = Color(0xFFC6F2EC),
    tertiary = Color(0xFF7FD8CF),
    onTertiary = Color(0xFF00322F),
    tertiaryContainer = Color(0xFF14504E),
    onTertiaryContainer = Color(0xFFC6F2EC),
    background = Color(0xFF0C1716),
    onBackground = Color(0xFFE7F2F0),
    surface = Color(0xFF0C1716),
    onSurface = Color(0xFFE7F2F0),
    onSurfaceVariant = Color(0xFFA9C4C1),
    surfaceContainerLowest = Color(0xFF07100F),
    surfaceContainerLow = Color(0xFF162726),
    surfaceContainer = Color(0xFF162726),
    surfaceContainerHigh = Color(0xFF1D3231),
    surfaceContainerHighest = Color(0xFF243D3B),
    outline = Color(0xFF7A9A97),
    outlineVariant = Color(0xFF2E4A48),
)

@Composable
fun PoschteTheme(content: @Composable () -> Unit) {
    val night = isSystemInDarkTheme()
    val context = LocalContext.current
    // Material You: Android 12 and up colour the app from the wallpaper; older ones get the petrol palette.
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (night) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        night -> dark
        else -> light
    }
    MaterialTheme(
        colorScheme = scheme,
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
