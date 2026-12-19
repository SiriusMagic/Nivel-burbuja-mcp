package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * «Metro» without a laser: trigonometry with the camera's tilt and the height the phone is held at. Aim the cross at the
 * foot of something (where it meets the floor): distance = height / tan(pitch). Then aim at its top: its height comes
 * from the same distance. Pure, so all of it is tested; metres and degrees.
 */
object Distance {
    private const val DEG = 180.0 / Math.PI
    /** Closer to the horizon than this the distance is meaningless (at 1,4 m it would be ~40 m). */
    const val MIN_PITCH = 2.0
    /** Farther than this the answer would be guesswork. */
    const val MAX_METRES = 40.0
    /** How far off the sensor can be, in degrees, for the ± shown. */
    const val SENSOR_ERROR = 0.5
    const val MIN_HEIGHT = 0.3
    const val MAX_HEIGHT = 2.5
    const val DEFAULT_HEIGHT = 1.4

    /**
     * How far below the horizon the back camera looks (gravity in the phone's axes, as the sensor reads it): + below,
     * − above, 0 with the phone upright. The camera looks along −z, so it is the share of gravity along +z.
     */
    fun pitch(gx: Double, gy: Double, gz: Double): Double {
        val g = sqrt(gx * gx + gy * gy + gz * gz)
        return if (g < 1e-6) 0.0 else asin((gz / g).coerceIn(-1.0, 1.0)) * DEG
    }

    /** Distance along the floor to the point under the cross; null at or above the horizon, or too far to be useful. */
    fun toBase(height: Double, pitch: Double): Double? {
        if (pitch < MIN_PITCH || pitch >= 90.0 || height <= 0) return null
        return (height / tan(Math.toRadians(pitch))).takeIf { it <= MAX_METRES }
    }

    /** Height above the floor of the point under the cross, [distance] away (aim higher than the phone: pitch < 0). */
    fun heightAt(height: Double, distance: Double, pitch: Double): Double? {
        if (abs(pitch) >= 89.0) return null
        return (height - distance * tan(Math.toRadians(pitch))).takeIf { it >= 0 }
    }

    /** Half the spread of [toBase] when the sensor is [error] degrees off either way: the «±» on the screen. */
    fun uncertainty(height: Double, pitch: Double, error: Double = SENSOR_ERROR): Double? {
        val near = toBase(height, pitch + error) ?: return null
        val far = if (pitch - error < MIN_PITCH) return null else height / tan(Math.toRadians(pitch - error))
        return (far - near) / 2
    }

    fun clampHeight(metres: Double) = metres.coerceIn(MIN_HEIGHT, MAX_HEIGHT)

    /** Ceilings people measure: a low basement to a church nave. */
    const val MIN_CEILING = 1.5
    const val MAX_CEILING = 15.0
    const val DEFAULT_CEILING = 2.4
    fun clampCeiling(metres: Double) = metres.coerceIn(MIN_CEILING, MAX_CEILING)

    /**
     * «Techo»: the same trigonometry upside down. Aiming up at a point of the ceiling ([pitch] < 0, above the horizon), the
     * distance along the floor to the point under it is (ceiling − phone height) ÷ tan(angle up). Null below the horizon,
     * too close to it, or with the phone at or above the ceiling.
     */
    fun toCeilingPoint(ceiling: Double, height: Double, pitch: Double): Double? = toBase(ceiling - height, -pitch)

    /** The ± of [toCeilingPoint], as [uncertainty] does for the floor. */
    fun ceilingUncertainty(ceiling: Double, height: Double, pitch: Double, error: Double = SENSOR_ERROR) =
        if (ceiling - height <= 0) null else uncertainty(ceiling - height, -pitch, error)
}
