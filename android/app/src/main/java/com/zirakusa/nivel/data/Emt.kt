package com.zirakusa.nivel.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A point or direction in space, inches: x to the right, y up, z out of the wall towards the person. */
data class Vec(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = Vec(x * k, y * k, z * k)
    operator fun unaryMinus() = Vec(-x, -y, -z)
    infix fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length get() = sqrt(this dot this)
    fun unit() = this * (1 / length)
    /** This vector turned [radians] round [axis] (a unit vector), right-hand rule. */
    fun turned(axis: Vec, radians: Double): Vec =
        this * cos(radians) + (axis cross this) * sin(radians) + axis * ((axis dot this) * (1 - cos(radians)))
    fun degreesTo(o: Vec) = Math.toDegrees(atan2((this cross o).length, this dot o))
}

/**
 * «Doblado de tubo EMT»: a route of legs (a direction and inches each) worked out into what a person bends: how much to
 * cut, where each mark goes from the end, its angle and how far to turn the tube between bends. Everything is inches and
 * follows the tube's axis with its real bend radius: length = Σ legs − Σ(2·R·tan(θ/2) − R·θ), for legs
 * measured to the axis. Legs measured to the back (the default, [Reference.BACK]) are first brought to the axis: each
 * 90° corner takes off another od·tan(θ/2), half from each of its two legs; to the inside it adds it. Below 90° legs always
 * go to the axis. Pure and tested.
 */
object Emt {
    enum class Dir(val key: String, val axis: Vec) {
        UP("up", Vec(0.0, 1.0, 0.0)), DOWN("down", Vec(0.0, -1.0, 0.0)), LEFT("left", Vec(-1.0, 0.0, 0.0)), RIGHT("right", Vec(1.0, 0.0, 0.0)),
        /** Out of the wall, towards the person; [BACK] goes into it. */
        FRONT("front", Vec(0.0, 0.0, 1.0)), BACK("back", Vec(0.0, 0.0, -1.0));
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    /**
     * Trade sizes with their factory numbers, all editable in «Mi dobladora» because they change with the maker: [od]
     * outside diameter, [radius] to the axis, [takeUp] (the inches a hand bender's arrow takes off a 90° stub) and
     * [shoe], the straight tube the shoe needs before a bend (an estimate). The [main] sizes carry the owner's own hand
     * benders' take-up (5, 6 and 8 in). The others are secondary: typical values to check; those without [hand] are not
     * bent by hand and their take-up is just radius + half the tube, so the mark is the start of the bend.
     */
    enum class Size(val key: String, val label: String, val od: Double, val radius: Double, val takeUp: Double, val shoe: Double,
        val main: Boolean, val hand: Boolean) {
        HALF("1/2", "1/2", 0.706, 4.0, 5.0, 2.0, true, true), THREE_QUARTERS("3/4", "3/4", 0.922, 4.5, 6.0, 2.5, true, true),
        ONE("1", "1", 1.163, 5.75, 8.0, 3.0, true, true), ONE_QUARTER("1-1/4", "1 1/4", 1.510, 7.25, 11.0, 4.0, false, true),
        ONE_HALF("1-1/2", "1 1/2", 1.740, 8.25, 8.25 + 0.87, 4.0, false, false), TWO("2", "2", 2.197, 9.5, 9.5 + 1.0985, 5.0, false, false);
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key?.trim()?.replace(' ', '-') } }
    }

    /** One bender's own numbers for a size. The radius is its own value, never worked out from the take-up. */
    data class Bender(val od: Double, val radius: Double, val takeUp: Double, val shoe: Double) {
        /** Radius + half the tube: from the back of a 90° bend to where it starts. */
        val setback get() = radius + od / 2
        /** How far before the start of the bend the arrow's mark goes (towards the end measured from). */
        val arrow get() = takeUp - setback
        val valid get() = listOf(od, radius, takeUp, shoe).all { it.isFinite() } && od in 0.2..6.0 && radius in od..60.0 && takeUp in 0.0..80.0 && shoe in 0.0..40.0
        companion object { fun of(s: Size) = Bender(s.od, s.radius, s.takeUp, s.shoe) }
    }

    /**
     * One leg as the person gives it: towards [dir], [length] inches. [turn] null: it ends up pointing exactly that way
     * (90° from a square leg); a number: it only bends that many degrees towards it (offsets and saddles).
     */
    data class Step(val dir: Dir, val length: Double, val turn: Double? = null)

    /** What the inches of a leg reach at its 90° corners. Below 90° (offsets) they always go to the axis. */
    enum class Reference(val key: String, val sign: Int) { BACK("back", 1), AXIS("axis", 0), INNER("inner", -1);
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } } }

    enum class Problem(val stops: Boolean) {
        /** Straight back over itself: no bend can do it. */
        REVERSAL(true), /** Two bends (or a bend and the end) need more tube than the leg has. */ TOO_SHORT(true),
        /** The first leg is shorter than the take-up: the arrow's mark would fall off the tube. */ MARK_OFF(true),
        SHOE(false), OVER_90(false), OVER_360(false), COUPLING(false), COLLIDES(false)
    }
    /**
     * [leg] is the step (or, for SHOE and OVER_90, the bend) it is about, from 1; 0 = the whole tube. [value]: inches or
     * degrees; for TOO_SHORT and MARK_OFF, the shortest that leg can be, measured the same way it was given.
     */
    data class Notice(val problem: Problem, val leg: Int = 0, val value: Double = 0.0)

    /**
     * One bend. All from the end measured: [start] is where the curve starts, [mark] where a hand bender's arrow goes
     * (hook towards that end). [rotate]: turn the tube this much before bending, positive clockwise looking from that end
     * along the tube. [piece] and [pieceMark]: which tube and the arrow's mark from that tube's own end, when there are couplings.
     */
    data class Mark(val number: Int, val start: Double, val mark: Double, val end: Double, val angle: Double, val rotate: Double,
        val piece: Int = 1, val pieceMark: Double = mark, val pieceStart: Double = start) { val centre get() = (start + end) / 2 }

    /** A straight leg once the straight-on steps are joined: axis lengths between corners. */
    data class Leg(val heading: Vec, val length: Double, val from: Vec, val to: Vec, val steps: List<Int>)

    data class Route(val legs: List<Leg>, val marks: List<Mark>, val cut: Double, val bender: Bender, val couplings: List<Double>, val notices: List<Notice>) {
        val degrees get() = marks.sumOf { it.angle }
        val possible get() = notices.none { it.problem.stops }
        val pieces: List<Double> get() = (listOf(0.0) + couplings + cut).zipWithNext { a, b -> b - a }
    }

    const val MAX_STEPS = 20
    const val MAX_LEG = 1200.0
    /** A whole tube: 10 ft. */
    const val STOCK = 120.0

    /** Which way the tube goes after a step, from [now]; null when it would turn straight back. */
    fun heading(now: Vec?, step: Step): Vec? {
        val axis = step.dir.axis
        if (now == null) return axis
        val between = now.degreesTo(axis)
        if (between < 1e-6) return now
        if (between > 175) return null
        val turn = step.turn
        if (turn == null || turn >= between - 1e-6) return axis
        return now.turned((now cross axis).unit(), Math.toRadians(turn)).unit()
    }

    /** Works [steps] out; [fromEnd] measures from the last leg's end instead of the first's; [stock] is a whole tube. Null with nothing to work out. */
    fun solve(steps: List<Step>, bender: Bender, reference: Reference = Reference.BACK, fromEnd: Boolean = false, stock: Double = STOCK): Route? {
        if (steps.isEmpty() || !bender.valid || steps.any { !it.length.isFinite() || it.length <= 0 }) return null
        val notices = mutableListOf<Notice>()
        val headings = mutableListOf<Vec>(); val lengths = mutableListOf<Double>(); val members = mutableListOf<MutableList<Int>>()
        for ((i, s) in steps.withIndex()) {
            val h = heading(headings.lastOrNull(), s)
            if (h == null) { notices += Notice(Problem.REVERSAL, i + 1); break }
            if (headings.isNotEmpty() && headings.last().degreesTo(h) < 1e-6) { lengths[lengths.lastIndex] += s.length; members.last() += i }
            else { headings += h; lengths += s.length; members += mutableListOf(i) }
        }
        if (fromEnd) { headings.reverse(); lengths.reverse(); members.reverse(); headings.indices.forEach { headings[it] = -headings[it] } }
        val n = headings.size
        val angles = (0 until n - 1).map { Math.toRadians(headings[it].degreesTo(headings[it + 1])) }
        // From what was measured to the axis: at a 90° corner the back is half a tube further out, the throat half a tube nearer.
        fun corner(k: Int) = angles.getOrNull(k)?.takeIf { Math.toDegrees(it) >= 89.5 }?.let { reference.sign * bender.od / 2 * tan(it / 2) } ?: 0.0
        val axis = (0 until n).map { lengths[it] - corner(it - 1) - corner(it) }
        // Drawn from the first leg's start even when it is measured from the other end.
        var at = if (fromEnd) (0 until n).fold(Vec(0.0, 0.0, 0.0)) { p, i -> p - headings[i] * axis[i] } else Vec(0.0, 0.0, 0.0)
        val legs = (0 until n).map { i -> val from = at; at += headings[i] * axis[i]; Leg(headings[i], axis[i], from, at, members[i]) }

        val tangent = angles.map { bender.radius * tan(it / 2) }
        val straights = (0 until n).map { axis[it] - (tangent.getOrNull(it - 1) ?: 0.0) - (tangent.getOrNull(it) ?: 0.0) }
        // The first leg also has to hold the arrow's mark.
        val hook = if (n > 1) maxOf(0.0, bender.arrow) else 0.0
        straights.forEachIndexed { i, s ->
            val missing = (if (i == 0) hook else 0.0) - s
            if (missing > 1e-6) notices += Notice(if (s < -1e-6) Problem.TOO_SHORT else Problem.MARK_OFF, members[i].first() + 1, lengths[i] + missing)
        }

        val normals = (0 until n - 1).map { (headings[it] cross headings[it + 1]).unit() }
        var s = 0.0
        val bare = angles.mapIndexed { i, a ->
            s += straights[i]
            val start = s; s += bender.radius * a
            // The bender's plane never moves: the tube turns the opposite way the route's plane does.
            val rotate = if (i == 0) 0.0 else -Math.toDegrees(atan2((normals[i - 1] cross normals[i]) dot headings[i], normals[i - 1] dot normals[i]))
            Mark(i + 1, start, start - bender.arrow, s, Math.toDegrees(a), tidy(rotate))
        }
        val cut = s + straights.last()
        val possible = notices.none { it.problem.stops }
        if (possible) bare.forEachIndexed { i, m -> if (straights[i] < bender.shoe - 1e-6) notices += Notice(Problem.SHOE, m.number, bender.shoe) }
        bare.forEach { if (it.angle > 90.5) notices += Notice(Problem.OVER_90, it.number, it.angle) }
        bare.sumOf { it.angle }.let { if (it > 360.01) notices += Notice(Problem.OVER_360, 0, it) }
        val couplings = if (possible) couplings(bare, cut, stock, maxOf(bender.shoe, bender.arrow)) else emptyList()
        couplings.forEach { notices += Notice(Problem.COUPLING, 0, it) }
        val marks = bare.map { m ->
            val piece = couplings.count { it <= m.start + 1e-9 }
            val from = if (piece == 0) 0.0 else couplings[piece - 1]
            m.copy(piece = piece + 1, pieceMark = m.mark - from, pieceStart = m.start - from)
        }
        val route = Route(legs, marks, cut, bender, couplings, notices)
        return if (possible && EmtShape.collides(route)) route.copy(notices = notices + Notice(Problem.COLLIDES)) else route
    }

    /** −180 and 180 are the same half turn; tiny leftovers are 0. */
    private fun tidy(degrees: Double) = if (abs(degrees) < 1e-6) 0.0 else if (abs(abs(degrees) - 180) < 1e-6) 180.0 else degrees

    /** Where tubes of [stock] join: as far along as they reach, moved back out of a bend (and [clear] of straight before it). */
    private fun couplings(marks: List<Mark>, cut: Double, stock: Double, clear: Double): List<Double> {
        if (stock < 12) return emptyList()
        val out = mutableListOf<Double>()
        var from = 0.0
        while (cut - from > stock + 1e-6 && out.size < 100) {
            var at = from + stock
            marks.asReversed().forEach { if (at > it.start - clear && at < it.end + COUPLING_ROOM) at = it.start - clear }
            if (at <= from + 1) at = from + stock
            out += at; from = at
        }
        return out
    }
    private const val COUPLING_ROOM = 2.0

    // ---- Trade figures ----
    /** Offsets: tube between bends ÷ height (30° → 2). */
    fun multiplier(degrees: Double) = 1 / sin(Math.toRadians(degrees))
    /** Offsets: how much nearer the far end comes, per inch of height (30° → 0,268, «1/4»). */
    fun shrink(degrees: Double) = tan(Math.toRadians(degrees) / 2)
    /** What a bend saves over a sharp corner on the axis: 2·R·tan(θ/2) − R·θ. */
    fun gain(radius: Double, degrees: Double) = Math.toRadians(degrees).let { 2 * radius * tan(it / 2) - radius * it }

    /** «Calibrar mi dobladora»: what one test bend says. [gain] is both legs (to the back) minus the tube; [takeUp] only when the mark was given. */
    data class Calibration(val gain: Double, val radius: Double, val takeUp: Double?)

    /**
     * From one 90° test bend: [tube] inches of straight tube before, the two legs measured to the back afterwards and, if
     * known, where the arrow's [mark] was from the first leg's end. Null when they cannot belong to one 90° bend.
     */
    fun calibrate(od: Double, tube: Double, legA: Double, legB: Double, mark: Double? = null): Calibration? {
        if (listOf(od, tube, legA, legB).any { !it.isFinite() || it <= 0 }) return null
        val gain = legA + legB - tube
        val radius = (gain - od) / (2 - PI / 2)
        if (radius !in od..60.0 || radius + od / 2 > minOf(legA, legB)) return null
        val takeUp = mark?.let { legA - it }
        if (takeUp != null && takeUp !in 0.0..80.0) return null
        return Calibration(gain, radius, takeUp)
    }

    /** Inches from what was typed: a plain number is in [unit]; «12 3/8», «5' 7"» and «30 cm» work too. Null if it is not a length. */
    fun parse(text: String, unit: LengthUnit): Double? = runCatching {
        val q = Calc.evaluate(text)
        when (q.dim) { 0 -> unit.toMetres(q.value) / INCH; 1 -> q.value / INCH; else -> null }
    }.getOrNull()?.takeIf { it > 0 && it <= MAX_LEG }

    /** «12 3/8″» to the sixteenth, or «31,4 cm» / «314 mm». */
    fun text(inches: Double, unit: LengthUnit): String = when (unit) {
        LengthUnit.CM, LengthUnit.MM -> Units.length(inches * INCH, unit)
        else -> Units.inchFraction(inches) + "″"
    }
    const val INCH = 0.0254
}
