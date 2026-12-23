package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.ceil

/**
 * «Calculadoras de obra»: one shape for all of them. A calculator is a small definition ([Def]): what it asks, how it is
 * worked out and its drawing; one screen and one MCP tool serve them all. Lengths are metres inside, whatever was typed.
 * Pure and tested; the definitions are in [BuildCalcs] and [BuildTrades].
 */
object Build {
    enum class Group(val key: String) {
        AREAS("areas"), CONCRETE("concrete"), ELECTRIC("electric"), STAIRS("stairs"), WALLS("walls"), ROOF("roof"), MASONRY("masonry"),
        FLOORS("floors"), PAINT("paint"), GARDEN("garden"), PLUMBING("plumbing"), RAILING("railing"), FIT("fit") }

    /** What a field holds; a plain number is read in the unit of its kind, and one with its own unit («4 in») always works. */
    enum class Kind { LENGTH, SMALL, AREA, VOLUME, NUMBER, COUNT, PERCENT, ANGLE, COVERAGE, CHOICE }

    /** The units a plain number is read in and results are shown in, from Ajustes › Unidad de longitud. */
    data class System(val big: LengthUnit, val small: LengthUnit, val imperial: Boolean) {
        val base get() = if (imperial) LengthUnit.FT else LengthUnit.M
        companion object {
            fun of(u: LengthUnit) = when (u) {
                LengthUnit.M -> System(u, LengthUnit.CM, false); LengthUnit.CM, LengthUnit.MM -> System(u, u, false)
                LengthUnit.IN, LengthUnit.FT, LengthUnit.YD -> System(u, LengthUnit.IN, true) } } }

    /** A starting value that is only the usual one: read yours on the [PRODUCT], or it depends on the job and the local code ([PRACTICE]). */
    enum class Typical(val key: String) { PRODUCT("product"), PRACTICE("practice") }

    /**
     * One field. [metric] and [imperial]: what it starts with, with its unit; for a choice, the option. [only]: shown only
     * when the choice [onlyOf] (the calculator's first one by default) is one of these. [optional]: may be left empty. [zero]: 0 is a fair answer. [typical]: the page and the tool say so.
     */
    class Input(val key: String, val kind: Kind, val metric: String, val imperial: String = metric, val options: List<String> = emptyList(),
        val only: Set<String> = emptySet(), val onlyOf: String? = null, val optional: Boolean = false, val zero: Boolean = false, val max: Double = 100_000.0, val typical: Typical? = null)

    enum class Show { LENGTH, SMALL, AREA, VOLUME, COUNT, NUMBER, PERCENT, ANGLE, TONNES, LITRES, VOLTS, AMPS, OHMS, WATTS, VERDICT }
    /** One result. [buy]: it can go to the materials list. For VERDICT, [value] picks the sentence (0 = no). */
    data class Out(val key: String, val show: Show, val value: Double, val buy: Boolean = false)

    class Values(private val numbers: Map<String, Double>, private val choices: Map<String, String>) {
        operator fun get(key: String) = numbers[key] ?: 0.0
        fun has(key: String) = key in numbers
        fun pick(key: String) = choices[key].orEmpty()
    }

    /** [formula] gives null when the numbers cannot be a real thing. */
    class Def(val id: String, val group: Group, val inputs: List<Input>, val code: Boolean = false, val formula: (Values) -> List<Out>?, val sketch: (Values) -> Sketch)

    // ---- The drawing: plain lines anyone can read, measured with the values typed ----
    sealed interface Mark
    data class Line(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val soft: Boolean = false) : Mark
    data class Poly(val points: List<Pair<Double, Double>>, val fill: Boolean = false, val strong: Boolean = false) : Mark
    data class Ring(val x: Double, val y: Double, val r: Double, val fill: Boolean = false, val strong: Boolean = false) : Mark
    /** A dimension line named after an input or a result: the screen writes its value on it. */
    data class Dim(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val key: String) : Mark
    class Sketch(val marks: List<Mark>)

    class Pen {
        val marks = mutableListOf<Mark>()
        fun line(x1: Double, y1: Double, x2: Double, y2: Double, soft: Boolean = false) { marks += Line(x1, y1, x2, y2, soft) }
        fun poly(vararg p: Pair<Double, Double>, fill: Boolean = false, strong: Boolean = false) { marks += Poly(p.toList(), fill, strong) }
        fun box(x: Double, y: Double, w: Double, h: Double, fill: Boolean = false, strong: Boolean = false) = poly(x to y, x + w to y, x + w to y + h, x to y + h, fill = fill, strong = strong)
        fun ring(x: Double, y: Double, r: Double, fill: Boolean = false, strong: Boolean = false) { marks += Ring(x, y, r, fill, strong) }
        fun dim(x1: Double, y1: Double, x2: Double, y2: Double, key: String) { marks += Dim(x1, y1, x2, y2, key) }
        /** A block seen from a corner, [w] × [h] in front and [d] going back. */
        fun solid(w: Double, h: Double, d: Double) {
            val k = d * 0.45
            poly(0.0 to 0.0, w to 0.0, w to h, 0.0 to h, fill = true); poly(0.0 to 0.0, k to -k, w + k to -k, w to 0.0); poly(w to 0.0, w + k to -k, w + k to h - k, w to h)
        }
    }
    fun draw(block: Pen.() -> Unit) = Sketch(Pen().apply(block).marks)
    /** [a] beside [b] = 100 on paper, never so thin or so long that the drawing cannot be read. */
    fun side(a: Double, b: Double, min: Double = 25.0, max: Double = 220.0) = if (a <= 0 || b <= 0) 100.0 else (a / b * 100).coerceIn(min, max)

    // ---- Reading what was typed ----
    class BadInput(val key: String) : Exception(key)

    /** The value of one field, in metres, m², m³, or as it is; null when it cannot be read. */
    fun read(i: Input, text: String, s: System): Double? = runCatching {
        val q = Calc.evaluate(text)
        val dim = when (i.kind) { Kind.LENGTH, Kind.SMALL -> 1; Kind.AREA -> 2; Kind.VOLUME -> 3; else -> 0 }
        val v = if (q.dim == dim) q.value else if (q.dim != 0) null else when (i.kind) {
            Kind.LENGTH -> s.big.toMetres(q.value); Kind.SMALL -> s.small.toMetres(q.value)
            Kind.AREA -> q.value / s.base.area(1.0); Kind.VOLUME -> q.value / s.base.volume(1.0)
            else -> q.value
        }
        if (i.kind == Kind.COVERAGE && s.imperial) v?.let { it * M2_PER_FT2 / L_PER_GAL } else v
    }.getOrNull()?.takeIf { it.isFinite() && it <= i.max && (it > 0 || i.zero && it == 0.0) && (i.kind != Kind.COUNT || it == Math.rint(it)) }

    /** The fields that count for what is chosen. */
    fun asked(d: Def, texts: Map<String, String>): List<Input> {
        val choices = d.inputs.filter { it.kind == Kind.CHOICE }
        return d.inputs.filter { i -> i.only.isEmpty() || choices.first { i.onlyOf == null || it.key == i.onlyOf }.let { texts[it.key]?.takeIf { t -> t in it.options } ?: it.metric } in i.only }
    }
    fun start(i: Input, s: System) = (if (s.imperial) i.imperial else i.metric).let { if (i.kind == Kind.CHOICE) it else it.replace('.', ',') }

    /** Everything typed as [Values]; missing fields take their starting value. Throws [BadInput] with the field at fault. */
    fun values(d: Def, texts: Map<String, String>, s: System): Values {
        val numbers = mutableMapOf<String, Double>(); val choices = mutableMapOf<String, String>()
        asked(d, texts).forEach { i ->
            val t = (texts[i.key] ?: start(i, s)).trim()
            if (i.kind == Kind.CHOICE) choices[i.key] = t.takeIf { it in i.options } ?: throw BadInput(i.key)
            else if (t.isEmpty() && i.optional) Unit
            else numbers[i.key] = read(i, t, s) ?: throw BadInput(i.key)
        }
        return Values(numbers, choices)
    }

    /** A result as text: «3,50 m», «6 1/4″», «12», «84 %». Sentences (VERDICT) are the screen's. */
    fun text(o: Out, s: System): String = when (o.show) {
        Show.LENGTH -> if (s.imperial) Units.feetInches(o.value) else if (s.big == LengthUnit.M) Units.number(o.value, 2) + " m" else Units.length(o.value, s.big)
        Show.SMALL -> if (s.imperial) Units.inchFraction(o.value / Emt.INCH) + "″" else Units.length(o.value, s.small)
        Show.AREA -> Units.area(o.value, s.base); Show.VOLUME -> if (s.imperial) Units.volume(o.value, LengthUnit.FT) else Units.number(o.value, 3) + " m³"
        Show.COUNT -> Units.number(o.value, 0); Show.NUMBER -> Units.number(o.value, 2)
        Show.PERCENT -> Units.number(o.value, 1) + " %"; Show.ANGLE -> Units.number(o.value, 1) + "°"
        Show.TONNES -> if (s.imperial) Units.number(o.value * LB_PER_TONNE, 0) + " lb" else Units.number(o.value, 2) + " t"
        Show.LITRES -> if (s.imperial) Units.number(o.value / L_PER_GAL, 1) + " gal" else Units.number(o.value, 1) + " L"
        Show.VOLTS -> Units.number(o.value, 2) + " V"; Show.AMPS -> Units.number(o.value, 2) + " A"
        Show.OHMS -> Units.number(o.value, if (abs(o.value) < 1) 4 else 2) + " Ω"; Show.WATTS -> Units.number(o.value, 0) + " W"
        Show.VERDICT -> Units.number(o.value, 0)
    }

    const val M2_PER_FT2 = 0.09290304
    const val L_PER_GAL = 3.785411784
    const val LB_PER_TONNE = 2204.622622
    /** Whole things to buy: 12,0000001 is still 12. */
    fun whole(x: Double) = ceil(x - 1e-6)

    val all: List<Def> by lazy { BuildCalcs.list + BuildTrades.list }
    fun find(id: String?) = all.firstOrNull { it.id == id }
}
