package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Área por puntos: the m² and the distances of a shape measured by hand or with the metro. Points (x, y) in metres make
 * any polygon, in the order of its corners (shoelace formula); a triangle can also come from its three sides (Heron).
 * Pure and tested; metres, m² and degrees.
 */
object Area {
    data class Point(val x: Double, val y: Double)

    /** What a shape gives: [sides] in order (the last one closes it), [perimeter], [area] in m². */
    data class Shape(val sides: List<Double>, val perimeter: Double, val area: Double, val angles: List<Double> = emptyList())

    /** Why a shape has no area. */
    enum class Problem { FEW_POINTS, CROSSING, NOT_A_TRIANGLE, NOT_POSITIVE }

    class Result private constructor(val shape: Shape?, val problem: Problem?) {
        companion object {
            fun of(shape: Shape) = Result(shape, null)
            fun no(problem: Problem) = Result(null, problem)
        }
    }

    const val MAX_POINTS = 50
    /** Nothing a phone measures is bigger than this (metres). */
    const val MAX_METRES = 10_000.0

    fun distance(a: Point, b: Point) = hypot(b.x - a.x, b.y - a.y)

    /** A polygon by its corners, in order. Needs 3 points, no repeated corners and sides that don't cross. */
    fun polygon(points: List<Point>): Result {
        val p = points.filterIndexed { i, pt -> i == 0 || pt != points[i - 1] }.let { if (it.size > 1 && it.first() == it.last()) it.dropLast(1) else it }
        if (p.size < 3) return Result.no(Problem.FEW_POINTS)
        if (crosses(p)) return Result.no(Problem.CROSSING)
        var twice = 0.0
        for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; twice += a.x * b.y - b.x * a.y }
        val area = abs(twice) / 2
        if (area < 1e-9) return Result.no(Problem.NOT_POSITIVE)
        val sides = p.indices.map { distance(p[it], p[(it + 1) % p.size]) }
        val angles = p.indices.map { i -> inner(p[(i - 1 + p.size) % p.size], p[i], p[(i + 1) % p.size], twice > 0) }
        return Result.of(Shape(sides, sides.sum(), area, angles))
    }

    /** A triangle by its sides (Heron); its angles opposite each side. */
    fun triangle(a: Double, b: Double, c: Double): Result {
        if (listOf(a, b, c).any { !it.isFinite() || it <= 0 }) return Result.no(Problem.NOT_POSITIVE)
        if (a + b <= c || a + c <= b || b + c <= a) return Result.no(Problem.NOT_A_TRIANGLE)
        val s = (a + b + c) / 2
        val area = sqrt(s * (s - a) * (s - b) * (s - c))
        fun angle(opposite: Double, x: Double, y: Double) = Math.toDegrees(acos(((x * x + y * y - opposite * opposite) / (2 * x * y)).coerceIn(-1.0, 1.0)))
        return Result.of(Shape(listOf(a, b, c), a + b + c, area, listOf(angle(a, b, c), angle(b, a, c), angle(c, a, b))))
    }

    /** A rectangle (a room, a wall): [width] × [length]. */
    fun rectangle(width: Double, length: Double): Result {
        if (!width.isFinite() || !length.isFinite() || width <= 0 || length <= 0) return Result.no(Problem.NOT_POSITIVE)
        return polygon(listOf(Point(0.0, 0.0), Point(width, 0.0), Point(width, length), Point(0.0, length)))
    }

    /**
     * The compass-like direction the back camera looks along, in degrees 0–360, from the rotation matrix's third column
     * ([r02], [r12]: the phone's z axis in the world's east and north). The camera looks along −z. Null when it looks
     * almost straight down, where the direction means nothing.
     */
    fun cameraHeading(r02: Double, r12: Double): Double? {
        val east = -r02; val north = -r12
        if (hypot(east, north) < 0.05) return null
        return (Math.toDegrees(kotlin.math.atan2(east, north)) + 360) % 360
    }

    /** A corner seen from where you stand: [distance] metres away towards [heading] degrees. */
    fun polar(distance: Double, heading: Double): Point {
        val a = Math.toRadians(heading)
        return Point(distance * kotlin.math.sin(a), distance * kotlin.math.cos(a))
    }

    /** A number as people write it: «3,5», «3.5», « 12 ». Null when it is not one, or out of range. */
    fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && abs(it) <= MAX_METRES }

    /** The inside angle at [b], in degrees, for a polygon turning counter-clockwise ([ccw]) or not. */
    private fun inner(a: Point, b: Point, c: Point, ccw: Boolean): Double {
        val ux = a.x - b.x; val uy = a.y - b.y; val vx = c.x - b.x; val vy = c.y - b.y
        val cross = ux * vy - uy * vx
        val dot = ux * vx + uy * vy
        var deg = Math.toDegrees(kotlin.math.atan2(abs(cross), dot))
        // Turning the other way than the polygon: a reflex corner.
        if ((cross > 0) == ccw && abs(cross) > 1e-12) deg = 360 - deg
        return deg
    }

    /** Whether two sides that don't share a corner cross each other. */
    private fun crosses(p: List<Point>): Boolean {
        val n = p.size
        for (i in 0 until n) for (j in i + 1 until n) {
            if (j == i + 1 || (i == 0 && j == n - 1)) continue
            if (segmentsCross(p[i], p[(i + 1) % n], p[j], p[(j + 1) % n])) return true
        }
        return false
    }

    private fun segmentsCross(a: Point, b: Point, c: Point, d: Point): Boolean {
        fun side(p: Point, q: Point, r: Point) = (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
        val d1 = side(c, d, a); val d2 = side(c, d, b); val d3 = side(a, b, c); val d4 = side(a, b, d)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }
}
