package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Tape.Point3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * The geometry of Metro AR's nine tools, on points in space as ARCore gives them (metres, y up). Pure and tested;
 * ARCore only supplies the points, the camera's position and the direction it looks.
 *
 * Areas use Newell's method (the shoelace formula in 3D): exact for any flat polygon, concave ones included.
 */
object Shapes {
    enum class Kind(val key: String) {
        LINE("line"), HEIGHT("height"), ANGLE("angle"), DISTANCE("distance"), POLYLINE("polyline"),
        RECTANGLE("rectangle"), CIRCLE("circle"), AREA("area"), VOLUME("volume");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    operator fun Point3.minus(o: Point3) = Point3(x - o.x, y - o.y, z - o.z)
    operator fun Point3.plus(o: Point3) = Point3(x + o.x, y + o.y, z + o.z)
    operator fun Point3.times(k: Double) = Point3(x * k, y * k, z * k)
    infix fun Point3.dot(o: Point3) = x * o.x + y * o.y + z * o.z
    infix fun Point3.cross(o: Point3) = Point3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun Point3.norm() = sqrt(this dot this)
    fun Point3.unit(): Point3 = norm().let { if (it < 1e-12) this else this * (1 / it) }

    fun distance(a: Point3, b: Point3) = (b - a).norm()

    /** The angle at [vertex] between the arms to [a] and [b], in degrees (0–180); null when an arm has no length. */
    fun angle(a: Point3, vertex: Point3, b: Point3): Double? {
        val u = a - vertex; val v = b - vertex
        if (u.norm() < 1e-9 || v.norm() < 1e-9) return null
        return Math.toDegrees(acos(((u dot v) / (u.norm() * v.norm())).coerceIn(-1.0, 1.0)))
    }

    /** The length of a chain of points (open). */
    fun pathLength(points: List<Point3>) = points.zipWithNext { a, b -> distance(a, b) }.sum()

    /** The perimeter of a closed polygon (the last side goes back to the first point). */
    fun perimeter(points: List<Point3>) = if (points.size < 2) 0.0 else pathLength(points) + distance(points.last(), points.first())

    /** Newell's normal of a polygon: its length is twice the area, its direction the polygon's facing. */
    fun newell(points: List<Point3>): Point3 {
        var nx = 0.0; var ny = 0.0; var nz = 0.0
        for (i in points.indices) {
            val a = points[i]; val b = points[(i + 1) % points.size]
            nx += (a.y - b.y) * (a.z + b.z); ny += (a.z - b.z) * (a.x + b.x); nz += (a.x - b.x) * (a.y + b.y)
        }
        return Point3(nx, ny, nz)
    }

    /** The area of a flat polygon in space, concave or not (shoelace via [newell]). */
    fun polygonArea(points: List<Point3>): Double = if (points.size < 3) 0.0 else newell(points).norm() / 2

    /** The area of the polygon seen from above (on the floor): what a vertical prism over it holds per metre of height. */
    fun floorArea(points: List<Point3>): Double = if (points.size < 3) 0.0 else abs(newell(points).y) / 2

    /** The volume of a box-like shape: the [base] (seen from above) raised [height] metres straight up. */
    fun prismVolume(base: List<Point3>, height: Double) = floorArea(base) * abs(height)

    /**
     * A rectangle from two corners [p1], [p2] (its first side) and any point [cursor] that sets how wide it is: only the
     * part of the cursor square to the first side counts, so the four corners are always a true rectangle.
     */
    fun rectangle(p1: Point3, p2: Point3, cursor: Point3): List<Point3> {
        val side = p2 - p1
        val len2 = side dot side
        val rel = cursor - p1
        val along = if (len2 < 1e-12) 0.0 else (rel dot side) / len2
        val width = rel - side * along
        return listOf(p1, p2, p2 + width, p1 + width)
    }

    /** A circle's measures from its radius: diameter, circumference and area. */
    data class Circle(val radius: Double, val diameter: Double, val circumference: Double, val area: Double)
    fun circle(radius: Double) = Circle(radius, 2 * radius, 2 * PI * radius, PI * radius * radius)

    /** [p] moved onto the plane through [origin] with normal [normal] («plano bloqueado»: the shape stays flat). */
    fun onPlane(p: Point3, origin: Point3, normal: Point3): Point3 {
        val n = normal.unit()
        if (n.norm() < 1e-9) return p
        return p - n * ((p - origin) dot n)
    }

    /**
     * Height without touching the top: how far above [base] the line of sight from [camera] along [forward] passes the
     * vertical through the base (the closest point between the two lines). Null when the phone looks along that
     * vertical, or away from it. Never below 0.
     */
    fun heightFrom(base: Point3, camera: Point3, forward: Point3): Double? {
        val f = forward.unit()
        val up = Point3(0.0, 1.0, 0.0)
        val w = base - camera
        val b = up dot f
        val denom = 1 - b * b
        if (denom < 1e-6) return null
        val d = up dot w; val e = f dot w
        val t = (b * e - d) / denom          // along the vertical, from the base
        val s = (e - b * d) / denom          // along the line of sight, from the camera
        if (s <= 0) return null
        return t.coerceAtLeast(0.0)
    }

    /** Area and volume close the shape when the cursor comes back near the first point: 6 cm, or 8 cm from afar. */
    fun snapsToFirst(points: List<Point3>, cursor: Point3, cameraDistance: Double): Boolean =
        points.size >= 3 && distance(points.first(), cursor) <= if (cameraDistance > 1.2) 0.08 else 0.06

    /** The vertical edge's top for a point at [height] above it. */
    fun raised(p: Point3, height: Double) = Point3(p.x, p.y + height, p.z)

    /** Horizontal distance between two points (on the floor). */
    fun levelDistance(a: Point3, b: Point3) = hypot(b.x - a.x, b.z - a.z)
}
