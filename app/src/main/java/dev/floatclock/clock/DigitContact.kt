package dev.floatclock.clock

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * How much closer than [FaceMetrics.OVERLAP] two neighbours must stand for their shapes, and not
 * just their boxes, to overlap by [FaceMetrics.MIN_CONTACT]. Usually nothing; but a 7 is hollow
 * under its arm where a 0 bulges, and some tilts lean neighbours apart. [drop] is how much lower
 * the right one stands.
 */
internal fun tuck(left: Int?, leftTilt: Float, right: Int?, rightTilt: Float, drop: Float = 0f): Float {
    if (left == null || right == null) return 0f
    val a = DigitGlyphs[left]
    val b = DigitGlyphs[right]
    val edgeA = edge(a, leftTilt, 0f, rightSide = true)
    val edgeB = edge(b, rightTilt, drop, rightSide = false)
    val spacing = (a.width + b.width) / 2 - FaceMetrics.OVERLAP
    var contact = Float.NEGATIVE_INFINITY
    for (row in edgeA.indices) contact = max(contact, edgeA[row] - edgeB[row] - spacing)
    return max(0f, FaceMetrics.MIN_CONTACT - contact)
}

/** The outermost x of a tilted digit on each of a stack of rows, relative to its middle. */
private fun edge(glyph: Glyph, tilt: Float, drop: Float, rightSide: Boolean): FloatArray {
    val outside = if (rightSide) Float.NEGATIVE_INFINITY else Float.POSITIVE_INFINITY
    val rows = FloatArray(ROWS) { outside }
    val c = cos(tilt * PI / 180).toFloat()
    val s = sin(tilt * PI / 180).toFloat()
    val points = glyph.outline
    var lastX = 0f
    var lastRow = 0f
    for (i in 0 until points.size / 2) {
        val px = points[2 * i] - glyph.width / 2
        val py = points[2 * i + 1] - FaceMetrics.DIGIT_HEIGHT / 2
        val x = px * c - py * s
        val row = (px * s + py * c + drop + FaceMetrics.DIGIT_HEIGHT / 2) / ROW_HEIGHT + MARGIN_ROWS
        if (i > 0) {
            // Every row between this point and the last one.
            var r = kotlin.math.ceil(min(row, lastRow)).toInt()
            while (r <= max(row, lastRow)) {
                val at = if (row == lastRow) x else lastX + (x - lastX) * (r - lastRow) / (row - lastRow)
                if (r in rows.indices) rows[r] = if (rightSide) max(rows[r], at) else min(rows[r], at)
                r++
            }
        }
        lastX = x
        lastRow = row
    }
    return rows
}

private const val ROW_HEIGHT = 10f
private const val MARGIN_ROWS = 6
private const val ROWS = 100 + 2 * MARGIN_ROWS + 1
