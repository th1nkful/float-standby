package dev.floatclock

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/** Shows the clock as an ordinary app, and offers the way to make it the screen saver. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ClockScreen(
                setWindowBrightness = window::setBrightness,
                actions = listOf(
                    "Set as screen saver" to { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) },
                    "Close" to ::finish,
                ),
                tips = SCREEN_SAVER_TIPS,
            )
        }
        window.prepareForClock()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.prepareForClock() // the bars return after a dialog or the shade
    }
}

/** The ways Android quietly keeps a screen saver from appearing. */
private val SCREEN_SAVER_TIPS = listOf(
    "It starts when the screen times out while charging. The power button skips it.",
    "In the screen saver settings, set When to show to While charging, unless the phone stands upright.",
    "Turn off Low light mode there, or Android shows its own clock in the dark.",
)
