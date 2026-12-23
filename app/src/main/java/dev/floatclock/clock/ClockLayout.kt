package dev.floatclock.clock

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Geometry of the face, in glyph units (1000 = digit height). All values were measured from
 * captures of the original and agree across them to within a few units.
 */
object FaceMetrics {
    const val DIGIT_HEIGHT = 1000f

    /** Neighbouring digits overlap by this much, measured between their upright boxes. */
    const val OVERLAP = 102f

    /** Gap between the last hour digit and the first minute digit. */
    const val COLON_GAP = 45f

    const val DISC_RADIUS = 123f

    /** Distance of each disc centre from the vertical middle of the digits. */
    const val DISC_OFFSET = 230.5f

    /** The colon turns about a point this far above its middle. */
    const val COLON_PIVOT = 150f

    /** Blur radius (sigma) of the frosted glass discs. */
    const val DISC_BLUR = 95f

    /** Digit height as a fraction of the screen height. */
    const val HEIGHT_FRACTION = 0.69f

    const val MAX_TILT = 5
}

/** Tilts, in degrees clockwise, of the four digit slots and of the colon; plus the burn-in drift. */
data class Pose(
    val tilts: List<Float>,
    val colonTilt: Float,
    val driftX: Float = 0f,
    val driftY: Float = 0f,
) {
    companion object {
        /**
         * The pose for a given minute. Tilts are whole degrees from 1 to 5 either way, as in the
         * original. Drift is -1..1 on each axis and walks a path that takes hours to repeat, so
         * no edge of the face rests on the same pixels all night.
         */
        fun forMinute(epochMinute: Long): Pose {
            val random = Random(epochMinute)
            fun tilt(): Float {
                val degrees = random.nextInt(1, FaceMetrics.MAX_TILT + 1)
                return (if (random.nextBoolean()) degrees else -degrees).toFloat()
            }
            return Pose(
                tilts = List(4) { tilt() },
                colonTilt = tilt(),
                driftX = sin(2 * PI * (epochMinute % 37) / 37).toFloat(),
                driftY = cos(2 * PI * (epochMinute % 23) / 23).toFloat(),
            )
        }
    }
}

/** What the face shows: four slots (tens of hours may be empty) in a given pose. */
data class Face(val digits: List<Int?>, val pose: Pose) {
    init {
        require(digits.size == 4 && pose.tilts.size == 4)
    }

    companion object {
        fun of(hour: Int, minute: Int, use24Hour: Boolean, pose: Pose): Face {
            val shown = if (use24Hour) hour else (hour + 11) % 12 + 1
            val tens = (shown / 10).takeIf { it != 0 || use24Hour }
            return Face(listOf(tens, shown % 10, minute / 10, minute % 10), pose)
        }
    }
}

/** Horizontal placement, in glyph units with 0 at the centre of the face. */
class FaceLayout(val slotCenters: FloatArray, val colonCenter: Float, val totalWidth: Float)

/** Lays out the face [progress] (0..1) of the way from [from] to [to]. */
fun layoutFace(from: Face, to: Face, progress: Float): FaceLayout {
    // An advance is a digit's width less one overlap, so an empty slot takes no room at all.
    fun advance(digit: Int?) = digit?.let { DigitGlyphs[it].width - FaceMetrics.OVERLAP } ?: 0f
    val advances = FloatArray(4) { lerp(advance(from.digits[it]), advance(to.digits[it]), progress) }
    val colonExtra = FaceMetrics.COLON_GAP + FaceMetrics.OVERLAP
    val total = advances.sum() + colonExtra + FaceMetrics.OVERLAP

    val centers = FloatArray(4)
    var x = -total / 2
    var colon = 0f
    for (slot in 0 until 4) {
        if (slot == 2) {
            // x is where the minutes would overlap the hours; the visible gap starts one overlap on.
            colon = x + FaceMetrics.OVERLAP + FaceMetrics.COLON_GAP / 2
            x += colonExtra
        }
        centers[slot] = x + (advances[slot] + FaceMetrics.OVERLAP) / 2
        x += advances[slot]
    }
    return FaceLayout(centers, colon, total)
}

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
