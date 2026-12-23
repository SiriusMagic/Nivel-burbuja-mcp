package com.zirakusa.nivel

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.screens.buildFormulas
import com.zirakusa.nivel.ui.screens.buildGroups
import com.zirakusa.nivel.ui.screens.buildLabels
import com.zirakusa.nivel.ui.screens.buildTitles
import com.zirakusa.nivel.ui.screens.buildVerdicts
import com.zirakusa.nivel.ui.theme.LevelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Inicio's search and favourites, the calculators' one page, the room by hand, the materials and the projects. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuildScreenTest {
    @get:Rule val compose = createComposeRule()
    private val state = LevelState(MapValues(), now = { 1_763_600_000_000 }, smoothing = 1.0)
    private fun start() = compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state) } }
    private fun shot(name: String) { compose.waitForIdle(); onView(isRoot()).captureRoboImage("build/screenshots/nivel-$name.png") }

    @Test fun everyWordIsThere() {
        assertTrue(Build.Group.entries.all { it.key in buildGroups })
        Build.all.forEach { d ->
            assertTrue(d.id, d.id in buildTitles && d.id in buildFormulas); d.inputs.forEach { assertTrue("${d.id} ${it.key}", it.key in buildLabels) }
            listOf(Build.System.of(LengthUnit.M)).forEach { s -> d.formula(Build.values(d, emptyMap(), s))!!.forEach { o -> assertTrue("${d.id} ${o.key}", o.key in buildLabels)
                if (o.show == Build.Show.VERDICT) assertTrue(o.key, "${o.key}_0" in buildVerdicts && "${o.key}_1" in buildVerdicts || o.key == "fits") } }
        }
        assertTrue("missing" in buildLabels && "fits_2" in buildVerdicts)
    }

    @Test fun searchAndFavourites() {
        start(); shot("home-build")
        compose.onNodeWithText("Buscar herramienta").performTextInput("caida")
        compose.onNodeWithText("Caída de tensión").assertExists(); compose.onNodeWithText("Caída de un tubo").assertExists(); shot("home-search")
        compose.onNodeWithContentDescription("Añadir a favoritos: Caída de tensión").performClick()
        compose.runOnIdle { state.back() }; assertEquals("", state.build.query)
        compose.onNodeWithText("Favoritos").assertExists(); shot("home-favourites")
        compose.onNodeWithText("Caída de tensión").performClick(); compose.waitForIdle(); assertEquals(Page.BUILD, state.page)
        compose.runOnIdle { state.back() }; assertEquals(Page.MAIN, state.page)
        compose.runOnIdle { state.build.query = "zzz" }; compose.onNodeWithText("Ninguna herramienta con esas palabras.").assertExists()
    }

    /** Every calculator opens with an answer; one is filled in and sends what to buy to the list. */
    @Test fun calculatorsAndMaterials() {
        start()
        Build.Group.entries.forEach { g -> compose.runOnIdle { state.openGroup(g) }; compose.waitForIdle() }
        Build.all.forEach { d -> compose.runOnIdle { state.openCalc(d) }; shot("calc-${d.id}") }
        compose.runOnIdle { state.openGroup(Build.Group.CONCRETE) }; shot("build-group")
        compose.onNodeWithText("Losa").performClick()
        compose.runOnIdle { val d = Build.find("slab")!!; state.build.type(d, "length", "x") }
        compose.onNodeWithText("Con esos números no sale. Revísalos.").assertExists()
        compose.runOnIdle { state.build.type(Build.find("slab")!!, "length", "4") }
        compose.onNodeWithText("110").assertExists(); compose.onNodeWithText("A la lista de materiales").performClick()
        compose.runOnIdle { assertEquals(listOf("Volumen", "Sacos"), state.build.materials.map { it.name }); state.back(); assertEquals(null, state.build.open)
            state.build.addMaterial("Tornillos", "200"); state.build.toggleMaterial(2); state.page = Page.MATERIALS }
        compose.onNodeWithText("Tornillos").assertExists(); shot("materials")
        compose.onNodeWithText("Quitar los marcados").performClick(); compose.runOnIdle { assertEquals(2, state.build.materials.size) }
    }

    @Test fun roomToPlan() {
        state.page = Page.ROOM; start()
        listOf("Derecha" to "4", "Arriba" to "2", "Izquierda" to "2", "Arriba" to "2", "Izquierda" to "2").forEach { (dir, metres) ->
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Añadir pared"))
            compose.onNodeWithContentDescription(dir).performClick(); compose.runOnIdle { state.build.wallLength = metres }; compose.onNodeWithText("Añadir pared").performClick() }
        compose.runOnIdle { state.build.roomHeight = "2,5" }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("12,00 m²")); shot("room")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ver el plano")); compose.onNodeWithText("Ver el plano").performClick(); compose.waitForIdle()
        assertEquals(Page.PLAN, state.page); assertEquals(12.0, state.area.result.shape!!.area, 1e-9); shot("room-plan")
    }

    @Test fun projects() {
        state.emt.run { dir = Emt.Dir.DOWN; length = "12"; add(); dir = Emt.Dir.RIGHT; length = "40"; add(); save("Cuadro") }
        state.build.addMaterial("Sacos", "110"); state.page = Page.PROJECTS; start()
        compose.onNodeWithText("Nombre del proyecto").performTextInput("Cocina"); compose.onNodeWithText("Crear").performClick()
        compose.onNodeWithText("Cuadro · 1/2″").performClick(); shot("project-edit"); compose.onNodeWithText("Listo").performClick()
        compose.onNodeWithText("Sacos 110").assertDoesNotExist(); shot("project")
        compose.onNodeWithText("Cuadro · 1/2″").performClick(); compose.waitForIdle(); assertEquals(Page.EMT, state.page)
        compose.runOnIdle { state.page = Page.PROJECTS; state.back(); assertEquals(null, state.build.projectOpen) }
        compose.onNodeWithText("Cocina · cosas: 1").assertExists()
    }

    /** A value that is only the usual one says so under its field until the person types theirs; and height by angle is linked, not repeated. */
    @Test fun typicalValuesAndHeightByAngle() {
        start(); val slab = Build.find("slab")!!; val product = "Valor típico: mira el dato de tu producto."; val practice = "Valor típico: depende de tu obra y de la norma local."
        compose.runOnIdle { state.openCalc(slab) }
        val page = compose.onNode(hasScrollToNodeAction())
        page.performScrollToNode(hasText(product)); compose.onNodeWithText(practice).assertExists(); shot("typical")
        compose.runOnIdle { state.build.type(slab, "bag_yield", "0,011 m3"); state.build.type(slab, "waste", "5") }
        compose.onNodeWithText(product).assertDoesNotExist(); compose.onNodeWithText(practice).assertDoesNotExist()
        listOf(Build.Group.AREAS, Build.Group.ROOF, Build.Group.WALLS).forEach { g -> compose.runOnIdle { state.openGroup(g) }; compose.onNodeWithText("Altura por ángulo (Metro)", substring = true).assertExists() }
        compose.onNodeWithText("Altura por ángulo (Metro)", substring = true).performClick()
        compose.runOnIdle { assertEquals(Page.MAIN, state.page); assertEquals(com.zirakusa.nivel.ui.Tab.CAMERA, state.tab); assertTrue(state.metro) }
    }

    /** A full list says so on the page, and a calculator adds all its results or none. */
    @Test fun fullListsSayIt() {
        val said = mutableListOf<Int>()
        repeat(com.zirakusa.nivel.data.MaterialStore.MAX - 1) { state.build.addMaterial("M$it", "1") }
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, com.zirakusa.nivel.ui.AppActions(toast = { said += it })) } }
        compose.runOnIdle { state.openCalc(Build.find("slab")!!) }; compose.onNodeWithText("A la lista de materiales").performClick()
        compose.runOnIdle { assertEquals(listOf(R.string.build_full), said); assertEquals(com.zirakusa.nivel.data.MaterialStore.MAX - 1, state.build.materials.size); state.build.addMaterial("Último", "1"); state.page = Page.MATERIALS }
        compose.onNodeWithText("Lista llena", substring = true).assertExists()
        compose.runOnIdle { state.emt.run { dir = Emt.Dir.DOWN; length = "12"; add(); repeat(com.zirakusa.nivel.data.EmtStore.MAX) { save("T$it") }; assertEquals(null, save("Otro")) }; state.page = Page.EMT }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lista llena", substring = true)); shot("emt-full")
    }
}
