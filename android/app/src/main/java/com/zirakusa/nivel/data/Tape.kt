package com.zirakusa.nivel.data

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * «Metro AR»: a tape between two points in space, as ARCore gives them (metres; y points up, against gravity). From
 * the phone to any surface (a wall, the ceiling, a roof) and from one marked point to another: the straight distance,
 * its level and upright parts, and the slope between them (a roof's pitch, a ramp). Pure and tested.
 */
object Tape {
    data class Point3(val x: Double, val y: Double, val z: Double)

    /** What lies between [from] and [to]. */
    data class Span(val straight: Double, val level: Double, val upright: Double, val slopeDegrees: Double)

    fun span(from: Point3, to: Point3): Span {
        val dx = to.x - from.x; val dy = to.y - from.y; val dz = to.z - from.z
        val level = hypot(dx, dz)
        return Span(sqrt(dx * dx + dy * dy + dz * dz), level, dy, Math.toDegrees(atan2(dy, level)))
    }

    /** What Metro AR sees now, for the MCP tool: the distance to the aimed surface and the tape from the mark. */
    data class Live(val distance: Double, val span: Span?, val depth: Boolean, val at: Long)

    /** On the floor plan (Área por puntos): seen from above, x to the right and y ahead (ARCore's −z). */
    fun onPlan(p: Point3): Area.Point = Area.Point(p.x, -p.z)

    /** A distance ARCore gives is shown only when it is believable: a surface found between 5 cm and 20 m away. */
    fun believable(metres: Double): Boolean = metres.isFinite() && metres in 0.05..20.0
}
