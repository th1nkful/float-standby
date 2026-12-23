package dev.floatclock.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.TimeZone

/**
 * The current local time to the minute. Sleeps until the next minute begins, and is woken early if
 * the clock is set or the timezone changes. Daylight saving needs no special case because the
 * local time is always read afresh.
 */
@Composable
fun rememberMinute(): State<ZonedDateTime> {
    // The app's own context: a screen saver's is torn down before its last coroutines have finished,
    // and unregistering from it then would crash.
    val context = LocalContext.current.applicationContext
    return produceState(currentMinute(), context) {
        val changes = Channel<Unit>(Channel.CONFLATED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // java.time caches the zone through TimeZone.getDefault().
                if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    intent.getStringExtra(Intent.EXTRA_TIMEZONE)?.let { TimeZone.setDefault(TimeZone.getTimeZone(it)) }
                }
                changes.trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            // A second opinion each minute from the system, in case our own timer was held up.
            addAction(Intent.ACTION_TIME_TICK)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        try {
            while (true) {
                value = currentMinute()
                withTimeoutOrNull(millisToNextMinute(System.currentTimeMillis())) { changes.receive() }
            }
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}

private fun currentMinute(): ZonedDateTime = ZonedDateTime.now().truncatedTo(ChronoUnit.MINUTES)

internal fun millisToNextMinute(now: Long): Long = 60_000 - Math.floorMod(now, 60_000L) + 5
