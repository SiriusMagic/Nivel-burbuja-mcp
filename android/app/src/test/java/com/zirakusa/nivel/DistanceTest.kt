package com.zirakusa.nivel

import com.zirakusa.nivel.data.Distance
import com.zirakusa.nivel.data.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** Metro without a laser: the camera's tilt, the distance on the floor, heights and the ±. Pure maths. */
class DistanceTest {
    private val e = 1e-6

    @Test fun pitchOfTheBackCamera() {
        assertEquals(0.0, Distance.pitch(0.0, 9.81, 0.0), e)                         // upright: looks at the horizon
        assertEquals(90.0, Distance.pitch(0.0, 0.0, 9.81), e)                        // flat, screen up: looks at the floor
        val g = aimedDown(30.0)
        assertEquals(30.0, Distance.pitch(g[0], g[1], g[2]), e)
        assertEquals(-15.0, aimedDown(-15.0).let { Distance.pitch(it[0], it[1], it[2]) }, e)
        assertEquals(0.0, Distance.pitch(0.0, 0.0, 0.0), e)                          // no sensor yet
    }

    @Test fun distanceToTheFootOfTheObject() {
        // 1,40 m high, 45° down: the floor 1,40 m away; 30° down: 1,40 / tan 30° = 2,42 m.
        assertEquals(1.4, Distance.toBase(1.4, 45.0)!!, e)
        assertEquals(2.4249, Distance.toBase(1.4, 30.0)!!, 1e-4)
        assertNull(Distance.toBase(1.4, 0.0))                                         // the horizon
        assertNull(Distance.toBase(1.4, -10.0))                                       // above it
        assertNull(Distance.toBase(1.4, 1.0))                                         // too close to it: ~80 m
        assertNull(Distance.toBase(0.0, 30.0))
    }

    @Test fun heightOfWhatTheCrossPointsAt() {
        val d = Distance.toBase(1.4, 30.0)!!
        assertEquals(1.4, Distance.heightAt(1.4, d, 0.0)!!, e)                        // straight ahead: the phone's height
        assertEquals(0.0, Distance.heightAt(1.4, d, 30.0)!!, e)                       // the foot again
        assertEquals(1.4 + d, Distance.heightAt(1.4, d, -45.0)!!, e)                  // 45° up: as high as it is far
        assertNull(Distance.heightAt(1.4, d, 40.0))                                   // under the floor
    }

    @Test fun plusMinusGrowsWithDistance() {
        val near = Distance.uncertainty(1.4, 45.0)!!
        val far = Distance.uncertainty(1.4, 10.0)!!
        assertTrue(near in 0.01..0.03)                                                // ±2 cm at 1,4 m
        assertTrue(far > near * 10)                                                   // ±~40 cm at 8 m
        assertNull(Distance.uncertainty(1.4, 2.2))                                    // the lower edge is past the horizon
    }

    @Test fun heightIsClampedAndNumbersAreSpanish() {
        assertEquals(0.3, Distance.clampHeight(0.1), e); assertEquals(2.5, Distance.clampHeight(9.0), e)
        assertEquals("3,24 m", Format.metres(3.2449)); assertEquals("85 cm", Format.metres(0.849)); assertEquals(1.23, Format.round2(1.2345), e)
    }

    @Test fun theCeilingIsTheFloorUpsideDown() {
        assertEquals(1.0, Distance.toCeilingPoint(2.4, 1.4, -45.0)!!, e)
        assertNull(Distance.toCeilingPoint(2.4, 1.4, 30.0))          // aiming down
        assertNull(Distance.toCeilingPoint(1.4, 1.4, -45.0))         // the phone is at the ceiling
        assertTrue(Distance.ceilingUncertainty(2.4, 1.4, -20.0)!! > 0)
        assertEquals(15.0, Distance.clampCeiling(40.0), e); assertEquals(1.5, Distance.clampCeiling(0.5), e)
    }

    /** Gravity (pointing up) with the phone upright and its back camera [pitch] degrees below the horizon. */
    private fun aimedDown(pitch: Double) = doubleArrayOf(0.0, 9.81 * cos(Math.toRadians(pitch)), 9.81 * sin(Math.toRadians(pitch)))
}
