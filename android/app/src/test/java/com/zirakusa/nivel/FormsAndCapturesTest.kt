package com.zirakusa.nivel

import com.zirakusa.nivel.data.CaptureStore
import com.zirakusa.nivel.data.FormStore
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.Forms.Field
import com.zirakusa.nivel.data.Forms.Type
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** «Formularios» (fields, formulas, tolerance, CSV, kept on the phone) and «Capturas» (folders, search, order, bin). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FormsAndCapturesTest {
    private val form = Forms.Form(1, "Ventanas", listOf(
        Field("ancho", "Ancho", Type.MEASURE, LengthUnit.CM, target = 1.2, tolerance = 0.005),
        Field("alto", "Alto", Type.MEASURE, LengthUnit.CM),
        Field("superficie", "Superficie", Type.FORMULA, formula = "ancho * alto"),
        Field("hojas", "Hojas", Type.NUMBER),
        Field("cristal", "Cristal", Type.YESNO),
        Field("tipo", "Tipo", Type.CHOICE, options = listOf("Corredera", "Abatible")),
        Field("nota", "Nota", Type.TEXT),
    ), listOf(mapOf("ancho" to "120", "alto" to "150", "hojas" to "2", "cristal" to "1", "tipo" to "Corredera", "nota" to "=cmd"),
        mapOf("ancho" to "4' ", "alto" to "1,1 m")), 5)

    private fun cell(row: Int, id: String, unit: LengthUnit = LengthUnit.M) = Forms.cell(form, form.rows[row], form.fields.first { it.id == id }, unit)

    @Test fun formulasAndTolerances() {
        assertEquals("120,0 cm", cell(0, "ancho").text); assertFalse(cell(0, "ancho").outOfTolerance)
        assertEquals("1,80 m²", cell(0, "superficie").text)
        assertEquals("2790,01 in²", cell(0, "superficie", LengthUnit.IN).text)
        assertEquals("sí", cell(0, "cristal").text)
        // Second row: 4 feet is 121,9 cm, more than 5 mm off 1,20 m.
        assertTrue(cell(1, "ancho").outOfTolerance)
        assertEquals(1.2192 * 1.1, cell(1, "superficie").quantity!!.value, 1e-9)
        val bad = form.copy(rows = listOf(mapOf("ancho" to "ancho de puerta")))
        assertNotNull(Forms.cell(bad, bad.rows[0], bad.fields[0], LengthUnit.M).problem)
        assertNotNull(Forms.cell(bad, bad.rows[0], bad.fields[2], LengthUnit.M).problem)   // a field it uses is broken
        val loop = form.copy(fields = form.fields + Field("x", "X", Type.FORMULA, formula = "y + 1") + Field("y", "Y", Type.FORMULA, formula = "x + 1"))
        assertTrue(Forms.cell(loop, loop.rows[0], loop.fields.first { it.id == "x" }, LengthUnit.M).problem!!.endsWith("refers to itself."))
        assertEquals(listOf("Z" to "Unknown: nada"), Forms.problems(form.copy(fields = listOf(Field("z", "Z", Type.FORMULA, formula = "nada * 2")))))
        assertEquals("ancho_total", Forms.slug("Ancho total", emptySet()))
        assertEquals("ano_2", Forms.slug("Año", setOf("ano")))
        assertEquals("pi_1", Forms.slug("PI", emptySet()))
        assertEquals("c_2_hojas", Forms.slug("2 hojas", emptySet()))
    }

    @Test fun csvAndStore() {
        val csv = Forms.csv(form, LengthUnit.M).lines()
        assertEquals("Ancho;Alto;Superficie;Hojas;Cristal;Tipo;Nota", csv[0])
        assertEquals("120,0 cm;150,0 cm;1,80 m²;2;sí;Corredera;'=cmd", csv[1])
        val store = FormStore(MapValues())
        store.save(form); store.save(form.copy(id = 2, name = "Puertas", updated = 9))
        assertEquals(listOf(2L, 1L), store.list().map { it.id })
        assertEquals(form, store.get(1))
        assertEquals(3L, store.nextId())
        store.delete(2); assertEquals(1, store.list().size)
    }

    @Test fun captureLibrary() {
        val store = CaptureStore(MapValues())
        val day = CaptureStore.DAY
        val a = store.addPhoto("a.png", listOf("2,35 m"), at = 1 * day)
        val folder = store.addFolder("Cocina", at = 2 * day)
        val b = store.addPhoto("b.png", listOf("S = 12,00 m²"), at = 3 * day, title = "Encimera")
        assertEquals("Medición 1", a.title)
        assertTrue(store.move(b.id, folder.id, 4 * day))
        assertFalse(store.move(folder.id, folder.id, 4 * day))                       // never inside itself
        assertEquals(listOf(folder.id, a.id), store.list(null).map { it.id })         // folders first
        assertEquals(listOf(b.id), store.list(folder.id).map { it.id })
        assertEquals(listOf(b.id), store.list(null, "12,00").map { it.id })          // search reaches the measures
        assertEquals(listOf(b.id), store.list(null, "enci").map { it.id })
        store.rename(a.id, "Pasillo", 5 * day)
        assertEquals(listOf(folder.id, a.id), store.list(null, order = CaptureStore.Order.NAME_ZA).map { it.id })
        assertEquals("Pasillo", store.all().first { it.id == a.id }.title)
        // The bin: the folder takes its photo with it; restoring brings both back.
        store.trash(folder.id, 10 * day)
        assertEquals(listOf(a.id), store.list(null).map { it.id }); assertEquals(listOf(folder.id), store.bin().map { it.id })
        assertEquals(25, store.daysLeft(store.bin()[0], 15 * day))
        store.restore(folder.id); assertEquals(listOf(b.id), store.list(folder.id).map { it.id })
        store.trash(a.id, 10 * day)
        assertEquals(emptyList<String>(), store.purge(39 * day))
        assertEquals(listOf("a.png"), store.purge(40 * day))                         // 30 days later: gone for good
        assertNull(store.all().firstOrNull { it.id == a.id })
        assertEquals(listOf("b.png"), store.erase(folder.id))
        store.order = CaptureStore.Order.OLDEST; assertEquals(CaptureStore.Order.OLDEST, store.order)
    }
}
