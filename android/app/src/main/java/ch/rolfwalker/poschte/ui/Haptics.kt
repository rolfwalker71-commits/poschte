package ch.rolfwalker.poschte.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import ch.rolfwalker.poschte.core.ViewMode

/** The chosen list view, with the old boolean "kacheln" as fallback for installations from before the three-way choice. */
fun viewMode(prefs: android.content.SharedPreferences): ViewMode =
    ViewMode.resolve(
        prefs.getString("ansicht", null),
        if (prefs.contains("kacheln")) prefs.getBoolean("kacheln", true) else null,
    )

/** True if the system animations are switched off (reduced motion): then nothing is animated. */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Haptic feedback that follows the one central switch "Vibration" in the settings (default on). */
class Haptics(private val prefs: android.content.SharedPreferences, private val feedback: androidx.compose.ui.hapticfeedback.HapticFeedback) {
    fun tick() { if (prefs.getBoolean("vibration", true)) feedback.performHapticFeedback(HapticFeedbackType.Confirm) }
    fun tap() { if (prefs.getBoolean("vibration", true)) feedback.performHapticFeedback(HapticFeedbackType.ContextClick) }
}

@Composable
fun rememberHaptics(): Haptics {
    val context = LocalContext.current
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { Haptics(context.getSharedPreferences("settings", Context.MODE_PRIVATE), feedback) }
}
