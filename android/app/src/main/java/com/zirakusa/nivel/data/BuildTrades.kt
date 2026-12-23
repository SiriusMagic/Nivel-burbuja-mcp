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
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Electricity, plumbing and «¿Cabe?». Code figures carry their article in the app; none replaces an electrician or the local code. */
internal object BuildTrades {
    private val PHASES = Input("phase", Kind.CHOICE, "single", options = listOf("single", "three"))
    private val VOLTS = Input("volts", Kind.NUMBER, "120", max = 1e6)
    val GAUGES = listOf("14", "12", "10", "8", "6", "4", "3", "2", "1", "1/0", "2/0", "3/0", "4/0")

    /** A copper wire's area in circular mils, from the definition of the AWG gauges (each step is 92^(1/39) in diameter). */
    fun circularMils(gauge: String): Double { val n = if (gauge.endsWith("/0")) 1.0 - gauge.removeSuffix("/0").toInt() else gauge.toDouble(); return (5 * 92.0.pow((36 - n) / 39)).pow(2) }
    /** Stranded copper at 75 °C: 10,371 Ω·cmil/ft at 20 °C, warmed (0,00393 per °C) and 2 % longer for the strands. Ohms per 1000 ft. */
    fun ohmsPerKft(gauge: String) = 10.371 * (1 + 0.00393 * 55) * 1.02 * 1000 / circularMils(gauge)

    /** EMT's whole inside area and THHN/THWN-2 wires', in² (NEC chapter 9, tables 4 and 5). Bigger wires: their own diameter, from the maker. */
    val EMT_AREA = linkedMapOf("1/2" to 0.304, "3/4" to 0.533, "1" to 0.864, "1-1/4" to 1.496, "1-1/2" to 2.036, "2" to 3.356)
    val WIRE_AREA = linkedMapOf("14" to 0.0097, "12" to 0.0133, "10" to 0.0211, "8" to 0.0366, "6" to 0.0507)
    private fun wire(v: Build.Values, n: String): Double = WIRE_AREA[v.pick("wire$n")] ?: v["diameter$n"].let { PI * (it / Emt.INCH).pow(2) / 4 }
    /** Table 1: one wire 53 %, two 31 %, more 40 %. */
    fun fillLimit(wires: Int) = when (wires) { 1 -> 53.0; 2 -> 31.0; else -> 40.0 }

    /** The most wires of [area] alone in a tube of [total]: one and two have their own limits. */
    fun mostWires(total: Double, area: Double): Int {
        fun ok(n: Int) = n * area <= fillLimit(n) / 100 * total + 1e-12
        val many = floor(total * fillLimit(3) / 100 / area + 1e-9).toInt()
        return if (many >= 3) many else (2 downTo 1).firstOrNull(::ok) ?: 0
    }

    /** The longest thing [width] wide that turns the corner between halls [a] and [b] wide, kept level: the tightest moment of the turn. */
    fun longestRoundCorner(a: Double, b: Double, width: Double): Double {
        if (width >= minOf(a, b)) return 0.0
        fun at(t: Double) = (a * cos(t) + b * sin(t) - width) / (sin(t) * cos(t))
        var lo = 1e-4; var hi = PI / 2 - 1e-4
        // One valley only: narrowed by thirds.
        repeat(200) { val p = lo + (hi - lo) / 3; val q = hi - (hi - lo) / 3; if (at(p) < at(q)) hi = q else lo = p }
        return at((lo + hi) / 2)
    }

    /** Whether a [p] × [q] rectangle fits in an [a] × [b] one: 2 straight, 1 only tilted, 0 no. */
    fun fits(p: Double, q: Double, a: Double, b: Double): Int {
        val big = maxOf(p, q); val thin = minOf(p, q); val wide = maxOf(a, b); val low = minOf(a, b)
        if (big <= wide && thin <= low) return 2
        if (thin > low) return 0
        val d2 = big * big + thin * thin
        return if (low >= (2 * big * thin * wide + (big * big - thin * thin) * sqrt(d2 - wide * wide)) / d2) 1 else 0
    }

    private fun len(key: String, m: String, i: String, typical: Typical? = null) = Input(key, Kind.LENGTH, m, i, max = 10_000.0, typical = typical)
    private fun small(key: String, m: String, i: String, typical: Typical? = null) = Input(key, Kind.SMALL, m, i, max = 100.0, typical = typical)
    private val ANGLE = Input("angle", Kind.ANGLE, "45", max = 90.0)
    private val THING = listOf(small("length", "200 cm", "80 in"), small("width", "90 cm", "36 in"), small("height", "80 cm", "32 in"))

    val list = listOf(
        Def("ohm", Group.ELECTRIC, listOf(Input("volts", Kind.NUMBER, "120", optional = true, max = 1e6), Input("amps", Kind.NUMBER, "10", optional = true, max = 1e6), Input("ohms", Kind.NUMBER, "", optional = true, max = 1e9), Input("watts", Kind.NUMBER, "", optional = true, max = 1e9)),
            formula = { v -> val u = v["volts"]; val i = v["amps"]; val r = v["ohms"]; val p = v["watts"]
                val given = listOf("volts", "amps", "ohms", "watts").filter(v::has)
                // Exactly two: volts and amps come from whichever they are.
                val pair = if (given.size != 2) null else when (given) {
                    listOf("volts", "amps") -> u to i; listOf("volts", "ohms") -> u to u / r; listOf("volts", "watts") -> u to p / u
                    listOf("amps", "ohms") -> i * r to i; listOf("amps", "watts") -> p / i to i; else -> sqrt(p * r) to sqrt(p / r) }
                pair?.let { (a, b) -> listOf(Out("volts", Show.VOLTS, a), Out("amps", Show.AMPS, b), Out("ohms", Show.OHMS, a / b), Out("watts", Show.WATTS, a * b)) } },
            sketch = { circuit("volts", "ohms") }),
        Def("power", Group.ELECTRIC, listOf(PHASES, VOLTS, Input("amps", Kind.NUMBER, "15", max = 1e6), Input("factor", Kind.NUMBER, "1", max = 1.0)),
            formula = { v -> val va = v["volts"] * v["amps"] * if (v.pick("phase") == "three") sqrt(3.0) else 1.0; listOf(Out("watts", Show.WATTS, va * v["factor"]), Out("kva", Show.NUMBER, va / 1000)) }, sketch = { circuit("volts", "amps") }),
        Def("voltage_drop", Group.ELECTRIC, listOf(PHASES, VOLTS, Input("amps", Kind.NUMBER, "15", max = 1e5), len("length", "30 m", "100 ft"), Input("gauge", Kind.CHOICE, "12", options = GAUGES), Input("ohms_kft", Kind.NUMBER, "", optional = true, max = 1e4)), code = true,
            formula = { v -> val r = if (v.has("ohms_kft")) v["ohms_kft"] else ohmsPerKft(v.pick("gauge"))
                val drop = (if (v.pick("phase") == "three") sqrt(3.0) else 2.0) * v["amps"] * r * (v["length"] / 0.3048) / 1000; val pct = drop / v["volts"] * 100
                if (pct >= 100) null else listOf(Out("drop", Show.VOLTS, drop), Out("percent", Show.PERCENT, pct), Out("end_volts", Show.VOLTS, v["volts"] - drop), Out("drop_ok", Show.VERDICT, if (pct <= 3) 1.0 else 0.0)) },
            sketch = { circuit("volts", "end_volts", "length") }),
        Def("conduit_fill", Group.ELECTRIC, listOf(Input("size", Kind.CHOICE, "1/2", options = EMT_AREA.keys.toList()), Input("wire1", Kind.CHOICE, "12", options = WIRE_AREA.keys.toList() + "other"), Input("diameter1", Kind.SMALL, "4 mm", "0.16 in", only = setOf("other"), onlyOf = "wire1", max = 0.2, typical = PRODUCT), Input("count1", Kind.COUNT, "3", max = 500.0),
            Input("wire2", Kind.CHOICE, "14", options = WIRE_AREA.keys.toList() + "other"), Input("diameter2", Kind.SMALL, "4 mm", "0.16 in", only = setOf("other"), onlyOf = "wire2", max = 0.2, typical = PRODUCT), Input("count2", Kind.COUNT, "0", zero = true, max = 500.0)), code = true,
            formula = { v -> val total = EMT_AREA.getValue(v.pick("size")); val n = (v["count1"] + v["count2"]).toInt(); val used = wire(v, "1") * v["count1"] + wire(v, "2") * v["count2"]; val limit = fillLimit(n); val pct = used / total * 100
                listOf(Out("fill", Show.PERCENT, pct), Out("limit", Show.PERCENT, limit), Out("fill_ok", Show.VERDICT, if (pct <= limit + 1e-9) 1.0 else 0.0), Out("most", Show.COUNT, mostWires(total, wire(v, "1")).toDouble())) },
            sketch = { v -> draw { ring(50.0, 50.0, 50.0, fill = true, strong = true); val r = sqrt(EMT_AREA.getValue(v.pick("size")) / PI)
                val wires = (List(v["count1"].toInt().coerceAtMost(60)) { wire(v, "1") } + List(v["count2"].toInt().coerceAtMost(60)) { wire(v, "2") }).map { (sqrt(it / PI) / r * 46).coerceIn(1.5, 46.0) }
                pack(wires, 47.0).forEach { (x, y, w) -> ring(50 + x, 50 + y, w, strong = true) }; dim(0.0, 114.0, 100.0, 114.0, "fill") } }),

        Def("pipe_fall", Group.PLUMBING, listOf(len("length", "6 m", "20 ft"), Input("slope", Kind.PERCENT, "2", "2.08", max = 100.0, typical = PRACTICE)),
            formula = { v -> listOf(Out("fall", Show.SMALL, v["length"] * v["slope"] / 100), Out("angle", Show.ANGLE, Math.toDegrees(atan(v["slope"] / 100)))) },
            sketch = { v -> draw { val h = (v["slope"] * 4).coerceIn(6.0, 50.0); line(0.0, 0.0, 130.0, 0.0, soft = true); poly(0.0 to 0.0, 130.0 to h, 130.0 to h + 9, 0.0 to 9.0, fill = true, strong = true); dim(0.0, -12.0, 130.0, -12.0, "length"); dim(144.0, 0.0, 144.0, h, "fall") } }),
        Def("offset", Group.PLUMBING, listOf(small("offset", "30 cm", "12 in"), ANGLE),
            formula = { v -> Math.toRadians(v["angle"]).let { a -> listOf(Out("travel", Show.SMALL, v["offset"] / sin(a)), Out("run", Show.SMALL, v["offset"] / tan(a)), Out("multiplier", Show.NUMBER, 1 / sin(a))) } }, sketch = { v -> bent(v["angle"], "offset") }),
        Def("rolling_offset", Group.PLUMBING, listOf(small("rise", "30 cm", "12 in"), small("roll", "40 cm", "16 in"), ANGLE),
            formula = { v -> val t = hypot(v["rise"], v["roll"]); Math.toRadians(v["angle"]).let { a -> listOf(Out("true_offset", Show.SMALL, t), Out("travel", Show.SMALL, t / sin(a)), Out("run", Show.SMALL, t / tan(a)), Out("turn", Show.ANGLE, Math.toDegrees(atan(v["roll"] / v["rise"])))) } },
            sketch = { v -> draw { val h = side(v["rise"], v["roll"], 30.0, 130.0); val k = 35.0; box(0.0, 0.0, 100.0, h); poly(0.0 to 0.0, k to -k, 100 + k to -k, 100.0 to 0.0); poly(100.0 to 0.0, 100 + k to -k, 100 + k to h - k, 100.0 to h)
                poly(0.0 to h, 100 + k to -k, strong = true); dim(-12.0, 0.0, -12.0, h, "rise"); dim(0.0, h + 14, 100.0, h + 14, "roll") } }),
        Def("parallel_bends", Group.PLUMBING, listOf(small("radius", "15 cm", "6 in"), small("spacing", "5 cm", "2 in"), Input("count", Kind.COUNT, "3", max = 30.0), Input("angle", Kind.ANGLE, "90", max = 180.0)),
            // Every tube bends round the same centre: each radius is one spacing more than the one inside it.
            formula = { v -> val last = v["radius"] + (v["count"] - 1) * v["spacing"]; Math.toRadians(v["angle"]).let { a -> listOf(Out("last_radius", Show.SMALL, last), Out("first_arc", Show.SMALL, v["radius"] * a), Out("last_arc", Show.SMALL, last * a), Out("arc_step", Show.SMALL, v["spacing"] * a)) } },
            sketch = { v -> draw { val n = v["count"].coerceIn(1.0, 8.0).toInt(); val last = v["radius"] + (n - 1) * v["spacing"]
                for (i in 0 until n) { val r = (v["radius"] + i * v["spacing"]) / last * 100; val a = Math.toRadians(minOf(v["angle"], 90.0)); val p = (0..12).map { 100 - r * cos(a * it / 12) to 100 - r * sin(a * it / 12) }
                    p.zipWithNext { q, w -> line(q.first, q.second, w.first, w.second) }; line(100 - r, 100.0, 100 - r, 125.0) }
                val r1 = v["radius"] / last * 100; dim(100 - r1, 100.0, 100.0, 100.0, "radius") } }),

        Def("fits_door", Group.FIT, THING + listOf(small("door_width", "80 cm", "32 in"), small("door_height", "200 cm", "80 in")),
            // It goes through lengthways: the two smaller sides must pass, straight or tilted.
            formula = { v -> val d = listOf(v["length"], v["width"], v["height"]).sorted(); val ok = fits(d[0], d[1], v["door_width"], v["door_height"])
                val spare = maxOf(minOf(v["door_width"] - d[0], v["door_height"] - d[1]), minOf(v["door_width"] - d[1], v["door_height"] - d[0]))
                listOf(Out("fits", Show.VERDICT, ok.toDouble())) + if (spare >= 0) listOf(Out("spare", Show.SMALL, spare)) else listOf(Out("missing", Show.SMALL, -spare)) },
            sketch = { v -> val d = listOf(v["length"], v["width"], v["height"]).sorted(); draw { val h = side(v["door_height"], v["door_width"], 60.0, 300.0); val k = 100 / v["door_width"]; box(0.0, 0.0, 100.0, h); line(-30.0, h, 130.0, h)
                val w = minOf(d[0] * k, 200.0); val t = minOf(d[1] * k, 260.0); box(50 - w / 2, h - t, w, t, fill = true, strong = true); dim(0.0, h + 14, 100.0, h + 14, "door_width"); dim(114.0, 0.0, 114.0, h, "door_height") } }),
        Def("fits_corner", Group.FIT, THING + listOf(small("hall_a", "100 cm", "40 in"), small("hall_b", "90 cm", "36 in"), small("ceiling", "240 cm", "96 in")),
            // Standing on any of its three faces, if the ceiling lets it: the best way round.
            formula = { v -> val d = listOf(v["length"], v["width"], v["height"])
                val ways = d.indices.filter { d[it] <= v["ceiling"] }.map { up -> d.filterIndexed { i, _ -> i != up }.sorted().let { (w, l) -> l to longestRoundCorner(v["hall_a"], v["hall_b"], w) } }
                val best = ways.maxByOrNull { (l, most) -> most - l }
                if (best == null) listOf(Out("fits", Show.VERDICT, 0.0)) else listOf(Out("fits", Show.VERDICT, if (best.first <= best.second) 2.0 else 0.0), Out("longest", Show.SMALL, best.second),
                    (best.second - best.first).let { if (it >= 0) Out("spare", Show.SMALL, it) else Out("missing", Show.SMALL, -it) }) },
            sketch = { v -> draw { val m = maxOf(v["hall_a"], v["hall_b"]); val a = v["hall_a"] / m * 60; val b = v["hall_b"] / m * 60; line(0.0, 0.0, 0.0, 140.0); line(0.0, 0.0, 140.0, 0.0); line(a, b, a, 140.0); line(a, b, 140.0, b)
                poly(3.0 to b + 30, a + 30 to 3.0, a + 38 to 14.0, 13.0 to b + 40, fill = true, strong = true); dim(0.0, 128.0, a, 128.0, "hall_a"); dim(126.0, 0.0, 126.0, b, "hall_b") } }),
    )

    private fun circuit(left: String, right: String, top: String? = null) = draw {
        line(0.0, 0.0, 130.0, 0.0); line(0.0, 80.0, 130.0, 80.0); line(0.0, 0.0, 0.0, 28.0); line(0.0, 52.0, 0.0, 80.0); line(130.0, 0.0, 130.0, 25.0); line(130.0, 55.0, 130.0, 80.0)
        ring(0.0, 40.0, 12.0, strong = true); box(122.0, 25.0, 16.0, 30.0, fill = true, strong = true); dim(20.0, 25.0, 20.0, 55.0, left); dim(112.0, 25.0, 112.0, 55.0, right); if (top != null) dim(0.0, -14.0, 130.0, -14.0, top)
    }
    private fun bent(angle: Double, key: String) = draw {
        val run = (60 / tan(Math.toRadians(angle.coerceIn(10.0, 90.0)))).coerceIn(0.0, 200.0)
        line(0.0, 60.0, 45.0, 60.0); poly(45.0 to 60.0, 45 + run to 0.0, strong = true); line(45 + run, 0.0, 90 + run, 0.0); line(45 + run, 60.0, 90 + run, 60.0, soft = true); dim(70 + run, 0.0, 70 + run, 60.0, key)
    }
    /** Circles laid from the middle out, for the drawing only: each at the nearest free spot. */
    private fun pack(radii: List<Double>, inside: Double): List<Triple<Double, Double, Double>> {
        val out = mutableListOf<Triple<Double, Double, Double>>()
        radii.sortedDescending().forEach { r ->
            var d = 0.0
            while (d <= inside - r) {
                val n = maxOf(1, (2 * PI * d / 2).toInt())
                val spot = (0 until n).map { val a = 2 * PI * it / n + PI / 2; d * cos(a) to d * sin(a) }.firstOrNull { (x, y) -> out.none { hypot(it.first - x, it.second - y) < it.third + r + 0.4 } }
                if (spot != null) { out += Triple(spot.first, spot.second, r); return@forEach }
                d += 1.0
            }
        }
        return out
    }
}
