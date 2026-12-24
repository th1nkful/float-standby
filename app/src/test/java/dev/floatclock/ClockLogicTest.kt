package dev.floatclock

import dev.floatclock.clock.Breath
import dev.floatclock.clock.Face
import dev.floatclock.clock.Pose
import dev.floatclock.clock.layoutFace
import dev.floatclock.clock.millisToNextMinute
import dev.floatclock.clock.tuck
import dev.floatclock.display.Brightness
import dev.floatclock.display.KnockDetector
import dev.floatclock.settings.ClockSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockLogicTest {
    private val pose = Pose(listOf(1f, 1f, 1f, 1f), 1f)
    private fun digits(h: Int, m: Int, use24: Boolean) = Face.of(h, m, use24, pose).digits

    @Test fun `12 hour format has no leading zero and no hour nought`() {
        assertEquals(listOf(1, 2, 0, 5), digits(0, 5, false))
        assertEquals(listOf(null, 9, 4, 1), digits(9, 41, false))
        assertEquals(listOf(1, 2, 3, 0), digits(12, 30, false))
        assertEquals(listOf(1, 1, 5, 9), digits(23, 59, false))
    }

    @Test fun `24 hour format always has four digits`() {
        assertEquals(listOf(0, 0, 0, 5), digits(0, 5, true))
        assertEquals(listOf(0, 9, 4, 1), digits(9, 41, true))
        assertEquals(listOf(2, 3, 5, 9), digits(23, 59, true))
    }

    @Test fun `every pose tilts by whole degrees from 1 to 5`() {
        for (minute in 0L until 5000L) {
            val p = Pose.forMinute(minute)
            for (tilt in p.tilts + p.colonTilt) {
                assertTrue(kotlin.math.abs(tilt) in 1f..5f && tilt % 1f == 0f)
            }
            assertTrue(p.driftX in -1f..1f && p.driftY in -1f..1f)
        }
    }

    @Test fun `spacing follows the measured rules`() {
        val face = Face(listOf(1, 0, 3, 5), pose)
        val l = layoutFace(face, face, 1f)
        val w = face.digits.map { dev.floatclock.clock.DigitGlyphs[it!!].width }
        fun gap(i: Int) = (l.slotCenters[i + 1] - w[i + 1] / 2) - (l.slotCenters[i] + w[i] / 2)
        assertEquals(-102f, gap(0), 0.1f)
        assertEquals(45f, gap(1), 0.1f)
        assertEquals(-102f, gap(2), 0.1f)
        assertEquals(l.slotCenters[1] + w[1] / 2 + 22.5f, l.colonCenter, 0.1f)
        assertEquals(-l.totalWidth / 2, l.slotCenters[0] - w[0] / 2, 0.1f)
        assertEquals(l.totalWidth / 2, l.slotCenters[3] + w[3] / 2, 0.1f)
    }

    @Test fun `neighbours are tucked in only when their shapes would not touch`() {
        assertEquals(0f, tuck(5, 3f, 1, -4f), 2f) // the reference capture stays as it was
        assertEquals(0f, tuck(null, 1f, 7, 1f), 0f)
        assertTrue(tuck(0, 1f, 7, 1f) > 20f)
        assertTrue(tuck(2, -5f, 4, 1f, drop = -14f) > tuck(2, -5f, 4, 1f))
    }

    @Test fun `breathing is gentle and smooth, and spacing follows it`() {
        val face = Face.of(9, 7, false, Pose.forMinute(0))
        var last = layoutFace(face, face, 1f, Breath(0f, 1f))
        for (tick in 1..3000) {
            val breath = Breath(tick / 15f, 1f)
            assertTrue((0..4).all { kotlin.math.abs(breath.sway(it)) <= 1.21f })
            val next = layoutFace(face, face, 1f, breath)
            for (slot in 1..3) assertEquals(last.slotCenters[slot], next.slotCenters[slot], 2f)
            last = next
        }
    }

    @Test fun `next minute`() {
        assertEquals(60_005L, millisToNextMinute(0))
        assertEquals(6L, millisToNextMinute(59_999))
    }

    @Test fun `auto dimming stays within the configured range`() {
        val s = ClockSettings(use24Hour = true, minBrightness = 0.1f, maxBrightness = 0.6f)
        assertEquals(0.1f, Brightness.target(s, null), 1e-4f)
        assertEquals(0.1f, Brightness.target(s, 0f), 1e-4f)
        assertEquals(0.6f, Brightness.target(s, 10_000f), 1e-4f)
        assertTrue(Brightness.target(s, 5f) in 0.2f..0.5f)
        assertEquals(0.25f, Brightness.target(s.copy(autoDim = false, brightness = 0.25f), 500f), 1e-4f)
    }

    @Test fun `brightness follows a sensor that never stops flickering`() = runBlocking {
        val sunrise = flow {
            emit(0f)
            while (true) { emit(60f + (0..5).random()); delay(20) }
        }
        val adapted = withTimeoutOrNull(2_000) { Brightness.settled(sunrise, settleMillis = 200).first { it >= 60f } }
        assertTrue("never adapted", adapted != null)
    }

    @Test fun `brightness sits out a passing flash, and settles on a lone reading`() = runBlocking {
        val headlights = flow { emit(1f); delay(20); emit(200f); delay(60); emit(1f); delay(400) }
        assertEquals(listOf(1f), Brightness.settled(headlights, settleMillis = 200).toList())
        val lamp = flow { emit(1f); delay(20); emit(80f); delay(400) }
        assertEquals(listOf(1f, 80f), Brightness.settled(lamp, settleMillis = 200).toList())
    }

    @Test fun `knock detector ignores rest and drift but notices a jolt`() {
        val d = KnockDetector()
        repeat(50) { assertFalse(d.onSample(9.7f + it * 0.001f, 0.05f * (it % 2), 0.9f)) }
        assertTrue(d.onSample(9.75f, 0.25f, 0.9f))
    }
}
