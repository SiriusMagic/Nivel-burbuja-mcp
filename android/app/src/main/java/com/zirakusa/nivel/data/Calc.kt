package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.pow

/**
 * «Calculadora» for building work, and the formulas of «Formularios»: a small parser written here (never `eval` nor a
 * script engine). It knows numbers with a comma or a point, fractions («3/16») and mixed ones («72 3/16»), lengths with
 * their unit («5' 7 1/2"», «1 m 20 cm», «350 mm»), areas and volumes («m2», «ft³»), + − × ÷ ^ and brackets, a few
 * functions (sqrt, sin, cos, tan, asin, acos, atan in degrees, abs, round) and pi. Names (a form's fields) come from
 * [Calc.evaluate]'s lookup. Lengths are kept in metres with their power ([Quantity.dim]: 1 length, 2 area, 3 volume).
 */
object Calc {
    data class Quantity(val value: Double, val dim: Int = 0)

    /** Why an expression has no value; [code] is what the MCP tool says. */
    class Error(val code: String, message: String) : Exception(message)

    const val MAX_LENGTH = 500
    private const val MAX_DEPTH = 40

    /** Length units after a number: how many metres one is, and its power (m2 = area). */
    private val UNITS: Map<String, Pair<Double, Int>> = buildMap {
        val lengths = mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0, "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144,
            "\"" to 0.0254, "″" to 0.0254, "'" to 0.3048, "′" to 0.3048)
        lengths.forEach { (k, v) -> put(k, v to 1) }
        listOf("mm", "cm", "m", "km", "in", "ft", "yd").forEach { k ->
            val v = lengths.getValue(k)
            put("${k}2", v * v to 2); put("$k²", v * v to 2); put("${k}3", v * v * v to 3); put("$k³", v * v * v to 3)
        }
    }

    private val FUNCTIONS = setOf("sqrt", "sin", "cos", "tan", "asin", "acos", "atan", "abs", "round")

    private sealed interface Token
    private data class Num(val value: Double) : Token
    private data class Word(val text: String) : Token
    private data class Sym(val c: Char) : Token

    private fun lex(text: String): List<Token> {
        if (text.length > MAX_LENGTH) throw Error("TOO_LONG", "At most $MAX_LENGTH characters.")
        val out = mutableListOf<Token>()
        var i = 0
        fun digitsAt(j: Int): Int { var k = j; while (k < text.length && text[k].isDigit()) k++; return k }
        while (i < text.length) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' || c == ',') && i + 1 < text.length && text[i + 1].isDigit() -> {
                    var j = digitsAt(i)
                    var integer = true
                    if (j < text.length && (text[j] == '.' || text[j] == ',') && j + 1 < text.length && text[j + 1].isDigit()) { integer = false; j = digitsAt(j + 1) }
                    var value = text.substring(i, j).replace(',', '.').toDouble()
                    // «3/16»: a fraction written together is one number, so «3/16"» is 3/16 of an inch.
                    if (integer && j + 1 < text.length && text[j] == '/' && text[j + 1].isDigit()) {
                        val k = digitsAt(j + 1)
                        if (k >= text.length || text[k] != '.' && text[k] != ',') {
                            val den = text.substring(j + 1, k).toDouble()
                            if (den == 0.0) throw Error("DIVIDE_BY_ZERO", "A fraction over 0.")
                            value /= den; j = k
                        }
                    } else if (integer) {
                        // «72 3/16»: a whole number, a space and a fraction is a mixed number.
                        var s = j; while (s < text.length && text[s] == ' ') s++
                        if (s > j && s < text.length && text[s].isDigit()) {
                            val n = digitsAt(s)
                            if (n + 1 < text.length && text[n] == '/' && text[n + 1].isDigit()) {
                                val d = digitsAt(n + 1)
                                val den = text.substring(n + 1, d).toDouble()
                                if (den != 0.0 && (d >= text.length || text[d] != '.' && text[d] != ',')) {
                                    value += text.substring(s, n).toDouble() / den; j = d
                                }
                            }
                        }
                    }
                    out += Num(value); i = j
                }
                c.isLetter() || c == '_' -> {
                    var j = i
                    while (j < text.length && (text[j].isLetterOrDigit() || text[j] == '_' || text[j] == '²' || text[j] == '³')) j++
                    out += Word(text.substring(i, j).lowercase()); i = j
                }
                c in "+-−*×·/÷^()'\"′″" -> { out += Sym(when (c) { '−' -> '-'; '×', '·' -> '*'; '÷' -> '/'; else -> c }); i++ }
                else -> throw Error("BAD_EXPRESSION", "Unexpected «$c».")
            }
        }
        return out
    }

    private class Parser(val tokens: List<Token>, val lookup: (String) -> Quantity?) {
        var at = 0
        var depth = 0
        fun peek(k: Int = 0) = tokens.getOrNull(at + k)
        fun bad(msg: String): Nothing = throw Error("BAD_EXPRESSION", msg)

        fun expr(): Quantity {
            if (++depth > MAX_DEPTH) throw Error("TOO_DEEP", "Too many brackets.")
            var left = term()
            while (true) {
                val t = peek() as? Sym ?: break
                if (t.c != '+' && t.c != '-') break
                at++
                val right = term()
                if (left.dim != right.dim) throw Error("UNITS_MISMATCH", "Cannot add or subtract a ${kind(left.dim)} and a ${kind(right.dim)}.")
                left = Quantity(if (t.c == '+') left.value + right.value else left.value - right.value, left.dim)
            }
            depth--
            return left
        }

        fun term(): Quantity {
            var left = unary()
            while (true) {
                val t = peek()
                val op = when {
                    t is Sym && (t.c == '*' || t.c == '/') -> { at++; t.c }
                    // «2 (3+4)» or «2 pi»: a number next to a bracket or a name multiplies.
                    t is Sym && t.c == '(' || t is Word && UNITS[t.text] == null -> '*'
                    else -> break
                }
                val right = unary()
                left = if (op == '*') Quantity(left.value * right.value, left.dim + right.dim) else {
                    if (right.value == 0.0) throw Error("DIVIDE_BY_ZERO", "Division by 0.")
                    Quantity(left.value / right.value, left.dim - right.dim)
                }
            }
            return left
        }

        fun unary(): Quantity {
            val t = peek()
            if (t is Sym && (t.c == '-' || t.c == '+')) { at++; val q = unary(); return if (t.c == '-') q.copy(value = -q.value) else q }
            return power()
        }

        fun power(): Quantity {
            val base = atom()
            val t = peek()
            if (t is Sym && t.c == '^') {
                at++
                val e = unary()
                if (e.dim != 0) bad("A power must be a plain number.")
                if (base.dim != 0 && e.value != Math.rint(e.value)) bad("A length can only be raised to a whole power.")
                return Quantity(base.value.pow(e.value), base.dim * e.value.toInt())
            }
            return base
        }

        /** A unit right after a number or a bracket: how many metres and which power; null when there is none. */
        fun unit(): Pair<Double, Int>? {
            val t = peek()
            val key = when (t) { is Word -> t.text; is Sym -> t.c.toString(); else -> return null }
            return UNITS[key]?.also { at++ }
        }

        fun atom(): Quantity {
            when (val t = peek() ?: bad("The expression ends too soon.")) {
                is Num -> {
                    at++
                    var q = unit()?.let { (k, d) -> Quantity(t.value * k, d) } ?: return Quantity(t.value)
                    // «5' 7"», «1 m 20 cm»: lengths written one after another add up.
                    while (q.dim == 1 && peek() is Num) {
                        val n = peek() as Num
                        val next = peek(1)
                        val key = when (next) { is Word -> next.text; is Sym -> next.c.toString(); else -> null }
                        val u = key?.let { UNITS[it] }?.takeIf { it.second == 1 } ?: break
                        at += 2
                        q = Quantity(q.value + n.value * u.first, 1)
                    }
                    return q
                }
                is Sym -> {
                    if (t.c != '(') bad("Unexpected «${t.c}».")
                    at++
                    val q = expr()
                    if ((peek() as? Sym)?.c != ')') bad("A bracket is not closed.")
                    at++
                    return unit()?.let { (k, d) -> if (q.dim != 0) bad("Brackets with a unit already have one.") else Quantity(q.value * k, d) } ?: q
                }
                is Word -> {
                    at++
                    if (t.text == "pi" || t.text == "π") return Quantity(Math.PI)
                    if (t.text in FUNCTIONS) {
                        if ((peek() as? Sym)?.c != '(') bad("${t.text} needs brackets: ${t.text}(…).")
                        at++
                        val q = expr()
                        if ((peek() as? Sym)?.c != ')') bad("A bracket is not closed.")
                        at++
                        return function(t.text, q)
                    }
                    if (UNITS.containsKey(t.text)) bad("A unit needs a number before it: «${t.text}».")
                    return lookup(t.text) ?: throw Error("UNKNOWN_NAME", "Nothing is called «${t.text}».")
                }
            }
        }

        fun function(name: String, q: Quantity): Quantity {
            fun plain() { if (q.dim != 0) bad("$name takes a plain number (degrees for angles).") }
            return when (name) {
                "sqrt" -> { if (q.dim % 2 != 0) bad("The square root of a length has no unit."); if (q.value < 0) throw Error("NOT_A_NUMBER", "Square root of a negative number."); Quantity(kotlin.math.sqrt(q.value), q.dim / 2) }
                "abs" -> q.copy(value = abs(q.value))
                "round" -> q.copy(value = Math.rint(q.value))
                "sin" -> { plain(); Quantity(kotlin.math.sin(Math.toRadians(q.value))) }
                "cos" -> { plain(); Quantity(kotlin.math.cos(Math.toRadians(q.value))) }
                "tan" -> { plain(); Quantity(kotlin.math.tan(Math.toRadians(q.value))) }
                "asin" -> { plain(); Quantity(Math.toDegrees(kotlin.math.asin(q.value))) }
                "acos" -> { plain(); Quantity(Math.toDegrees(kotlin.math.acos(q.value))) }
                else -> { plain(); Quantity(Math.toDegrees(kotlin.math.atan(q.value))) }
            }
        }
    }

    private fun kind(dim: Int) = when (dim) { 0 -> "plain number"; 1 -> "length"; 2 -> "area"; 3 -> "volume"; else -> "length^$dim" }

    /** The value of [text]; [lookup] gives the value of a name (a form's field), null when there is none. */
    fun evaluate(text: String, lookup: (String) -> Quantity? = { null }): Quantity {
        val tokens = lex(text)
        if (tokens.isEmpty()) throw Error("BAD_EXPRESSION", "The expression is empty.")
        val p = Parser(tokens, lookup)
        val q = p.expr()
        if (p.at != tokens.size) throw Error("BAD_EXPRESSION", "Something is left over after the expression.")
        if (!q.value.isFinite()) throw Error("NOT_A_NUMBER", "The result is not a number.")
        if (q.dim !in 0..3) throw Error("UNITS_MISMATCH", "The result is a ${kind(q.dim)}, which is not a length, area or volume.")
        return q
    }

    /** The names an expression uses (to check a form's formula refers to fields that exist). */
    fun names(text: String): Set<String> = lex(text).filterIsInstance<Word>().map { it.text }
        .filter { it !in FUNCTIONS && it != "pi" && !UNITS.containsKey(it) }.toSet()

    /** The answer as text: a plain number, or a length, area or volume in [unit] (and feet-inches for lengths in ft/in). */
    fun text(q: Quantity, unit: LengthUnit): String = when (q.dim) {
        0 -> plain(q.value)
        1 -> Units.length(q.value, unit) + if (unit == LengthUnit.FT || unit == LengthUnit.IN) "  (${Units.feetInches(q.value)})" else ""
        2 -> Units.area(q.value, unit)
        else -> Units.volume(q.value, unit)
    }

    /** A plain number Spanish style, up to 6 decimals without trailing zeros: «0,1875», «12». */
    fun plain(v: Double): String {
        val s = String.format(java.util.Locale.ROOT, "%.6f", v).trimEnd('0').trimEnd('.')
        return (if (s == "-0") "0" else s).replace('.', ',')
    }

    /** «Redondeo»: [decimals] (0–6) in the unit chosen, or the nearest 1/[denominator] (2–64) of it, as a mixed fraction. */
    data class Rounding(val decimals: Int? = null, val denominator: Int? = null) {
        init {
            require(decimals == null || decimals in 0..6) { "decimals 0–6" }
            require(denominator == null || denominator in setOf(2, 4, 8, 16, 32, 64)) { "denominator 2–64" }
        }
    }

    /**
     * The answer rounded: a length in [unit] («7 3/8 in», «2,5 m»), a plain number, or areas and volumes in [unit]²/³ (a
     * fraction only makes sense for lengths and numbers; areas and volumes then keep two decimals).
     */
    fun rounded(q: Quantity, unit: LengthUnit, r: Rounding): String {
        val (value, symbol) = when (q.dim) {
            0 -> q.value to ""
            1 -> unit.of(q.value) to " " + unit.symbol
            2 -> unit.area(q.value) to " " + unit.symbol + "²"
            else -> unit.volume(q.value) to " " + unit.symbol + "³"
        }
        val den = r.denominator
        val body = if (den != null && q.dim <= 1) Units.inchFraction(value, den)
            else Units.number(value, r.decimals ?: 2)
        return body + symbol
    }
}
