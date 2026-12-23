package com.zirakusa.nivel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.SlopeUnit
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.Accent
import com.zirakusa.nivel.ui.theme.LevelTheme
import com.zirakusa.nivel.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotsTest {
    @get:Rule val compose = createComposeRule()
    private val state = LevelState(MapValues(), now = { 1_763_600_000_000 }, smoothing = 1.0)

    private var t = 1L
    /** Most shots are of the level tools: they start on «Nivel» (the app itself opens on the grid of «Herramientas»). */
    @org.junit.Before fun startOnLevel() { state.tab = Tab.LEVEL }
    /** Feeds the same sample for 2,4 s of sensor time, so the plumb bob's swing settles too. */
    private fun feed(x: Double, y: Double, z: Double) = repeat(150) { t += 16; state.onGravity(x, y, z, at = t) }
    private fun lean(x: Double, y: Double) = gravityFor(x, y).let { feed(it[0], it[1], it[2]) }
    private fun upright(roll: Double) = feed(9.81 * sin(Math.toRadians(roll)), 9.81 * cos(Math.toRadians(roll)), 0.4)
    private fun shot(name: String) { compose.waitForIdle(); onView(isRoot()).captureRoboImage("build/screenshots/nivel-$name.png") }

    /** The camera's picture stands in as a sky-and-ground gradient (Robolectric has no camera). */
    private val placeholder: @Composable (Modifier) -> Unit = { m ->
        Box(m.background(Brush.verticalGradient(listOf(Color(0xFF6E8FB5), Color(0xFFB9C7D6), Color(0xFF5C5445), Color(0xFF3A342B)))))
    }

    @Test fun levelPlumbInclineAndRuler() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        lean(2.8, 1.5)
        compose.onNodeWithText("X: 02,8°").assertExists()
        compose.onNodeWithText("Y: 01,5°").assertExists()
        shot("level")
        lean(0.2, -0.3)
        compose.onNodeWithText("X: 00,2°").assertExists()
        shot("level-centred")
        lean(2.8, 1.5)
        compose.onNodeWithText("Calibrar").performClick()
        compose.onNodeWithText("X: 00,0°").assertExists()
        state.changeUnit(SlopeUnit.PERCENT); lean(3.6, 2.0)
        compose.onNodeWithText("X: 1,4 %").assertExists()

        compose.runOnIdle { state.tab = Tab.PLUMB }
        upright(-0.9)
        compose.onNodeWithText("-0,9°").assertExists()
        shot("plumb")
        compose.onNodeWithText("Ángulo").performClick()
        feed(-0.15, -9.45, 2.64)
        compose.onNodeWithText("Referencia").assertExists()
        shot("incline")
        compose.onNodeWithText("Cara frontal").performClick()
        assertEquals(true, state.front)

        compose.onNodeWithText("Regla").performClick()
        compose.onNodeWithText("pulg").assertExists()
        shot("ruler")
        compose.onNodeWithText("pulg").performClick()
        shot("ruler-inches")
    }

    /** Regla › «Área por puntos»: an L-shaped room by its corners, then a triangle by its sides; «Guardar» keeps it. */
    @Test fun areaByPoints() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        compose.onNodeWithText("Regla").performClick()
        compose.onNodeWithText("Área por puntos").performClick()
        compose.onNodeWithText("Escribe al menos 3 esquinas (x, y en metros).").assertExists()
        val a = state.area
        compose.runOnIdle {
            repeat(3) { a.addPoint() }
            listOf("0" to "0", "4" to "0", "4" to "2", "2" to "2", "2" to "4", "0" to "4").forEachIndexed { i, (x, y) -> a.points[i].x = x; a.points[i].y = y }
        }
        compose.onNodeWithText("12,00 m²").assertExists()
        shot("area-points")
        // «Plano»: the same L-shaped room as a plan, with the ceiling for the walls and volume.
        compose.onNodeWithContentDescription("Plano").performClick()
        compose.runOnIdle { a.planTitle = "Dormitorio"; a.planHeight = "2,5" }
        compose.onNodeWithText("PDF").assertExists()
        shot("plan")
        compose.onNodeWithContentDescription("Atrás").performClick()
        compose.onNodeWithText("Triángulo por lados").performClick()
        compose.runOnIdle { a.sides[0] = "3"; a.sides[1] = "4"; a.sides[2] = "5" }
        compose.onNodeWithText("6,00 m²").assertExists()
        shot("area-triangle")
        assertEquals(6.0, state.saveArea()!!.x, 1e-9)
    }

    /** Metro AR (beta): the distance to a wall and the tape from a mark up to the ceiling, with ARCore faked. */
    @Test fun arMetro() {
        state.cameraAllowed = true; state.page = com.zirakusa.nivel.ui.Page.AR
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, AppActions(arOffered = true), preview = placeholder) } }
        compose.onNodeWithText("Mueve el teléfono", substring = true).assertDoesNotExist()
        compose.runOnIdle { state.ar.depth = true; state.ar.onFrame(false, null, null) }
        compose.onNodeWithText("Mueve el teléfono", substring = true).assertExists()
        compose.runOnIdle {
            state.ar.onFrame(true, com.zirakusa.nivel.data.Tape.Point3(0.0, 0.0, -3.0), 3.0); state.ar.mark()
            state.ar.onFrame(true, com.zirakusa.nivel.data.Tape.Point3(0.0, 2.4, -3.0), 3.9)
        }
        compose.onNodeWithText("3,90 m").assertExists()
        shot("ar-metro")
        state.ar.stop()
    }

    /** En horizontal cada pestaña cabe sin solaparse (antes se reutilizaba la vertical aplastada). */
    @Config(qualifiers = "es-w891dp-h411dp-land-xhdpi")
    @Test fun landscapeTabs() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        lean(2.8, 1.5); shot("land-level")
        // X e Y van una debajo de la otra en el panel de la derecha: caben enteras aunque la unidad sea larga.
        state.changeUnit(SlopeUnit.MM_PER_M); lean(2.8, 1.5)
        compose.onAllNodesWithText("mm/m", substring = true).assertCountEquals(2)
        shot("land-level-mm")
        state.changeUnit(SlopeUnit.DEGREES)
        compose.runOnIdle { state.tab = Tab.PLUMB }; upright(-0.9); shot("land-plumb")
        compose.onNodeWithText("Ángulo").performClick(); feed(-0.15, -9.45, 2.64); shot("land-incline")
        compose.onNodeWithText("Regla").performClick(); shot("land-ruler")
        state.tab = Tab.CAMERA; shot("land-camera")
    }

    /** «Cámara» that cannot open: what happened, with «Volver» and «Reintentar», instead of a black picture. */
    @Test fun cameraThatFails() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        state.cameraAllowed = true; state.tab = Tab.CAMERA
        compose.waitForIdle()
        CameraStatus.failed = true
        compose.onNodeWithText("No se pudo abrir la cámara").assertExists()
        shot("camera-failed")
        compose.onNodeWithText("Reintentar").performClick()
        compose.waitForIdle()
        assertEquals(false, CameraStatus.failed)
        CameraStatus.failed = true
        compose.onNodeWithText("Volver").performClick()
        compose.waitForIdle()
        assertEquals(Tab.HOME, state.tab)
        assertEquals(false, CameraStatus.failed)
    }

    /** Un teléfono pequeño en horizontal: el nivel redondo se ajusta a la altura y «Calibrar» sigue a la vista. */
    @Config(qualifiers = "es-w640dp-h360dp-land-xhdpi")
    @Test fun landscapeSmallPhone() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        lean(2.8, 1.5)
        compose.onNodeWithText("Calibrar").assertIsDisplayed()
        shot("land-level-small")
    }

    @Test fun cameraMeasurementsSettingsAndMcp() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        state.tab = Tab.CAMERA
        compose.onNodeWithText("Permitir cámara").assertExists()
        shot("camera-permission")
        state.cameraAllowed = true; upright(-9.0)
        compose.onNodeWithText("-9°").assertExists()
        shot("camera")
        compose.onNodeWithText("Metro").performClick()
        state.changePhoneHeight(1.4)
        feed(0.0, 9.81 * kotlin.math.cos(Math.toRadians(30.0)), 9.81 * kotlin.math.sin(Math.toRadians(30.0)))
        compose.onNodeWithText("2,42 m").assertExists()
        shot("camera-metro")
        compose.onNodeWithText("Fijar base").performClick()
        compose.onNodeWithText("Altura del objeto").assertExists()
        compose.onNodeWithText("Horizonte").performClick()
        compose.onNodeWithContentDescription("Cerrar").performClick()
        assertEquals(Tab.HOME, state.tab)
        compose.runOnIdle { state.tab = Tab.LEVEL }

        compose.onNodeWithContentDescription("Mediciones guardadas").performClick()
        compose.onNodeWithText("Aún no hay mediciones").assertExists()
        shot("measurements-empty")
        compose.onNodeWithText("Empezar a medir").performClick()
        lean(2.8, 1.5)
        compose.onNodeWithContentDescription("Guardar medición").performClick()
        state.tab = Tab.PLUMB; upright(-0.9); state.save()
        state.tab = Tab.INCLINE; feed(-0.15, -9.45, 2.64); state.save()
        state.page = Page.MEASUREMENTS
        compose.onNodeWithText("Inclinómetro").assertExists()
        shot("measurements")
        state.page = Page.MAIN

        state.tab = Tab.SETTINGS
        compose.onNodeWithText("Restablecer calibración").assertExists()
        shot("settings")
        // The family's settings from Stone (module familia).
        listOf("Pantalla inmersiva", "Idioma", "Conexión IPC con Gateway Hub", "Opiniones y sugerencias", "Sobre Herramientas").forEach { compose.onNodeWithText(it).performScrollTo().assertExists() }
        compose.onNodeWithText("Temas y personalización").performScrollTo().performClick()
        compose.onNodeWithText("Restablecer personalización").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Atrás").performScrollTo().performClick()
        compose.onNodeWithText("Sobre Herramientas").performScrollTo().assertExists()
    }

    @Test fun lightAndBlackThemes() {
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        state.changeTheme(ThemeMode.LIGHT); state.changeAccent(Accent.AZUL)
        lean(-4.0, 2.5)
        shot("level-light")
        state.tab = Tab.SETTINGS
        compose.onNodeWithText("Temas y personalización").performScrollTo().performClick()
        compose.onNodeWithText("Negro").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Lima").performScrollTo().performClick()
        assertEquals(ThemeMode.BLACK, state.themeMode); assertEquals(Accent.LIMA, state.accent)
        shot("settings-black")
        compose.onNodeWithContentDescription("Atrás").performScrollTo().performClick()
        state.tab = Tab.LEVEL
        shot("level-black")
    }

    /** «Herramientas»: the grid of tools, and each workshop page with something typed in. */
    @Test fun homeAndWorkshop() {
        state.tab = Tab.HOME
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, AppActions(arOffered = true), preview = placeholder) } }
        shot("home")
        // «Medir» comes after «Obra», further down the grid.
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(androidx.compose.ui.test.hasText("Medir"))
        compose.onNodeWithText("Medir").assertExists()
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(androidx.compose.ui.test.hasText("Calculadora de obra"))
        compose.onNodeWithText("Calculadora de obra").performClick()
        assertEquals(Page.CALC, state.page)
        compose.runOnIdle { state.workshop.expression = "2 m + 50 cm" }
        compose.onNodeWithText("2,50 m").assertExists()
        compose.runOnIdle { state.workshop.expression = "7.4 in"; state.workshop.rounding = com.zirakusa.nivel.data.Calc.Rounding(denominator = 8)
            state.changeLengthUnit(com.zirakusa.nivel.data.LengthUnit.IN) }
        compose.onNodeWithText("7 3/8 in").assertExists()
        shot("calc")
        compose.runOnIdle { state.changeLengthUnit(com.zirakusa.nivel.data.LengthUnit.M) }
        compose.runOnIdle { state.page = Page.CONVERT; state.workshop.value = "10" }
        compose.onNodeWithText("3,048 m").assertExists()
        shot("convert")
        compose.runOnIdle {
            state.page = Page.BOARDS
            state.workshop.pieces[0].length = "900"; state.workshop.pieces[0].quantity = "5"
        }
        compose.onNodeWithText("Listones: 3").assertExists()
        shot("boards")
        compose.runOnIdle {
            state.page = Page.SHEETS
            state.workshop.parts[0].length = "600"; state.workshop.parts[0].width = "400"; state.workshop.parts[0].quantity = "8"
        }
        compose.onNodeWithText("Tableros: 1").assertExists()
        shot("sheets")
        compose.runOnIdle { state.page = Page.MITER; state.workshop.corner = "135"; state.workshop.spring = "38" }
        compose.onNodeWithText("22,5°").assertExists()
        shot("miter")
        compose.runOnIdle {
            state.page = Page.FORMS
            val id = state.newForm("Ventanas")!!
            val f = state.forms.get(id)!!
            state.saveForm(f.copy(fields = listOf(
                com.zirakusa.nivel.data.Forms.Field("ancho", "Ancho", com.zirakusa.nivel.data.Forms.Type.MEASURE, com.zirakusa.nivel.data.LengthUnit.CM),
                com.zirakusa.nivel.data.Forms.Field("alto", "Alto", com.zirakusa.nivel.data.Forms.Type.MEASURE, com.zirakusa.nivel.data.LengthUnit.CM),
                com.zirakusa.nivel.data.Forms.Field("superficie", "Superficie", com.zirakusa.nivel.data.Forms.Type.FORMULA, formula = "ancho * alto")),
                rows = listOf(mapOf("ancho" to "120", "alto" to "150"))))
        }
        compose.onNodeWithText("Rellenar").performClick()
        compose.onNodeWithText("Superficie: 1,80 m²").performScrollTo().assertExists()
        shot("forms")
        compose.runOnIdle { state.page = Page.CAPTURES; state.formOpen = null }
        compose.onNodeWithText("Aún no hay capturas", substring = true).assertExists()
        shot("captures")
        compose.runOnIdle {
            state.captures.addFolder("Cocina", 1)
            state.captures.addPhoto("a.png", listOf("1,20 m"), 2); state.captures.addPhoto("b.png", listOf("2,00 m²"), 3)
            state.capturesChanged()
        }
        compose.onNodeWithText("Medición 2").assertExists()
        shot("captures-grid")
        compose.runOnIdle { state.captureSelected = setOf(2L, 3L) }
        compose.onNodeWithText("Elegidas: 2").assertExists()
        compose.runOnIdle { state.captures.moveAll(state.captureSelected, 1, 4); state.captureSelected = emptySet(); state.capturesChanged() }
        compose.onNodeWithText("Medición 2").assertDoesNotExist()
        compose.runOnIdle { state.changeCaptureGrid(false) }
        shot("captures-list")
        compose.runOnIdle { state.page = Page.PHOTO }
        compose.onNodeWithText("Elegir foto").assertExists()
        compose.runOnIdle { state.back() }
        assertEquals(Page.MAIN, state.page)
    }

    /** Metro AR › «Área»: a 2 × 3 m floor by its corners (ARCore faked), closed on the first point. */
    @Test fun arArea() {
        state.cameraAllowed = true; state.page = Page.AR
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, AppActions(arOffered = true), preview = placeholder) } }
        compose.runOnIdle {
            val ar = state.ar
            ar.select(com.zirakusa.nivel.data.Shapes.Kind.AREA)
            listOf(0.0 to -1.0, 2.0 to -1.0, 2.0 to -4.0, 0.0 to -4.0, 0.0 to -1.0).forEach { (x, z) ->
                ar.onFrame(true, com.zirakusa.nivel.data.Tape.Point3(x, 0.0, z), 1.5, com.zirakusa.nivel.data.Tape.Point3(0.0, 1.0, 0.0)); ar.add()
            }
        }
        compose.onNodeWithText("6,00 m²", substring = true).assertExists()
        compose.onNodeWithText("→ Plano").performClick()
        assertEquals(Page.PLAN, state.page)
        assertEquals(6.0, state.area.result.shape!!.area, 1e-9)
        state.ar.stop()
    }

    /** «Doblado EMT»: a 3D route drawn with the arrows, its marks, the bending animation, the ready-made bends and the sheet. */
    @Test fun emtBending() {
        state.page = Page.EMT
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, preview = placeholder) } }
        val list = androidx.compose.ui.test.hasScrollToNodeAction()
        fun scrollTo(text: String) = compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText(text, substring = true))
        shot("emt-empty")
        val s = state.emt
        // Down 12, right 30 3/8, up 14, by the person's own taps.
        listOf("Abajo" to "12", "Derecha" to "30 3/8", "Arriba" to "14").forEach { (dir, inches) ->
            scrollTo("Añadir:")
            compose.onNodeWithContentDescription(dir).performScrollTo().performClick()
            compose.runOnIdle { s.length = inches }
            compose.onNodeWithText("Añadir:", substring = true).performScrollTo().performClick()
        }
        compose.runOnIdle { assertEquals(3, s.steps.size); assertEquals(7.0, s.route!!.marks[0].mark, 1e-9) }
        compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText("De frente")); shot("emt-front")
        compose.runOnIdle { s.dir = com.zirakusa.nivel.data.Emt.Dir.UP; s.length = "3 1/2" }
        scrollTo("Añadir:"); shot("emt-pad")
        compose.runOnIdle { s.dir = com.zirakusa.nivel.data.Emt.Dir.FRONT; s.length = "15"; s.add(); s.dir = com.zirakusa.nivel.data.Emt.Dir.RIGHT; s.length = "18"; s.add(); s.view = com.zirakusa.nivel.ui.EmtState.View.SPACE }
        compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText("De frente")); shot("emt-3d")
        scrollTo("Tubo a cortar"); shot("emt-result")
        scrollTo("Primera curva"); shot("emt-marks")
        compose.runOnIdle { s.view = com.zirakusa.nivel.ui.EmtState.View.BEND; s.done = 1.5 }
        compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText("De frente"))
        compose.onNodeWithText("Curva 2 de 4", substring = true).assertExists(); shot("emt-bending")
        compose.runOnIdle { s.assist(com.zirakusa.nivel.data.EmtAssist.Kind.OFFSET); s.aHeight = "6"; s.aDistance = "40" }
        scrollTo("Dibujar esta curva"); shot("emt-offset-form")
        compose.onNodeWithText("Dibujar esta curva").performClick()
        compose.runOnIdle { s.view = com.zirakusa.nivel.ui.EmtState.View.FRONT }
        compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText("De frente")); shot("emt-offset")
        compose.runOnIdle { s.benderOpen = true }
        compose.onNode(list).performScrollToNode(androidx.compose.ui.test.hasText("Valores de serie")); shot("emt-bender")
        // A stub shorter than the take-up: a warning and no marks.
        compose.runOnIdle { s.benderOpen = false; s.clear(); s.dir = com.zirakusa.nivel.data.Emt.Dir.DOWN; s.length = "4 5/8"; s.add(); s.dir = com.zirakusa.nivel.data.Emt.Dir.RIGHT; s.length = "30"; s.add() }
        scrollTo("más corto que el descuento"); compose.onNodeWithText("Marcas desde el extremo A").assertDoesNotExist(); shot("emt-short")
    }

    /** A tube that cannot be bent shows its warning and nothing to mark: no marks card, no cut length, no sheet to share. */
    @Test fun emtThatCannotBeBentHasNoMarks() {
        val s = state.emt; state.page = Page.EMT; var sheet: EmtExport.Sheet? = null
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state); s.route?.let { sheet = com.zirakusa.nivel.ui.screens.emtSheet(s, it, "") } } }
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        fun route(vararg legs: String) = compose.runOnIdle { s.clear(); legs.forEachIndexed { i, l -> s.dir = if (i % 2 == 0) com.zirakusa.nivel.data.Emt.Dir.DOWN else com.zirakusa.nivel.data.Emt.Dir.RIGHT; s.length = l; s.add() } }
        route("12", "40"); compose.waitForIdle(); org.junit.Assert.assertNotNull(sheet)
        list.performScrollToNode(androidx.compose.ui.test.hasText("Marcas desde el extremo A"))
        for ((legs, why) in listOf(arrayOf("4 7/8", "40") to com.zirakusa.nivel.data.Emt.Problem.MARK_OFF, arrayOf("3", "40") to com.zirakusa.nivel.data.Emt.Problem.TOO_SHORT, arrayOf("12", "3", "12") to com.zirakusa.nivel.data.Emt.Problem.TOO_SHORT)) {
            route(*legs); compose.waitForIdle()
            assertEquals(false, s.route!!.possible); assertEquals(true, s.route!!.notices.any { it.problem == why }); assertEquals(null, sheet)
            list.performScrollToNode(androidx.compose.ui.test.hasText("⚠", substring = true))
            // The whole page, from top to bottom: nothing that gives a mark, a length to cut or a sheet.
            for (text in listOf("Marcas desde el extremo A", "Tubo a cortar", "Compartir imagen", "Compartir PDF"))
                assertEquals(text, true, runCatching { list.performScrollToNode(androidx.compose.ui.test.hasText(text, substring = true)) }.isFailure)
        }
    }

    /** The sheet that is shared, as an image (the PDF draws the same page; Robolectric cannot write a PDF). */
    @Test fun emtSheet() {
        val s = state.emt
        var sheet: EmtExport.Sheet? = null
        listOf("down" to "12", "right" to "30 3/8", "up" to "14", "front" to "15", "right" to "18").forEach { (d, l) -> s.dir = com.zirakusa.nivel.data.Emt.Dir.from(d)!!; s.length = l; s.add() }
        compose.setContent { LevelTheme(state.themeMode, state.accent) { sheet = com.zirakusa.nivel.ui.screens.emtSheet(s, s.route!!, "Cuadro de la cocina") } }
        compose.waitForIdle()
        java.io.File("build/screenshots").mkdirs()
        java.io.File("build/screenshots/nivel-emt-sheet.png").outputStream().use { EmtExport.png(sheet!!, it) }
    }
}
