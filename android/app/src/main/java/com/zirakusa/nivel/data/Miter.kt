package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * «Inglete»: how to set the saw for two boards that meet at a corner. For a corner of [corner] degrees (90 for a
 * picture frame, 135 for an octagon), each board is cut at half of it measured from its edge, and the mitre saw's
 * scale (0 = square cut) reads 90 − half. Closed frames of N sides have corners of 180 − 360 / N. Compound cuts
 * (crown moulding laid at a [spring] angle against the wall) use the usual formulas for the mitre and the bevel.
 * Pure and tested; degrees.
 */
object Miter {
    data class Cut(val corner: Double, val edgeAngle: Double, val sawMiter: Double)
    data class Compound(val miter: Double, val bevel: Double)

    /** Null when the corner is not between 1° and 359°. */
    fun cut(corner: Double): Cut? {
        if (!corner.isFinite() || corner <= 0.0 || corner >= 360.0) return null
        val half = corner / 2
        return Cut(corner, half, abs(90 - half))
    }

    /** The corner of a closed frame with [sides] equal sides (3–360). */
    fun polygonCorner(sides: Int): Double? = if (sides in 3..360) 180.0 - 360.0 / sides else null

    /**
     * Crown moulding: wall corner [corner] (90 inside or outside) and the moulding's [spring] angle against the wall
     * (38° and 45° are common). Mitre = atan(sin(spring) / tan(corner/2)); bevel = asin(cos(spring)·cos(corner/2)).
     */
    fun compound(corner: Double, spring: Double): Compound? {
        if (!corner.isFinite() || !spring.isFinite() || corner <= 0 || corner >= 180 || spring <= 0 || spring >= 90) return null
        val half = Math.toRadians(corner / 2); val s = Math.toRadians(spring)
        val miter = Math.toDegrees(atan(sin(s) / tan(half)))
        val bevel = Math.toDegrees(kotlin.math.asin(cos(s) * cos(half)))
        return Compound(miter, bevel)
    }

    /**
     * «Del inclinómetro»: the corner where a slope meets flat ground (a ramp, a stair's skirting). Leaning the phone on
     * the slope gives its [incline]; the boards meet at 180° minus it.
     */
    fun cornerFromIncline(incline: Double): Double? = abs(incline).takeIf { it.isFinite() && it > 0.05 && it < 179.95 }?.let { 180.0 - it }
}
