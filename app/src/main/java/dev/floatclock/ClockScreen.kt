package dev.floatclock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.floatclock.clock.ClockPalette
import dev.floatclock.clock.Face
import dev.floatclock.clock.FloatClock
import dev.floatclock.clock.Pose
import dev.floatclock.clock.rememberMinute
import dev.floatclock.display.Brightness
import dev.floatclock.display.Sensors
import dev.floatclock.settings.SettingsCog
import dev.floatclock.settings.SettingsPanel
import dev.floatclock.settings.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/**
 * The whole experience, shared by the screen saver and the app.
 *
 * @param setWindowBrightness sets `screenBrightness` on the hosting window, 0..1.
 * @param actions extra buttons for the settings panel.
 * @param tips advice shown above those buttons.
 * @param onSwipeUp leaves the clock, or null if the host has its own way out.
 */
@Composable
fun ClockScreen(
    setWindowBrightness: (Float) -> Unit,
    actions: List<Pair<String, () -> Unit>>,
    tips: List<String> = emptyList(),
    onSwipeUp: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val sensors = remember { Sensors(context) }
    val settings by store.observe()
    val minute by rememberMinute()

    var panelOpen by remember { mutableStateOf(false) }
    var cogShown by remember { mutableStateOf(false) }
    var resting by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }

    // Close a forgotten panel, so it can neither light the room nor burn in.
    LaunchedEffect(panelOpen, touches) {
        if (panelOpen) {
            delay(PANEL_TIMEOUT_MILLIS)
            panelOpen = false
        }
    }

    LaunchedEffect(cogShown, touches) {
        if (cogShown) {
            delay(COG_TIMEOUT_MILLIS)
            cogShown = false
        }
    }

    // Motion to wake. Its sensors are registered only while the clock is resting.
    LaunchedEffect(settings.motionToWake, settings.restAfterMinutes, panelOpen, touches, resting) {
        when {
            !settings.motionToWake || panelOpen -> resting = false
            resting -> {
                sensors.presence().first()
                resting = false
            }
            else -> {
                delay(settings.restAfterMinutes * 60_000L)
                resting = true
            }
        }
    }

    // Screen brightness: the panel's own light output, set through the window.
    val lux by produceState<Float?>(null, settings.autoDim, resting) {
        if (settings.autoDim && !resting) {
            sensors.light().collectLatest {
                if (Brightness.isNoticeable(value, it)) {
                    if (value != null) delay(LIGHT_SETTLE_MILLIS) // sit out passing headlights
                    value = it
                }
            }
        }
    }
    val brightness = remember { Animatable(0f) }
    val target = if (resting) 0f else Brightness.target(settings, lux)
    LaunchedEffect(target, panelOpen) {
        // Follow the sliders directly; otherwise ease, and more slowly on the way down.
        if (panelOpen) brightness.snapTo(target)
        else brightness.animateTo(target, tween(if (target < brightness.value) 3_000 else 900))
    }
    val currentSetter by rememberUpdatedState(setWindowBrightness)
    val level = Brightness.toWindow(brightness.value)
    LaunchedEffect(level) { currentSetter(level) }

    // Resting draws nothing: on an OLED, black pixels are switched off.
    val visibility by animateFloatAsState(if (resting) 0f else 1f, tween(900), label = "resting")

    val face = remember(minute, settings.use24Hour) {
        Face.of(minute.hour, minute.minute, settings.use24Hour, Pose.forMinute(minute.toEpochSecond() / 60))
    }
    val palette = remember(settings.intensity, settings.warmth) { ClockPalette.of(settings.intensity, settings.warmth) }

    LandscapeBox(
        sensors,
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed != it.previousPressed }) touches++
                    }
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures {
                        // A tap wakes the clock and offers the settings, but never covers the time. (Whether
                        // it was dark can't be relied on here: the tap itself may have set off the sensors.)
                        cogShown = resting || !panelOpen && !cogShown
                        resting = false
                        panelOpen = false
                    }
                }
                .pointerInput(onSwipeUp) {
                    if (onSwipeUp == null) return@pointerInput
                    var travelled = 0f
                    detectVerticalDragGestures(
                        onDragStart = { travelled = 0f },
                        onDragEnd = { if (travelled < -80.dp.toPx()) onSwipeUp() },
                    ) { _, amount -> travelled += amount }
                },
        ) {
            if (visibility > 0f) {
                FloatClock(
                    face,
                    palette,
                    Modifier.fillMaxSize().graphicsLayer { alpha = visibility },
                    drift = if (settings.burnInProtection) 1f else 0f,
                    breathing = settings.breathing && !resting,
                )
            }
        }
        AnimatedVisibility(cogShown && !panelOpen, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
            SettingsCog(
                onClick = {
                    cogShown = false
                    panelOpen = true
                },
                Modifier.padding(12.dp),
            )
        }
        AnimatedVisibility(
            panelOpen,
            Modifier.align(Alignment.CenterEnd),
            enter = fadeIn() + slideInHorizontally { it / 3 },
            exit = fadeOut() + slideOutHorizontally { it / 3 },
        ) {
            SettingsPanel(settings, store::save, actions, tips = tips)
        }
    }
}

/**
 * Lays its content out in landscape even if the window is portrait, turning it to suit the way the
 * phone is lying. A screen saver has no public way to insist on an orientation, and with the
 * system's rotation lock on it would otherwise come up sideways.
 */
@Composable
private fun LandscapeBox(
    sensors: Sensors,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val quarterTurn by produceState(90f) { sensors.rightEdgeUp()?.let { value = if (it) 90f else -90f } }
    Box(modifier) {
        Box(
            Modifier.layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val portrait = height > width
                val placeable = measurable.measure(if (portrait) Constraints.fixed(height, width) else Constraints.fixed(width, height))
                layout(width, height) {
                    placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                        rotationZ = if (portrait) quarterTurn else 0f
                    }
                }
            },
            content = content,
        )
    }
}

private const val COG_TIMEOUT_MILLIS = 5_000L
private const val PANEL_TIMEOUT_MILLIS = 45_000L
private const val LIGHT_SETTLE_MILLIS = 1_500L
