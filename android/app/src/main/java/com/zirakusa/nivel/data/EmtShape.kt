package com.zirakusa.nivel.data

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** The tube's axis in space, bent from the marks alone (as the person will do it), for the drawing and the animation. */
object EmtShape {
    /** A point of the axis; [s] inches along the tube. */
    data class Point(val s: Double, val at: Vec)

    /**
     * The tube with the first [done] bends made (2.5 = the third one half way). It follows only the sheet: arrow marks,
     * angles and turns, from where the first leg starts; so the finished shape checks the marks against the route.
     */
    fun bent(route: Emt.Route, done: Double = route.marks.size.toDouble(), stepDegrees: Double = 6.0): List<Point> {
        var d = route.legs.first().heading
        var at = route.legs.first().from
        // The plane of the first bend; with no bends any perpendicular does.
        var n = route.legs.getOrNull(1)?.let { (d cross it.heading).unit() } ?: Vec(0.0, 0.0, 1.0)
        val r = route.bender.radius
        val out = mutableListOf(Point(0.0, at))
        var s = 0.0
        route.marks.forEachIndexed { i, m ->
            val start = m.mark + route.bender.arrow
            at += d * (start - s); s = start
            out += Point(s, at)
            n = n.turned(d, Math.toRadians(-m.rotate))
            val part = (done - i).coerceIn(0.0, 1.0)
            val whole = Math.toRadians(m.angle); val total = whole * part
            if (total > 0) {
                val k = maxOf(1, ceil(m.angle * part / stepDegrees).toInt())
                val centre = at + (n cross d) * r
                val arm = at - centre; val heading = d
                for (j in 1..k) { val a = total * j / k; at = centre + arm.turned(n, a); out += Point(s + r * a, at); d = heading.turned(n, a) }
            }
            s += r * whole
            if (part < 1) { at += d * (r * (whole - total)); out += Point(s, at) }
        }
        out += Point(route.cut, at + d * (route.cut - s))
        return out
    }

    /** The point of the axis [s] inches along [points]. */
    fun along(points: List<Point>, s: Double): Vec {
        val i = points.indexOfFirst { it.s >= s }.let { if (it < 0) points.lastIndex else it }
        if (i == 0) return points[0].at
        val a = points[i - 1]; val b = points[i]
        val k = if (b.s - a.s < 1e-9) 1.0 else ((s - a.s) / (b.s - a.s)).coerceIn(0.0, 1.0)
        return a.at + (b.at - a.at) * k
    }

    /** Whether two parts of the finished tube (not neighbours) are closer than its thickness. */
    fun collides(route: Emt.Route): Boolean {
        val p = bent(route, stepDegrees = 10.0)
        val od = route.bender.od
        for (i in 0 until p.size - 1) for (j in i + 2 until p.size - 1) {
            if (p[j].s - p[i + 1].s < 2 * od) continue
            if (distance(p[i].at, p[i + 1].at, p[j].at, p[j + 1].at) < od * 0.999) return true
        }
        return false
    }

    /** The shortest distance between segments a–b and c–d. */
    internal fun distance(a: Vec, b: Vec, c: Vec, d: Vec): Double {
        val u = b - a; val v = d - c; val w = a - c
        val uu = u dot u; val vv = v dot v; val uv = u dot v; val uw = u dot w; val vw = v dot w
        val det = uu * vv - uv * uv
        var s = if (det > 1e-9) ((uv * vw - vv * uw) / det).coerceIn(0.0, 1.0) else 0.0
        var t = if (vv < 1e-12) 0.0 else (uv * s + vw) / vv
        if (t !in 0.0..1.0 || det <= 1e-9) {
            t = t.coerceIn(0.0, 1.0)
            s = if (uu < 1e-12) 0.0 else ((uv * t - uw) / uu).coerceIn(0.0, 1.0)
            if (vv >= 1e-12) t = ((uv * s + vw) / vv).coerceIn(0.0, 1.0)
        }
        return ((a + u * s) - (c + v * t)).length
    }

    /** How the tube is looked at: [yaw] turns it left and right, [pitch] looks from above, in degrees. Front view = 0, 0. */
    data class Camera(val yaw: Double = 0.0, val pitch: Double = 0.0) {
        /** On screen (x right, y down) and how near (z towards the person). */
        fun see(p: Vec): Vec {
            val a = Math.toRadians(yaw); val b = Math.toRadians(pitch)
            val x = p.x * cos(a) + p.z * sin(a); val z = -p.x * sin(a) + p.z * cos(a)
            return Vec(x, -(p.y * cos(b) - z * sin(b)), p.y * sin(b) + z * cos(b))
        }
        fun dragged(dx: Double, dy: Double) = Camera((yaw + dx) % 360, (pitch + dy).coerceIn(-89.0, 89.0))
        companion object { val FRONT = Camera(); val CORNER = Camera(-35.0, 25.0) }
    }

    /** Fits what [camera] sees of [points] in [width] × [height] with [margin] all round: screen = seen · [scale] + ([dx], [dy]). */
    data class Fit(val camera: Camera, val scale: Double, val dx: Double, val dy: Double) {
        fun x(p: Vec) = camera.see(p).x * scale + dx
        fun y(p: Vec) = camera.see(p).y * scale + dy
    }
    fun fit(points: List<Vec>, camera: Camera, width: Double, height: Double, margin: Double): Fit {
        val seen = points.map(camera::see)
        val x0 = seen.minOf { it.x }; val x1 = seen.maxOf { it.x }; val y0 = seen.minOf { it.y }; val y1 = seen.maxOf { it.y }
        val k = minOf((width - 2 * margin) / maxOf(x1 - x0, 1.0), (height - 2 * margin) / maxOf(y1 - y0, 1.0)).coerceIn(1e-6, width / 12)
        return Fit(camera, k, width / 2 - (x0 + x1) / 2 * k, height / 2 - (y0 + y1) / 2 * k)
    }
}
