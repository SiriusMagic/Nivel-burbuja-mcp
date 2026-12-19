package com.zirakusa.nivel

import com.zirakusa.nivel.data.ArDrawing
import com.zirakusa.nivel.data.Figure
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Shapes
import com.zirakusa.nivel.data.Shapes.Kind
import com.zirakusa.nivel.data.Tape.Point3
import com.zirakusa.nivel.data.Units
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** Metro AR's nine tools, units and the drawing over the camera: pure maths, no ARCore. */
class ShapesTest {
    private fun p(x: Double, y: Double, z: Double) = Point3(x, y, z)
    /** A point on the floor: x to the right, y ahead (ARCore's −z). */
    private fun f(x: Double, y: Double) = Point3(x, 0.0, -y)

    @Test fun unitsConvertAndRead() {
        assertEquals("3,24 m", Units.length(3.24, LengthUnit.M))
        assertEquals("85 cm", Units.length(0.85, LengthUnit.M))
        assertEquals("1250 mm", Units.length(1.25, LengthUnit.MM))
        assertEquals("125,0 cm", Units.length(1.25, LengthUnit.CM))
        assertEquals("39,37 in", Units.length(1.0, LengthUnit.IN))
        assertEquals("3,28 ft", Units.length(1.0, LengthUnit.FT))
        assertEquals("1,09 yd", Units.length(1.0, LengthUnit.YD))
        assertEquals("10,76 ft²", Units.area(1.0, LengthUnit.FT))
        assertEquals("35,31 ft³", Units.volume(1.0, LengthUnit.FT))
        assertEquals("1,00 m³", Units.volume(1.0, LengthUnit.M))
        assertEquals("0 mm", Units.length(-0.0001, LengthUnit.MM))
        assertEquals("10′ 6 1/2″", Units.feetInches((126.5) * 0.0254))
        assertEquals("0′ 3/16″", Units.feetInches(0.1875 * 0.0254))
        assertEquals("72 3/16", Units.inchFraction(72.1875))
        assertEquals(LengthUnit.FT, LengthUnit.from("ft")); assertNull(LengthUnit.from("league"))
    }

    @Test fun basicGeometry() {
        assertEquals(5.0, Shapes.distance(p(0.0, 0.0, 0.0), p(3.0, 4.0, 0.0)), 1e-9)
        assertEquals(90.0, Shapes.angle(f(1.0, 0.0), f(0.0, 0.0), f(0.0, 1.0))!!, 1e-9)
        assertEquals(45.0, Shapes.angle(f(1.0, 0.0), f(0.0, 0.0), f(1.0, 1.0))!!, 1e-9)
        assertNull(Shapes.angle(f(0.0, 0.0), f(0.0, 0.0), f(1.0, 1.0)))
        // An L-shaped room (concave): 12 m², where a fan from a badly placed first corner would get it wrong.
        val l = listOf(f(2.0, 2.0), f(2.0, 4.0), f(0.0, 4.0), f(0.0, 0.0), f(4.0, 0.0), f(4.0, 2.0))
        assertEquals(12.0, Shapes.polygonArea(l), 1e-9)
        assertEquals(16.0, Shapes.perimeter(l), 1e-9)
        // The same room on a wall (vertical plane) has the same area; seen from above it has none.
        val wall = l.map { p(it.x, -it.z, -3.0) }
        assertEquals(12.0, Shapes.polygonArea(wall), 1e-9); assertEquals(0.0, Shapes.floorArea(wall), 1e-9)
        assertEquals(24.0, Shapes.prismVolume(l, 2.0), 1e-9)
        val c = Shapes.circle(1.0)
        assertEquals(2.0, c.diameter, 1e-9); assertEquals(2 * PI, c.circumference, 1e-9); assertEquals(PI, c.area, 1e-9)
    }

    @Test fun rectangleIsAlwaysSquare() {
        // The hand shakes: the third tap is off to the side, only its square part counts.
        val r = Shapes.rectangle(f(0.0, 0.0), f(3.0, 0.0), f(3.4, 2.0))
        assertEquals(f(3.0, 2.0), r[2]); assertEquals(f(0.0, 2.0), r[3])
        val fig = Figure(Kind.RECTANGLE)
        assertFalse(fig.add(f(0.0, 0.0))); assertFalse(fig.add(f(3.0, 0.0))); assertTrue(fig.add(f(3.4, 2.0)))
        val m = fig.measures()
        assertEquals(10.0, m.perimeter!!, 1e-9); assertEquals(6.0, m.area!!, 1e-9)
        fig.move(3, f(0.0, 3.0))                          // dragging the fourth corner widens it
        assertEquals(9.0, fig.measures().area!!, 1e-9)
    }

    @Test fun heightFromTheCamera() {
        // Phone 1,5 m up, base 3 m ahead on the floor, looking at a point 2 m up the vertical through it.
        val h = Shapes.heightFrom(f(0.0, 3.0), p(0.0, 1.5, 0.0), p(0.0, 0.5, -3.0))!!
        assertEquals(2.0, h, 1e-9)
        assertNull(Shapes.heightFrom(f(0.0, 3.0), p(0.0, 1.5, 0.0), p(0.0, 1.0, 0.0)))   // straight up: no crossing
        assertNull(Shapes.heightFrom(f(0.0, 3.0), p(0.0, 1.5, 0.0), p(0.0, 0.0, 1.0)))   // looking away
        val fig = Figure(Kind.HEIGHT)
        assertFalse(fig.add(f(0.0, 3.0)))
        assertTrue(fig.raising)
        assertEquals(2.0, fig.measures(liveHeight = 2.0).height!!, 1e-9)
        assertTrue(fig.add(f(0.0, 3.0), liveHeight = 1.85))
        assertEquals(1.85, fig.measures().height!!, 1e-9)
        assertTrue(fig.undo()); assertTrue(fig.raising)      // back to raising
    }

    @Test fun lineDistanceAngleCircle() {
        val line = Figure(Kind.LINE)
        line.add(f(0.0, 0.0))
        assertEquals(2.0, line.measures(cursor = f(2.0, 0.0)).length!!, 1e-9)   // follows the cross
        line.add(f(1.0, 0.0)); assertTrue(line.done)
        assertEquals(1.0, line.measures(cursor = f(9.0, 0.0)).length!!, 1e-9)   // finished: the cross no longer counts
        val d = Figure(Kind.DISTANCE); assertTrue(d.add(f(0.0, 4.0)))
        assertEquals(5.0, d.measures(camera = p(3.0, 0.0, 0.0)).length!!, 1e-9)
        val a = Figure(Kind.ANGLE); a.add(f(1.0, 0.0)); a.add(f(0.0, 0.0)); a.add(f(0.0, 1.0))
        assertEquals(90.0, a.measures().angle!!, 1e-9)
        val c = Figure(Kind.CIRCLE); c.add(f(0.0, 0.0)); c.add(f(0.5, 0.0))
        assertEquals(PI * 0.25, c.measures().area!!, 1e-9)
    }

    @Test fun polylineUndoAndFinish() {
        val pl = Figure(Kind.POLYLINE)
        pl.add(f(0.0, 0.0)); assertFalse(pl.canFinish); pl.add(f(1.0, 0.0)); pl.add(f(1.0, 2.0))
        assertTrue(pl.canFinish); pl.finish(); assertTrue(pl.done)
        assertEquals(3.0, pl.measures().length!!, 1e-9)
        assertTrue(pl.undo()); assertFalse(pl.done); assertEquals(3, pl.points.size)   // reopened
        assertTrue(pl.undo()); assertEquals(2, pl.points.size)
        pl.undo(); assertFalse(pl.undo())                                             // empty: the page drops it
    }

    @Test fun areaSnapsClosedAndVolumeRises() {
        val area = Figure(Kind.AREA, normal = p(0.0, 1.0, 0.0))
        area.add(f(0.0, 0.0)); area.add(f(4.0, 0.0)); area.add(f(4.0, 3.0))
        area.add(p(0.0, 0.3, -3.0))                       // a point off the floor lands on the floor (locked plane)
        assertEquals(0.0, area.points[3].y, 1e-9)
        assertFalse(area.done)
        assertTrue(area.add(f(0.03, 0.02)))               // 3,6 cm from the first corner: closes
        assertEquals(12.0, area.measures().area!!, 1e-9); assertEquals(14.0, area.measures().perimeter!!, 1e-9)
        assertTrue(area.undo()); assertFalse(area.closed)

        val box = Figure(Kind.VOLUME)
        box.add(f(0.0, 0.0)); box.add(f(2.0, 0.0)); box.add(f(2.0, 1.0)); box.add(f(0.0, 1.0))
        box.finish(); assertTrue(box.raising); assertFalse(box.done)
        assertEquals(1.5, box.measures(liveHeight = 0.75).volume!!, 1e-9)
        assertTrue(box.add(f(0.0, 0.0), liveHeight = 0.5))
        assertEquals(1.0, box.measures().volume!!, 1e-9)
        box.undo(); assertTrue(box.raising); box.undo(); assertFalse(box.closed)
    }

    @Test fun drawingOverTheCamera() {
        // A camera that maps x, y straight to the screen (w = 1): (−1…1) → (0…1000) × (1000…0).
        val identity = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
        assertEquals(ArDrawing.P2(500f, 500f), ArDrawing.project(identity, p(0.0, 0.0, 0.0), 1000, 1000))
        assertEquals(ArDrawing.P2(1000f, 0f), ArDrawing.project(identity, p(1.0, 1.0, 0.0), 1000, 1000))
        val behind = identity.copyOf().also { it[15] = 0f; it[11] = 1f }   // w = z: points with z ≤ 0 are behind
        assertNull(ArDrawing.project(behind, p(0.0, 0.0, -1.0), 1000, 1000))

        val rect = Figure(Kind.RECTANGLE).apply { add(f(0.0, 0.0)); add(f(1.0, 0.0)); add(f(1.0, 1.0)) }
        val items = ArDrawing.items(listOf(rect), null, null, null, LengthUnit.CM) { ArDrawing.P2(it.x.toFloat(), (-it.z).toFloat()) }
        assertEquals(1, items.count { it is ArDrawing.Outline })
        assertEquals(4, items.count { it is ArDrawing.Dot })
        assertTrue(items.any { it is ArDrawing.Label && it.text == "P = 400,0 cm · S = 10000,00 cm²" })
        assertEquals(4, items.count { it is ArDrawing.Label && it.text == "100,0 cm" })
        val noDots = ArDrawing.items(listOf(rect), null, null, null, LengthUnit.M, dots = false) { ArDrawing.P2(0f, 0f) }
        assertEquals(0, noDots.count { it is ArDrawing.Dot })
        assertEquals(48, ArDrawing.ring(f(0.0, 0.0), f(1.0, 0.0), null).size)
        assertTrue(ArDrawing.ring(f(0.0, 0.0), f(1.0, 0.0), null).all { kotlin.math.abs(Shapes.distance(it, f(0.0, 0.0)) - 1.0) < 1e-9 })
    }
}
