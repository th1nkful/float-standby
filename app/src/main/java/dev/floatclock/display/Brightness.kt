package dev.floatclock.display

import dev.floatclock.settings.ClockSettings
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/** Pure rules that turn settings and room light into a brightness for the clock's window. */
object Brightness {
    /** At or above this many lux the clock is at its maximum: roughly a lamp-lit bedroom. */
    private const val BRIGHT_ROOM_LUX = 150f

    /**
     * Converts a perceptual slider position to `WindowManager.LayoutParams.screenBrightness`, which
     * is close to linear in light output. 0 selects the lowest level the panel supports.
     */
    fun toWindow(level: Float): Float = level.coerceIn(0f, 1f).pow(2.2f)

    /** Room light on a 0..1 scale that follows how bright it looks, which is logarithmic. */
    fun roomLevel(lux: Float): Float =
        (ln(1f + lux.coerceAtLeast(0f)) / ln(1f + BRIGHT_ROOM_LUX)).coerceAtMost(1f)

    /** The slider position to display at. [lux] is null until the sensor first reports. */
    fun target(settings: ClockSettings, lux: Float?): Float {
        if (!settings.autoDim) return settings.brightness
        val low = minOf(settings.minBrightness, settings.maxBrightness)
        val high = maxOf(settings.minBrightness, settings.maxBrightness)
        // With no reading yet, start dark: too dim for a moment beats a flash in the night.
        return low + (high - low) * roomLevel(lux ?: 0f)
    }

    /** Whether a new reading differs enough from the last to act on; filters sensor flicker. */
    fun isNoticeable(previousLux: Float?, lux: Float): Boolean =
        previousLux == null || abs(roomLevel(lux) - roomLevel(previousLux)) >= 0.04f
}
