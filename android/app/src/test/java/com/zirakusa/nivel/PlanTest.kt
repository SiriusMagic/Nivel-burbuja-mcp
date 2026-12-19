package com.zirakusa.nivel

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Area.Point
import com.zirakusa.nivel.data.Plan
import com.zirakusa.nivel.ui.AreaState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Plano»: the page laid out from a shape, its SVG, the walls and volume, and the triangle placed from its sides. */
class PlanTest {
    private val room = listOf(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 3.0), Point(0.0, 3.0))

    @Test fun aRoomOnAPage() {
        val shape = Area.polygon(room).shape!!
        val d = Plan.drawing(room, shape, "Sala", height = 2.5)
        assertTrue(Plan.fits(d)); assertEquals(4, d.corners.size)
        assertEquals(0.5, d.scaleMetres, 1e-9)
        // y goes down on the page: the corner at y = 3 m is above the one at y = 0.
        assertTrue(d.corners[3].second < d.corners[0].second)
        val texts = d.labels.map { it.text }
        assertTrue("4,00 m" in texts); assertTrue("3,00 m" in texts); assertTrue("A" in texts && "D" in texts)
        assertTrue(texts.any { it == "Paredes: 35,00 m² (techo a 2,50 m)" }); assertTrue(texts.any { it == "Volumen: 30,00 m³" })
        // Each side's length sits outside the room.
        val four = d.labels.first { it.text == "4,00 m" }
        assertTrue(four.y > d.corners[0].second || four.y < d.corners[3].second)
        assertFalse(Plan.drawing(room, shape, "Sala").labels.any { it.text.startsWith("Paredes") })
    }

    @Test fun svgIsEscapedAndWellFormed() {
        val shape = Area.polygon(room).shape!!
        val svg = Plan.svg(Plan.drawing(room, shape, "<script>alert(\"x\")</script> & co"))
        assertTrue(svg.startsWith("<svg")); assertTrue(svg.trimEnd().endsWith("</svg>"))
        assertFalse(svg.contains("<script>")); assertTrue(svg.contains("&lt;script&gt;alert(&quot;x&quot;)"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream())
    }

    @Test fun trianglesWallsAndGrid() {
        val t = Plan.triangleCorners(3.0, 4.0, 5.0)!!
        assertEquals(6.0, Area.polygon(t).shape!!.area, 1e-9)
        assertEquals(5.0, Area.distance(t[0], t[1]), 1e-9); assertEquals(3.0, Area.distance(t[1], t[2]), 1e-9); assertEquals(4.0, Area.distance(t[2], t[0]), 1e-9)
        assertNull(Plan.triangleCorners(1.0, 1.0, 5.0))
        val r = Plan.room(Area.polygon(room).shape!!, 2.4)!!
        assertEquals(33.6, r.walls, 1e-9); assertEquals(28.8, r.volume, 1e-9)
        assertNull(Plan.room(Area.polygon(room).shape!!, -1.0)); assertNull(Plan.room(Area.polygon(room).shape!!, null))
        assertEquals(0.25, Plan.gridStep(3.0), 1e-9); assertEquals(1.0, Plan.gridStep(12.0), 1e-9); assertEquals(10.0, Plan.gridStep(80.0), 1e-9)
        assertEquals("A", Plan.letter(0)); assertEquals("Z", Plan.letter(25)); assertEquals("A1", Plan.letter(26))
        // A long, thin shape (a corridor of 30 × 1 m) still fits.
        val corridor = listOf(Point(0.0, 0.0), Point(30.0, 0.0), Point(30.0, 1.0), Point(0.0, 1.0))
        assertTrue(Plan.fits(Plan.drawing(corridor, Area.polygon(corridor).shape!!, "Pasillo")))
    }

    @Test fun thePageOfTheArea() {
        val area = AreaState()
        assertNull(area.plan("Plano"))
        area.kind = AreaState.Kind.TRIANGLE
        area.sides[0] = "3"; area.sides[1] = "4"; area.sides[2] = "5"; area.planHeight = "2,5"
        val d = area.plan("Plano")
        assertNotNull(d); assertEquals(3, d!!.corners.size); assertEquals("Plano", d.labels.first().text)
        area.planTitle = "  Terraza  "
        assertEquals("Terraza", area.plan("Plano")!!.labels.first().text)
    }
}
