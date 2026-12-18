package com.zirakusa.nivel

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Area.Point
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.ui.AreaState
import com.zirakusa.nivel.ui.LevelState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Área por puntos: polygons by their corners, triangles by their sides, rectangles, and what the page keeps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AreaTest {
    private val e = 1e-9

    @Test fun polygonsByTheirCorners() {
        val room = Area.polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 3.0), Point(0.0, 3.0))).shape!!
        assertEquals(12.0, room.area, e); assertEquals(14.0, room.perimeter, e)
        assertEquals(listOf(4.0, 3.0, 4.0, 3.0), room.sides)
        room.angles.forEach { assertEquals(90.0, it, e) }
        // Clockwise gives the same; an L-shaped room has a corner of 270°.
        assertEquals(12.0, Area.polygon(listOf(Point(0.0, 0.0), Point(0.0, 3.0), Point(4.0, 3.0), Point(4.0, 0.0))).shape!!.area, e)
        val l = Area.polygon(listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 2.0), Point(2.0, 2.0), Point(2.0, 4.0), Point(0.0, 4.0))).shape!!
        assertEquals(12.0, l.area, e); assertEquals(270.0, l.angles[3], e); assertEquals(16.0, l.perimeter, e)
        // A right triangle 3-4-5, and the first corner repeated at the end is the same shape.
        val t = Area.polygon(listOf(Point(0.0, 0.0), Point(3.0, 0.0), Point(0.0, 4.0), Point(0.0, 0.0))).shape!!
        assertEquals(6.0, t.area, e); assertEquals(12.0, t.perimeter, e)
    }

    @Test fun shapesWithoutArea() {
        assertEquals(Area.Problem.FEW_POINTS, Area.polygon(listOf(Point(0.0, 0.0), Point(1.0, 1.0))).problem)
        assertEquals(Area.Problem.NOT_POSITIVE, Area.polygon(listOf(Point(0.0, 0.0), Point(1.0, 1.0), Point(2.0, 2.0))).problem)
        // A bow tie: the corners out of order.
        assertEquals(Area.Problem.CROSSING, Area.polygon(listOf(Point(0.0, 0.0), Point(2.0, 2.0), Point(2.0, 0.0), Point(0.0, 2.0))).problem)
    }

    @Test fun trianglesBySidesAndRectangles() {
        Area.triangle(3.0, 4.0, 5.0).shape!!.let { assertEquals(6.0, it.area, e); assertEquals(90.0, it.angles[2], 1e-9); assertEquals(180.0, it.angles.sum(), 1e-9) }
        assertEquals(Math.sqrt(3.0) / 4 * 4, Area.triangle(2.0, 2.0, 2.0).shape!!.area, e)
        assertEquals(Area.Problem.NOT_A_TRIANGLE, Area.triangle(1.0, 2.0, 3.0).problem)
        assertEquals(Area.Problem.NOT_POSITIVE, Area.triangle(0.0, 2.0, 3.0).problem)
        assertEquals(7.5, Area.rectangle(2.5, 3.0).shape!!.area, e)
        assertEquals(3.5, Area.number(" 3,5 ")); assertEquals(3.5, Area.number("3.5")); assertNull(Area.number("tres")); assertNull(Area.number("1e9"))
        assertEquals("12,50 m²", Format.squareMetres(12.5))
    }

    @Test fun pointsAndSidesTakenWithTheMetro() {
        // Where the back camera looks: rotation matrix column (phone z in east, north); it looks along −z.
        assertEquals(0.0, Area.cameraHeading(0.0, -1.0)!!, e); assertEquals(90.0, Area.cameraHeading(-1.0, 0.0)!!, e)
        assertNull(Area.cameraHeading(0.0, 0.01))                    // straight down: no direction
        val a = AreaState()
        // Standing in the middle of a 4 × 4 room: each corner 2√2 m away, a quarter turn apart (the first one is «ahead»).
        val r = 2 * Math.sqrt(2.0)
        listOf(37.0, 127.0, 217.0, 307.0).forEachIndexed { i, h -> assertEquals(i + 1, a.addPolar(r, h)) }
        assertEquals(16.0, a.result.shape!!.area, 0.05)   // corners kept to the centimetre
        assertEquals(AreaState.Kind.POINTS, a.kind)
        // Sides: a, b, c in turn, then it starts again.
        listOf(3.0, 4.0, 5.0).forEachIndexed { i, d -> assertEquals(i, a.addSide(d)) }
        assertEquals(AreaState.Kind.TRIANGLE, a.kind); assertEquals(6.0, a.result.shape!!.area, 1e-9)
        assertEquals(0, a.addSide(2.0)); assertEquals(2, a.missing)
    }

    @Test fun thePageWorksOutWhatIsTypedAndSavesIt() {
        val state = LevelState(MapValues(), now = { 1_000L })
        val area = state.area
        assertNull(state.saveArea())                       // nothing typed yet
        area.points[1].x = "4"; area.points[1].y = "0"; area.points[2].x = "4"; area.points[2].y = "3,"   // «3,» half written
        assertEquals(6.0, area.result.shape!!.area, e)
        area.addPoint(); area.points[3].x = "0"; area.points[3].y = "3"
        assertEquals(12.0, area.result.shape!!.area, e)
        assertEquals(Mode.AREA, state.saveArea()!!.mode)
        state.measurements.first().let { assertEquals(12.0, it.x, e); assertEquals(14.0, it.y, e) }
        area.removePoint(3); area.removePoint(2)          // never fewer than 3 rows
        assertEquals(3, area.points.size)
        area.kind = AreaState.Kind.TRIANGLE
        area.sides[0] = "3"; area.sides[1] = "4"; area.sides[2] = "5"
        assertEquals(6.0, area.result.shape!!.area, e)
        area.clear(); assertEquals(3, area.missing)
    }
}
