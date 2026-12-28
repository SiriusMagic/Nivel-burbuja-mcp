package com.zirakusa.nivel

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.FormStore
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.MeasurementStore
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.SavedPlanStore
import com.zirakusa.nivel.data.SavedPlans
import com.zirakusa.nivel.data.Tilt
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.LevelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Measurements, forms and plans at their limit: a new one is refused aloud, and what 1.0.0 kept loads whole and stays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
class FullListsTest {
    @get:Rule val compose = createComposeRule()

    /** Full lists written out as 1.0.0 stores them, newest first. */
    private fun old() = MapValues().apply {
        put("measurements", (MeasurementStore.MAX downTo 1).joinToString(",", "[", "]") { """{"id":$it,"mode":"level","x":1.5,"y":-0.5,"at":$it}""" })
        put("forms", (FormStore.MAX downTo 1).joinToString(",", "[", "]") {
            """{"id":$it,"name":"F$it","updated":$it,"fields":[{"id":"ancho","label":"Ancho","type":"measure","unit":"cm","options":[],"formula":"","note":""}],"cover":"","conclusion":"","rows":[{"ancho":"$it"}]}""" })
        put("saved_plans", (SavedPlans.MAX downTo 1).joinToString(",", "[", "]") {
            """{"id":$it,"name":"Plan $it","kind":"boards","updated":$it,"stock":"2440","kerf":"3","width":"","height":"","rotate":true,"horizontal":true,"corner":"","spring":"","rows":[{"length":"900","width":"","quantity":"$it","label":""}]}""" })
    }

    @Test fun savedPlansFromBeforeKeepTheirDirection() {
        fun way(json: String) = SavedPlans.parse(org.json.JSONObject("""{"id":1,"name":"a","kind":"sheets"$json}"""))!!.inputs.way
        assertEquals(Cuts.Way.DOWN, way(""","horizontal":false""")); assertEquals(Cuts.Way.ACROSS, way(""","horizontal":true"""))
        Cuts.Way.entries.forEach { w -> val e = SavedPlans.Entry(1, "a", SavedPlans.Kind.SHEETS, SavedPlans.Inputs(way = w), 0); assertEquals(w, SavedPlans.parse(SavedPlans.json(e))!!.inputs.way) }
    }

    @Test fun fullListsFromTheLastVersionLoadAndStay() {
        val kv = old(); val measures = MeasurementStore(kv); val forms = FormStore(kv); val plans = SavedPlanStore(kv)
        val m = measures.list(); val f = forms.list(); val p = plans.list()
        assertEquals(MeasurementStore.MAX, m.size); assertEquals(FormStore.MAX, f.size); assertEquals(SavedPlans.MAX, p.size)
        assertEquals("1", f.last().rows[0]["ancho"]); assertEquals("1", p.last().inputs.rows[0].quantity)
        // Refused, and everything exactly as it was.
        assertNull(measures.add(Mode.LEVEL, Tilt(9.0, 9.0), 9_999)); assertFalse(forms.save(f[0].copy(id = forms.nextId(), updated = 9_999)))
        assertNull(plans.save("Otro", SavedPlans.Kind.BOARDS, p[0].inputs, 9_999)); assertNull(plans.save("", SavedPlans.Kind.MITER, p[0].inputs, 9_999))
        assertEquals(m, measures.list()); assertEquals(f, forms.list()); assertEquals(p, plans.list())
        // What is there can still be changed: the oldest of each.
        assertTrue(forms.save(f.last().copy(name = "Cocina", updated = 9_999))); assertEquals("Cocina", forms.list().first().name); assertEquals(FormStore.MAX, forms.list().size)
        assertEquals(1L, plans.save("plan 1", SavedPlans.Kind.BOARDS, p[0].inputs, 9_999)); assertEquals(SavedPlans.MAX, plans.list().size)
        // With one gone there is room again.
        measures.delete(1); forms.delete(2); plans.delete(2)
        assertNotNull(measures.add(Mode.LEVEL, Tilt(9.0, 9.0), 9_999)); assertTrue(forms.save(f[0].copy(id = forms.nextId())))
        assertNotNull(plans.save("", SavedPlans.Kind.MITER, p[0].inputs, 10_000)); assertEquals("Plan 2", plans.list().first().name)
    }

    /** Without a name a plan takes a free one and never replaces another. */
    @Test fun unnamedPlansNeverReplaceAnother() {
        val s = SavedPlanStore(MapValues()); val i = SavedPlans.Inputs(corner = "90")
        val first = s.save("", SavedPlans.Kind.MITER, i, 1)!!; s.save("", SavedPlans.Kind.MITER, i.copy(corner = "120"), 2); s.delete(first)
        s.save("", SavedPlans.Kind.MITER, i, 3); s.save(" ", SavedPlans.Kind.MITER, i, 4)
        assertEquals(listOf("Plan 3", "Plan 1", "Plan 2"), s.list().map { it.name }); assertEquals("120", s.list().last().inputs.corner)
    }

    @Test fun thePagesSayIt() {
        val said = mutableListOf<Int>(); val state = LevelState(old(), now = { 1_763_600_000_000 }, smoothing = 1.0)
        compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state, AppActions(toast = { said += it })) } }
        compose.runOnIdle { state.tab = Tab.LEVEL; state.onGravity(0.5, 0.0, 9.8) }
        compose.onNodeWithContentDescription("Guardar medición").performClick()
        compose.runOnIdle { assertEquals(listOf(R.string.measurements_full), said); assertEquals(MeasurementStore.MAX, state.measurements.size)
            state.area.room(listOf(com.zirakusa.nivel.data.Area.Point(0.0, 0.0), com.zirakusa.nivel.data.Area.Point(4.0, 0.0), com.zirakusa.nivel.data.Area.Point(4.0, 3.0)), null); state.page = Page.AREA }
        compose.onNodeWithContentDescription("Guardar medición").performClick()
        compose.runOnIdle { assertEquals(List(2) { R.string.measurements_full }, said); state.page = Page.MEASUREMENTS }
        compose.onNodeWithText("Lista llena (máximo: 500)", substring = true).assertExists()
        compose.runOnIdle { state.page = Page.FORMS }
        compose.onNodeWithText("Lista llena (máximo: 100)", substring = true).assertExists()
        compose.runOnIdle { assertNull(state.newForm("Otro")); assertNull(state.formOpen); assertEquals(FormStore.MAX, state.formList.size); state.page = Page.MITER }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lista llena (máximo: 100)", substring = true))
        compose.runOnIdle { assertFalse(state.savePlan("Otro", SavedPlans.Kind.MITER)); assertEquals(SavedPlans.MAX, state.planList.size) }
    }
}
