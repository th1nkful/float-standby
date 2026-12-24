package dev.floatclock.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.floatclock.clock.ClockPalette

// Red on black throughout, so that opening the settings at night doesn't cost you your night vision.
private val Ink = Color(0xFFD03A30)
internal val Quiet = Color(0xFF8A2A24)
private val Track = Color(0xFF331110)
private val Panel = Color(0xFF0E0404)

@Composable
fun SettingsPanel(
    settings: ClockSettings,
    onChange: (ClockSettings) -> Unit,
    actions: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
    tips: List<String> = emptyList(),
) {
    Column(
        modifier
            .fillMaxHeight()
            .width(372.dp)
            .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
            .background(Panel)
            // Being scrollable also keeps touches here from reaching the clock, where a tap closes this.
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // First, so that nobody has to go looking for them.
        actions.forEach { (label, action) ->
            Label(
                label,
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Track)
                    .clickable(role = Role.Button, onClick = action)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            )
        }
        tips.forEach { Detail(it) }
        if (actions.isNotEmpty()) Spacer(Modifier.height(10.dp))

        Choice("Time", listOf("12-hour", "24-hour"), if (settings.use24Hour) 1 else 0) {
            onChange(settings.copy(use24Hour = it == 1))
        }

        Heading("Clock colour")
        Slider("Red intensity", settings.intensity, { onChange(settings.copy(intensity = it)) }, min = ClockPalette.MIN_INTENSITY)
        Slider("Warmth", settings.warmth, { onChange(settings.copy(warmth = it)) })

        Heading("Screen brightness")
        Toggle("Dim with the room", "Follows the ambient light sensor", settings.autoDim) {
            onChange(settings.copy(autoDim = it))
        }
        if (settings.autoDim) {
            Slider("In the dark", settings.minBrightness, {
                onChange(settings.copy(minBrightness = it, maxBrightness = maxOf(it, settings.maxBrightness)))
            })
            Slider("In a lit room", settings.maxBrightness, {
                onChange(settings.copy(maxBrightness = it, minBrightness = minOf(it, settings.minBrightness)))
            })
        } else {
            Slider("Brightness", settings.brightness, { onChange(settings.copy(brightness = it)) })
        }

        Heading("Screen")
        Toggle("Breathing", "Sways the digits gently between minutes", settings.breathing) {
            onChange(settings.copy(breathing = it))
        }
        Toggle("Burn-in protection", "Shifts the clock slightly each minute", settings.burnInProtection) {
            onChange(settings.copy(burnInProtection = it))
        }
        Toggle("Motion to wake", "Goes dark when idle, and lights up for a knock, a hand near the top of the screen, or a lamp", settings.motionToWake) {
            onChange(settings.copy(motionToWake = it))
        }
        if (settings.motionToWake) {
            Choice("Go dark after", REST_MINUTES.map { "$it min" }, REST_MINUTES.indexOf(settings.restAfterMinutes)) {
                onChange(settings.copy(restAfterMinutes = REST_MINUTES[it]))
            }
        }
    }
}

private val REST_MINUTES = listOf(1, 5, 15, 30)

@Composable
private fun Label(text: String, modifier: Modifier = Modifier, color: Color = Ink) =
    BasicText(text, modifier, TextStyle(color = color, fontSize = 16.sp, fontWeight = FontWeight.Medium))

@Composable
private fun Detail(text: String) =
    BasicText(text, style = TextStyle(color = Quiet, fontSize = 13.sp, lineHeight = 17.sp))

@Composable
private fun Heading(text: String) =
    BasicText(text, Modifier.padding(top = 14.dp), TextStyle(color = Quiet, fontSize = 13.sp, fontWeight = FontWeight.Medium))

@Composable
private fun Toggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Label(title)
            Detail(detail)
        }
        Box(
            Modifier.size(52.dp, 30.dp).clip(CircleShape).background(if (checked) Ink else Track),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.padding(4.dp).size(22.dp).clip(CircleShape).background(if (checked) Panel else Quiet))
        }
    }
}

@Composable
private fun Choice(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        Label(title)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Track).padding(3.dp)) {
            options.forEachIndexed { index, option ->
                val on = index == selected
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (on) Ink else Color.Transparent)
                        .selectable(on, role = Role.RadioButton) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) { Label(option, color = if (on) Panel else Ink) }
            }
        }
    }
}

@Composable
private fun Slider(title: String, value: Float, onChange: (Float) -> Unit, min: Float = 0f) {
    val fraction = ((value - min) / (1f - min)).coerceIn(0f, 1f)
    val change by rememberUpdatedState { f: Float -> onChange(min + (1f - min) * f.coerceIn(0f, 1f)) }
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(title)
            Label("${(fraction * 100).toInt()}%", color = Quiet)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .semantics {
                    contentDescription = title
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    setProgress { change(it); true }
                }
                .pointerInput(Unit) {
                    val inset = 12.dp.toPx()
                    fun at(x: Float) = change((x - inset) / (size.width - 2 * inset))
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        // Claim only sideways drags and taps; upright drags scroll the panel.
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume(); at(c.position.x) }
                        if (start != null) {
                            horizontalDrag(start.id) { it.consume(); at(it.position.x) }
                        } else if (currentEvent.changes.none { it.isConsumed }) {
                            at(down.position.x)
                        }
                    }
                }
                .drawBehind {
                    val inset = 12.dp.toPx()
                    val thickness = 6.dp.toPx()
                    val span = size.width - 2 * inset
                    val top = center.y - thickness / 2
                    val corner = CornerRadius(thickness / 2)
                    drawRoundRect(Track, Offset(inset, top), Size(span, thickness), corner)
                    drawRoundRect(Ink, Offset(inset, top), Size(span * fraction, thickness), corner)
                    drawCircle(Ink, inset, Offset(inset + span * fraction, center.y))
                },
        )
    }
}
