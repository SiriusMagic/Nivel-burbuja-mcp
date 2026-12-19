package com.zirakusa.nivel.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Ajustes › Unidad de longitud: what every length, area and volume on screen is shown in. The app measures and keeps
 * metres; only the text changes. [perMetre] is how many of this unit fit in a metre. [key] is what the MCP tools say.
 */
enum class LengthUnit(val key: String, val symbol: String, val perMetre: Double, val decimals: Int) {
    MM("mm", "mm", 1000.0, 0), CM("cm", "cm", 100.0, 1), M("m", "m", 1.0, 2),
    IN("in", "in", 1 / 0.0254, 2), FT("ft", "ft", 1 / 0.3048, 2), YD("yd", "yd", 1 / 0.9144, 2);

    fun of(metres: Double) = metres * perMetre
    fun toMetres(value: Double) = value / perMetre
    fun area(m2: Double) = m2 * perMetre * perMetre
    fun volume(m3: Double) = m3 * perMetre * perMetre * perMetre

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key || it.name == key }
    }
}

/** Lengths, areas and volumes as text in a [LengthUnit], Spanish style («3,24 m», «12,50 m²», «10 ft 6 1/2 in»). */
object Units {
    private val SPANISH: Locale = Locale.forLanguageTag("es-ES")

    internal fun number(value: Double, decimals: Int): String =
        String.format(SPANISH, "%.${decimals}f", value).let { if (it.trimStart('-').all { c -> c == '0' || c == ',' }) it.trimStart('-') else it }

    /** «3,24 m»; in metres, under one metre it reads «85 cm» as the app always did. */
    fun length(metres: Double, unit: LengthUnit): String =
        if (unit == LengthUnit.M) Format.metres(metres) else "${number(unit.of(metres), unit.decimals)} ${unit.symbol}"

    fun area(m2: Double, unit: LengthUnit): String = "${number(unit.area(m2), if (unit == LengthUnit.MM) 0 else 2)} ${unit.symbol}²"
    fun volume(m3: Double, unit: LengthUnit): String = "${number(unit.volume(m3), if (unit == LengthUnit.MM) 0 else 2)} ${unit.symbol}³"

    /**
     * Carpenters' feet and inches with a fraction rounded to 1/[denominator] inch, simplified: «10′ 6 1/2″», «0′ 3/16″»,
     * «-1′ 0″».
     */
    fun feetInches(metres: Double, denominator: Int = 16): String {
        val sign = if (metres < 0) "-" else ""
        val steps = round(abs(metres) / 0.0254 * denominator).toLong()
        val wholeInches = steps / denominator
        var num = steps % denominator; var den = denominator.toLong()
        while (num > 0 && num % 2 == 0L && den % 2 == 0L) { num /= 2; den /= 2 }
        val feet = wholeInches / 12; val inches = wholeInches % 12
        val inchText = when {
            num == 0L -> "$inches"
            inches == 0L -> "$num/$den"
            else -> "$inches $num/$den"
        }
        return "$sign$feet′ $inchText″"
    }

    /** A number of inches as a mixed fraction to 1/[denominator]: «72 3/16». */
    fun inchFraction(inches: Double, denominator: Int = 16): String {
        val sign = if (inches < 0) "-" else ""
        val steps = round(abs(inches) * denominator).toLong()
        var num = steps % denominator; var den = denominator.toLong()
        while (num > 0 && num % 2 == 0L && den % 2 == 0L) { num /= 2; den /= 2 }
        val whole = steps / denominator
        return sign + when { num == 0L -> "$whole"; whole == 0L -> "$num/$den"; else -> "$whole $num/$den" }
    }

}
