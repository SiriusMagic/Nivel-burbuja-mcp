package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Emt.Dir
import com.zirakusa.nivel.data.Emt.Step
import kotlin.math.sin
import kotlin.math.tan

/**
 * The usual bends asked for by name, turned into the same legs a person would add by hand: so they are drawn, checked
 * and marked exactly like any route, and can be edited afterwards. Inches; null when the numbers make no sense.
 */
object EmtAssist {
    enum class Kind(val key: String) { STUB("stub_90"), OFFSET("offset"), SADDLE_3("saddle_3"), SADDLE_4("saddle_4"), BACK_TO_BACK("back_to_back");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
        val angled get() = this == OFFSET || this == SADDLE_3 || this == SADDLE_4
        val wide get() = this == SADDLE_4 || this == BACK_TO_BACK }

    /**
     * [height]: the stub, the offset, what the saddle jumps over or the first stub. [distance]: the rest of the tube
     * (stub), from the end to where the offset is finished, from the end to the middle of the obstacle, or between the
     * two backs. [width]: the flat top of a four-point saddle or the second stub. [angle]: of the offset's bends, the
     * three-point saddle's middle bend or the four bends. [after]: tube left past the last bend.
     */
    data class Ask(val kind: Kind, val height: Double, val distance: Double, val width: Double = 0.0, val angle: Double = 30.0, val after: Double = 12.0)

    fun steps(a: Ask): List<Step>? {
        if (listOf(a.height, a.distance, a.after).any { !it.isFinite() || it <= 0 || it > Emt.MAX_LEG }) return null
        if (a.kind.wide && !(a.width > 0 && a.width <= Emt.MAX_LEG)) return null
        if (a.kind.angled && a.angle !in 5.0..(if (a.kind == Kind.SADDLE_3) 120.0 else 80.0)) return null
        val half = Math.toRadians(if (a.kind == Kind.SADDLE_3) a.angle / 2 else a.angle)
        val slant = a.height / sin(half)
        val along = a.height / tan(half)
        val before = when (a.kind) { Kind.OFFSET, Kind.SADDLE_3 -> a.distance - along; Kind.SADDLE_4 -> a.distance - a.width / 2 - along; else -> a.distance }
        if (before <= 0) return null
        return when (a.kind) {
            Kind.STUB -> listOf(Step(Dir.DOWN, a.height), Step(Dir.RIGHT, a.distance))
            Kind.BACK_TO_BACK -> listOf(Step(Dir.DOWN, a.height), Step(Dir.RIGHT, a.distance), Step(Dir.UP, a.width))
            Kind.OFFSET -> listOf(Step(Dir.RIGHT, before), Step(Dir.UP, slant, a.angle), Step(Dir.RIGHT, a.after))
            Kind.SADDLE_3 -> listOf(Step(Dir.RIGHT, before), Step(Dir.UP, slant, a.angle / 2), Step(Dir.DOWN, slant, a.angle), Step(Dir.RIGHT, a.after))
            Kind.SADDLE_4 -> listOf(Step(Dir.RIGHT, before), Step(Dir.UP, slant, a.angle), Step(Dir.RIGHT, a.width),
                Step(Dir.DOWN, slant, a.angle), Step(Dir.RIGHT, a.after))
        }
    }
}
