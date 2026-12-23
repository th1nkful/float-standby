package dev.floatclock

import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

/** Fullscreen over the cutout, with the system bars hidden and the screen kept on. */
fun Window.prepareForClock() {
    addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    setDecorFitsSystemWindows(false)
    attributes = attributes.apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
    decorView.windowInsetsController?.apply {
        hide(WindowInsets.Type.systemBars())
        systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

/**
 * Sets the physical brightness of the display while this window is showing. This needs no
 * permission, overrides the system's level and its adaptive brightness, and lapses by itself when
 * the window goes away, so the user's own setting is never touched.
 */
fun Window.setBrightness(level: Float) {
    if (attributes.screenBrightness != level) {
        attributes = attributes.apply { screenBrightness = level }
    }
}
