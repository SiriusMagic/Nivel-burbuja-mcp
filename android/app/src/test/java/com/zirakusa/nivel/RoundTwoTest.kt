package com.zirakusa.nivel

import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.CaptureStore
import com.zirakusa.nivel.data.FormStore
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.Forms.Field
import com.zirakusa.nivel.data.Forms.Type
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.PhotoScale
import com.zirakusa.nivel.data.SavedPlanStore
import com.zirakusa.nivel.data.SavedPlans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The second round of 1.0.0: rounding, form conversions, locks, copy and paste, the report's pages, kept plans, rotation, capture views. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoundTwoTest {
    @Test fun calculatorRounding() {
        val q = Calc.evaluate("7.4 in")
        assertEquals("7 3/8 in", Calc.rounded(q, LengthUnit.IN, Calc.Rounding(denominator = 8)))
        assertEquals("7 13/32 in", Calc.rounded(q, LengthUnit.IN, Calc.Rounding(denominator = 32)))
        assertEquals("7 1/2 in", Calc.rounded(q, LengthUnit.IN, Calc.Rounding(denominator = 2)))
        assertEquals("18,796 cm", Calc.rounded(q, LengthUnit.CM, Calc.Rounding(decimals = 3)))
        assertEquals("19 cm", Calc.rounded(q, LengthUnit.CM, Calc.Rounding(decimals = 0)))
        assertEquals("3 1/4", Calc.rounded(Calc.evaluate("13 / 4"), LengthUnit.M, Calc.Rounding(denominator = 64)))
        assertEquals("12,00 m²", Calc.rounded(Calc.evaluate("3 m * 4 m"), LengthUnit.M, Calc.Rounding(denominator = 8)))   // no fraction for areas
        assertTrue(runCatching { Calc.Rounding(denominator = 3) }.isFailure)
        assertTrue(runCatching { Calc.Rounding(decimals = 7) }.isFailure)
    }

    private val form = Forms.Form(1, "Ventanas", listOf(
        Field("ancho", "Ancho", Type.MEASURE, LengthUnit.CM),
        Field("ref", "Referencia", Type.TEXT, locked = true),
        Field("ancho_ft", "Ancho en pies", Type.CONVERSION, LengthUnit.FT, formula = "ancho")),
        listOf(mapOf("ancho" to "91,44", "ref" to "V1"), mapOf("ancho" to "120", "ref" to "V2")), 5)

    @Test fun conversionLockCopyAndPaste() {
        assertEquals("3,00 ft", Forms.cell(form, form.rows[0], form.fields[2], LengthUnit.M).text)
        val noSource = form.copy(fields = form.fields.map { if (it.id == "ancho_ft") it.copy(formula = "") else it })
        assertEquals("Choose the field to convert.", Forms.cell(noSource, form.rows[0], noSource.fields[2], LengthUnit.M).problem)
        assertEquals(listOf("Ancho en pies" to "Unknown: nada"), Forms.problems(form.copy(fields = form.fields.map { if (it.id == "ancho_ft") it.copy(formula = "nada") else it })))

        val dup = Forms.duplicateRow(form, 0)
        assertEquals(3, dup.rows.size); assertEquals(dup.rows[0], dup.rows[1])
        // Pasting keeps the locked field's own value.
        val pasted = Forms.pasteRow(form, 1, form.rows[0] + ("otro" to "x"))
        assertEquals(mapOf("ancho" to "91,44", "ref" to "V2"), pasted.rows[1])
        assertEquals(form, Forms.pasteRow(form, 9, form.rows[0]))

        val twin = Forms.duplicateField(form, form.fields[1])
        assertEquals(listOf("ancho", "ref", "referencia_2", "ancho_ft"), twin.fields.map { it.id })
        assertFalse(twin.fields[2].locked); assertEquals("V1", twin.rows[0]["referencia_2"])
        val other = Forms.pasteField(form, form.fields[0])
        assertEquals("ancho_2", other.fields.last().id)
    }

    @Test fun reportPagesAndJsonKeepEverything() {
        val big = form.copy(rows = List(60) { mapOf("ancho" to "$it") }, cover = "Obra", conclusion = "Fin")
        val pages = Forms.reportPages(big, 28)
        assertEquals(listOf(Forms.Page.Cover, Forms.Page.Table(0, 28), Forms.Page.Table(28, 56), Forms.Page.Table(56, 60), Forms.Page.Conclusion), pages)
        assertEquals(listOf(Forms.Page.Table(0, 0)), Forms.reportPages(form.copy(rows = emptyList()), 28))
        val store = FormStore(MapValues())
        store.save(big)
        val back = store.get(1)!!
        assertEquals("Obra", back.cover); assertEquals("Fin", back.conclusion)
        assertTrue(back.fields[1].locked); assertEquals(Type.CONVERSION, back.fields[2].type); assertEquals(LengthUnit.FT, back.fields[2].unit)
    }

    @Test fun plansKeptWithAName() {
        val store = SavedPlanStore(MapValues())
        val boards = SavedPlans.Inputs(stock = "2440", kerf = "3", rows = listOf(SavedPlans.Row("900", quantity = "5", label = "Zócalo")))
        val id = store.save("Cocina", SavedPlans.Kind.BOARDS, boards, 10)
        assertEquals(id, store.save("cocina", SavedPlans.Kind.BOARDS, boards.copy(kerf = "4"), 20))   // same name replaces
        store.save("Cocina", SavedPlans.Kind.MITER, SavedPlans.Inputs(corner = "90", spring = "45"), 30)
        assertEquals(2, store.list().size)
        val kept = store.list().first { it.kind == SavedPlans.Kind.BOARDS }
        assertEquals("4", kept.inputs.kerf); assertEquals("Zócalo", kept.inputs.rows[0].label)
        assertEquals(3, SavedPlans.boards(kept.inputs)!!.boards.size)
        val m = store.list().first { it.kind == SavedPlans.Kind.MITER }
        assertEquals(45.0, SavedPlans.miter(m.inputs)!!.sawMiter, 1e-9)
        assertEquals(35.26, SavedPlans.crown(m.inputs)!!.miter, 0.01)
        val sheet = SavedPlans.sheets(SavedPlans.Inputs(width = "2440", height = "1220", kerf = "3", rows = listOf(SavedPlans.Row("600", "400", "8"))))!!
        assertEquals(1, sheet.sheets.size)
        assertNull(SavedPlans.boards(SavedPlans.Inputs(stock = "", rows = boards.rows)))
        store.delete(id!!); assertEquals(1, store.list().size)
        assertEquals("Plan 1", store.list().let { store.save("  ", SavedPlans.Kind.SHEETS, SavedPlans.Inputs(), 40); store.list().first().name })
    }

    @Test fun rotatingAPageAndCaptureViews() {
        // A 400 × 300 picture turned clockwise is 300 × 400: the top-left corner goes to the top-right.
        assertEquals(PhotoScale.Px(300.0, 0.0), PhotoScale.rotate(PhotoScale.Px(0.0, 0.0), 300))
        assertEquals(PhotoScale.Px(290.0, 50.0), PhotoScale.rotate(PhotoScale.Px(50.0, 10.0), 300))

        val kv = MapValues()
        val store = CaptureStore(kv)
        assertTrue(store.grid)
        store.grid = false
        assertFalse(CaptureStore(kv).grid)
        val folder = store.addFolder("Cocina", 1).id
        val a = store.addPhoto("a.png", emptyList(), 2).id; val b = store.addPhoto("b.png", emptyList(), 3).id
        assertEquals(2, store.moveAll(listOf(a, b, folder), folder, 4) )      // the folder cannot go inside itself
        assertEquals(setOf(a, b), store.list(folder).map { it.id }.toSet())
        store.trashAll(listOf(a, b), 5)
        assertTrue(store.list(folder).isEmpty()); assertEquals(2, store.bin().size)
    }
}
