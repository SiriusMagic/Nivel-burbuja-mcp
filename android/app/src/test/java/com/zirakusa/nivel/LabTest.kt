package com.zirakusa.nivel

import androidx.compose.ui.geometry.Offset
import com.zirakusa.nivel.data.Lab
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.MeasurementStore
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.MotionPoint
import com.zirakusa.nivel.data.MotionResult
import com.zirakusa.nivel.data.MotorReport
import com.zirakusa.nivel.data.ShakeEvents
import com.zirakusa.nivel.data.ShakeStatus
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.screens.MotionForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** What a test needs of the real engine, written by it (sacudida.sts, onda.bin, motor.json, estado.json). */
internal object LabFiles {
    fun bytes(name: String): ByteArray = LabFiles::class.java.getResourceAsStream("/$name")!!.use { it.readBytes() }
    fun text(name: String) = bytes(name).decodeToString()
}

/** «Laboratorio»: its maths, the files and answers of the engine, and what is kept. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LabTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun smallPhysics() {
        assertEquals(343.2, Lab.soundSpeed(20.0), 0.1); assertEquals(331.3, Lab.soundSpeed(0.0), 1e-9)
        Lab.fall(10.0).let { (t, v) -> assertEquals(1.428, t, 1e-3); assertEquals(14.005, v, 1e-3) }
        assertEquals(2.006, Lab.pendulumPeriod(1.0), 1e-3)
        assertEquals(Lab.G, Lab.pendulumGravity(1.0, Lab.pendulumPeriod(1.0)), 1e-9)
        assertEquals(1.5, Lab.positive(" 1,5 ")!!, 0.0)
        for (bad in listOf("", "0", "-1", "abc", "NaN", "Infinity", "1e999")) assertNull(bad, Lab.positive(bad))
        assertEquals(1.0 / 640, Lab.scale(1.0, 640.0, 0.0)!!, 1e-12); assertNull(Lab.scale(1.0, 3.0, 3.0))
    }

    @Test fun motorZones() {
        val small = Lab.Power.SMALL
        assertEquals("AABBCCD", listOf(0.1, 0.71, 0.72, 1.8, 1.81, 4.5, 4.6).map(small::zone).joinToString(""))
        assertEquals('B', Lab.Power.LARGE.zone(4.5)); assertNull(Lab.Power.from("enorme"))
    }

    @Test fun readsTheEnginesAnswers() {
        val m = MotorReport.of(LabFiles.text("motor.json"))!!
        assertEquals("unbalance_hint", m.verdict); assertEquals(1740.0, m.rpm, 0.1); assertTrue(m.guessed); assertEquals(3.49, m.velocity, 0.01); assertEquals(180.0, m.maxHz, 0.0)
        assertEquals("C", m.zone); assertEquals('C', Lab.Power.SMALL.zone(m.velocity))   // the same limits as the engine
        for (bad in listOf(null, "", "{}", "[1]")) assertNull(MotorReport.of(bad))
        val s = ShakeStatus.of(LabFiles.text("estado.json"))!!
        assertEquals("warming_up", s.state); assertEquals(200.0, s.hz, 0.01); assertEquals(6.86, s.backgroundMg, 0.01); assertEquals(50.0, s.columnsPerSecond, 0.0)
        assertNull(ShakeStatus.of(null)); assertNull(ShakeStatus.of("nada"))
    }

    @Test fun readsTheEventsOfTheEngineAndSurvivesBadFiles() {
        val dir = folder.newFolder(); val store = ShakeEvents(dir); val good = LabFiles.bytes("sacudida.sts")
        assertEquals(0, store.count); assertTrue(ShakeEvents(File(dir, "no-existe")).list().isEmpty())
        File(dir, "20251120-005320.sts").writeBytes(good); File(dir, "20251121-005320.sts").writeBytes(good)
        val e = store.list(1).single()
        assertEquals("20251121-005320", e.name); assertEquals(1_763_600_000_055, e.at); assertEquals(22.7, e.seconds, 0.02)
        assertEquals(37.9, e.peakMg, 0.05); assertEquals(5.08, e.hz, 0.01); assertEquals(13.95, e.velocity, 0.01); assertEquals("quake", e.profile)
        // Cut anywhere, with another name, a length that lies or nothing inside: skipped, never a crash.
        val lies = good.clone().also { for (i in 8..11) it[i] = 0x7F }
        listOf(ByteArray(0), good.copyOf(3), good.copyOf(12), good.copyOf(40), ByteArray(500), lies).forEachIndexed { i, b -> File(dir, "malo$i.sts").writeBytes(b) }
        File(dir, "otra.txt").writeText("x")
        assertEquals(2, store.list().size)
        // Only names from the list: no path gets out of the folder.
        val out = folder.newFile("fuera.sts").apply { writeBytes(good) }
        for (n in listOf("../fuera", out.path.removeSuffix(".sts"), "", "otra")) { assertNull(n, store.file(n)); assertFalse(store.delete(n)) }
        assertTrue(store.delete("20251120-005320")); assertEquals(1, store.list().size); assertTrue(out.exists())
    }

    @Test fun keepsLabMeasurementsInTheirOwnUnits() {
        val values = MapValues(); val s = LevelState(values, now = { 5L })
        assertNotNull(s.keep(Mode.SONAR, 1.236, 0.008)); s.keep(Mode.MOTOR, 3.494, 1739.98); s.keep(Mode.MOTION, 9.803, 0.021)
        val kept = MeasurementStore(values).list().associateBy { it.mode }
        assertEquals(1.24, kept.getValue(Mode.SONAR).x, 0.0); assertEquals(3.49, kept.getValue(Mode.MOTOR).x, 0.0); assertEquals(9.8, kept.getValue(Mode.MOTION).x, 0.0); assertEquals(0.02, kept.getValue(Mode.MOTION).y, 0.0)
        assertEquals(1.24, s.lastMetro!!, 0.0)   // a side of «Área» can take it
        while (!s.measurementsFull) s.keep(Mode.SONAR, 1.0, 0.0)
        assertNull(s.keep(Mode.SONAR, 2.0, 0.0)); assertEquals(MeasurementStore.MAX, s.measurements.size)
    }

    @Test fun marksOnTheVideo() {
        assertNull(MotionForm().scale)
        var f = MotionForm().mark(Offset(10f, 10f), next = true); assertEquals(1, f.active)
        f = f.mark(Offset(0f, 100f), true); assertEquals(2, f.active); assertNull(f.scale)
        f = f.mark(Offset(200f, 100f), true); assertEquals(0.005, f.scale!!, 1e-9)
        assertEquals(2, f.active); assertEquals(Offset(210f, 100f), f.mark(Offset(210f, 100f), next = false).to)
        assertEquals(0.0025, f.copy(reference = "0,5").scale!!, 1e-9); assertNull(f.copy(reference = "medio").scale)
        assertEquals(1.0 / 640, MotionForm.SAMPLE.scale!!, 1e-12)
    }

    /** The app's licences page replaces the family's to add the engine's: it must still say everything the family's says. */
    @Test fun licencesNameTheEnginesParts() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        for (l in listOf("es", "en")) {
            val shown = app.assets.open("familia/licenses_$l.md").bufferedReader().readLines()
            assertTrue(shown.any { "RustFFT" in it } && shown.any { it.startsWith("Permission is hereby granted") })
            val family = File("../familia/src/main/assets/familia/licenses_$l.md").readLines()
            assertTrue(family.size > 10); assertEquals(emptyList<String>(), family.filter { it !in shown })
        }
    }

    @Test fun motionSheet() {
        val r = MotionResult(9.8, 0.02, null, null, listOf(MotionPoint(0.0, 0.0, 1.0, 3.0, 4.0, -9.8, false)))
        assertTrue(r.likeEarth); assertFalse(r.copy(gravity = 8.9).likeEarth); assertEquals(5.0, r.points[0].speed, 1e-9)
        assertEquals("t_s;x_m;y_m;vx_m_s;vy_m_s;ay_m_s2\r\n0.00000;0.00000;1.00000;3.00000;4.00000;-9.80000\r\n", r.csv())
    }
}
