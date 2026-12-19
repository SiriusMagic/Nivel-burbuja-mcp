package com.zirakusa.nivel

import com.zirakusa.nivel.data.ArDrawing
import com.zirakusa.nivel.data.ArEnvironment
import com.zirakusa.nivel.data.ArEnvironment.Frame
import com.zirakusa.nivel.data.ArEnvironment.Problem
import com.zirakusa.nivel.data.Tape.Point3
import com.zirakusa.nivel.ui.ArState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Metro AR's advice (§4.12: wait 5 s, then every 5 s), the volume's pitch limit (§4.11) and deleting one shape. */
class ArEnvironmentTest {
    @Test fun closeAndFlatAreSaidAtOnce() {
        val w = ArEnvironment.Watch()
        assertEquals(Problem.TOO_CLOSE, w.onFrame(Frame(0, true, true, distance = 0.2, grazing = 80.0)))
        assertEquals(Problem.STEEP, w.onFrame(Frame(10, true, true, distance = 1.5, grazing = 10.0)))
        assertNull(w.onFrame(Frame(20, true, true, distance = 1.5, grazing = 60.0)))
        assertEquals(90.0, ArEnvironment.grazing(Point3(0.0, -1.0, 0.0), Point3(0.0, 1.0, 0.0))!!, 1e-9)
        assertEquals(0.0, ArEnvironment.grazing(Point3(1.0, 0.0, 0.0), Point3(0.0, 1.0, 0.0))!!, 1e-9)
    }

    @Test fun withoutSurfaceItWaitsFiveSecondsThenEveryFive() {
        val w = ArEnvironment.Watch()
        assertNull(w.onFrame(Frame(1_000, true, false, light = 0.05)))
        assertNull(w.onFrame(Frame(5_999, true, false, light = 0.05)))
        assertEquals(Problem.DARK, w.onFrame(Frame(6_000, true, false, light = 0.05)))
        // The light comes back but the advice holds until the next 5 s.
        assertEquals(Problem.DARK, w.onFrame(Frame(8_000, true, false, light = 0.8)))
        assertEquals(Problem.FEATURELESS, w.onFrame(Frame(11_000, true, false, light = 0.8)))
        // ARCore's own reason comes first.
        assertEquals(Problem.FEATURELESS, w.onFrame(Frame(12_000, false, false, failure = Problem.FAST)))
        assertEquals(Problem.FAST, w.onFrame(Frame(16_000, false, false, failure = Problem.FAST)))
        // A surface ends it and restarts the wait.
        assertNull(w.onFrame(Frame(16_100, true, true, distance = 1.0)))
        assertNull(w.onFrame(Frame(17_000, true, false)))
    }

    @Test fun movingFastByTheCamerasOwnSpeed() {
        val w = ArEnvironment.Watch()
        var p: Problem? = null
        (0..60).forEach { i -> p = w.onFrame(Frame(i * 100L, true, false, light = 0.9, camera = Point3(i * 0.1, 0.0, 0.0))) }   // 1 m/s
        assertEquals(Problem.FAST, p)
        val calm = ArEnvironment.Watch()
        (0..60).forEach { i -> p = calm.onFrame(Frame(i * 100L, true, false, light = 0.9, camera = Point3(i * 0.01, 0.0, 0.0))) }
        assertEquals(Problem.FEATURELESS, p)
    }

    @Test fun volumeHeightIsHeldWhenPointingAlmostUp() {
        val r = ArEnvironment.RaiseLimit()
        assertNull(r.update(0.03, 30.0).height)                     // not started under 5 cm
        assertEquals(1.0, r.update(1.0, 60.0).height!!, 1e-9)
        val up = r.update(5.0, 80.0)
        assertEquals(0.7, up.height!!, 1e-9); assertFalse(up.shown)  // 0,7 × the last good height, box not drawn
        assertEquals(0.7, r.update(9.0, 85.0).height!!, 1e-9)       // held while above
        assertTrue(r.update(1.2, 70.0).shown)
        assertEquals(0.7, r.update(9.0, 82.0).height!!, 1e-9)       // still the first crossing's value
        r.reset()
        assertEquals(0.02, r.update(null, 85.0).height!!, 1e-9)     // at least 2 cm
        assertEquals(78.0, ArEnvironment.RaiseLimit.MAX_PITCH, 0.0)
        assertEquals(90.0, ArEnvironment.pitch(Point3(0.0, 2.0, 0.0)), 1e-9)
    }

    @Test fun theStateSaysTheAdviceAndDeletesOneShape() {
        val ar = ArState()
        ar.onCamera(Point3(0.0, 1.5, 0.0), Point3(0.0, -1.0, 0.0), FloatArray(16), 100, 100)
        ar.onFrame(true, Point3(0.0, 0.0, -0.1), 0.2, Point3(0.0, 1.0, 0.0), at = 0)
        assertEquals(Problem.TOO_CLOSE, ar.advice)
        ar.onCamera(Point3(0.0, 1.5, 0.0), Point3(1.0, 0.0, 0.0), FloatArray(16), 100, 100)
        ar.onFrame(true, Point3(2.0, 0.0, 0.0), 2.0, Point3(0.0, 1.0, 0.0), at = 10)
        assertEquals(Problem.STEEP, ar.advice)
        ar.onFrame(false, null, null, failure = ArState.Status.DARK, at = 100)
        assertNull(ar.advice)
        ar.onFrame(false, null, null, failure = ArState.Status.DARK, at = 5_200)
        assertEquals(Problem.DARK, ar.advice)

        fun aim(x: Double) = ar.onFrame(true, Point3(x, 0.0, -1.0), 1.0, at = 6_000)
        aim(0.0); ar.add(); aim(1.0); ar.add()            // a line
        aim(3.0); ar.add(); aim(5.0); ar.add()            // another
        assertEquals(2, ar.figures.size)
        assertTrue(ar.remove(0))
        assertEquals(1, ar.figures.size)
        assertEquals(2.0, ar.figures.single().measures().length!!, 1e-9)
        assertFalse(ar.remove(5))
        ar.stop()
    }

    @Test fun mainLabelsCarryTheirShapeForTheCross() {
        val f = com.zirakusa.nivel.data.Figure(com.zirakusa.nivel.data.Shapes.Kind.LINE, listOf(Point3(0.0, 0.0, -1.0), Point3(1.0, 0.0, -1.0)), done = true)
        val items = ArDrawing.items(listOf(f), null, null, null, com.zirakusa.nivel.data.LengthUnit.M) { ArDrawing.P2(it.x.toFloat() * 100, 100f) }
        val label = items.filterIsInstance<ArDrawing.Label>().single { it.big }
        assertEquals(0, label.figure)
        val x = ArDrawing.closeAt(label, 2f)
        assertEquals(label.at.x, x.x, 1e-6f); assertTrue(x.y < label.at.y)
        val photo = ArDrawing.items(listOf(f), null, null, null, com.zirakusa.nivel.data.LengthUnit.M, dots = false) { ArDrawing.P2(it.x.toFloat() * 100, 100f) }
        assertEquals(-1, photo.filterIsInstance<ArDrawing.Label>().single { it.big }.figure)   // no cross on a capture
    }
}
