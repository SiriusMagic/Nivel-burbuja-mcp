package com.zirakusa.nivel

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.stone.wind.Bloqueos
import com.stone.wind.Estado
import com.stone.wind.Resumen
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.MotionPoint
import com.zirakusa.nivel.data.MotionResult
import com.zirakusa.nivel.data.MotorReport
import com.zirakusa.nivel.data.ShakeEvent
import com.zirakusa.nivel.data.ShakeStatus
import com.zirakusa.nivel.lab.SonarActions
import com.zirakusa.nivel.lab.SonarMode
import com.zirakusa.nivel.lab.SonarNotice
import com.zirakusa.nivel.lab.SonarUi
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.screens.*
import com.zirakusa.nivel.ui.theme.LevelTheme
import com.zirakusa.nivel.ui.theme.ThemeMode
import com.zirakusa.sonar.nativo.Echo
import com.zirakusa.sonar.nativo.Material
import com.zirakusa.sonar.nativo.Motion
import com.zirakusa.sonar.nativo.SonarState
import com.zirakusa.sonar.nativo.TapResult
import com.zirakusa.sonar.nativo.WallReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** «Laboratorio»'s six pages with made-up or engine-written readings: a PC has no engine, microphone nor camera for them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LabScreensTest {
    @get:Rule val compose = createComposeRule()
    private fun shot(name: String) { compose.waitForIdle(); onView(isRoot()).captureRoboImage("build/screenshots/lab-$name.png") }
    private fun show(mode: ThemeMode = ThemeMode.DARK, page: @Composable () -> Unit) = LevelState(MapValues()).let { s -> compose.setContent { LevelTheme(mode, s.accent) { page() } } }
    private fun scrollTo(text: String) { compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true)) }

    private val done = mutableListOf<String>()
    private val hands = object : SonarActions {
        override fun select(mode: SonarMode) { done += "select $mode" }
        override fun toggle() { done += "toggle" }
        override fun calibrate() { done += "zero" }
        override fun measure() { done += "measure" }
        override fun rememberTap(solid: Boolean) { done += "tap $solid" }
        override fun testPhone() { done += "test" }
        override fun changeCelsius(celsius: Float) { done += "celsius" }
    }

    @Test fun homeShowsTheLabOnlyWhereItsEngineRuns() {
        var actions by mutableStateOf(AppActions())
        val state = LevelState(MapValues())
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, actions) } }
        scrollTo("Movimiento en video"); shot("home")
        for (t in listOf("Sonar", "Sismógrafo", "Revisar un motor", "Ver el aire", "Osciloscopio")) scrollTo(t)
        actions = AppActions(airOffered = false); compose.waitForIdle()
        state.build.query = "ver el aire"; compose.waitForIdle(); compose.onNodeWithText("Ver el aire").assertDoesNotExist()
        state.build.query = "sismógrafo"; compose.waitForIdle(); compose.onNodeWithText("Sismógrafo").assertExists()
        actions = AppActions(labOffered = false); compose.waitForIdle(); compose.onNodeWithText("Sismógrafo").assertDoesNotExist()
    }

    /** Without the microphone's permission, nothing of the engine is made: only the reason and the button. */
    @Test fun asksForTheMicrophoneOnlyWhenOpened() {
        val state = LevelState(MapValues()); state.page = Page.SONAR
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state) } }
        compose.onNodeWithText("Permitir micrófono").assertIsDisplayed(); shot("mic")
        state.page = Page.SCOPE; compose.onNodeWithText("Permitir micrófono").assertIsDisplayed()
        compose.onNodeWithText("no graba nada", substring = true).assertExists()
        state.page = Page.AIR; compose.onNodeWithText("Permitir cámara").assertIsDisplayed()
    }

    @Test fun sonar() {
        val echoes = listOf(Echo(1.24f, -20f, 18f), Echo(3.1f, -30f, 9f))
        var ui by mutableStateOf(SonarUi(running = true, sonar = SonarState(echoes = echoes), heading = 0.6f)); var saved = 0.0
        show { SonarContent(ui, hands, {}) { m, _ -> saved = m } }
        compose.onNodeWithText("Eco más cercano").assertIsDisplayed(); shot("sonar-radar")
        ui = SonarUi(SonarMode.MEASURE, running = true, wall = WallReading(2.413f, 0.006f), notice = SonarNotice.FILTERED_MIC)
        compose.onNodeWithText("Distancia a la pared").assertIsDisplayed(); shot("sonar-measure")
        scrollTo("Guardar medición"); compose.onNodeWithText("Guardar medición").performClick(); assertEquals(2.413, saved, 1e-3)
        scrollTo("Probar este teléfono"); compose.onNodeWithText("Aire", substring = true, ignoreCase = true).assertExists()
        ui = SonarUi(SonarMode.MEASURE, wall = WallReading(null, 0f)); compose.onNodeWithText("Ningún eco claro", substring = true).assertExists()
        compose.onNodeWithText("Guardar medición").assertDoesNotExist()   // nothing to save
        ui = SonarUi(SonarMode.WATCH, running = true, sonar = SonarState(motion = Motion(true, true, 1.8f, -0.4f, 12f)))
        scrollTo("Se acerca a"); shot("sonar-watch")
        val heard = TapResult.Heard(Material.HOLLOW, 0.8f, 400f, 30f, listOf(182f to 0f, 410f to -9f, 1200f to -21f))
        ui = SonarUi(SonarMode.TAP, running = true, tap = heard, solidRefs = 2, hollowRefs = 1)
        compose.onNodeWithText("Hueco").assertIsDisplayed(); shot("sonar-tap")
        compose.onNodeWithText("Es hueco (1)").performClick(); assertTrue("tap false" in done)
        ui = ui.copy(solidRefs = 0); compose.onAllNodesWithText("182 Hz").onFirst().assertExists()   // without both kinds it does not judge
    }

    private val wave = LabFiles.bytes("onda.bin").let { b -> FloatArray(b.size / 4).also { ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it) } }
    private val shake = ShakeEvent("20251120-005320", 1_763_600_000_055, 22.7, 37.9, 5.08, 13.95, "quake")

    @Test fun seismograph() {
        var ui by mutableStateOf(QuakeUi()); var started = false; var opened = ""
        show { QuakeContent(ui, null, listOf(shake, shake.copy(name = "b", peakMg = 6.2)), {}, {}, {}, { opened = it }, {}) { started = true } }
        compose.onNodeWithText("Parado").assertIsDisplayed(); shot("quake-off")
        compose.onNodeWithText("Vigilar").performClick(); assertTrue(started)
        scrollTo("37,9 mg"); compose.onNodeWithText("37,9 mg").performClick(); assertEquals(shake.name, opened)
        ui = QuakeUi(true, ShakeStatus("watching", 199.9, 0.42, 1.1, 50.0), saved = 2, thresholdMg = 20)
        scrollTo("Vigilando vibraciones"); compose.onNodeWithText("2 sacudidas guardadas").assertExists(); compose.onNodeWithText("Parar").assertExists()
    }

    @Test fun seismographEvent() {
        var deleted = false; val shared = mutableListOf<Boolean>()
        show { QuakeEvent(shake, wave, {}, { deleted = true }) { shared += it } }
        compose.onNodeWithText("CSV").performClick(); compose.onNodeWithText("miniSEED").performClick(); assertEquals(listOf(true, false), shared); shot("quake-event")
        compose.onNodeWithText("Eliminar").performClick(); compose.onNodeWithText("¿Borrar esta sacudida?").assertExists(); assertTrue(!deleted)   // asks first
        compose.onNodeWithText("Cancelar").performClick(); assertTrue(!deleted)
        compose.onNodeWithText("Eliminar").performClick(); compose.onAllNodesWithText("Eliminar")[1].performClick(); assertTrue(deleted)
    }

    @Test fun motor() {
        val spectrum = FloatArray(300) { i -> 0.02f + (if (i in 47..49) 1f else 0f) + (if (i in 96..97) 0.25f else 0f) }
        var elapsed by mutableStateOf<Int?>(null); var saved = false
        show { MotorContent(MotorForm("1750"), elapsed, false, MotorReport.of(LabFiles.text("motor.json")), spectrum, MotorChange(-42.0, false), true, {}, {}, {}, { saved = true }) {} }
        compose.onNodeWithText("3,49 mm/s").assertIsDisplayed(); compose.onNodeWithText("Parece desbalance", substring = true).assertExists(); compose.onNodeWithText("-42 %", substring = true).assertExists(); shot("motor")
        compose.onNodeWithText("Guardar medición").performClick(); assertTrue(saved)
        scrollTo("Medir (60 s)"); shot("motor-form")
        elapsed = 13; compose.onNodeWithText("47 s").assertIsDisplayed()
    }

    @Test fun air() {
        var ui by mutableStateOf(AirUi())
        show { AirContent(ui, {}, {}, {}, {}, {}) { m -> Box(m.background(Brush.verticalGradient(listOf(Color(0xFF6E8FB5), Color(0xFF3A342B))))) } }
        compose.onNodeWithText("Midiendo la luz", substring = true).assertExists()
        ui = AirUi(reading = Resumen(Estado.LISTO, 29.8f, 0.01f, 0.012f, 0.9f, 0.2f, 0.31f), locks = Bloqueos(true, true, false, true, true, 30)); shot("air")
        compose.onNodeWithText("no deja fijar todo", substring = true).assertExists()
        ui = AirUi(reading = Resumen(Estado.LISTO, 29.8f, 0.01f, 0.012f, 0.2f, 0.2f, 0.31f)); compose.onNodeWithText("Falta textura", substring = true).assertExists()
        ui = AirUi(failed = true); compose.onNodeWithText("Intentar de nuevo").assertIsDisplayed()
    }

    @Test fun oscilloscope() {
        val trace = FloatArray(1200) { i -> (0.6 * sin(2 * PI * (i / 2) / 150.0)).toFloat() + if (i % 2 == 0) -0.01f else 0.01f }
        val curve = FloatArray(600) { i -> -95f + (if (i in 268..274) 85f else 0f) + (if (i in 326..330) 40f else 0f) }
        var tone = ToneSetup()
        show { ScopeContent(ScopeSetup(), tone, ScopeReading(440.02, 0.013, 1.2, 0.424), trace, curve, 0, false, true, {}, {}) { tone = it } }
        compose.onNodeWithText("440,0 Hz").assertIsDisplayed(); shot("scope")
        scrollTo("Nunca conectes"); shot("scope-tone"); assertEquals(0.1f, tone.volume, 0f); assertTrue(!tone.on)   // silent and low until asked
    }

    @Test fun motion() {
        var form by mutableStateOf(MotionForm.SAMPLE); var frame by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null); var measured = false
        val path = (0..30).map { i -> val t = i / 30.0; MotionPoint(t, 1.2 * t, 4.0 * t - 4.9 * t * t, 1.2, 4.0 - 9.8 * t, -9.8, i < 3 || i > 27) }
        var result by mutableStateOf<MotionResult?>(null)
        show(ThemeMode.LIGHT) { MotionContent(frame, form, result, false, null, {}, { form = it }, {}, {}, {}, {}) { measured = true } }
        compose.onNodeWithText("Ejemplo").assertIsDisplayed(); compose.onNodeWithText("cámara quieta", substring = true).assertExists()
        frame = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888).also { Canvas(it).drawColor(0xFF8FA0B0.toInt()) }.asImageBitmap()
        scrollTo("Medir"); compose.onNodeWithText("Medir").performClick(); assertTrue(measured)
        result = MotionResult(9.80, 0.02, null, null, path); scrollTo("9,80"); compose.onNodeWithText("Coincide con la gravedad", substring = true).assertExists(); shot("motion")
        scrollTo("Tamaño del cuadro"); shot("motion-marks")
        form = MotionForm(); result = null; scrollTo("Marca el objeto"); compose.onNodeWithText("Medir").assertDoesNotExist()
    }
}
