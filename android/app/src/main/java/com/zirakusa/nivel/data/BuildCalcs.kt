package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Build.Def
import com.zirakusa.nivel.data.Build.Group
import com.zirakusa.nivel.data.Build.Input
import com.zirakusa.nivel.data.Build.Kind
import com.zirakusa.nivel.data.Build.Out
import com.zirakusa.nivel.data.Build.Show
import com.zirakusa.nivel.data.Build.Typical
import com.zirakusa.nivel.data.Build.Typical.PRACTICE
import com.zirakusa.nivel.data.Build.Typical.PRODUCT
import com.zirakusa.nivel.data.Build.draw
import com.zirakusa.nivel.data.Build.side
import com.zirakusa.nivel.data.Build.whole
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sqrt

/** Building calculators: areas, concrete, stairs, walls, roofs, masonry, floors, paint, ground and railings. General trade formulas. */
internal object BuildCalcs {
    private val WASTE = Input("waste", Kind.PERCENT, "10", zero = true, max = 100.0, typical = PRACTICE)
    /** A bag's yield is printed on it; these are only common ones to start with (25 kg; 80 lb). */
    private val BAG = Input("bag_yield", Kind.VOLUME, "0.012 m3", "0.6 ft3", max = 10.0, typical = PRODUCT)
    private fun len(key: String, m: String, i: String, only: Set<String> = emptySet(), zero: Boolean = false, typical: Typical? = null) = Input(key, Kind.LENGTH, m, i, only = only, zero = zero, max = 10_000.0, typical = typical)
    private fun small(key: String, m: String, i: String, only: Set<String> = emptySet(), zero: Boolean = false, typical: Typical? = null) = Input(key, Kind.SMALL, m, i, only = only, zero = zero, max = 100.0, typical = typical)
    private fun openings() = Input("openings", Kind.AREA, "0", zero = true)

    private fun concrete(v: Build.Values, volume: Double) = (volume * (1 + v["waste"] / 100)).let { listOf(Out("volume", Show.VOLUME, it, true), Out("bags", Show.COUNT, whole(it / v["bag_yield"]), true)) }

    val list = listOf(
        Def("area", Group.AREAS, listOf(Input("shape", Kind.CHOICE, "rectangle", options = listOf("rectangle", "circle", "ring", "trapezoid")),
            len("length", "4 m", "12 ft", setOf("rectangle")), len("width", "3 m", "10 ft", setOf("rectangle")),
            len("diameter", "2 m", "6 ft", setOf("circle", "ring")), len("inner", "1 m", "3 ft", setOf("ring")),
            len("base_a", "4 m", "12 ft", setOf("trapezoid")), len("base_b", "3 m", "10 ft", setOf("trapezoid")), len("height", "2 m", "6 ft", setOf("trapezoid"))),
            formula = { v -> when (v.pick("shape")) {
                "circle" -> v["diameter"].let { listOf(Out("area", Show.AREA, PI * it * it / 4), Out("perimeter", Show.LENGTH, PI * it)) }
                "ring" -> if (v["inner"] >= v["diameter"]) null else listOf(Out("area", Show.AREA, PI * (v["diameter"] * v["diameter"] - v["inner"] * v["inner"]) / 4))
                "trapezoid" -> listOf(Out("area", Show.AREA, (v["base_a"] + v["base_b"]) / 2 * v["height"]))
                else -> listOf(Out("area", Show.AREA, v["length"] * v["width"]), Out("perimeter", Show.LENGTH, 2 * (v["length"] + v["width"]))) } },
            sketch = { v -> draw { when (v.pick("shape")) {
                "circle", "ring" -> { ring(50.0, 50.0, 50.0, fill = true, strong = true); if (v.pick("shape") == "ring") { val r = (v["inner"] / v["diameter"] * 50).coerceIn(5.0, 45.0); ring(50.0, 50.0, r, strong = true); dim(50 - r, 50.0, 50 + r, 50.0, "inner") }; dim(0.0, 112.0, 100.0, 112.0, "diameter") }
                "trapezoid" -> { val b = side(v["base_b"], v["base_a"]); poly(0.0 to 80.0, 100.0 to 80.0, 50 + b / 2 to 0.0, 50 - b / 2 to 0.0, fill = true, strong = true); dim(0.0, 92.0, 100.0, 92.0, "base_a"); dim(50 - b / 2, -12.0, 50 + b / 2, -12.0, "base_b"); line(50.0, 0.0, 50.0, 80.0, soft = true); dim(50.0, 0.0, 50.0, 80.0, "height") }
                else -> plan(v) } } }),
        Def("volume", Group.AREAS, listOf(Input("shape", Kind.CHOICE, "box", options = listOf("box", "cylinder", "cone")),
            len("length", "2 m", "6 ft", setOf("box")), len("width", "1 m", "4 ft", setOf("box")), len("diameter", "1 m", "4 ft", setOf("cylinder", "cone")), len("height", "1 m", "3 ft")),
            formula = { v -> val v3 = when (v.pick("shape")) { "box" -> v["length"] * v["width"]; "cylinder" -> PI * v["diameter"] * v["diameter"] / 4; else -> PI * v["diameter"] * v["diameter"] / 12 } * v["height"]
                listOf(Out("volume", Show.VOLUME, v3), Out("litres", Show.LITRES, v3 * 1000)) },
            sketch = { v -> draw { if (v.pick("shape") == "box") block(v, "length", "height", "width") else { val h = side(v["height"], v["diameter"]); line(0.0, h, 100.0, h); if (v.pick("shape") == "cone") poly(0.0 to h, 50.0 to 0.0, 100.0 to h, fill = true, strong = true) else box(0.0, 0.0, 100.0, h, fill = true, strong = true)
                dim(0.0, h + 14, 100.0, h + 14, "diameter"); dim(116.0, 0.0, 116.0, h, "height") } } }),

        Def("slab", Group.CONCRETE, listOf(len("length", "4 m", "12 ft"), len("width", "3 m", "10 ft"), small("thickness", "10 cm", "4 in"), WASTE, BAG),
            formula = { v -> listOf(Out("area", Show.AREA, v["length"] * v["width"])) + concrete(v, v["length"] * v["width"] * v["thickness"]) }, sketch = { v -> draw { block(v, "length", "thickness", "width") } }),
        Def("footing", Group.CONCRETE, listOf(len("length", "10 m", "30 ft"), small("width", "40 cm", "16 in"), small("depth", "30 cm", "12 in"), Input("count", Kind.COUNT, "1", max = 1000.0), WASTE, BAG),
            formula = { v -> concrete(v, v["length"] * v["width"] * v["depth"] * v["count"]) }, sketch = { v -> draw { block(v, "length", "depth", "width") } }),
        Def("column", Group.CONCRETE, listOf(Input("shape", Kind.CHOICE, "round", options = listOf("round", "square")), small("diameter", "30 cm", "12 in", setOf("round")), small("side", "30 cm", "12 in", setOf("square")),
            len("height", "2.5 m", "8 ft"), Input("count", Kind.COUNT, "1", max = 1000.0), WASTE, BAG),
            formula = { v -> concrete(v, (if (v.pick("shape") == "round") PI * v["diameter"] * v["diameter"] / 4 else v["side"] * v["side"]) * v["height"] * v["count"]) },
            sketch = { v -> val k = if (v.pick("shape") == "round") "diameter" else "side"
                draw { val w = (v[k] / v["height"] * 100).coerceIn(12.0, 100.0); box(0.0, 0.0, w, 100.0, fill = true, strong = true); line(-20.0, 100.0, w + 20, 100.0); dim(0.0, -12.0, w, -12.0, k); dim(w + 14, 0.0, w + 14, 100.0, "height") } }),

        Def("stairs", Group.STAIRS, listOf(len("rise", "2.7 m", "9 ft"), small("riser", "18 cm", "7 1/2 in", typical = PRACTICE), small("tread", "28 cm", "10 in", typical = PRACTICE)), code = true,
            // As many equal risers as fit without passing the one asked; one tread fewer, the floor above is the last step.
            formula = { v -> val n = whole(v["rise"] / v["riser"]); if (n < 2 || n > 200) null else { val r = v["rise"] / n; val run = (n - 1) * v["tread"]
                listOf(Out("risers", Show.COUNT, n), Out("riser_real", Show.SMALL, r), Out("treads", Show.COUNT, n - 1), Out("run", Show.LENGTH, run), Out("stringer", Show.LENGTH, sqrt(run * run + v["rise"] * v["rise"])),
                    Out("angle", Show.ANGLE, Math.toDegrees(atan(r / v["tread"]))), Out("comfort", Show.SMALL, 2 * r + v["tread"])) } },
            sketch = { v -> val n = whole(v["rise"] / v["riser"]).coerceIn(2.0, 24.0).toInt(); val t = (v["tread"] / (v["rise"] / n)).coerceIn(0.6, 3.0) * 100 / n
                draw { for (i in 0 until n) { val y = 100 - 100.0 * i / n; line(i * t, y, i * t, y - 100.0 / n); if (i < n - 1) line(i * t, y - 100.0 / n, (i + 1) * t, y - 100.0 / n) }
                    val w = (n - 1) * t; line(w, 0.0, w + 25, 0.0); line(-15.0, 100.0, w, 100.0, soft = true); line(12.0, 112.0, w + 12, 12.0, soft = true); dim(w + 14, 0.0, w + 14, 100.0, "rise"); dim(0.0, 116.0, w, 116.0, "run") } }),

        Def("studs", Group.WALLS, listOf(len("length", "4 m", "12 ft"), small("spacing", "40 cm", "16 in", typical = PRACTICE), Input("corners", Kind.COUNT, "0", zero = true, max = 100.0), Input("doors", Kind.COUNT, "0", zero = true, max = 100.0), Input("plates", Kind.COUNT, "3", max = 6.0, typical = PRACTICE)),
            // One per spacing and one to close; two more for each corner or opening.
            formula = { v -> listOf(Out("studs", Show.COUNT, whole(v["length"] / v["spacing"]) + 1 + 2 * v["corners"] + 2 * v["doors"], true), Out("plate_length", Show.LENGTH, v["length"] * v["plates"], true)) },
            sketch = { v -> draw { val n = whole(v["length"] / v["spacing"]).coerceIn(1.0, 24.0).toInt(); box(0.0, 0.0, 150.0, 5.0, fill = true); box(0.0, 75.0, 150.0, 5.0, fill = true); for (i in 0..n) { val x = (150.0 - 4) * i / n; box(x, 5.0, 4.0, 70.0, strong = true) }
                dim(0.0, 94.0, 150.0, 94.0, "length"); dim(2.0, 40.0, 2 + 146.0 / n, 40.0, "spacing") } }),
        Def("boards", Group.WALLS, listOf(len("length", "4 m", "12 ft"), len("height", "2.5 m", "8 ft"), Input("sides", Kind.CHOICE, "1", options = listOf("1", "2")), openings(), len("sheet_height", "2.4 m", "8 ft", typical = PRODUCT), len("sheet_width", "1.2 m", "4 ft", typical = PRODUCT), WASTE),
            formula = { v -> val a = (v["length"] * v["height"] - v["openings"]) * v.pick("sides").toInt(); if (a <= 0) null else listOf(Out("area", Show.AREA, a), Out("sheets", Show.COUNT, whole(a * (1 + v["waste"] / 100) / (v["sheet_height"] * v["sheet_width"])), true)) },
            sketch = { v -> draw { grid(v, "sheet_width", "sheet_height") } }),

        Def("pitch", Group.ROOF, listOf(len("rise", "1 m", "4 ft"), len("run", "3 m", "12 ft")),
            formula = { v -> val k = v["rise"] / v["run"]; listOf(Out("angle", Show.ANGLE, Math.toDegrees(atan(k))), Out("percent", Show.PERCENT, k * 100), Out("per12", Show.NUMBER, k * 12)) },
            sketch = { v -> draw { val h = side(v["rise"], v["run"], 10.0, 150.0); poly(0.0 to h, 100.0 to h, 100.0 to 0.0, fill = true, strong = true); dim(0.0, h + 14, 100.0, h + 14, "run"); dim(114.0, 0.0, 114.0, h, "rise") } }),
        Def("rafter", Group.ROOF, listOf(len("span", "8 m", "24 ft"), Input("pitch12", Kind.NUMBER, "4", max = 48.0), len("overhang", "0.5 m", "1 ft", zero = true), small("ridge", "4 cm", "1 1/2 in", zero = true, typical = PRODUCT)),
            // Half the span less half the ridge board, up the slope; the overhang is measured level and goes up it too.
            formula = { v -> val run = (v["span"] - v["ridge"]) / 2; val slope = sqrt(1 + v["pitch12"] * v["pitch12"] / 144); if (run <= 0) null else
                listOf(Out("rafter", Show.LENGTH, run * slope), Out("rafter_total", Show.LENGTH, (run + v["overhang"]) * slope, true), Out("ridge_height", Show.LENGTH, run * v["pitch12"] / 12), Out("angle", Show.ANGLE, Math.toDegrees(atan(v["pitch12"] / 12)))) },
            sketch = { v -> roof(v, "span", "overhang") }),
        Def("roof_area", Group.ROOF, listOf(len("length", "10 m", "40 ft"), len("width", "8 m", "24 ft"), Input("pitch12", Kind.NUMBER, "4", max = 48.0), Input("pack", Kind.AREA, "3 m2", "33.3 ft2", typical = PRODUCT), WASTE),
            formula = { v -> val a = v["length"] * v["width"] * sqrt(1 + v["pitch12"] * v["pitch12"] / 144); listOf(Out("area", Show.AREA, a), Out("packs", Show.COUNT, whole(a * (1 + v["waste"] / 100) / v["pack"]), true)) },
            sketch = { v -> roof(v, "width", null) }),

        Def("masonry", Group.MASONRY, listOf(len("length", "5 m", "16 ft"), len("height", "2 m", "8 ft"), openings(), small("unit_length", "39 cm", "15 5/8 in", typical = PRODUCT), small("unit_height", "19 cm", "7 5/8 in", typical = PRODUCT), small("thickness", "19 cm", "7 5/8 in", typical = PRODUCT), small("joint", "1 cm", "3/8 in", typical = PRACTICE), WASTE),
            formula = { v -> val a = v["length"] * v["height"] - v["openings"]; val cell = (v["unit_length"] + v["joint"]) * (v["unit_height"] + v["joint"]); if (a <= 0) null else
                listOf(Out("area", Show.AREA, a), Out("units", Show.COUNT, whole(a / cell * (1 + v["waste"] / 100)), true),
                    // Joints filled the whole thickness of the wall: hollow blocks take less.
                    Out("mortar", Show.VOLUME, a * v["thickness"] * (1 - v["unit_length"] * v["unit_height"] / cell) * (1 + v["waste"] / 100), true)) },
            sketch = { v -> draw { val h = side(v["unit_height"], v["unit_length"], 15.0, 100.0) * 0.4; for (r in 0..3) { val off = if (r % 2 == 0) 0.0 else -20.0; for (c in 0..3) { val x0 = maxOf(0.0, off + c * 42); val x1 = minOf(126.0, off + c * 42 + 40); if (x1 > x0) box(x0, r * (h + 2), x1 - x0, h, fill = true) } }
                val b = 4 * (h + 2); dim(0.0, b + 10, 126.0, b + 10, "length"); dim(138.0, 0.0, 138.0, b, "height"); dim(0.0, -10.0, 40.0, -10.0, "unit_length") } }),
        Def("tile", Group.FLOORS, listOf(len("length", "4 m", "12 ft"), len("width", "3 m", "10 ft"), small("tile_length", "60 cm", "24 in", typical = PRODUCT), small("tile_width", "30 cm", "12 in", typical = PRODUCT), small("joint", "3 mm", "1/8 in", zero = true, typical = PRACTICE), small("thickness", "9 mm", "3/8 in", typical = PRODUCT), Input("per_box", Kind.COUNT, "8", max = 1000.0, typical = PRODUCT), WASTE),
            formula = { v -> val a = v["length"] * v["width"]; val cell = (v["tile_length"] + v["joint"]) * (v["tile_width"] + v["joint"]); val n = whole(a / cell * (1 + v["waste"] / 100))
                listOf(Out("area", Show.AREA, a), Out("tiles", Show.COUNT, n, true), Out("boxes", Show.COUNT, whole(n / v["per_box"]), true), Out("grout", Show.LITRES, a * v["thickness"] * (1 - v["tile_length"] * v["tile_width"] / cell) * 1000, true)) },
            sketch = { v -> draw { grid(v, "tile_length", "tile_width", "width") } }),
        Def("paint", Group.PAINT, listOf(len("length", "14 m", "46 ft"), len("height", "2.5 m", "8 ft"), openings(), Input("coats", Kind.COUNT, "2", max = 10.0, typical = PRACTICE), Input("coverage", Kind.COVERAGE, "10", "350", max = 1000.0, typical = PRODUCT)),
            formula = { v -> val a = v["length"] * v["height"] - v["openings"]; if (a <= 0) null else listOf(Out("area", Show.AREA, a), Out("paint", Show.LITRES, a * v["coats"] / v["coverage"], true)) },
            sketch = { v -> draw { val h = side(v["height"], v["length"], 30.0, 100.0); box(0.0, 0.0, 100.0, h); box(0.0, 0.0, 60.0, h, fill = true); box(52.0, h * 0.3, 8.0, h * 0.4, strong = true); line(60.0, h / 2, 78.0, h / 2); line(78.0, h / 2, 78.0, h * 0.85); dim(0.0, h + 14, 100.0, h + 14, "length"); dim(114.0, 0.0, 114.0, h, "height") } }),

        Def("gravel", Group.GARDEN, listOf(len("length", "5 m", "16 ft"), len("width", "2 m", "6 ft"), small("depth", "10 cm", "4 in"), Input("density", Kind.NUMBER, "1.6", max = 10.0, typical = PRODUCT), WASTE),
            formula = { v -> val c = v["length"] * v["width"] * v["depth"] * (1 + v["waste"] / 100); listOf(Out("volume", Show.VOLUME, c, true), Out("weight", Show.TONNES, c * v["density"], true)) }, sketch = { v -> draw { block(v, "length", "depth", "width") } }),
        Def("excavation", Group.GARDEN, listOf(len("length", "5 m", "16 ft"), len("width", "2 m", "6 ft"), len("depth", "1 m", "3 ft"), Input("batter", Kind.NUMBER, "0", zero = true, max = 5.0), Input("swell", Kind.PERCENT, "25", zero = true, max = 200.0, typical = PRACTICE)),
            // Sloped sides: the prismoidal rule, exact for a hole that widens evenly on its four sides.
            formula = { v -> val e = v["batter"] * v["depth"]; fun a(k: Double) = (v["length"] + 2 * e * k) * (v["width"] + 2 * e * k)
                val c = v["depth"] / 6 * (a(0.0) + 4 * a(0.5) + a(1.0))
                listOf(Out("volume", Show.VOLUME, c), Out("loose", Show.VOLUME, c * (1 + v["swell"] / 100)), Out("top_length", Show.LENGTH, v["length"] + 2 * e), Out("top_width", Show.LENGTH, v["width"] + 2 * e)) },
            sketch = { v -> draw { val h = side(v["depth"], v["width"], 20.0, 120.0); val e = (v["batter"] * h).coerceAtMost(80.0); line(-e - 25, 0.0, -e, 0.0); line(100 + e, 0.0, 125 + e, 0.0); poly(-e to 0.0, 0.0 to h, 100.0 to h, 100 + e to 0.0, fill = true, strong = true); dim(0.0, h + 14, 100.0, h + 14, "width"); dim(50.0, 0.0, 50.0, h, "depth") } }),
        Def("balusters", Group.RAILING, listOf(len("length", "2 m", "6 ft"), small("bar", "2 cm", "3/4 in", typical = PRODUCT), small("max_gap", "10 cm", "4 in", typical = PRACTICE)), code = true,
            // The fewest bars that leave every gap, ends included, equal and within the largest one allowed.
            formula = { v -> val n = whole((v["length"] - v["max_gap"]) / (v["bar"] + v["max_gap"])).coerceAtLeast(0.0); if (n > 5000) null else ((v["length"] - n * v["bar"]) / (n + 1)).let { gap ->
                listOf(Out("bars", Show.COUNT, n, true), Out("gap", Show.SMALL, gap), Out("step", Show.SMALL, gap + v["bar"])) } },
            sketch = { v -> draw { val n = whole((v["length"] - v["max_gap"]) / (v["bar"] + v["max_gap"])).coerceIn(1.0, 14.0).toInt(); line(0.0, 0.0, 150.0, 0.0); line(0.0, 70.0, 150.0, 70.0); line(0.0, -8.0, 0.0, 80.0); line(150.0, -8.0, 150.0, 80.0)
                val g = 150.0 / (n + 1); for (i in 1..n) box(i * g - 2, 0.0, 4.0, 70.0, strong = true); dim(0.0, 92.0, 150.0, 92.0, "length"); if (n > 0) dim(2.0, 35.0, g - 2, 35.0, "gap") } }),
    )

    private fun Build.Pen.plan(v: Build.Values) { val h = side(v["width"], v["length"], 30.0, 160.0); box(0.0, 0.0, 100.0, h, fill = true, strong = true); dim(0.0, h + 14, 100.0, h + 14, "length"); dim(114.0, 0.0, 114.0, h, "width") }
    private fun Build.Pen.block(v: Build.Values, front: String, up: String, back: String) {
        val h = side(v[up], v[front], 8.0, 160.0); val d = side(v[back], v[front], 20.0, 130.0); val k = d * 0.45
        solid(100.0, h, d); dim(0.0, h + 14, 100.0, h + 14, front); dim(-12.0, 0.0, -12.0, h, up); dim(110.0, h + 4, 110 + k, h + 4 - k, back)
    }
    /** The wall or floor with its sheets or tiles to scale. */
    private fun Build.Pen.grid(v: Build.Values, w: String, h: String, down: String = "height") {
        val tall = side(v[down], v["length"], 25.0, 160.0); val cw = (v[w] / v["length"] * 100).coerceIn(4.0, 100.0); val ch = (v[h] / v[down] * tall).coerceIn(4.0, tall)
        box(0.0, 0.0, 100.0, tall, fill = true, strong = true)
        var x = cw; while (x < 99.5) { line(x, 0.0, x, tall, soft = true); x += cw }
        var y = tall - ch; while (y > 0.5) { line(0.0, y, 100.0, y, soft = true); y -= ch }
        dim(0.0, tall + 14, 100.0, tall + 14, "length"); dim(114.0, 0.0, 114.0, tall, down)
    }
    private fun roof(v: Build.Values, span: String, overhang: String?) = draw {
        val h = v["pitch12"] / 12 * 60; val e = overhang?.let { (v[it] / v[span] * 120).coerceIn(0.0, 40.0) } ?: 0.0; val d = e * h / 60
        poly(-e to h + d, 60.0 to 0.0, 120 + e to h + d, strong = true); line(0.0, h, 120.0, h); line(0.0, h, 0.0, h + 45); line(120.0, h, 120.0, h + 45)
        dim(0.0, h + 58, 120.0, h + 58, span)
    }
}
