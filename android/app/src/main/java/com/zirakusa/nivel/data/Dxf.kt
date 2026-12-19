package com.zirakusa.nivel.data

import java.util.Locale

/**
 * The plan as a DXF file (AutoCAD R12, plain text), which every CAD program opens: metres, y north up. Layers: MUROS
 * (the room's sides and the walls' outside face), PUERTAS and VENTANAS (their symbols), COTAS (each side's length
 * and the corners' letters). Pure and tested.
 */
object Dxf {
    private fun n(v: Double) = String.format(Locale.ROOT, "%.4f", v)

    private class Writer {
        val b = StringBuilder()
        fun pair(code: Int, value: String) { b.append(code).append('\n').append(value).append('\n') }
        fun line(layer: String, a: Area.Point, c: Area.Point) {
            pair(0, "LINE"); pair(8, layer)
            pair(10, n(a.x)); pair(20, n(a.y)); pair(30, "0.0"); pair(11, n(c.x)); pair(21, n(c.y)); pair(31, "0.0")
        }
        fun text(layer: String, at: Area.Point, height: Double, text: String) {
            pair(0, "TEXT"); pair(8, layer); pair(10, n(at.x)); pair(20, n(at.y)); pair(30, "0.0"); pair(40, n(height))
            pair(1, ascii(text))
        }
    }

    /** DXF R12 is ASCII: accents become plain letters, anything else a «?»; no line breaks. */
    fun ascii(text: String): String = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").map { if (it.code in 32..126) it else if (it == '²') '2' else if (it == '³') '3' else '?' }.joinToString("")

    fun plan(points: List<Area.Point>, openings: List<Plan.Opening> = emptyList(), wall: Double = 0.0, title: String = "Plano"): String {
        val w = Writer()
        w.pair(0, "SECTION"); w.pair(2, "HEADER"); w.pair(9, "\$INSUNITS"); w.pair(70, "6"); w.pair(0, "ENDSEC")
        w.pair(0, "SECTION"); w.pair(2, "TABLES"); w.pair(0, "TABLE"); w.pair(2, "LAYER"); w.pair(70, "4")
        listOf("MUROS" to 7, "PUERTAS" to 30, "VENTANAS" to 5, "COTAS" to 8).forEach { (name, colour) ->
            w.pair(0, "LAYER"); w.pair(2, name); w.pair(70, "0"); w.pair(62, colour.toString()); w.pair(6, "CONTINUOUS")
        }
        w.pair(0, "ENDTAB"); w.pair(0, "ENDSEC")
        w.pair(0, "SECTION"); w.pair(2, "ENTITIES")
        val fitting = openings.filter { Plan.fits(points, it) }
        for (i in points.indices) {
            val a = points[i]; val b = points[(i + 1) % points.size]
            // The side, cut where its openings are.
            val cuts = fitting.filter { it.side == i }.sortedBy { it.offset }
            val len = Area.distance(a, b)
            fun at(d: Double) = Area.Point(a.x + (b.x - a.x) * d / len, a.y + (b.y - a.y) * d / len)
            var from = 0.0
            cuts.forEach { o -> if (o.offset > from) w.line("MUROS", at(from), at(o.offset)); from = maxOf(from, o.offset + o.width) }
            if (from < len) w.line("MUROS", at(from), b)
            w.text("COTAS", at(len / 2), 0.15, Units.length(len, LengthUnit.M))
            w.text("COTAS", a, 0.2, Plan.letter(i))
        }
        Plan.outline(points, wall).let { o -> o.indices.forEach { w.line("MUROS", o[it], o[(it + 1) % o.size]) } }
        fitting.forEach { o ->
            val (_, lines) = Plan.symbol(points, o)
            val layer = if (o.kind == Plan.OpeningKind.DOOR) "PUERTAS" else "VENTANAS"
            lines.forEach { (a, b) -> w.line(layer, a, b) }
        }
        if (points.isNotEmpty()) w.text("COTAS", Area.Point(points.minOf { it.x }, points.maxOf { it.y } + 0.6), 0.3, title)
        w.pair(0, "ENDSEC"); w.pair(0, "EOF")
        return w.b.toString()
    }
}
