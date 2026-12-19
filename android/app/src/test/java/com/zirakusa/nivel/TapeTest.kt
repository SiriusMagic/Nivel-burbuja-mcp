package com.zirakusa.nivel

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.data.Tape.Point3
import com.zirakusa.nivel.mcp.LiveReading
import com.zirakusa.nivel.ui.ArState
import com.zirakusa.nivel.ui.AreaState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Metro AR: the tape between two points in space, what a frame gives the page, and its corners on the floor plan. */
class TapeTest {
    @Test fun aTapeInSpace() {
        val s = Tape.span(Point3(0.0, 0.0, 0.0), Point3(3.0, 0.0, -4.0))
        assertEquals(5.0, s.straight, 1e-9); assertEquals(5.0, s.level, 1e-9); assertEquals(0.0, s.upright, 1e-9); assertEquals(0.0, s.slopeDegrees, 1e-9)
        // From the eaves to the ridge of a roof: 4 m across and 2 m up is a slope of 26,6°.
        val roof = Tape.span(Point3(0.0, 2.5, 0.0), Point3(4.0, 4.5, 0.0))
        assertEquals(26.565, roof.slopeDegrees, 1e-3); assertEquals(2.0, roof.upright, 1e-9)
        // Straight up, to the ceiling.
        assertEquals(90.0, Tape.span(Point3(1.0, 0.0, 1.0), Point3(1.0, 2.4, 1.0)).slopeDegrees, 1e-9)
        assertEquals(Area.Point(1.5, 2.0), Tape.onPlan(Point3(1.5, 0.3, -2.0)))
        assertTrue(Tape.believable(2.0)); assertFalse(Tape.believable(0.01)); assertFalse(Tape.believable(30.0)); assertFalse(Tape.believable(Double.NaN))
    }

    @Test fun framesMarksAndTheArea() {
        val ar = ArState(); val area = AreaState()
        ar.onFrame(tracking = false, hit = null, metres = null)
        assertEquals(ArState.Status.LOOK_AROUND, ar.status); assertFalse(ar.mark()); assertNull(LiveReading.ar)
        ar.onFrame(true, null, null); assertEquals(ArState.Status.NO_SURFACE, ar.status)
        ar.onFrame(true, Point3(0.0, 0.0, -2.0), 2.0)
        assertEquals(ArState.Status.READY, ar.status); assertEquals(2.0, ar.distance!!, 1e-9); assertNotNull(LiveReading.ar)
        assertNull(ar.addSide(area))                                   // no mark yet
        assertTrue(ar.mark()); assertEquals(1, ar.addPoint(area))
        ar.onFrame(true, Point3(3.0, 0.0, -2.0), 3.6)
        assertEquals(3.0, ar.span!!.straight, 1e-9); assertEquals(2, ar.addPoint(area))
        ar.onFrame(true, Point3(3.0, 0.0, -6.0), 6.7); assertEquals(3, ar.addPoint(area))
        // Corners (0, 2), (3, 2), (3, 6): a right triangle of 3 × 4 = 6 m².
        assertEquals(6.0, area.result.shape!!.area, 1e-9); assertEquals(3, area.fromMetro)
        assertEquals(0, ar.addSide(area))                              // side a: from the mark to here
        assertEquals("5,00", area.sides[0])
        // A far reading is not believed.
        ar.onFrame(true, Point3(0.0, 0.0, -40.0), 40.0); assertNull(ar.distance)
        ar.stop(); assertNull(LiveReading.ar)
    }

    @Test fun cornersFromTheTwoMetrosAreNotMixed() {
        val area = AreaState()
        area.addPolar(2.0, 0.0); area.addPolar(2.0, 90.0)
        area.addPlan(Area.Point(5.0, 5.0))                             // Metro AR starts a new shape
        assertEquals(1, area.parsed.size); assertEquals(Area.Point(5.0, 5.0), area.parsed[0])
        area.addPolar(1.0, 0.0)                                        // and back
        assertEquals(1, area.parsed.size)
    }
}
