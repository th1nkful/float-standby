package dev.floatclock.display

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sqrt

/** Sensor access. Each flow holds its sensor only while collected. None of these need permission. */
class Sensors(context: Context) {
    private val manager = context.getSystemService(SensorManager::class.java)

    /** Room light in lux. The sensor reports only when the light changes. */
    fun light(): Flow<Float> = readings(Sensor.TYPE_LIGHT, SensorManager.SENSOR_DELAY_NORMAL).map { it[0] }

    /**
     * Emits when something suggests a person is near: a hand by the top of the screen, a knock or
     * movement of the phone or its table, or a light coming on.
     *
     * Android offers no way to notice someone moving across the room short of running the camera,
     * so this is a near-field stand-in for Apple's Motion to Wake.
     */
    fun presence(): Flow<Unit> = merge(handNearby(), knock(), lightComingOn())

    private fun handNearby(): Flow<Unit> {
        val range = manager.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.maximumRange ?: return emptyFlow()
        var wasFar = false // ignore a sensor that is already covered
        return readings(Sensor.TYPE_PROXIMITY, SensorManager.SENSOR_DELAY_NORMAL).mapNotNull {
            val near = it[0] < minOf(range, NEAR_CM)
            (Unit.takeIf { near && wasFar }).also { wasFar = !near }
        }
    }

    private fun knock(): Flow<Unit> {
        val detector = KnockDetector()
        // A knock is over within a few hundredths of a second, so look often: but only while resting.
        return readings(Sensor.TYPE_ACCELEROMETER, KNOCK_SAMPLE_MICROS)
            .mapNotNull { Unit.takeIf { _ -> detector.onSample(it[0], it[1], it[2]) } }
    }

    private fun lightComingOn(): Flow<Unit> {
        var baseline: Float? = null
        return light().mapNotNull { lux ->
            val before = baseline ?: lux
            baseline = lux
            Unit.takeIf { lux > 3f && lux > before * 3f }
        }
    }

    /**
     * Which way up the phone is lying on its side: true if its right edge is uppermost, false if
     * its left edge is, null if it isn't clearly on its side. Reads the sensor once.
     */
    suspend fun rightEdgeUp(): Boolean? = withTimeoutOrNull(1_000) {
        val x = readings(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_UI).first()[0]
        if (abs(x) < 3f) null else x > 0
    }

    private fun readings(type: Int, delay: Int): Flow<FloatArray> {
        val sensor = manager.getDefaultSensor(type) ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(event.values.copyOf())
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, delay)
            awaitClose { manager.unregisterListener(listener) }
        }.buffer(64, BufferOverflow.DROP_OLDEST) // keep the brief readings: a wave, a knock
    }

    private companion object {
        const val NEAR_CM = 5f
        const val KNOCK_SAMPLE_MICROS = 10_000 // 100 a second
    }
}

/** Spots a jolt against a slowly adapting estimate of gravity. */
internal class KnockDetector(private val threshold: Float = 0.15f) {
    private var gravity: FloatArray? = null

    fun onSample(x: Float, y: Float, z: Float): Boolean {
        val g = gravity ?: run { gravity = floatArrayOf(x, y, z); return false }
        val dx = x - g[0]
        val dy = y - g[1]
        val dz = z - g[2]
        g[0] += dx * 0.2f
        g[1] += dy * 0.2f
        g[2] += dz * 0.2f
        return sqrt(dx * dx + dy * dy + dz * dz) > threshold
    }
}
