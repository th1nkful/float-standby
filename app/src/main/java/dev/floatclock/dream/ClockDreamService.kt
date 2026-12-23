package dev.floatclock.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.service.dreams.DreamService
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.floatclock.ClockScreen
import dev.floatclock.prepareForClock
import dev.floatclock.setBrightness

/**
 * The clock as a screen saver. The system starts it when the phone is idle and charging, and ends
 * it on unplugging, a press of the power button, or an incoming call or alarm.
 */
class ClockDreamService : DreamService() {
    private var host: ComposeHost? = null

    /** Android itself lets a screen saver that keeps the screen on carry on running on battery. */
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = finish()
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(unplugged, IntentFilter(Intent.ACTION_POWER_DISCONNECTED), RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        unregisterReceiver(unplugged)
        super.onDestroy()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true // taps open the settings instead of ending the dream
        isFullscreen = true
        isScreenBright = true // stay awake; how bright is set on the window
        window.attributes = window.attributes.apply {
            screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        val host = ComposeHost().also { host = it }
        val view = ComposeView(this).apply {
            setContent {
                ClockScreen(
                    setWindowBrightness = window::setBrightness,
                    actions = listOf("Close" to ::wakeUp),
                    onSwipeUp = ::wakeUp,
                )
            }
        }
        // Compose looks for these on the window's root, where an activity would have put them.
        window.decorView.setViewTreeLifecycleOwner(host)
        window.decorView.setViewTreeSavedStateRegistryOwner(host)
        setContentView(view)
        window.prepareForClock()
        host.moveTo(Lifecycle.State.STARTED)
    }

    /**
     * Passes window changes on to the system, as an activity does. DreamService drops them, which
     * would leave the clock's brightness and orientation without effect.
     */
    override fun onWindowAttributesChanged(attrs: WindowManager.LayoutParams) {
        super.onWindowAttributesChanged(attrs)
        val decor = window?.peekDecorView() ?: return
        if (decor.isAttachedToWindow) window.windowManager.updateViewLayout(decor, attrs)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        host?.moveTo(Lifecycle.State.RESUMED)
    }

    override fun onDreamingStopped() {
        // Stops the timer and lets go of every sensor.
        host?.moveTo(Lifecycle.State.CREATED)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        host?.moveTo(Lifecycle.State.DESTROYED)
        host = null
        super.onDetachedFromWindow()
    }
}

/** The owners Compose expects from an activity, which a DreamService doesn't provide. */
private class ComposeHost : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this).apply {
        performAttach()
        performRestore(null)
    }

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = savedState.savedStateRegistry

    fun moveTo(state: Lifecycle.State) {
        registry.currentState = state
    }
}
