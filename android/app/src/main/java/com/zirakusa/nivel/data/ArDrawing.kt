package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Shapes.Kind
import com.zirakusa.nivel.data.Tape.Point3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * What Metro AR paints over the camera: lines, outlines, dots and labels in screen pixels, worked out from the figures
 * in space and the camera's view-projection matrix. The page paints it with Compose and «Captura» paints the same
 * items on the photo, so the picture shows exactly what the screen did. Pure and tested.
 */
object ArDrawing {
    data class P2(val x: Float, val y: Float)

    sealed interface Item
    data class Line(val a: P2, val b: P2, val live: Boolean = false) : Item
    data class Outline(val points: List<P2>, val fill: Boolean) : Item
    data class Dot(val at: P2, val figure: Int, val index: Int) : Item
    /** A text pill; a shape's main label carries its [figure] (−1 for none) and shows a «×» to delete that shape. */
    data class Label(val text: String, val at: P2, val big: Boolean = false, val figure: Int = -1) : Item

    /** Where a main label's «×» sits (above the pill's middle), at [scale] pixels per dp; the page taps there to delete. */
    fun closeAt(label: Label, scale: Float): P2 {
        val lines = label.text.count { it == '\n' } + 1
        return P2(label.at.x, label.at.y - (lines * 20f / 2 + 18f) * scale)
    }

    /**
     * A point in space on the screen: [viewProj] is ARCore's projection × view (column-major, as OpenGL), the screen
     * [width] × [height] pixels with y down. Null when the point is behind the camera.
     */
    fun project(viewProj: FloatArray, p: Point3, width: Int, height: Int): P2? {
        val x = p.x.toFloat(); val y = p.y.toFloat(); val z = p.z.toFloat()
        val cx = viewProj[0] * x + viewProj[4] * y + viewProj[8] * z + viewProj[12]
        val cy = viewProj[1] * x + viewProj[5] * y + viewProj[9] * z + viewProj[13]
        val cw = viewProj[3] * x + viewProj[7] * y + viewProj[11] * z + viewProj[15]
        if (cw <= 1e-4f) return null
        return P2((cx / cw + 1f) / 2f * width, (1f - cy / cw) / 2f * height)
    }

    /** The texts of one figure's main result, in [unit]: «2,35 m», «45,0°», «P = 4,00 m · S = 1,00 m²»… */
    fun summary(f: Figure, m: Figure.Measures, unit: LengthUnit): String {
        fun l(v: Double) = Units.length(v, unit)
        return when (f.kind) {
            Kind.LINE, Kind.DISTANCE -> m.length?.let(::l) ?: ""
            Kind.HEIGHT -> m.height?.let { "↕ " + l(it) } ?: ""
            Kind.ANGLE -> m.angle?.let { Format.angle(it) } ?: ""
            Kind.POLYLINE -> m.length?.let { "P = " + l(it) } ?: ""
            Kind.RECTANGLE -> if (m.area != null) "P = ${l(m.perimeter!!)} · S = ${Units.area(m.area, unit)}" else m.length?.let(::l) ?: ""
            Kind.CIRCLE -> m.radius?.let { "R = ${l(it)} · D = ${l(2 * it)}\nC = ${l(m.perimeter!!)} · S = ${Units.area(m.area!!, unit)}" } ?: ""
            Kind.AREA -> listOfNotNull(m.area?.let { "S = " + Units.area(it, unit) }, m.perimeter?.let { "P = " + l(it) }).joinToString(" · ")
            Kind.VOLUME -> m.volume?.let { "V = ${Units.volume(it, unit)}\nS = ${Units.area(m.area ?: 0.0, unit)} · h = ${l(m.height ?: 0.0)}" }
                ?: listOfNotNull(m.area?.let { "S = " + Units.area(it, unit) }, m.perimeter?.let { "P = " + l(it) }).joinToString(" · ")
        }
    }

    /** A ring of [n] points round [centre] through [edge], on the plane with [normal] (the floor when unknown). */
    fun ring(centre: Point3, edge: Point3, normal: Point3?, n: Int = 48): List<Point3> = with(Shapes) {
        val r = edge - centre
        val radius = r.norm()
        if (radius < 1e-9) return emptyList()
        val nn = (normal ?: Point3(0.0, 1.0, 0.0)).unit()
        val u = (r - nn * (r dot nn)).unit().let { if (it.norm() < 1e-9) r.unit() else it }
        val v = (nn cross u).unit()
        (0 until n).map { i -> val a = 2 * PI * i / n; centre + u * (radius * cos(a)) + v * (radius * sin(a)) }
    }

    /**
     * Everything to paint for [figures] (the last one may be unfinished and follow the [cursor]). [project] turns a
     * point into pixels; [camera] and [liveHeight] as in [Figure.measures]. [dots] = false for «Captura» (no handles).
     */
    fun items(figures: List<Figure>, cursor: Point3?, camera: Point3?, liveHeight: Double?, unit: LengthUnit,
        dots: Boolean = true, project: (Point3) -> P2?): List<Item> = buildList {
        fun mid(a: P2, b: P2) = P2((a.x + b.x) / 2, (a.y + b.y) / 2)
        fun centroid(ps: List<P2>) = P2(ps.map { it.x }.average().toFloat(), ps.map { it.y }.average().toFloat())
        figures.forEachIndexed { fi, f ->
            val m = f.measures(cursor, camera, liveHeight)
            val open = !f.done && !f.raising && cursor != null
            val pts = f.corners + if (open && f.kind != Kind.DISTANCE) listOf(cursor) else emptyList()
            val shown = when (f.kind) {
                Kind.RECTANGLE -> if (open && f.points.size == 2) Shapes.rectangle(f.points[0], f.points[1], cursor) else pts
                Kind.HEIGHT -> if (f.points.size == 1 && liveHeight != null) listOf(f.points[0], Shapes.raised(f.points[0], liveHeight)) else pts
                else -> pts
            }
            val screen = shown.map(project)
            if (screen.any { it == null }) return@forEachIndexed        // part of it is behind the phone
            val s = screen.filterNotNull()
            val loop = f.kind == Kind.RECTANGLE && s.size == 4 || (f.kind == Kind.AREA || f.kind == Kind.VOLUME) && (f.closed || f.done)
            when (f.kind) {
                Kind.CIRCLE -> if (shown.size >= 2) {
                    ring(shown[0], shown[1], f.normal).map(project).takeIf { r -> r.none { it == null } }?.let { add(Outline(it.filterNotNull(), true)) }
                    add(Line(s[0], s[1], open))
                }
                Kind.AREA, Kind.RECTANGLE -> if (loop) add(Outline(s, true)) else s.zipWithNext { a, b -> add(Line(a, b, open)) }
                Kind.VOLUME -> {
                    if (loop) add(Outline(s, true)) else s.zipWithNext { a, b -> add(Line(a, b, open)) }
                    val h = f.height ?: if (f.raising) liveHeight else null
                    if (h != null && loop) {
                        val top = f.points.map { project(Shapes.raised(it, h)) }
                        if (top.none { it == null }) {
                            add(Outline(top.filterNotNull(), false))
                            s.zip(top.filterNotNull()).forEach { (a, b) -> add(Line(a, b)) }
                        }
                    }
                }
                else -> s.zipWithNext { a, b -> add(Line(a, b, open || f.raising)) }
            }
            // Each side's length on polylines, outlines and rectangles.
            if (f.kind in setOf(Kind.POLYLINE, Kind.AREA, Kind.RECTANGLE, Kind.VOLUME) && s.size >= 2) {
                val sideList = if (loop) s + s.first() else s
                val world = if (loop) shown + shown.first() else shown
                sideList.zipWithNext().forEachIndexed { i, (a, b) ->
                    add(Label(Units.length(Shapes.distance(world[i], world[i + 1]), unit), mid(a, b)))
                }
            }
            if (dots) f.corners.forEachIndexed { i, p -> project(p)?.let { add(Dot(it, fi, i)) } }
            val text = summary(f, m, unit)
            if (text.isNotEmpty()) {
                val at = when {
                    f.kind == Kind.ANGLE && s.size >= 2 -> s[1]
                    f.kind == Kind.CIRCLE -> s[0]
                    loop || f.kind == Kind.POLYLINE -> centroid(s)
                    s.size >= 2 -> mid(s[0], s[s.size - 1])
                    else -> s.firstOrNull() ?: return@forEachIndexed
                }
                add(Label(text, P2(at.x, at.y - 28f), big = true, figure = if (dots) fi else -1))
            }
        }
    }
}
