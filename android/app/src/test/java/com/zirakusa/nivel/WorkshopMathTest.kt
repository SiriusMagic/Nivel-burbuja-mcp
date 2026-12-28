package com.zirakusa.nivel

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Convert
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.Dxf
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Miter
import com.zirakusa.nivel.data.PhotoScale
import com.zirakusa.nivel.data.PhotoScale.Px
import com.zirakusa.nivel.data.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The workshop tools: calculator, converter, cut lists, mitre, measuring on a photo, plan openings and DXF. */
class WorkshopMathTest {
    private fun calc(text: String) = Calc.evaluate(text)
    private fun err(text: String): String = try { calc(text); fail("«$text» should fail"); "" } catch (e: Calc.Error) { e.code }

    @Test fun calculatorWithFractionsAndUnits() {
        assertEquals(7.0, calc("1 + 2 * 3").value, 1e-12)
        assertEquals(9.0, calc("(1 + 2) * 3").value, 1e-12)
        assertEquals(3.5, calc("3,5").value, 1e-12)
        assertEquals(0.1875, calc("3/16").value, 1e-12)
        assertEquals(72.1875, calc("72 3/16").value, 1e-12)
        assertEquals(-2.0, calc("−4 ÷ 2").value, 1e-12)
        assertEquals(8.0, calc("2^3").value, 1e-12)
        assertEquals(1.0, calc("sin(90)").value, 1e-12)
        assertEquals(Math.PI * 4, calc("pi * 2^2").value, 1e-12)
        // Lengths: «5' 7 1/2"» is 67,5 inches; adding metres and centimetres; areas and volumes.
        calc("5' 7 1/2\"").let { assertEquals(1, it.dim); assertEquals(67.5 * 0.0254, it.value, 1e-12) }
        assertEquals(1.2, calc("1 m 20 cm").value, 1e-12)
        assertEquals(1.25, calc("1 m + 250 mm").value, 1e-12)
        calc("3 m * 4 m").let { assertEquals(2, it.dim); assertEquals(12.0, it.value, 1e-12) }
        calc("2 m * 3 m * 0,5 m").let { assertEquals(3, it.dim); assertEquals(3.0, it.value, 1e-12) }
        assertEquals(0, calc("12 m2 / 3 m / 4 m").dim)
        assertEquals(2.0, calc("sqrt(4 m2)").value, 1e-12)
        assertEquals(2, calc("(2 + 1) ft * 1 ft").dim)
        assertEquals(10.0, Calc.evaluate("ancho * 2") { if (it == "ancho") Calc.Quantity(5.0) else null }.value, 1e-12)
        assertEquals("UNITS_MISMATCH", err("1 m + 2"))
        assertEquals("DIVIDE_BY_ZERO", err("1 / 0"))
        assertEquals("BAD_EXPRESSION", err("1 +"))
        assertEquals("BAD_EXPRESSION", err("(1 + 2"))
        assertEquals("BAD_EXPRESSION", err("2; DROP TABLE"))
        assertEquals("UNKNOWN_NAME", err("alto * 2"))
        assertEquals("NOT_A_NUMBER", err("sqrt(-1)"))
        assertEquals("BAD_EXPRESSION", err(""))
        assertEquals("TOO_LONG", err("1+".repeat(300) + "1"))
        assertEquals("TOO_DEEP", err("(".repeat(60) + "1" + ")".repeat(60)))
        assertEquals("1,70 m", Calc.text(calc("5' 7\""), LengthUnit.M))
        assertEquals("5,58 ft  (5′ 7″)", Calc.text(calc("5' 7\""), LengthUnit.FT))
        assertEquals("0,1875", Calc.text(calc("3/16"), LengthUnit.M))
        assertEquals(setOf("ancho", "alto"), Calc.names("ancho * alto + 2 m"))
    }

    @Test fun converter() {
        assertEquals(30.48, Convert.convert(Convert.Category.LENGTH, 1.0, "ft", "cm")!!, 1e-9)
        assertEquals(10.7639, Convert.convert(Convert.Category.AREA, 1.0, "m2", "ft2")!!, 1e-4)
        assertEquals(212.0, Convert.convert(Convert.Category.TEMPERATURE, 100.0, "c", "f")!!, 1e-9)
        assertEquals(-40.0, Convert.convert(Convert.Category.TEMPERATURE, -40.0, "f", "c")!!, 1e-9)
        assertEquals(100.0, Convert.convert(Convert.Category.ANGLE, 45.0, "deg", "percent")!!, 1e-9)
        assertEquals(45.0, Convert.convert(Convert.Category.ANGLE, 1000.0, "mm_per_m", "deg")!!, 1e-9)
        assertNull(Convert.convert(Convert.Category.ANGLE, 90.0, "deg", "percent"))
        assertEquals(14.5038, Convert.convert(Convert.Category.PRESSURE, 1.0, "bar", "psi")!!, 1e-4)
        assertNull(Convert.convert(Convert.Category.LENGTH, 1.0, "ft", "kg"))
        assertNull(Convert.convert(Convert.Category.LENGTH, Double.NaN, "ft", "m"))
    }

    @Test fun boardCutList() {
        val pieces = listOf(1200.0, 800.0, 800.0, 600.0, 400.0, 2500.0, 3000.0).mapIndexed { i, l -> Cuts.Piece("P${i + 1}", l) }
        val plan = Cuts.boards(listOf(2400.0, 2440.0), pieces, kerf = 3.0)
        assertEquals(listOf("P7", "P6"), plan.unplaced.map { it.label }.sorted().reversed())   // longer than any board
        assertEquals(2, plan.boards.size)
        plan.boards.forEach { b -> assertTrue(b.used <= b.stock); assertEquals(b.pieces.sumOf { it.length } + 3.0 * (b.pieces.size - 1), b.used, 1e-9) }
        assertEquals(3800.0, plan.piecesTotal, 1e-9)
        assertTrue(plan.waste in 0.0..1.0)
        val csv = Cuts.csv(plan)
        assertTrue(csv.startsWith("tabla;largo_mm;pieza")); assertTrue(csv.contains("sin_tabla;;P7;3000"))
        assertEquals("'=SUM(A1)", Cuts.safe("=SUM(A1)"))
    }

    @Test fun sheetCutList() {
        val parts = List(4) { Cuts.Part("A$it", 1200.0, 600.0) } + listOf(Cuts.Part("B", 2000.0, 1000.0), Cuts.Part("XL", 3000.0, 3000.0))
        val plan = Cuts.sheets(2440.0, 1220.0, parts, kerf = 4.0, rotate = true)
        assertEquals(listOf("XL"), plan.unplaced.map { it.label })
        // Nothing overlaps or goes off the sheet.
        plan.sheets.forEach { s ->
            s.placed.forEach { p -> assertTrue(p.x >= 0 && p.y >= 0 && p.x + p.width <= 2440 + 1e-9 && p.y + p.height <= 1220 + 1e-9) }
            for (i in s.placed.indices) for (j in i + 1 until s.placed.size) {
                val a = s.placed[i]; val b = s.placed[j]
                assertFalse(a.x < b.x + b.width && b.x < a.x + a.width && a.y < b.y + b.height && b.y < a.y + a.height)
            }
        }
        assertEquals(5, plan.sheets.sumOf { it.placed.size })
        assertEquals(2, plan.sheets.size)
        val vertical = Cuts.sheets(2440.0, 1220.0, parts.dropLast(1), kerf = 4.0, rotate = false, horizontal = false)
        assertEquals(5, vertical.sheets.sumOf { it.placed.size }); assertTrue(vertical.waste in 0.0..1.0)
        assertTrue(Cuts.csv(plan).lines().first() == "plancha;pieza;x_mm;y_mm;ancho_mm;alto_mm;girada")
    }

    /** 40 lists at random: every piece once, inside its board with its cuts, the same plan each time, and never more stock than the simple way. */
    @Test(timeout = 60_000) fun boardsNeverUseMoreThanTheSimpleWay() {
        val r = kotlin.random.Random(3); var simple = 0.0; var now = 0.0; var slowest = 0L
        repeat(40) { n ->
            val stock = if (n % 2 == 0) listOf(6000.0) else listOf(2440.0, 3050.0, 3660.0); val kerf = if (n % 5 == 0) 2.5 else 3.0
            val pieces = List(r.nextInt(2, 60)) { Cuts.Piece("P$it", r.nextInt(50, 475) * 5.0 + if (n % 7 == 0) 0.4 else 0.0) }
            val at = System.nanoTime(); val plan = Cuts.boards(stock, pieces, kerf); slowest = maxOf(slowest, System.nanoTime() - at)
            assertEquals(pieces.sortedBy { it.label }, plan.boards.flatMap { it.pieces }.sortedBy { it.label }); assertTrue(plan.unplaced.isEmpty())
            plan.boards.forEach { b ->
                assertTrue(b.stock in stock); assertTrue(b.pieces.isNotEmpty())
                assertEquals(b.pieces.sumOf { it.length } + kerf * (b.pieces.size - 1), b.used, 1e-6); assertTrue(b.used <= b.stock + 1e-9)
            }
            assertEquals(plan, Cuts.boards(stock, pieces, kerf))
            // First fit decreasing, as it was before 1.2.0.
            val open = ArrayList<Double>()
            pieces.sortedByDescending { it.length }.forEach { p -> val i = open.indexOfFirst { it + kerf + p.length <= stock.last() + 1e-9 }; if (i < 0) open += p.length else open[i] += kerf + p.length }
            val before = open.sumOf { u -> stock.first { it + 1e-9 >= u } }
            assertTrue("$n", plan.stockTotal <= before + 1e-6); simple += before; now += plan.stockTotal
        }
        println("listones: antes $simple mm, ahora $now mm; la lista más lenta ${slowest / 1_000_000} ms")
        assertTrue("$simple $now", now < simple * 0.995)
        // 5+3+2 and 4+4+2: the longest-first way puts 5+4 together and needs a third bar.
        assertEquals(2, Cuts.boards(listOf(6000.0), listOf(5, 4, 4, 3, 2, 2).map { Cuts.Piece("$it", it * 600.0) }, 0.0).boards.size)
    }

    /** Whether [placed] can be cut out of the rectangle with cuts that go right across, [kerf] wide: what a table saw can do. */
    private fun guillotine(placed: List<Cuts.Placed>, x0: Double, y0: Double, x1: Double, y1: Double, kerf: Double): Boolean {
        if (placed.size <= 1) return placed.all { it.x >= x0 - 1e-6 && it.y >= y0 - 1e-6 && it.x + it.width <= x1 + 1e-6 && it.y + it.height <= y1 + 1e-6 }
        for (p in placed) {
            val cx = p.x + p.width
            val (a, rest) = placed.partition { it.x + it.width <= cx + 1e-6 }
            if (rest.isNotEmpty() && rest.all { it.x >= cx + kerf - 1e-6 }) return guillotine(a, x0, y0, cx, y1, kerf) && guillotine(rest, cx + kerf, y0, x1, y1, kerf)
            val cy = p.y + p.height
            val (b, under) = placed.partition { it.y + it.height <= cy + 1e-6 }
            if (under.isNotEmpty() && under.all { it.y >= cy + kerf - 1e-6 }) return guillotine(b, x0, y0, x1, cy, kerf) && guillotine(under, x0, cy + kerf, x1, y1, kerf)
        }
        return false
    }

    @Test(timeout = 60_000) fun sheetsSaveWithoutImpossibleCuts() {
        val r = kotlin.random.Random(5); var strips = 0; var both = 0; var now = 0; var slowest = 0L
        repeat(60) { n ->
            val kinds = List(r.nextInt(2, 8)) { r.nextInt(15, 120) * 10.0 to r.nextInt(15, 90) * 10.0 }; val rotate = n % 3 != 0
            val parts = kinds.flatMapIndexed { k, (w, h) -> List(r.nextInt(1, 9)) { Cuts.Part("$k-$it", w, h) } }
            val at = System.nanoTime(); val plan = Cuts.sheets(2440.0, 1220.0, parts, 3.0, rotate, Cuts.Way.SAVE); slowest = maxOf(slowest, System.nanoTime() - at)
            assertEquals(parts.map { it.label }.sorted(), plan.sheets.flatMap { s -> s.placed.map { it.part.label } }.sorted())
            plan.sheets.forEach { s ->
                assertTrue("$n", guillotine(s.placed, 0.0, 0.0, 2440.0, 1220.0, 3.0))
                s.placed.forEach { assertEquals(if (it.rotated) it.part.height to it.part.width else it.part.width to it.part.height, it.width to it.height); assertTrue(rotate || !it.rotated) }
            }
            assertEquals(plan, Cuts.sheets(2440.0, 1220.0, parts, 3.0, rotate, Cuts.Way.SAVE))
            val a = Cuts.sheets(2440.0, 1220.0, parts, 3.0, rotate, Cuts.Way.ACROSS).sheets.size; val b = Cuts.sheets(2440.0, 1220.0, parts, 3.0, rotate, Cuts.Way.DOWN).sheets.size
            assertTrue(plan.sheets.size <= minOf(a, b)); strips += a; both += minOf(a, b); now += plan.sheets.size
        }
        println("tableros: tiras a lo ancho $strips, la mejor de las dos $both, ahora $now; la lista más lenta ${slowest / 1_000_000} ms")
        assertTrue(now < both)
        val big = Cuts.sheets(2440.0, 1220.0, listOf(Cuts.Part("XL", 3000.0, 3000.0), Cuts.Part("A", 100.0, 100.0)), 3.0, true, Cuts.Way.SAVE)
        assertEquals(listOf("XL"), big.unplaced.map { it.label }); assertEquals(1, big.sheets.size)
    }

    /** The longest list allowed, with the most awkward sizes, doesn't hold the screen. */
    @Test(timeout = 60_000) fun longListsStayQuick() {
        val r = kotlin.random.Random(9)
        val pieces = List(Cuts.MAX_PIECES) { Cuts.Piece("$it", r.nextInt(3000, 30000) / 10.0) }; val parts = List(Cuts.MAX_PIECES) { Cuts.Part("$it", r.nextInt(100, 1200) + 0.5, r.nextInt(100, 900) + 0.5) }
        val at = System.nanoTime()
        assertEquals(500, Cuts.boards(listOf(3000.0, 6000.0, 12000.0), pieces, 3.2).boards.sumOf { it.pieces.size }); val mid = System.nanoTime()
        assertEquals(500, Cuts.sheets(2440.0, 1220.0, parts, 3.2, true, Cuts.Way.SAVE).sheets.sumOf { it.placed.size }); val end = System.nanoTime()
        println("500 piezas: listones ${(mid - at) / 1_000_000} ms, tableros ${(end - mid) / 1_000_000} ms")
    }

    @Test fun mitreCuts() {
        Miter.cut(90.0)!!.let { assertEquals(45.0, it.edgeAngle, 1e-9); assertEquals(45.0, it.sawMiter, 1e-9) }
        Miter.cut(135.0)!!.let { assertEquals(67.5, it.edgeAngle, 1e-9); assertEquals(22.5, it.sawMiter, 1e-9) }
        assertEquals(135.0, Miter.polygonCorner(8)!!, 1e-9); assertNull(Miter.polygonCorner(2))
        assertNull(Miter.cut(0.0)); assertNull(Miter.cut(400.0))
        // Crown moulding at a 90° corner: 38° spring → mitre 31,62°, bevel 33,86°; 45° → 35,26° and 30°.
        Miter.compound(90.0, 38.0)!!.let { assertEquals(31.62, it.miter, 0.01); assertEquals(33.86, it.bevel, 0.01) }
        Miter.compound(90.0, 45.0)!!.let { assertEquals(35.26, it.miter, 0.01); assertEquals(30.0, it.bevel, 0.01) }
        assertEquals(170.0, Miter.cornerFromIncline(-10.0)!!, 1e-9); assertNull(Miter.cornerFromIncline(0.0))
    }

    @Test fun measuringOnAPhoto() {
        val scale = PhotoScale.Scale.of(Px(0.0, 0.0), Px(200.0, 0.0), 1.0)!!   // 200 px = 1 m
        assertEquals(2.5, PhotoScale.length(scale, Px(0.0, 0.0), Px(300.0, 400.0))!!, 1e-9)
        assertNull(PhotoScale.Scale.of(Px(1.0, 1.0), Px(1.0, 1.0), 1.0))
        // A door 0,8 × 2 m photographed at an angle: its four corners map back to a true rectangle.
        val door = listOf(Px(100.0, 100.0), Px(300.0, 140.0), Px(310.0, 520.0), Px(90.0, 600.0))
        val persp = PhotoScale.Perspective.of(door, 0.8, 2.0)!!
        assertEquals(0.8, PhotoScale.length(persp, door[0], door[1])!!, 1e-9)
        assertEquals(2.0, PhotoScale.length(persp, door[1], door[2])!!, 1e-9)
        assertEquals(Math.hypot(0.8, 2.0), PhotoScale.length(persp, door[0], door[2])!!, 1e-9)
        assertEquals(90.0, PhotoScale.angle(persp, door[0], door[1], door[2])!!, 1e-6)
        assertEquals(1.6, PhotoScale.area(persp, door).shape!!.area, 1e-9)
        assertNull(PhotoScale.Perspective.of(listOf(Px(0.0, 0.0), Px(1.0, 0.0), Px(2.0, 0.0), Px(3.0, 0.0)), 1.0, 1.0))
    }

    @Test fun planWithWallsDoorsWindowsAndDxf() {
        val room = listOf(Area.Point(0.0, 0.0), Area.Point(4.0, 0.0), Area.Point(4.0, 3.0), Area.Point(0.0, 3.0))
        val door = Plan.Opening(0, Plan.OpeningKind.DOOR, 0.5, 0.9)
        val window = Plan.Opening(2, Plan.OpeningKind.WINDOW, 1.0, 1.2)
        assertTrue(Plan.fits(room, door)); assertFalse(Plan.fits(room, door.copy(offset = 3.5))); assertFalse(Plan.fits(room, door.copy(side = 9)))
        // The walls' outside face, 0,2 m out: a 4,4 × 3,4 rectangle round the room.
        val outer = Plan.outline(room, 0.2)
        assertEquals(Area.Point(-0.2, -0.2).x, outer[0].x, 1e-9); assertEquals(-0.2, outer[0].y, 1e-9)
        assertEquals(4.2, outer[2].x, 1e-9); assertEquals(3.2, outer[2].y, 1e-9)
        assertEquals(14.96, Area.polygon(outer).shape!!.area, 1e-9)
        // The door swings into the room (y > 0 above the bottom side).
        val (gap, lines) = Plan.symbol(room, door)
        assertEquals(0.5, gap.first.x, 1e-9); assertEquals(1.4, gap.second.x, 1e-9)
        assertEquals(0.9, lines[0].second.y, 1e-9)
        val shape = Area.polygon(room).shape!!
        val d = Plan.drawing(room, shape, "Sala", openings = listOf(door, window, door.copy(offset = 9.0)), wall = 0.2, unit = LengthUnit.CM)
        assertEquals(2, d.marks.size); assertEquals(4, d.outer.size); assertTrue(d.labels.any { it.text == "400,0 cm" })
        val svg = Plan.svg(d)
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream())
        val dxf = Dxf.plan(room, listOf(door, window), 0.2, "Salón")
        assertTrue(dxf.startsWith("0\nSECTION\n")); assertTrue(dxf.trimEnd().endsWith("EOF"))
        assertTrue(dxf.contains("PUERTAS")); assertTrue(dxf.contains("VENTANAS")); assertTrue(dxf.contains("\nSalon\n"))
        assertTrue(dxf.all { it.code < 128 })
        // The bottom side is cut by the door: two wall pieces, 0–0,5 and 1,4–4.
        assertTrue(dxf.contains("10\n1.4000\n20\n0.0000"))
    }
}
