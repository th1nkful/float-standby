package dev.floatclock.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** The button that opens the settings: small and dim, but with room around it for a sleepy finger. */
@Composable
fun SettingsCog(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .size(64.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Settings" }
            .padding(20.dp),
    ) {
        val r = size.minDimension / 2
        val tooth = Size(r * 0.42f, r * 0.5f)
        repeat(8) { i ->
            rotate(i * 45f) {
                drawRoundRect(Quiet, Offset(center.x - tooth.width / 2, center.y - r), tooth, CornerRadius(r * 0.1f))
            }
        }
        drawCircle(Quiet, r * 0.54f, style = Stroke(r * 0.38f))
    }
}
