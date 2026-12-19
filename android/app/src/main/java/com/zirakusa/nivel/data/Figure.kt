package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Shapes.Kind
import com.zirakusa.nivel.data.Tape.Point3

/**
 * One shape being measured in Metro AR, step by step: each «＋» adds the point under the cross ([add]), «Hecho» ends a
 * chain or an outline ([finish]), «Deshacer» goes one step back or reopens a finished shape ([undo]) and a finished
 * point can be dragged ([move]). Pure: the page keeps a list of these and ARCore only gives the points.
 *
 * Rectangles keep their three defining points (two corners and the width); [corners] gives the four. Volumes keep the
 * base's outline and the [height] raised over it. [normal] is the surface's facing at the first point: rectangles,
 * areas and volume bases stay on that plane («plano bloqueado»).
 */
class Figure(val kind: Kind, points: List<Point3> = emptyList(), var height: Double? = null, var done: Boolean = false,
    var closed: Boolean = false, var normal: Point3? = null) {
    val points: MutableList<Point3> = points.toMutableList()

    /** What the shape gives (null where it does not apply). Lengths in metres, area m², volume m³, angle degrees. */
    data class Measures(val length: Double? = null, val perimeter: Double? = null, val area: Double? = null,
        val volume: Double? = null, val angle: Double? = null, val radius: Double? = null, val height: Double? = null,
        val sides: List<Double> = emptyList())

    /** How many points this kind takes before it is done by itself (0 = as many as you like, then «Hecho»). */
    val fixedPoints: Int get() = when (kind) {
        Kind.DISTANCE -> 1; Kind.LINE, Kind.CIRCLE, Kind.HEIGHT -> 2; Kind.ANGLE, Kind.RECTANGLE -> 3
        Kind.POLYLINE, Kind.AREA, Kind.VOLUME -> 0
    }

    /** Whether the base is outlined and the next taps set the height (Volume) or the top (Height). */
    val raising: Boolean get() = !done && ((kind == Kind.VOLUME && closed) || (kind == Kind.HEIGHT && points.size == 1))

    /** «Hecho» is offered: a chain or outline with enough points that is still open. */
    val canFinish: Boolean get() = !done && when (kind) {
        Kind.POLYLINE -> points.size >= 2
        Kind.AREA -> points.size >= 3
        Kind.VOLUME -> !closed && points.size >= 3
        else -> false
    }

    private fun flat(p: Point3): Point3 {
        val n = normal ?: return p
        val first = points.firstOrNull() ?: return p
        return if (kind == Kind.RECTANGLE || kind == Kind.AREA || (kind == Kind.VOLUME && !closed)) Shapes.onPlane(p, first, n) else p
    }

    /**
     * «＋» with the cross on [p]; [liveHeight] is the height the phone points at (Height and Volume). [cameraDistance]
     * widens the snap to the first point from afar. Returns true when the figure is finished.
     */
    fun add(p: Point3, liveHeight: Double? = null, cameraDistance: Double = 1.0): Boolean {
        if (done) return true
        if (raising) {
            height = (liveHeight ?: return false).coerceAtLeast(MIN_HEIGHT)
            if (kind == Kind.HEIGHT) points.add(Shapes.raised(points[0], height!!))
            done = true; return true
        }
        val q = flat(p)
        if ((kind == Kind.AREA || kind == Kind.VOLUME) && Shapes.snapsToFirst(points, q, cameraDistance)) { finish(); return done }
        if (points.size < MAX_POINTS) points.add(q)
        if (fixedPoints in 1..points.size && kind != Kind.HEIGHT) done = true
        return done
    }

    /** «Hecho»: ends a chain, closes an outline (a volume then asks for its height). */
    fun finish() {
        if (!canFinish) return
        when (kind) {
            Kind.VOLUME -> closed = true
            Kind.AREA -> { closed = true; done = true }
            else -> done = true
        }
    }

    /** «Deshacer»: one step back. False when nothing is left (the page then drops the figure). */
    fun undo(): Boolean {
        when {
            kind == Kind.VOLUME && done -> { done = false; height = null }
            kind == Kind.VOLUME && closed -> closed = false
            kind == Kind.AREA && closed -> { closed = false; done = false }
            kind == Kind.HEIGHT && done -> { done = false; height = null; points.removeAt(points.lastIndex) }
            kind == Kind.POLYLINE && done -> done = false
            else -> { if (points.isNotEmpty()) points.removeAt(points.lastIndex); done = false }
        }
        return points.isNotEmpty()
    }

    /** Points to show and drag: a rectangle's four corners, a volume's base, the rest as taken. */
    val corners: List<Point3> get() = if (kind == Kind.RECTANGLE && points.size == 3) Shapes.rectangle(points[0], points[1], points[2]) else points

    /** A finished point dragged to [p]. For a rectangle, corners 2 and 3 both set the width. */
    fun move(index: Int, p: Point3) {
        when {
            kind == Kind.RECTANGLE && points.size == 3 -> {
                val i = index.coerceAtMost(2)
                if (index == 3) {   // the fourth corner: same width as moving the third, seen from P1
                    val w = p - points[0]; points[2] = points[1] + w
                } else points[i] = p
            }
            kind == Kind.HEIGHT -> if (index == 0 && points.isNotEmpty()) {
                points[0] = p; if (points.size > 1) points[1] = Shapes.raised(p, height ?: 0.0)
            } else if (index == 1 && points.isNotEmpty()) {
                height = (p.y - points[0].y).coerceAtLeast(MIN_HEIGHT); points[1] = Shapes.raised(points[0], height!!)
            }
            index in points.indices -> points[index] = p
        }
    }
    private operator fun Point3.minus(o: Point3) = Point3(x - o.x, y - o.y, z - o.z)
    private operator fun Point3.plus(o: Point3) = Point3(x + o.x, y + o.y, z + o.z)

    /**
     * The measures now. While unfinished the [cursor] counts as the next point (so the length follows the cross),
     * [camera] is the phone's position (for Distance) and [liveHeight] the height it points at.
     */
    fun measures(cursor: Point3? = null, camera: Point3? = null, liveHeight: Double? = null): Measures {
        val live = if (!done && !raising && cursor != null) points + flat(cursor) else points.toList()
        return when (kind) {
            Kind.LINE -> if (live.size >= 2) Measures(length = Shapes.distance(live[0], live[1])) else Measures()
            Kind.DISTANCE -> live.firstOrNull()?.let { p -> camera?.let { Measures(length = Shapes.distance(it, p)) } } ?: Measures()
            Kind.HEIGHT -> (if (done) height else liveHeight)?.let { Measures(height = it, length = it) } ?: Measures()
            Kind.ANGLE -> if (live.size >= 3) Measures(angle = Shapes.angle(live[0], live[1], live[2])) else Measures()
            Kind.POLYLINE -> Measures(length = Shapes.pathLength(live), sides = live.zipWithNext { a, b -> Shapes.distance(a, b) })
            Kind.RECTANGLE -> {
                val c = if (live.size >= 3) Shapes.rectangle(live[0], live[1], live[2]) else live
                if (c.size == 4) {
                    val sides = c.indices.map { Shapes.distance(c[it], c[(it + 1) % 4]) }
                    Measures(perimeter = sides.sum(), area = sides[0] * sides[1], sides = sides)
                } else Measures(length = Shapes.pathLength(c))
            }
            Kind.CIRCLE -> if (live.size >= 2) Shapes.circle(Shapes.distance(live[0], live[1])).let {
                Measures(radius = it.radius, length = it.diameter, perimeter = it.circumference, area = it.area)
            } else Measures()
            Kind.AREA -> {
                val outline = if (closed) points else live
                Measures(perimeter = if (closed) Shapes.perimeter(outline) else Shapes.pathLength(outline),
                    area = if (outline.size >= 3) Shapes.polygonArea(outline) else null,
                    sides = (if (closed) outline + outline.take(1) else outline).zipWithNext { a, b -> Shapes.distance(a, b) })
            }
            Kind.VOLUME -> {
                val outline = if (closed) points else live
                val h = height ?: if (raising) liveHeight else null
                Measures(perimeter = if (closed) Shapes.perimeter(outline) else Shapes.pathLength(outline),
                    area = if (outline.size >= 3) Shapes.polygonArea(outline) else null, height = h,
                    volume = h?.let { Shapes.prismVolume(outline, it) })
            }
        }
    }

    companion object {
        const val MAX_POINTS = 50
        /** A height is never shown below 1 cm. */
        const val MIN_HEIGHT = 0.01
    }
}

/** What Metro AR shows now, for the MCP tool: the shapes, the cross, the phone and the height it points at; [at] in ms. */
data class ArLive(val figures: List<Figure>, val cursor: Point3?, val camera: Point3?, val liveHeight: Double?, val at: Long,
    val advice: ArEnvironment.Problem? = null, val heightHeld: Boolean = false)
