package dev.floatclock.clock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val TRANSITION_MILLIS = 1100

/** The sway is so slow that 15 or so frames a second look smooth, for a fraction of the work. */
private const val BREATH_FRAME_MILLIS = 50L

/**
 * The clock face. When [face] changes, digits that differ shrink away while their replacements
 * swell in, and everything eases into its new pose.
 *
 * @param drift how far the layout may wander from the centre, 0 to keep it still.
 * @param breathing whether the digits sway gently in between. If not, nothing is redrawn then.
 */
@Composable
fun FloatClock(
    face: Face,
    palette: ClockPalette,
    modifier: Modifier = Modifier,
    drift: Float = 1f,
    breathing: Boolean = false,
) {
    var from by remember { mutableStateOf(face) }
    var to by remember { mutableStateOf(face) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(face) {
        if (face != to) {
            from = to
            to = face
            progress.snapTo(0f)
            progress.animateTo(1f, tween(TRANSITION_MILLIS, easing = LinearEasing))
        }
    }

    // How deeply, so that the switch doesn't make the digits jump.
    val depth by animateFloatAsState(if (breathing) 1f else 0f, tween(2_000), label = "breath")
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(breathing) {
        val offset = seconds
        var start = -1L
        while (breathing) {
            withFrameNanos {
                if (start < 0) start = it
                seconds = offset + (it - start) / 1e9f
            }
            delay(BREATH_FRAME_MILLIS)
        }
    }

    val discLayers = listOf(rememberGraphicsLayer(), rememberGraphicsLayer())
    val label = face.digits.let { d -> "${d[0] ?: ""}${d[1]}:${d[2]}${d[3]}" }

    Canvas(modifier.semantics { contentDescription = label }) {
        drawFace(from, to, progress.value, palette, drift, Breath(seconds, depth), discLayers)
    }
}

/** A digit ready to draw: its outline in screen space and how opaque it is. */
private class PlacedDigit(val path: Path, val alpha: Float)

private fun DrawScope.drawFace(
    from: Face,
    to: Face,
    progress: Float,
    palette: ClockPalette,
    drift: Float,
    breath: Breath,
    discLayers: List<GraphicsLayer>,
) {
    val moved = FastOutSlowInEasing.transform(progress)
    val layout = layoutFace(from, to, moved, breath)

    val margin = size.width * 0.03f
    val unit = min(
        size.height * FaceMetrics.HEIGHT_FRACTION / FaceMetrics.DIGIT_HEIGHT,
        (size.width - 2 * margin) / layout.totalWidth,
    )
    val room = Offset(
        ((size.width - layout.totalWidth * unit) / 2 - margin).coerceIn(0f, 16.dp.toPx()),
        12.dp.toPx(),
    )
    val origin = Offset(
        center.x + room.x * drift * lerp(from.pose.driftX, to.pose.driftX, moved),
        center.y + room.y * drift * lerp(from.pose.driftY, to.pose.driftY, moved),
    )

    // Slots in order; a slot holds two digits only while one is replacing the other.
    val slots = List(4) { slot ->
        val tilt = lerp(from.pose.tilts[slot], to.pose.tilts[slot], moved) + breath.sway(slot)
        val center = Offset(
            origin.x + layout.slotCenters[slot] * unit,
            origin.y + breath.bob(slot) * unit,
        )
        fun place(digit: Int?, scale: Float, alpha: Float): PlacedDigit? =
            if (digit == null || alpha <= 0f) null
            else PlacedDigit(DigitGlyphs[digit].placed(center, unit * scale, tilt), alpha)

        if (from.digits[slot] == to.digits[slot]) {
            listOfNotNull(place(to.digits[slot], 1f, 1f))
        } else {
            val leaving = (progress / 0.5f).coerceIn(0f, 1f)
            val arriving = ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f)
            listOfNotNull(
                place(from.digits[slot], 1f - 0.35f * leaving * leaving, 1f - leaving),
                place(to.digits[slot], lerp(0.6f, 1f, easeOutBack(arriving)), (arriving * 2).coerceAtMost(1f)),
            )
        }
    }

    slots.flatten().forEach { drawPath(it.path, palette.digit, it.alpha) }
    for (slot in 0 until 3) {
        for (left in slots[slot]) for (right in slots[slot + 1]) {
            clipPath(left.path) { drawPath(right.path, palette.overlap, min(left.alpha, right.alpha)) }
        }
    }

    val colonDegrees = lerp(from.pose.colonTilt, to.pose.colonTilt, moved) + breath.sway(Breath.COLON)
    val colonTilt = colonDegrees * PI.toFloat() / 180f
    discLayers.forEachIndexed { index, layer ->
        // Positions of the discs relative to the colon's pivot, above the middle of the face.
        val arm = (if (index == 0) -FaceMetrics.DISC_OFFSET else FaceMetrics.DISC_OFFSET) + FaceMetrics.COLON_PIVOT
        val disc = Offset(
            origin.x + (layout.colonCenter - arm * sin(colonTilt)) * unit,
            origin.y + (arm * cos(colonTilt) - FaceMetrics.COLON_PIVOT) * unit,
        )
        drawGlassDisc(disc, FaceMetrics.DISC_RADIUS * unit, FaceMetrics.DISC_BLUR * unit, slots.flatten(), palette, layer)
    }
}

/**
 * Frosted glass: the digits behind the disc, blurred. As on iOS, the blur sees only what lies within
 * the disc's own bounds, mirrored at the edges, which gives those soft, even washes of colour. This
 * reproduces the discs in the reference capture to within 1 level in 255.
 */
private fun DrawScope.drawGlassDisc(
    center: Offset,
    radius: Float,
    sigma: Float,
    digits: List<PlacedDigit>,
    palette: ClockPalette,
    layer: GraphicsLayer,
) {
    val side = ceil(radius * 2).toInt()
    val corner = center - Offset(side / 2f, side / 2f)
    val blurRadius = (sigma - 0.5f) / 0.57735f // the inverse of Android's radius-to-sigma rule
    layer.renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Mirror)
    layer.record(size = IntSize(side, side)) {
        drawRect(palette.glass)
        translate(-corner.x, -corner.y) {
            digits.forEach { drawPath(it.path, palette.glassOverDigit, it.alpha) }
        }
    }
    val circle = Path().apply { addOval(Rect(center, radius)) }
    clipPath(circle) {
        // Opaque base, so that the digits can never show through unblurred.
        drawRect(palette.glass, corner, Size(side.toFloat(), side.toFloat()))
        translate(corner.x, corner.y) { drawLayer(layer) }
    }
}

/** This glyph scaled by [scale], turned by [tilt] degrees about its middle, and moved to [center]. */
private fun Glyph.placed(center: Offset, scale: Float, tilt: Float): Path {
    val matrix = Matrix().apply {
        translate(center.x, center.y)
        rotateZ(tilt)
        scale(scale, scale)
        translate(-width / 2, -FaceMetrics.DIGIT_HEIGHT / 2)
    }
    return Path().also { it.fillType = path.fillType; it.addPath(path); it.transform(matrix) }
}

/** Settles with a slight overshoot. */
private fun easeOutBack(t: Float): Float {
    val s = 1.2f
    val u = t - 1
    return 1 + (s + 1) * u * u * u + s * u * u
}

// Previews at the Pixel 8a's landscape size. The first two reproduce known captures.

private const val PIXEL_8A = "spec:width=915dp,height=412dp,dpi=420"

@Preview(device = PIXEL_8A)
@Composable
private fun Reference451() = PreviewFace(listOf(null, 4, 5, 1), Pose(listOf(0f, 2f, 3f, -4f), -5f))

@Preview(device = PIXEL_8A)
@Composable
private fun Reference1230() = PreviewFace(listOf(1, 2, 3, 0), Pose(listOf(-5f, 1f, 4f, 2f), -3f))

@Preview(device = PIXEL_8A)
@Composable
private fun Widest() = PreviewFace(listOf(2, 0, 0, 4), Pose(listOf(3f, -2f, 1f, -5f), 2f))

@Composable
internal fun PreviewFace(digits: List<Int?>, pose: Pose, palette: ClockPalette = ClockPalette.of()) {
    FloatClock(Face(digits, pose), palette, Modifier.fillMaxSize().background(Color.Black))
}
