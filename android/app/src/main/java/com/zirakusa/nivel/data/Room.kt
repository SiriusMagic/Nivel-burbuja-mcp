package com.zirakusa.nivel.data

import kotlin.math.hypot

/**
 * «Habitación a mano»: a room walked round wall by wall (a direction and a length each), with a tape or a laser. The last
 * wall closes by itself; [Result.gap] says how much is missing to come back to the start. The shape is [Area]'s, so it
 * goes on to the plan. Metres.
 */
object Room {
    data class Wall(val dir: Emt.Dir, val length: Double)
    /** [corners] as in Área por puntos; [closing] the wall added to close (0 = it closed by itself). */
    data class Result(val corners: List<Area.Point>, val shape: Area.Shape?, val problem: Area.Problem?, val closing: Double)

    val DIRS = listOf(Emt.Dir.UP, Emt.Dir.DOWN, Emt.Dir.LEFT, Emt.Dir.RIGHT)
    const val MAX_WALLS = 40

    fun solve(walls: List<Wall>): Result {
        var x = 0.0; var y = 0.0
        val points = mutableListOf(Area.Point(0.0, 0.0))
        walls.forEachIndexed { i, w ->
            x += w.dir.axis.x * w.length; y += w.dir.axis.y * w.length
            // Two walls straight on are one; only real corners stay.
            if (i > 0 && walls[i - 1].dir == w.dir) points[points.lastIndex] = Area.Point(x, y) else points += Area.Point(x, y)
        }
        val closing = hypot(x, y)
        // A tape is never exact: ending within 1 cm of the start is closed.
        val corners = if (closing < 0.01 && points.size > 1) points.dropLast(1) else points
        val r = Area.polygon(corners)
        return Result(corners, r.shape, r.problem, if (closing < 0.01) 0.0 else closing)
    }

    /** What the walls take: their area (perimeter × [height]) and the room's volume. */
    fun wallArea(s: Area.Shape, height: Double) = s.perimeter * height
    fun volume(s: Area.Shape, height: Double) = s.area * height
}
