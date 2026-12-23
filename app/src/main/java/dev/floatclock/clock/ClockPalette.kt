package dev.floatclock.clock

import androidx.compose.ui.graphics.Color

/**
 * Every colour on the face. The defaults are sampled from StandBy in Night Mode: digits #9A0000,
 * overlaps #D60000, and smoky discs that redden where a digit sits behind them.
 */
data class ClockPalette(
    val digit: Color,
    val overlap: Color,
    val glass: Color,
    val glassOverDigit: Color,
) {
    companion object {
        const val DEFAULT_INTENSITY = 154f / 255f
        const val MIN_INTENSITY = 0.08f

        /**
         * @param intensity red level of the digits, 0..1. This is how brightly pixels are drawn and
         * is separate from the screen's own brightness.
         * @param warmth 0 is the pure red of Night Mode; 1 leans towards ember orange.
         */
        fun of(intensity: Float = DEFAULT_INTENSITY, warmth: Float = 0f): ClockPalette {
            val level = intensity.coerceIn(MIN_INTENSITY, 1f)
            val scale = level / DEFAULT_INTENSITY
            fun tint(r: Int, g: Int, b: Int) = Color(
                red = (r / 255f * scale).coerceAtMost(1f),
                green = ((g + r * 0.28f * warmth) / 255f * scale).coerceAtMost(1f),
                blue = (b / 255f * scale).coerceAtMost(1f),
            )
            // Above this level a pure red overlap would clip and vanish into the digits, so the
            // remaining headroom is made up with a little green and blue.
            val overlap = tint(214, 0, 0)
            val clipped = (214f / 255f * scale - 1f).coerceAtLeast(0f)
            return ClockPalette(
                digit = tint(154, 0, 0),
                overlap = overlap.copy(
                    green = (overlap.green + clipped * 0.9f).coerceAtMost(1f),
                    blue = (overlap.blue + clipped * 0.8f).coerceAtMost(1f),
                ),
                glass = tint(60, 37, 34),
                glassOverDigit = tint(157, 13, 10),
            )
        }
    }
}
