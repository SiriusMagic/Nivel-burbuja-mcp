package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * «Plano»: the drawing of a room measured with Área por puntos, ready to be saved as an image, a PDF or an SVG. Pure:
 * [drawing] lays out everything on a page in pixels (grid every metre, the shape, each side's length, the corners'
 * letters, a scale bar and the totals); [svg] writes it out, and the Android side paints the same [Drawing] on a Canvas.
 * With the ceiling height it also gives the walls' m² (paint, tiles) and the room's volume (air conditioning).
 */
object Plan {
    const val WIDTH = 1000.0
    const val HEIGHT = 1414.0 // A4, portrait
    private const val MARGIN = 80.0
    /** The shape keeps clear of the page's sides, so the length beside a vertical side fits. */
    private const val BOX = 160.0
    private const val TOP = 190.0
    private const val BOTTOM = 300.0

    enum class Anchor { START, MIDDLE, END }
    data class Line(val x1: Double, val y1: Double, val x2: Double, val y2: Double)
    data class Label(val text: String, val x: Double, val y: Double, val size: Double, val bold: Boolean = false, val anchor: Anchor = Anchor.MIDDLE, val muted: Boolean = false)

    /**
     * A page: [corners] of the shape (pixels, y down), [grid] lines, [labels], [scale] bar and its metres; [outer] is the
     * walls' outside face when they have a thickness, [marks] the doors and windows.
     */
    data class Drawing(val corners: List<Pair<Double, Double>>, val grid: List<Line>, val labels: List<Label>, val scale: Line, val scaleMetres: Double,
        val outer: List<Pair<Double, Double>> = emptyList(), val marks: List<Mark> = emptyList())

    /** A door or a window in the side from corner [side] to the next: [offset] metres from that corner, [width] wide. */
    data class Opening(val side: Int, val kind: OpeningKind, val offset: Double, val width: Double)
    enum class OpeningKind(val key: String) { DOOR("door"), WINDOW("window");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } } }

    /** An opening drawn: the [gap] cut in the wall and its symbol's [lines] (a door's leaf and swing, a window's panes). */
    data class Mark(val kind: OpeningKind, val gap: Line, val lines: List<Line>)

    /** Whether [o] fits in its side of [points]. */
    fun fits(points: List<Area.Point>, o: Opening): Boolean {
        if (o.side !in points.indices || !o.offset.isFinite() || !o.width.isFinite() || o.offset < 0 || o.width <= 0) return false
        return o.offset + o.width <= Area.distance(points[o.side], points[(o.side + 1) % points.size]) + 1e-9
    }

    /** +1 when the corners go counter-clockwise (y up), −1 otherwise. */
    private fun turn(points: List<Area.Point>): Double {
        var twice = 0.0
        for (i in points.indices) { val a = points[i]; val b = points[(i + 1) % points.size]; twice += a.x * b.y - b.x * a.y }
        return if (twice >= 0) 1.0 else -1.0
    }

    /**
     * The walls' outside face: each side moved [thickness] metres outwards and the corners where they meet (mitred).
     * Empty when there is no thickness.
     */
    fun outline(points: List<Area.Point>, thickness: Double): List<Area.Point> {
        if (thickness <= 0 || !thickness.isFinite() || points.size < 3) return emptyList()
        val s = turn(points)
        val n = points.size
        fun shifted(i: Int): Pair<Area.Point, Area.Point> {
            val a = points[i]; val b = points[(i + 1) % n]
            val len = Area.distance(a, b).takeIf { it > 1e-12 } ?: 1.0
            val nx = (b.y - a.y) / len * s * thickness; val ny = -(b.x - a.x) / len * s * thickness   // outwards
            return Area.Point(a.x + nx, a.y + ny) to Area.Point(b.x + nx, b.y + ny)
        }
        return points.indices.map { i ->
            val (p1, p2) = shifted((i - 1 + n) % n); val (q1, q2) = shifted(i)
            val d1x = p2.x - p1.x; val d1y = p2.y - p1.y; val d2x = q2.x - q1.x; val d2y = q2.y - q1.y
            val den = d1x * d2y - d1y * d2x
            if (kotlin.math.abs(den) < 1e-12) q1 else {
                val t = ((q1.x - p1.x) * d2y - (q1.y - p1.y) * d2x) / den
                Area.Point(p1.x + t * d1x, p1.y + t * d1y)
            }
        }
    }

    /** An opening in metres: the gap's two ends, the hinge side's inward direction and the symbol's lines. */
    fun symbol(points: List<Area.Point>, o: Opening): Pair<Pair<Area.Point, Area.Point>, List<Pair<Area.Point, Area.Point>>> {
        val a = points[o.side]; val b = points[(o.side + 1) % points.size]
        val len = Area.distance(a, b)
        val ux = (b.x - a.x) / len; val uy = (b.y - a.y) / len
        val s = turn(points)
        val nx = -uy * s; val ny = ux * s                       // inwards
        val p = Area.Point(a.x + ux * o.offset, a.y + uy * o.offset)
        val q = Area.Point(p.x + ux * o.width, p.y + uy * o.width)
        val lines = when (o.kind) {
            OpeningKind.DOOR -> {
                // The leaf, open at 90° into the room, and its swing as a quarter circle back to the far jamb.
                val leaf = Area.Point(p.x + nx * o.width, p.y + ny * o.width)
                val arc = (0..12).map { k ->
                    val t = Math.PI / 2 * k / 12
                    Area.Point(p.x + (ux * kotlin.math.cos(t) + nx * kotlin.math.sin(t)) * o.width, p.y + (uy * kotlin.math.cos(t) + ny * kotlin.math.sin(t)) * o.width)
                }
                listOf(p to leaf) + arc.zipWithNext()
            }
            OpeningKind.WINDOW -> {
                val d = 0.05
                listOf(Area.Point(p.x + nx * d, p.y + ny * d) to Area.Point(q.x + nx * d, q.y + ny * d),
                    Area.Point(p.x - nx * d, p.y - ny * d) to Area.Point(q.x - nx * d, q.y - ny * d), p to q)
            }
        }
        return (p to q) to lines
    }

    /** The page's words (Spanish by default; the screen passes the phone's language). */
    data class Words(val perimeter: String = "Perímetro", val walls: String = "Paredes", val ceilingAt: String = "techo a", val volume: String = "Volumen")

    /** What a room gives besides its floor: [walls] m² (perimeter × height) and [volume] m³. */
    data class Room(val walls: Double, val volume: Double)

    fun room(shape: Area.Shape, height: Double?): Room? =
        height?.takeIf { it.isFinite() && it > 0 && it <= Area.MAX_METRES }?.let { Room(shape.perimeter * it, shape.area * it) }

    /** The corners of a triangle by its sides: A at the origin, B along x, C above. Null when it isn't a triangle. */
    fun triangleCorners(a: Double, b: Double, c: Double): List<Area.Point>? {
        if (Area.triangle(a, b, c).shape == null) return null
        // Sides: a = BC, b = CA, c = AB.
        val x = (b * b + c * c - a * a) / (2 * c)
        val y = kotlin.math.sqrt(max(0.0, b * b - x * x))
        return listOf(Area.Point(0.0, 0.0), Area.Point(c, 0.0), Area.Point(x, y))
    }

    /** The letter of corner [i]: A…Z, then A1, B1… */
    fun letter(i: Int): String = ('A' + i % 26).toString() + (if (i >= 26) (i / 26).toString() else "")

    /** A tidy grid step: at most 12 lines across the shape. */
    fun gridStep(span: Double): Double = listOf(0.1, 0.25, 0.5, 1.0, 2.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1000.0)
        .firstOrNull { span / it <= 12 } ?: 1000.0

    /**
     * The page for [points] (metres, y north up) whose measures are [shape]. [title] goes on top (escaped in the SVG);
     * [height] is the ceiling, when known.
     */
    fun drawing(points: List<Area.Point>, shape: Area.Shape, title: String, height: Double? = null, words: Words = Words(),
        openings: List<Opening> = emptyList(), wall: Double = 0.0, unit: LengthUnit = LengthUnit.M): Drawing {
        fun len(v: Double) = Units.length(v, unit)
        val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }; val maxY = points.maxOf { it.y }
        val spanX = max(maxX - minX, 1e-6); val spanY = max(maxY - minY, 1e-6)
        val boxW = WIDTH - 2 * BOX; val boxH = HEIGHT - TOP - BOTTOM
        val k = min(boxW / spanX, boxH / spanY)
        val offX = BOX + (boxW - spanX * k) / 2; val offY = TOP + (boxH - spanY * k) / 2
        fun px(p: Area.Point) = Pair(offX + (p.x - minX) * k, offY + (maxY - p.y) * k)
        val corners = points.map(::px)

        val step = gridStep(max(spanX, spanY))
        val grid = buildList {
            var gx = floor(minX / step) * step
            while (gx <= ceil(maxX / step) * step + 1e-9) {
                val x = offX + (gx - minX) * k
                if (x >= BOX - 1 && x <= WIDTH - BOX + 1) add(Line(x, TOP, x, HEIGHT - BOTTOM))
                gx += step
            }
            var gy = floor(minY / step) * step
            while (gy <= ceil(maxY / step) * step + 1e-9) {
                val y = offY + (maxY - gy) * k
                if (y >= TOP - 1 && y <= HEIGHT - BOTTOM + 1) add(Line(BOX, y, WIDTH - BOX, y))
                gy += step
            }
        }

        val labels = mutableListOf<Label>()
        labels += Label(title, MARGIN, 90.0, 44.0, bold = true, anchor = Anchor.START)
        labels += Label(Units.area(shape.area, unit), MARGIN, 145.0, 34.0, anchor = Anchor.START)
        // Sides: their length just outside the middle of each one.
        val cx = corners.sumOf { it.first } / corners.size; val cy = corners.sumOf { it.second } / corners.size
        val sideLengths = if (shape.sides.size == corners.size) shape.sides else corners.indices.map { i ->
            Area.distance(points[i], points[(i + 1) % points.size])
        }
        for (i in corners.indices) {
            val a = corners[i]; val b = corners[(i + 1) % corners.size]
            val mx = (a.first + b.first) / 2; val my = (a.second + b.second) / 2
            val dx = b.first - a.first; val dy = b.second - a.second; val len = hypot(dx, dy).takeIf { it > 0 } ?: continue
            var nx = -dy / len; var ny = dx / len
            if (nx * (mx - cx) + ny * (my - cy) < 0) { nx = -nx; ny = -ny }
            // Beside a vertical side the text starts (or ends) next to the line; above or below one it is centred.
            val anchor = when { nx > 0.7 -> Anchor.START; nx < -0.7 -> Anchor.END; else -> Anchor.MIDDLE }
            val gap = if (anchor == Anchor.MIDDLE) 30.0 else 14.0
            labels += Label(len(sideLengths[i]), mx + nx * gap, my + ny * gap + 9, 26.0, bold = true, anchor = anchor)
        }
        // Corners: their letter just outside, away from the two neighbours (into the room's notch at a corner over 180°).
        for ((i, c) in corners.withIndex()) {
            val prev = corners[(i - 1 + corners.size) % corners.size]; val next = corners[(i + 1) % corners.size]
            var dx = c.first - (prev.first + next.first) / 2; var dy = c.second - (prev.second + next.second) / 2
            if ((shape.angles.getOrNull(i) ?: 0.0) > 180) { dx = -dx; dy = -dy }
            val len = hypot(dx, dy).takeIf { it > 1e-6 } ?: run { dx = c.first - cx; dy = c.second - cy; hypot(dx, dy).takeIf { it > 1e-6 } ?: 1.0 }
            labels += Label(letter(i), c.first + dx / len * 26, c.second + dy / len * 26 + 8, 24.0, muted = true)
        }
        // Totals at the bottom.
        var y = HEIGHT - BOTTOM + 70
        labels += Label("${words.perimeter}: ${len(shape.perimeter)}", MARGIN, y, 28.0, anchor = Anchor.START)
        room(shape, height)?.let { r ->
            y += 40; labels += Label("${words.walls}: ${Units.area(r.walls, unit)} (${words.ceilingAt} ${len(height!!)})", MARGIN, y, 28.0, anchor = Anchor.START)
            y += 40; labels += Label("${words.volume}: ${Units.volume(r.volume, unit)}", MARGIN, y, 28.0, anchor = Anchor.START)
        }
        if (shape.angles.size == corners.size) {
            y += 40
            labels += Label(corners.indices.joinToString("  ") { "${letter(it)} ${Format.wholeDegrees(shape.angles[it])}" },
                MARGIN, y, 22.0, anchor = Anchor.START, muted = true)
        }
        // Scale bar: one grid step.
        val barY = HEIGHT - 45
        val scale = Line(WIDTH - MARGIN - step * k, barY, WIDTH - MARGIN, barY)
        labels += Label(len(step), (scale.x1 + scale.x2) / 2, barY - 16, 22.0, muted = true)
        labels += Label("Herramientas", MARGIN, barY + 8, 22.0, anchor = Anchor.START, muted = true)
        fun line(a: Area.Point, b: Area.Point) = px(a).let { p -> px(b).let { q -> Line(p.first, p.second, q.first, q.second) } }
        val marks = openings.filter { fits(points, it) }.map { o ->
            val (gap, lines) = symbol(points, o)
            Mark(o.kind, line(gap.first, gap.second), lines.map { (a, b) -> line(a, b) })
        }
        return Drawing(corners, grid, labels, scale, step, outline(points, wall).map(::px), marks)
    }

    /** The page as an SVG file (text only, every label escaped). */
    fun svg(d: Drawing): String = buildString {
        fun n(v: Double) = String.format(java.util.Locale.ROOT, "%.1f", v)
        append("""<svg xmlns="http://www.w3.org/2000/svg" width="${n(WIDTH)}" height="${n(HEIGHT)}" viewBox="0 0 ${n(WIDTH)} ${n(HEIGHT)}">""").append('\n')
        append("""<rect width="100%" height="100%" fill="#FFFFFF"/>""").append('\n')
        append("""<g stroke="#E3E6EA" stroke-width="1">""")
        d.grid.forEach { append("""<line x1="${n(it.x1)}" y1="${n(it.y1)}" x2="${n(it.x2)}" y2="${n(it.y2)}"/>""") }
        append("</g>\n")
        append("""<polygon points="${d.corners.joinToString(" ") { "${n(it.first)},${n(it.second)}" }}" fill="#DDF5A8" fill-opacity="0.6" stroke="#1D2A16" stroke-width="5" stroke-linejoin="round"/>""").append('\n')
        if (d.outer.size >= 3) append("""<polygon points="${d.outer.joinToString(" ") { "${n(it.first)},${n(it.second)}" }}" fill="none" stroke="#1D2A16" stroke-width="3" stroke-linejoin="miter"/>""").append('\n')
        d.marks.forEach { m ->
            append("""<line x1="${n(m.gap.x1)}" y1="${n(m.gap.y1)}" x2="${n(m.gap.x2)}" y2="${n(m.gap.y2)}" stroke="#FFFFFF" stroke-width="9"/>""")
            m.lines.forEach { append("""<line x1="${n(it.x1)}" y1="${n(it.y1)}" x2="${n(it.x2)}" y2="${n(it.y2)}" stroke="${if (m.kind == OpeningKind.DOOR) "#8A4B12" else "#1E5AA8"}" stroke-width="2.5"/>""") }
            append('\n')
        }
        d.corners.forEach { append("""<circle cx="${n(it.first)}" cy="${n(it.second)}" r="7" fill="#1D2A16"/>""") }
        append('\n')
        append("""<line x1="${n(d.scale.x1)}" y1="${n(d.scale.y1)}" x2="${n(d.scale.x2)}" y2="${n(d.scale.y2)}" stroke="#1D2A16" stroke-width="6"/>""").append('\n')
        d.labels.forEach {
            val anchor = when (it.anchor) { Anchor.START -> "start"; Anchor.MIDDLE -> "middle"; Anchor.END -> "end" }
            append("""<text x="${n(it.x)}" y="${n(it.y)}" font-family="sans-serif" font-size="${n(it.size)}" text-anchor="$anchor" fill="${if (it.muted) "#6B7280" else "#111827"}"${if (it.bold) " font-weight=\"bold\"" else ""}>${escape(it.text)}</text>""").append('\n')
        }
        append("</svg>\n")
    }

    fun escape(text: String): String = buildString(text.length) {
        for (ch in text) when (ch) {
            '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&apos;")
            else -> if (ch.code < 0x20 && ch != '\t') append(' ') else append(ch)
        }
    }

    /** True when every corner of [d] lies on the page (used by the tests). */
    fun fits(d: Drawing): Boolean = d.corners.all { (x, y) -> x in 0.0..WIDTH && y in 0.0..HEIGHT } && abs(d.scale.x2 - d.scale.x1) > 0
}
