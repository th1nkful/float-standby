package dev.floatclock.settings

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.content.edit
import dev.floatclock.clock.ClockPalette

/** Brightness values are positions on a perceptual 0..1 scale, not backlight levels. */
data class ClockSettings(
    val use24Hour: Boolean,
    val intensity: Float = ClockPalette.DEFAULT_INTENSITY,
    val warmth: Float = 0f,
    val brightness: Float = 0.25f,
    val autoDim: Boolean = true,
    val minBrightness: Float = 0f,
    val maxBrightness: Float = 0.85f,
    val burnInProtection: Boolean = true,
    val breathing: Boolean = true,
    val motionToWake: Boolean = false,
    val restAfterMinutes: Int = 5,
)

/** Settings shared by the app and the screen saver, kept in SharedPreferences. */
class SettingsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("clock", Context.MODE_PRIVATE)

    fun load(): ClockSettings {
        val d = ClockSettings(use24Hour = DateFormat.is24HourFormat(context))
        return ClockSettings(
            use24Hour = prefs.getBoolean("use24Hour", d.use24Hour),
            intensity = prefs.getFloat("intensity", d.intensity),
            warmth = prefs.getFloat("warmth", d.warmth),
            brightness = prefs.getFloat("brightness", d.brightness),
            autoDim = prefs.getBoolean("autoDim", d.autoDim),
            minBrightness = prefs.getFloat("minBrightness", d.minBrightness),
            // 0.5 was the default up to 1.1.1, too dim by day, and got saved along with other changes.
            maxBrightness = prefs.getFloat("maxBrightness", d.maxBrightness).let { if (it == 0.5f) d.maxBrightness else it },
            burnInProtection = prefs.getBoolean("burnInProtection", d.burnInProtection),
            breathing = prefs.getBoolean("breathing", d.breathing),
            motionToWake = prefs.getBoolean("motionToWake", d.motionToWake),
            restAfterMinutes = prefs.getInt("restAfterMinutes", d.restAfterMinutes),
        )
    }

    fun save(settings: ClockSettings) = prefs.edit {
        // Until the user picks a format, keep following the system's.
        if (prefs.contains("use24Hour") || settings.use24Hour != DateFormat.is24HourFormat(context)) {
            putBoolean("use24Hour", settings.use24Hour)
        }
        putFloat("intensity", settings.intensity)
        putFloat("warmth", settings.warmth)
        putFloat("brightness", settings.brightness)
        putBoolean("autoDim", settings.autoDim)
        putFloat("minBrightness", settings.minBrightness)
        putFloat("maxBrightness", settings.maxBrightness)
        putBoolean("burnInProtection", settings.burnInProtection)
        putBoolean("breathing", settings.breathing)
        putBoolean("motionToWake", settings.motionToWake)
        putInt("restAfterMinutes", settings.restAfterMinutes)
    }

    @Composable
    fun observe(): State<ClockSettings> {
        val state = remember { mutableStateOf(load()) }
        DisposableEffect(Unit) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.value = load() }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return state
    }
}
