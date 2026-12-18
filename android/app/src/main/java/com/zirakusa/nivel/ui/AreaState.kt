package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Area

/**
 * Área por puntos, as typed: [points] (x, y as text, so «3,» can be half written) or a [triangle] by its three sides.
 * [result] is worked out from what parses; the page only shows it.
 */
class AreaState {
    enum class Kind { POINTS, TRIANGLE }

    class Row(x: String = "", y: String = "") {
        var x by mutableStateOf(x)
        var y by mutableStateOf(y)
        fun point(): Area.Point? = Area.number(x)?.let { px -> Area.number(y)?.let { Area.Point(px, it) } }
    }

    var kind by mutableStateOf(Kind.POINTS)
    /** How many points or sides came from the metro since the last «Empezar de nuevo» (shown in Metro). */
    var fromMetro by mutableStateOf(0); private set
    /** Three corners to start with: a right triangle is the most common first shape. */
    val points = mutableStateListOf(Row("0", "0"), Row(), Row())
    val sides = mutableStateListOf("", "", "")

    fun addPoint() { if (points.size < Area.MAX_POINTS) points.add(Row()) }
    /** The next empty side gets [metres] (after c, it starts again at a); the triangle is shown. Its index, 0–2. */
    fun addSide(metres: Double): Int {
        kind = Kind.TRIANGLE
        fromMetro++
        val i = sides.indexOfFirst { Area.number(it) == null }.let { if (it < 0) { for (k in sides.indices) sides[k] = ""; 0 } else it }
        sides[i] = text(metres)
        return i
    }

    /**
     * A corner measured with the metro: [distance] towards [heading]. The first one starts a new shape (corners typed by
     * hand are in another frame) and fixes «north», so P1 is straight ahead. Its number from 1; [MAX_POINTS] when full.
     */
    fun addPolar(distance: Double, heading: Double): Int {
        kind = Kind.POINTS
        fromMetro++
        val start = north ?: heading.also { north = it; points.clear(); points.addAll(listOf(Row(), Row(), Row())) }
        val p = Area.polar(distance, heading - start)
        val i = points.indexOfFirst { it.point() == null }.takeIf { it >= 0 }
            ?: if (points.size >= Area.MAX_POINTS) return Area.MAX_POINTS else { points.add(Row()); points.lastIndex }
        points[i].x = text(p.x); points[i].y = text(p.y)
        return i + 1
    }
    private var north: Double? = null
    private fun text(v: Double) = String.format(java.util.Locale.forLanguageTag("es-ES"), "%.2f", v)

    fun removePoint(i: Int) { if (points.size > 3 && i in points.indices) points.removeAt(i) }
    fun clear() { north = null; fromMetro = 0; points.clear(); points.addAll(listOf(Row("0", "0"), Row(), Row())); for (i in sides.indices) sides[i] = "" }

    /** The corners that parse, in order; a corner half written is left out (and counted in [missing]). */
    val parsed: List<Area.Point> get() = points.mapNotNull { it.point() }
    val missing: Int get() = when (kind) {
        Kind.POINTS -> points.count { it.point() == null }
        Kind.TRIANGLE -> sides.count { Area.number(it) == null }
    }

    val result: Area.Result get() = when (kind) {
        Kind.POINTS -> Area.polygon(parsed)
        Kind.TRIANGLE -> sides.map { Area.number(it) }.let { (a, b, c) ->
            if (a == null || b == null || c == null) Area.Result.no(Area.Problem.FEW_POINTS) else Area.triangle(a, b, c)
        }
    }
}
