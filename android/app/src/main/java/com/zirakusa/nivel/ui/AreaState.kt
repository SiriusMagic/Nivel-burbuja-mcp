package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Plan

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
    var fromMetro by mutableIntStateOf(0); private set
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
        if (fromAr) { fromAr = false; north = null }
        val start = north ?: heading.also { north = it; restart() }
        return put(Area.polar(distance, heading - start))
    }

    /**
     * A corner from Metro AR, already on the floor plan (metres). The first one starts a new shape (the metro's
     * corners and the ones typed by hand are in other frames). Its number from 1; [MAX_POINTS] when full.
     */
    fun addPlan(p: Area.Point): Int {
        kind = Kind.POINTS
        fromMetro++
        if (!fromAr) { fromAr = true; north = null; restart() }
        return put(p)
    }

    private fun restart() { points.clear(); points.addAll(listOf(Row(), Row(), Row())) }
    private fun put(p: Area.Point): Int {
        val i = points.indexOfFirst { it.point() == null }.takeIf { it >= 0 }
            ?: if (points.size >= Area.MAX_POINTS) return Area.MAX_POINTS else { points.add(Row()); points.lastIndex }
        points[i].x = text(p.x); points[i].y = text(p.y)
        return i + 1
    }
    private var north: Double? = null
    private var fromAr = false
    private fun text(v: Double) = String.format(java.util.Locale.forLanguageTag("es-ES"), "%.2f", v)

    fun removePoint(i: Int) { if (points.size > 3 && i in points.indices) points.removeAt(i) }
    fun clear() { north = null; fromAr = false; fromMetro = 0; points.clear(); points.addAll(listOf(Row("0", "0"), Row(), Row())); for (i in sides.indices) sides[i] = "" }

    /** The corners that parse, in order; a corner half written is left out (and counted in [missing]). */
    val parsed: List<Area.Point> get() = points.mapNotNull { it.point() }
    val missing: Int get() = when (kind) {
        Kind.POINTS -> points.count { it.point() == null }
        Kind.TRIANGLE -> sides.count { Area.number(it) == null }
    }

    /** The corners to draw the plan with: the points typed, or the triangle laid out from its sides. Null when no shape. */
    val corners: List<Area.Point>? get() = when (kind) {
        Kind.POINTS -> parsed.takeIf { result.shape != null }
        Kind.TRIANGLE -> sides.map { Area.number(it) }.let { (a, b, c) -> if (a == null || b == null || c == null) null else Plan.triangleCorners(a, b, c) }
    }

    /** «Plano»: its title and the ceiling height (text; empty = no walls nor volume). */
    var planTitle by mutableStateOf("")
    var planHeight by mutableStateOf("")

    /** The plan's page, or null while there is no shape. */
    fun plan(defaultTitle: String, words: Plan.Words = Plan.Words()): Plan.Drawing? {
        val shape = result.shape ?: return null
        val c = corners ?: return null
        return Plan.drawing(c, shape, planTitle.trim().ifEmpty { defaultTitle }.take(60), Area.number(planHeight), words)
    }

    val result: Area.Result get() = when (kind) {
        Kind.POINTS -> Area.polygon(parsed)
        Kind.TRIANGLE -> sides.map { Area.number(it) }.let { (a, b, c) ->
            if (a == null || b == null || c == null) Area.Result.no(Area.Problem.FEW_POINTS) else Area.triangle(a, b, c)
        }
    }
}
