package com.zirakusa.nivel.data

/**
 * «Conversor»: a value from one unit to another of the same kind. Every unit is a factor to the kind's base unit
 * (temperature also has an offset). Pure and tested; [Category.key] and [Unit.key] are what the MCP tool says.
 */
object Convert {
    /** [factor] base units in one of these; [offset] is added after (°C → K). */
    data class Unit(val key: String, val factor: Double, val offset: Double = 0.0)

    enum class Category(val key: String, val units: List<Unit>) {
        LENGTH("length", listOf(Unit("mm", 0.001), Unit("cm", 0.01), Unit("m", 1.0), Unit("km", 1000.0), Unit("in", 0.0254),
            Unit("ft", 0.3048), Unit("yd", 0.9144), Unit("mi", 1609.344), Unit("nmi", 1852.0))),
        AREA("area", listOf(Unit("mm2", 1e-6), Unit("cm2", 1e-4), Unit("m2", 1.0), Unit("ha", 1e4), Unit("km2", 1e6),
            Unit("in2", 0.00064516), Unit("ft2", 0.09290304), Unit("yd2", 0.83612736), Unit("acre", 4046.8564224))),
        VOLUME("volume", listOf(Unit("ml", 1e-6), Unit("l", 1e-3), Unit("m3", 1.0), Unit("cm3", 1e-6), Unit("in3", 1.6387064e-5),
            Unit("ft3", 0.028316846592), Unit("yd3", 0.764554857984), Unit("gal", 0.003785411784), Unit("gal_uk", 0.00454609))),
        MASS("mass", listOf(Unit("g", 0.001), Unit("kg", 1.0), Unit("t", 1000.0), Unit("oz", 0.028349523125), Unit("lb", 0.45359237))),
        TEMPERATURE("temperature", listOf(Unit("c", 1.0, 273.15), Unit("f", 5.0 / 9, 459.67 * 5 / 9), Unit("k", 1.0))),
        SPEED("speed", listOf(Unit("m_s", 1.0), Unit("km_h", 1 / 3.6), Unit("mph", 0.44704), Unit("kn", 1852.0 / 3600), Unit("ft_s", 0.3048))),
        PRESSURE("pressure", listOf(Unit("pa", 1.0), Unit("kpa", 1000.0), Unit("bar", 1e5), Unit("psi", 6894.757293168), Unit("atm", 101325.0),
            Unit("psf", 47.880258980), Unit("mmhg", 133.322387415))),
        FORCE("force", listOf(Unit("n", 1.0), Unit("kn", 1000.0), Unit("kgf", 9.80665), Unit("lbf", 4.4482216152605))),
        POWER("power", listOf(Unit("w", 1.0), Unit("kw", 1000.0), Unit("hp", 745.69987158227), Unit("cv", 735.49875), Unit("btu_h", 0.29307107))),
        FLOW("flow", listOf(Unit("l_min", 1e-3 / 60), Unit("l_s", 1e-3), Unit("m3_h", 1.0 / 3600), Unit("gpm", 0.003785411784 / 60), Unit("cfm", 0.028316846592 / 60))),
        ANGLE("angle", listOf(Unit("deg", 1.0), Unit("rad", 180 / Math.PI), Unit("grad", 0.9), Unit("percent", Double.NaN), Unit("mm_per_m", Double.NaN)));

        fun unit(key: String) = units.firstOrNull { it.key == key }
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    /** [value] in [from] as [to]; null when either unit is not of [category] or the result is not a number. */
    fun convert(category: Category, value: Double, from: String, to: String): Double? {
        val a = category.unit(from) ?: return null
        val b = category.unit(to) ?: return null
        if (!value.isFinite()) return null
        val result = if (category == Category.ANGLE) fromDegrees(toDegrees(value, a) ?: return null, b)
            else (value * a.factor + a.offset - b.offset) / b.factor
        return result?.takeIf { it.isFinite() }
    }

    /** Slopes are angles too: percent = 100·tan, mm per metre = 1000·tan. */
    private fun toDegrees(v: Double, u: Unit): Double? = when (u.key) {
        "percent" -> Math.toDegrees(kotlin.math.atan(v / 100))
        "mm_per_m" -> Math.toDegrees(kotlin.math.atan(v / 1000))
        else -> v * u.factor
    }
    private fun fromDegrees(deg: Double, u: Unit): Double? = when (u.key) {
        "percent" -> if (kotlin.math.abs(deg) >= 90) null else kotlin.math.tan(Math.toRadians(deg)) * 100
        "mm_per_m" -> if (kotlin.math.abs(deg) >= 90) null else kotlin.math.tan(Math.toRadians(deg)) * 1000
        else -> deg / u.factor
    }
}
