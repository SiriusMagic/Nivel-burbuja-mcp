package com.zirakusa.nivel

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.BuildTrades
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.Favourites
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.MaterialStore
import com.zirakusa.nivel.data.ProjectStore
import com.zirakusa.nivel.data.Room
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

/** «Calculadoras de obra» against sums done by hand, and the room, materials, projects and favourites. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuildTest {
    private val metric = Build.System.of(LengthUnit.M); private val imperial = Build.System.of(LengthUnit.FT)
    private fun outs(id: String, vararg t: Pair<String, String>, s: Build.System = metric) = Build.find(id)!!.let { d -> d.formula(Build.values(d, t.toMap(), s)) }
    private fun run(id: String, vararg t: Pair<String, String>, s: Build.System = metric) = outs(id, *t, s = s)!!.associate { it.key to it.value }
    private fun Map<String, Double>.has(key: String, v: Double, e: Double = 1e-3) = assertEquals(key, v, getValue(key), e)

    /** Every calculator works as it opens, in both systems, and can be drawn. */
    @Test fun everyoneOpensWithAnAnswerAndADrawing() {
        assertEquals(Build.all.size, Build.all.map { it.id }.toSet().size); assertTrue(Build.Group.entries.all { g -> Build.all.any { it.group == g } })
        for (d in Build.all) for (s in listOf(metric, imperial)) {
            val options = d.inputs.firstOrNull { it.kind == Build.Kind.CHOICE }.let { c -> c?.options?.map { mapOf(c.key to it) } ?: listOf(emptyMap()) }
            for (o in options) {
                val v = Build.values(d, o, s); val out = d.formula(v)
                assertNotNull("${d.id} $o", out); assertTrue(d.id, out!!.all { it.value.isFinite() && Build.text(it, s).isNotEmpty() })
                val marks = d.sketch(v).marks; assertTrue(d.id, marks.size >= 2)
                marks.filterIsInstance<Build.Dim>().forEach { m -> assertTrue("${d.id} ${m.key}", d.inputs.any { it.key == m.key } || out.any { it.key == m.key }) }
            }
        }
    }

    @Test fun areasConcreteAndGround() {
        run("area", "length" to "4", "width" to "3").let { it.has("area", 12.0); it.has("perimeter", 14.0) }
        run("area", "shape" to "ring", "diameter" to "2", "inner" to "1").has("area", 0.75 * PI); assertNull(outs("area", "shape" to "ring", "diameter" to "1", "inner" to "1"))
        run("area", "shape" to "trapezoid", "base_a" to "4", "base_b" to "2", "height" to "3").has("area", 9.0)
        run("volume", "shape" to "cone", "diameter" to "2", "height" to "3").has("volume", PI)
        // 4 × 3 m × 10 cm = 1,2 m³; + 10 % = 1,32; ÷ 0,012 = 110 bags.
        run("slab", "length" to "4", "width" to "3", "thickness" to "10").let { it.has("volume", 1.32); it.has("bags", 110.0) }
        // 12 × 10 ft × 4 in = 40 ft³; no waste; 0.6 ft³ a bag → 66.7 → 67.
        run("slab", "waste" to "0", s = imperial).let { it.has("volume", 40 * 0.3048.pow(3), 1e-6); it.has("bags", 67.0) }
        run("column", "diameter" to "30", "height" to "2,5", "count" to "4", "waste" to "0").has("volume", PI * 0.0225 * 10)
        run("footing", "length" to "10", "width" to "40", "depth" to "30", "waste" to "0").has("volume", 1.2)
        run("gravel", "length" to "5", "width" to "2", "depth" to "10", "waste" to "0").let { it.has("volume", 1.0); it.has("weight", 1.6) }
        // 5 × 2 × 1 straight = 10 m³; at 1:1 the top is 7 × 4: 1/6·(10 + 4·18 + 28) = 18,333.
        run("excavation").let { it.has("volume", 10.0); it.has("loose", 12.5) }; run("excavation", "batter" to "1").let { it.has("volume", 110 / 6.0); it.has("top_length", 7.0) }
    }

    @Test fun stairsWallsAndRoofs() {
        // 2,70 m at 18 cm at most: 15 risers of 18; 14 treads of 28 = 3,92 m; stringer √(3,92² + 2,7²).
        run("stairs").let { it.has("risers", 15.0); it.has("riser_real", 0.18); it.has("treads", 14.0); it.has("run", 3.92); it.has("stringer", sqrt(3.92 * 3.92 + 2.7 * 2.7)); it.has("comfort", 0.64) }
        run("stairs", "rise" to "9 ft", "riser" to "7 3/4 in", s = imperial).let { it.has("risers", 14.0); it.has("riser_real", 108 / 14.0 * Emt.INCH) }
        assertNull(outs("stairs", "rise" to "10 cm"))
        // 12 ft at 16 in: 9 spaces, 10 studs; a corner and a door add 4.
        run("studs", s = imperial).let { it.has("studs", 10.0); it.has("plate_length", 36 * 0.3048) }; run("studs", "corners" to "1", "doors" to "1", s = imperial).has("studs", 14.0)
        // 4 × 2,5 = 10 m² both sides less 2 = 16… (10 − 2) × 2 = 16; + 10 % ÷ 2,88 = 6,1 → 7.
        run("boards", "sides" to "2", "openings" to "2").let { it.has("area", 16.0); it.has("sheets", 7.0) }; assertNull(outs("boards", "openings" to "50"))
        run("pitch", "rise" to "4 ft", "run" to "12 ft").let { it.has("per12", 4.0); it.has("angle", 18.435); it.has("percent", 33.333) }
        // 24 ft span, 6/12, no ridge or overhang: run 12 ft × 1,1180 = 13,416 ft; 6 ft up.
        run("rafter", "span" to "24 ft", "pitch12" to "6", "overhang" to "0", "ridge" to "0").let { it.has("rafter", 13.4164 * 0.3048); it.has("ridge_height", 6 * 0.3048) }
        run("roof_area", "length" to "10", "width" to "8", "pitch12" to "12").has("area", 80 * sqrt(2.0))
    }

    @Test fun masonryTilePaintAndRailings() {
        // 40 × 20 cm cells: 12,5 blocks a m²; 10 m² → 125, + 10 % → 138.
        run("masonry").let { it.has("area", 10.0); it.has("units", 138.0); it.has("mortar", 10 * 0.19 * (1 - 0.39 * 0.19 / 0.08) * 1.1) }
        run("tile", "joint" to "0", "waste" to "0").let { it.has("tiles", 67.0); it.has("boxes", 9.0); it.has("grout", 0.0) }
        run("paint", "openings" to "5").let { it.has("area", 30.0); it.has("paint", 6.0) }
        // 350 ft²/gal: 46 × 8 = 368 ft² twice = 736 → 2.103 gal.
        assertEquals("2,1 gal", Build.text(outs("paint", s = imperial)!!.last(), imperial))
        // 2 m, bars of 2 cm, 10 cm at most: (200 − 10) / 12 = 15,8 → 16 bars; gaps (200 − 32) / 17 = 9,88 cm.
        run("balusters").let { it.has("bars", 16.0); it.has("gap", 1.68 / 17); it.has("step", 1.68 / 17 + 0.02) }
        run("balusters", "length" to "0.08").has("bars", 0.0)
    }

    @Test fun electricity() {
        run("ohm").let { it.has("ohms", 12.0); it.has("watts", 1200.0) }
        run("ohm", "volts" to "", "amps" to "", "ohms" to "12", "watts" to "1200").let { it.has("volts", 120.0); it.has("amps", 10.0) }
        run("ohm", "volts" to "240", "amps" to "", "watts" to "4800").has("amps", 20.0)
        assertNull(outs("ohm", "ohms" to "3")); assertNull(outs("ohm", "volts" to ""))
        run("power", "phase" to "three", "volts" to "208", "amps" to "10", "factor" to "0.9").has("watts", 208 * 10 * sqrt(3.0) * 0.9)
        // Published 75 °C stranded copper: 14 → 3.14, 12 → 1.98, 8 → 0.778 Ω per 1000 ft.
        assertEquals(3.14, BuildTrades.ohmsPerKft("14"), 0.02); assertEquals(1.98, BuildTrades.ohmsPerKft("12"), 0.02); assertEquals(0.778, BuildTrades.ohmsPerKft("8"), 0.005)
        assertEquals(211_600.0, BuildTrades.circularMils("4/0"), 1.0); assertEquals(105_500.0, BuildTrades.circularMils("1/0"), 100.0)
        // 100 ft at 15 A in 12 AWG with 1.98: 2 × 15 × 0.198 = 5.94 V, 4.95 %.
        run("voltage_drop", "ohms_kft" to "1.98", s = imperial).let { it.has("drop", 5.94); it.has("percent", 4.95); it.has("drop_ok", 0.0) }
        run("voltage_drop", "gauge" to "6", s = imperial).has("drop_ok", 1.0)
        // Three 12 AWG in 1/2 EMT: 0.0399 / 0.304 = 13.1 %; at 40 % nine fit.
        run("conduit_fill").let { it.has("fill", 13.125); it.has("limit", 40.0); it.has("most", 9.0); it.has("fill_ok", 1.0) }
        run("conduit_fill", "count1" to "10").has("fill_ok", 0.0); run("conduit_fill", "count1" to "1").has("limit", 53.0); run("conduit_fill", "count1" to "1", "count2" to "1").has("limit", 31.0)
        run("conduit_fill", "wire1" to "other", "diameter1" to "0.2 in", "count1" to "1").has("fill", PI * 0.01 / 0.304 * 100)
    }

    @Test fun plumbingAndFits() {
        run("pipe_fall", "length" to "6", "slope" to "2").has("fall", 0.12)
        run("offset", "offset" to "30").let { it.has("travel", 0.3 * sqrt(2.0)); it.has("run", 0.3); it.has("multiplier", sqrt(2.0)) }
        // 3-4-5: 30 up and 40 across is 50 of true offset.
        run("rolling_offset").let { it.has("true_offset", 0.5); it.has("travel", 0.5 * sqrt(2.0)); it.has("turn", 53.130) }
        run("parallel_bends").let { it.has("last_radius", 0.25); it.has("first_arc", 0.15 * PI / 2); it.has("arc_step", 0.05 * PI / 2) }
        run("fits_door").let { it.has("fits", 2.0); it.has("spare", 0.0) }
        run("fits_door", "door_width" to "75").let { it.has("fits", 0.0); it.has("missing", 0.05) }
        // A 210 × 10 board in a 80 × 200 opening: only on the slant (the diagonal is 215).
        assertEquals(1, BuildTrades.fits(210.0, 5.0, 80.0, 200.0)); assertEquals(0, BuildTrades.fits(214.0, 20.0, 80.0, 200.0)); assertEquals(2, BuildTrades.fits(80.0, 200.0, 200.0, 80.0)); assertEquals(0, BuildTrades.fits(90.0, 85.0, 80.0, 200.0))
        // The classic pole: two halls of 1 m let 2√2 m round when it has no width; every 1 of width takes 2 of length.
        assertEquals(2 * sqrt(2.0), BuildTrades.longestRoundCorner(1.0, 1.0, 0.0), 1e-6); assertEquals(2 * sqrt(2.0) - 1.0, BuildTrades.longestRoundCorner(1.0, 1.0, 0.5), 1e-6)
        assertEquals((1 + 2.0.pow(2 / 3.0)).pow(1.5), BuildTrades.longestRoundCorner(1.0, 2.0, 0.0), 1e-6); assertEquals(0.0, BuildTrades.longestRoundCorner(1.0, 1.0, 1.0), 0.0)
        // A sofa of 200 × 90 × 80 stood on end goes round where it does not lying down.
        run("fits_corner").has("fits", 2.0); run("fits_corner", "ceiling" to "150").has("fits", 0.0); run("fits_corner", "ceiling" to "50").has("fits", 0.0)
    }

    /** Which starting values are only the usual ones: the CHANGELOG lists these same fields. */
    @Test fun typicalValuesAreMarked() {
        fun of(t: Build.Typical) = Build.all.associate { d -> d.id to d.inputs.filter { it.typical == t }.map { it.key }.toSet() }.filterValues { it.isNotEmpty() }
        assertEquals(mapOf("slab" to setOf("bag_yield"), "footing" to setOf("bag_yield"), "column" to setOf("bag_yield"), "boards" to setOf("sheet_height", "sheet_width"), "rafter" to setOf("ridge"), "roof_area" to setOf("pack"),
            "masonry" to setOf("unit_length", "unit_height", "thickness"), "tile" to setOf("tile_length", "tile_width", "thickness", "per_box"), "paint" to setOf("coverage"), "gravel" to setOf("density"), "balusters" to setOf("bar"),
            "conduit_fill" to setOf("diameter1", "diameter2")), of(Build.Typical.PRODUCT))
        assertEquals(mapOf("slab" to setOf("waste"), "footing" to setOf("waste"), "column" to setOf("waste"), "stairs" to setOf("riser", "tread"), "studs" to setOf("spacing", "plates"), "boards" to setOf("waste"), "roof_area" to setOf("waste"),
            "masonry" to setOf("joint", "waste"), "tile" to setOf("joint", "waste"), "paint" to setOf("coats"), "gravel" to setOf("waste"), "excavation" to setOf("swell"), "balusters" to setOf("max_gap"), "pipe_fall" to setOf("slope")), of(Build.Typical.PRACTICE))
    }

    @Test fun readsWhatIsTyped() {
        val d = Build.find("slab")!!; val t = d.inputs.first { it.key == "thickness" }
        assertEquals(0.1, Build.read(t, "10", metric)!!, 1e-9); assertEquals(0.1016, Build.read(t, "4", imperial)!!, 1e-9); assertEquals(0.1016, Build.read(t, "4 in", metric)!!, 1e-9)
        listOf("", "x", "-3", "0", "3 m2", "1/0").forEach { assertNull(it, Build.read(t, it, metric)) }
        assertEquals("width", runCatching { Build.values(d, mapOf("width" to "x"), metric) }.exceptionOrNull()!!.message)
        assertEquals("shape", runCatching { Build.values(Build.find("area")!!, mapOf("shape" to "star"), metric) }.exceptionOrNull()!!.message)
        assertNull(Build.read(Build.find("studs")!!.inputs.first { it.key == "corners" }, "1,5", metric))
        assertEquals(listOf("shape", "diameter"), Build.asked(Build.find("area")!!, mapOf("shape" to "circle")).map { it.key })
        assertNull(Build.find("nada"))
    }

    @Test fun roomByHand() {
        fun w(d: Emt.Dir, l: Double) = Room.Wall(d, l)
        // An L: 4 across, 2 up, 2 back, 2 up, 2 back; the last wall closes 4.
        val r = Room.solve(listOf(w(Emt.Dir.RIGHT, 4.0), w(Emt.Dir.UP, 2.0), w(Emt.Dir.LEFT, 2.0), w(Emt.Dir.UP, 2.0), w(Emt.Dir.LEFT, 2.0)))
        assertEquals(12.0, r.shape!!.area, 1e-9); assertEquals(4.0, r.closing, 1e-9); assertEquals(16.0, r.shape.perimeter, 1e-9); assertEquals(40.0, Room.wallArea(r.shape, 2.5), 1e-9)
        assertEquals(0.0, Room.solve(listOf(w(Emt.Dir.RIGHT, 4.0), w(Emt.Dir.UP, 3.0), w(Emt.Dir.LEFT, 1.0), w(Emt.Dir.LEFT, 3.0), w(Emt.Dir.DOWN, 3.005))).closing, 0.0)
        assertEquals(Area.Problem.FEW_POINTS, Room.solve(listOf(w(Emt.Dir.RIGHT, 4.0))).problem)
    }

    @Test fun materialsProjectsAndFavourites() {
        val kv = MapValues(); val m = MaterialStore(kv)
        val a = m.add(" Sacos ", "110", "Losa", 1)!!; m.add("=HACK()", "2", "", 2); assertNull(m.add("  ", "", "", 3))
        m.toggle(a); assertTrue(m.list()[0].done); assertEquals("Sacos", m.list()[0].name)
        assertEquals("\"✓\";\"a\"\r\n\"x\";\"Sacos\";\"110\";\"Losa\"\r\n\"\";\"'=HACK()\";\"2\";\"\"\r\n", MaterialStore.csv(m.list(), listOf("✓", "a")))
        m.clearDone(); assertEquals(1, m.list().size)
        val p = ProjectStore(kv); val id = p.add("Cocina", 5)!!; val ref = ProjectStore.Ref(ProjectStore.Kind.EMT, 3)
        p.toggle(id, ref, 6); assertEquals(setOf(ref), p.list().single().refs); p.toggle(id, ref, 7); assertTrue(p.list().single().refs.isEmpty())
        p.rename(id, "Baño", 8); assertEquals("Baño", p.list().single().name); p.delete(id); assertTrue(p.list().isEmpty())
        kv.put("projects", "[{\"id\":1},{\"id\":2,\"name\":\"B\",\"refs\":[\"raro:1\",\"plan:4\"]}]"); assertEquals(setOf(ProjectStore.Ref(ProjectStore.Kind.PLAN, 4)), p.list().single().refs)
        val f = Favourites(kv); f.toggle("EMT"); f.toggle("slab"); assertEquals(listOf("EMT", "slab"), f.list()); f.toggle("EMT"); assertEquals(listOf("slab"), f.list())
        assertTrue(Favourites.matches("angulo tec", listOf("Ángulo", "altura del techo"))); assertFalse(Favourites.matches("angulo xyz", listOf("Ángulo"))); assertTrue(Favourites.matches(" ", listOf("a")))
    }

    /** «Caben» agrees with the limit of that many wires: one 53 %, two 31 %, more 40 %. */
    @Test fun mostWiresKeepTheirOwnLimit() {
        run("conduit_fill", "wire1" to "6").has("most", 1.0); run("conduit_fill", "wire1" to "12").has("most", 9.0)
        // 0.44 in across: 0.152 in², half of a 1/2 tube.
        run("conduit_fill", "wire1" to "other", "diameter1" to "0.44 in", "count1" to "1").let { it.has("fill", 50.0, 0.1); it.has("most", 1.0); it.has("fill_ok", 1.0) }
        run("conduit_fill", "wire1" to "other", "diameter1" to "0.5 in", "count1" to "1").let { it.has("most", 0.0); it.has("fill_ok", 0.0) }
        val wires = BuildTrades.WIRE_AREA.keys.map { arrayOf("wire1" to it) } + (1..60).map { arrayOf("wire1" to "other", "diameter1" to "${it * 0.02} in") }
        for (size in BuildTrades.EMT_AREA.keys) for (w in wires) {
            fun at(n: Int) = run("conduit_fill", "size" to size, "count1" to "$n", *w)
            val most = at(1).getValue("most").toInt()
            if (most in 1..500) assertEquals("$size ${w.toList()} $most", 1.0, at(most).getValue("fill_ok"), 0.0)
            if (most < 500) assertEquals("$size ${w.toList()} ${most + 1}", 0.0, at(most + 1).getValue("fill_ok"), 0.0)
        }
    }

    @Test fun fullListsRefuseAndKeepEverything() {
        val m = MaterialStore(MapValues()); repeat(MaterialStore.MAX) { m.add("M$it", "1", "", 1) }
        assertNull(m.add("Otro", "1", "", 2)); assertEquals(MaterialStore.MAX, m.list().size); assertEquals("M0", m.list().first().name)
        val p = ProjectStore(MapValues()); repeat(ProjectStore.MAX) { p.add("P$it", 1) }
        assertNull(p.add("Otro", 2)); assertEquals(ProjectStore.MAX, p.list().size)
    }
}
