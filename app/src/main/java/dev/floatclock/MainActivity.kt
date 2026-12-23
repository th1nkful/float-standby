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
            )
        }
        window.prepareForClock()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.prepareForClock() // the bars return after a dialog or the shade
    }
}
