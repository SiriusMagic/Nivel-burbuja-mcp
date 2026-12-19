package com.zirakusa.nivel

import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.Settings
import com.zirakusa.nivel.data.Tilt
import com.zirakusa.nivel.mcp.LiveReading
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The screen state: calibration, the level beep, saving on each screen (org.json needs Robolectric). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LevelStateTest {
    private val values = MapValues()
    private var beeps = 0
    private val state = LevelState(values, now = { 5_000 }, smoothing = 1.0) { beeps++ }

    private fun feed(x: Double, y: Double) = gravityFor(x, y).let { state.onGravity(it[0], it[1], it[2], at = 5_000) }

    @Test fun calibrateMakesTheSurfaceZero() {
        feed(1.2, -0.8)
        assertFalse(state.level)
        state.calibrate()
        assertEquals(0.0, state.tilt.x, 1e-9); assertTrue(state.level)
        assertEquals(1.2, Settings(values).calibration.x, 1e-6)       // remembered
        assertEquals(1.2, LiveReading.latest!!.raw.x, 1e-6)           // the MCP tools read the raw reading
        state.resetCalibration()
        assertEquals(Tilt.ZERO, Settings(values).calibration)
    }

    @Test fun turningTheScreenMovesTheBubbleAtOnce() {
        // A real filter (not the tests' 1.0): the phone is still, leaning 3° in its own axes, and the display turns to landscape.
        val smoothed = LevelState(MapValues(), now = { 5_000 }, smoothing = 0.15)
        val phone = gravityFor(3.0, 0.0)
        repeat(200) { smoothed.onGravity(phone[0], phone[1], phone[2], rotation = 0, at = 5_000) }
        assertEquals(3.0, smoothed.raw.x, 0.01)
        smoothed.onGravity(phone[0], phone[1], phone[2], rotation = 1, at = 5_000)   // the very first sample after turning
        assertEquals(0.0, smoothed.raw.x, 0.01)                                    // no sweep through the old reading
        assertEquals(3.0, smoothed.raw.y, 0.01)
    }

    @Test fun beepsOnceWhenItBecomesLevel() {
        feed(3.0, 0.0); feed(0.2, 0.1)
        assertEquals(0, beeps)                                        // sound off by default
        state.changeSound(true)
        feed(3.0, 0.0); feed(0.2, 0.1); feed(0.1, 0.1)
        assertEquals(1, beeps)
    }

    @Test fun metroMeasuresDistanceAndHeight() {
        fun aim(pitch: Double) = state.onGravity(0.0, 9.81 * kotlin.math.cos(Math.toRadians(pitch)), 9.81 * kotlin.math.sin(Math.toRadians(pitch)), at = 5_000)
        state.tab = Tab.CAMERA; state.metro = true
        assertEquals(1.4, state.phoneHeight, 1e-9)                    // default height
        state.changePhoneHeight(1.5)
        assertEquals(1.5, Settings(values).phoneHeight, 1e-9)        // remembered
        aim(-5.0)
        assertNull(state.distance); assertFalse(state.fixBase())      // above the horizon: nothing to fix
        aim(45.0)
        assertEquals(1.5, state.distance!!, 1e-6)
        assertEquals(45.0, LiveReading.latest!!.pitch, 1e-6)        // the MCP tool reads the camera's tilt
        assertTrue(state.fixBase())
        aim(-45.0)
        assertEquals(3.0, state.objectHeight!!, 1e-6)                 // 1,5 m + 1,5 m
        val saved = state.save()!!
        assertEquals(Mode.DISTANCE, saved.mode); assertEquals(1.5, saved.x, 1e-9); assertEquals(3.0, saved.y, 1e-9)
        state.clearBase(); assertNull(state.objectHeight)
        state.changePhoneHeight(9.0); assertEquals(2.5, state.phoneHeight, 1e-9)
    }

    @Test fun savesWhatTheOpenScreenMeasures() {
        assertNull(state.save())                                      // nothing measured yet
        feed(2.8, 1.5)
        assertEquals(Mode.LEVEL, state.save()!!.mode)
        state.tab = Tab.PLUMB
        assertEquals(Mode.PLUMB, state.save()!!.mode)
        state.tab = Tab.INCLINE
        val incline = state.save()!!
        assertEquals(Mode.INCLINE, incline.mode)
        assertEquals(listOf(3L, 2L, 1L), state.measurements.map { it.id })
        state.delete(incline.id)
        assertEquals(2, state.measurements.size)
    }

    /** Metro AR: a line by two points, «Deshacer» back to one, a drag moves a finished point, the rest is summed up. */
    @Test fun arShapesAddUndoAndDrag() {
        val ar = state.ar
        fun aim(x: Double, z: Double) = ar.onFrame(true, com.zirakusa.nivel.data.Tape.Point3(x, 0.0, z), 1.0)
        assertFalse(ar.add())                       // nothing aimed yet
        aim(0.0, -1.0); assertTrue(ar.add())
        aim(1.5, -1.0); assertTrue(ar.add())
        assertTrue(ar.figures.single().done)
        assertEquals("1,50 m", ar.summaries(com.zirakusa.nivel.data.LengthUnit.M).single())
        ar.undo()
        assertEquals(1, ar.figures.single().points.size)
        aim(2.0, -1.0); ar.add()
        ar.startDrag(0, 1, 0f, 0f); ar.dragged(com.zirakusa.nivel.data.Tape.Point3(3.0, 0.0, -1.0)); ar.release()
        assertEquals("300,0 cm", ar.summaries(com.zirakusa.nivel.data.LengthUnit.CM).single())
        assertNotNull(LiveReading.shapes)
        ar.select(com.zirakusa.nivel.data.Shapes.Kind.CIRCLE)
        aim(0.0, -2.0); ar.add()
        ar.select(com.zirakusa.nivel.data.Shapes.Kind.LINE)   // the half-done circle goes away
        assertEquals(1, ar.figures.size)
        ar.clear(); assertTrue(ar.figures.isEmpty())
        ar.stop()
    }

    /** Back goes up one step at a time and ends on «Herramientas». */
    @Test fun backAndToolsGrid() {
        assertEquals(Tab.HOME, state.tab)
        state.open(com.zirakusa.nivel.ui.Tool.PLAN)
        assertEquals(com.zirakusa.nivel.ui.Page.PLAN, state.page)
        state.back(); assertEquals(com.zirakusa.nivel.ui.Page.AREA, state.page)
        state.back(); assertEquals(com.zirakusa.nivel.ui.Page.MAIN, state.page)
        state.open(com.zirakusa.nivel.ui.Tool.INCLINE); assertEquals(Tab.INCLINE, state.tab)
        state.back(); assertEquals(Tab.HOME, state.tab)
        state.open(com.zirakusa.nivel.ui.Tool.AR_VOLUME)
        assertEquals(com.zirakusa.nivel.ui.Page.AR, state.page); assertEquals(com.zirakusa.nivel.data.Shapes.Kind.VOLUME, state.ar.mode)
        state.changeLengthUnit(com.zirakusa.nivel.data.LengthUnit.FT)
        assertEquals(com.zirakusa.nivel.data.LengthUnit.FT, LevelState(values).lengthUnit)
    }
}
