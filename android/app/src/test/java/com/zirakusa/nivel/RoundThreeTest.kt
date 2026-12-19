package com.zirakusa.nivel

import android.graphics.Bitmap
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.CaptureStore
import com.zirakusa.nivel.data.FormReport
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.PhotoScale.Px
import com.zirakusa.nivel.mcp.LiveReading
import com.zirakusa.nivel.ui.PhotoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Third round of 1.0.0: annotation marks and rotation, selections in Capturas, 1/64 rounding, the report's layout. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoundThreeTest {
    private fun photo() = PhotoState().apply { open(Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)) }

    @Test fun textArrowColourAndWidth() {
        val p = photo()
        p.tool = PhotoState.Tool.TEXT
        assertFalse(p.tap(Px(10.0, 10.0)))                 // no text typed: nothing placed
        assertTrue(p.marks.isEmpty() && p.pending.isEmpty())
        p.note = "  Ventana  "; p.color = PhotoState.COLORS[2]; p.stroke = 5f
        assertTrue(p.tap(Px(10.0, 20.0)))
        val text = p.marks.single()
        assertEquals("Ventana", text.text); assertEquals(PhotoState.COLORS[2], text.color); assertEquals(5f, text.width)
        assertEquals("Ventana", p.describe(text, LengthUnit.M))

        p.tool = PhotoState.Tool.ARROW; p.color = PhotoState.COLORS[0]; p.stroke = 2f
        assertFalse(p.tap(Px(0.0, 0.0))); assertTrue(p.tap(Px(100.0, 0.0)))
        val arrow = p.marks.last()
        assertEquals(PhotoState.Tool.ARROW, arrow.tool); assertEquals(2f, arrow.width); assertEquals(PhotoState.COLORS[0], arrow.color)
        assertEquals("?", p.describe(arrow, LengthUnit.M))  // no scale yet
        p.tool = PhotoState.Tool.SCALE; p.tap(Px(0.0, 100.0)); p.tap(Px(200.0, 100.0)); p.scaleLength = "2"
        assertEquals("1,00 m", p.describe(arrow, LengthUnit.M))
        // What the AI may read.
        val sheet = LiveReading.photo!!
        assertEquals(listOf("text", "arrow"), sheet.notes.map { it.kind }); assertTrue(sheet.scaled)
        p.undo(); assertEquals(1, p.marks.size); assertEquals(1, LiveReading.photo!!.notes.size)
    }

    @Test fun rotateTurnsThePictureScaleAndMarks() {
        val p = photo()
        p.tool = PhotoState.Tool.SCALE; p.tap(Px(0.0, 0.0)); p.tap(Px(100.0, 0.0)); p.scaleLength = "1"
        p.tool = PhotoState.Tool.LINE; p.tap(Px(0.0, 50.0)); p.tap(Px(0.0, 250.0))
        p.tool = PhotoState.Tool.PERSPECTIVE; p.tap(Px(10.0, 10.0))      // pending corner turns too
        val before = p.describe(p.marks.single(), LengthUnit.M)
        p.rotate()
        assertEquals(300, p.picture!!.width); assertEquals(400, p.picture!!.height)
        assertEquals(listOf(Px(300.0, 0.0), Px(300.0, 100.0)), p.scalePoints)
        assertEquals(listOf(Px(250.0, 0.0), Px(50.0, 0.0)), p.marks.single().points)
        assertEquals(listOf(Px(290.0, 10.0)), p.pending.toList())
        assertEquals("2,00 m", before); assertEquals(before, p.describe(p.marks.single(), LengthUnit.M))   // same measure after turning
        assertEquals(300, LiveReading.photo!!.width)
        repeat(3) { p.rotate() }
        assertEquals(listOf(Px(0.0, 50.0), Px(0.0, 250.0)), p.marks.single().points)                   // four turns: back home
    }

    @Test fun selectAllAndGalleryForTheChosen() {
        val store = CaptureStore(MapValues())
        val folder = store.addFolder("Cocina", 1).id
        val a = store.addPhoto("a.png", emptyList(), 2, folder).id
        store.addPhoto("b.png", emptyList(), 3, folder)
        val c = store.addPhoto("c.png", emptyList(), 4).id
        val gone = store.addPhoto("d.png", emptyList(), 5, folder).id
        store.trash(gone, 6)
        assertEquals(setOf(folder, c), store.allShown(null))
        assertEquals(setOf(c), store.allShown(null, "medición 3"))
        // A chosen folder brings its pictures (not the ones in the bin); a picture chosen twice counts once.
        assertEquals(listOf("a.png", "b.png", "c.png"), store.photosIn(listOf(folder, a, c)))
        assertTrue(store.photosIn(emptyList()).isEmpty())
    }

    @Test fun roundingToSixtyFourthsOfAnInch() {
        // 0,123 m = 4,842519… in: 4 54/64 = 4 27/32 is the nearest 64th (4,84375).
        assertEquals("4 27/32 in", Calc.rounded(Calc.evaluate("0.123 m"), LengthUnit.IN, Calc.Rounding(denominator = 64)))
        // 1,01 in → 1 1/64 (1,015625 is nearer than 1).
        assertEquals("1 1/64 in", Calc.rounded(Calc.evaluate("1.01 in"), LengthUnit.IN, Calc.Rounding(denominator = 64)))
        assertEquals("-2 1/64", Calc.rounded(Calc.evaluate("-2.012"), LengthUnit.M, Calc.Rounding(denominator = 64)))
    }

    @Test fun reportLayout() {
        val measure: (String, FormReport.Style) -> Float = { t, _ -> t.length * 6f }   // 6 points a letter
        val form = Forms.Form(1, "Ventanas", listOf(
            Forms.Field("ancho", "Ancho", Forms.Type.MEASURE, LengthUnit.CM, target = 1.0, tolerance = 0.01),
            Forms.Field("nota", "Nota muy larga para una columna estrecha que no cabe nunca entera en la mitad de una hoja", Forms.Type.TEXT)),
            List(30) { mapOf("ancho" to if (it == 0) "120" else "100", "nota" to "ok") }, 1, cover = "Obra de la calle Mayor", conclusion = "")
        val pages = FormReport.pages(form, LengthUnit.M, measure)
        assertEquals(3, pages.size)                                          // cover + 28 rows + 2 rows, no conclusion page
        assertTrue(pages[0].items.any { it.style == FormReport.Style.BODY && it.text == "Obra de la calle Mayor" })
        val table = pages[1].items
        val header = table.filter { it.style == FormReport.Style.HEADER }
        assertEquals(listOf(FormReport.MARGIN, FormReport.MARGIN + (FormReport.WIDTH - 2 * FormReport.MARGIN) / 2), header.map { it.x })
        assertTrue(header[1].text.length * 6f <= (FormReport.WIDTH - 2 * FormReport.MARGIN) / 2 - 4)   // cut to its column
        assertEquals(1, table.count { it.style == FormReport.Style.WARN })    // 120 cm is out of 1 m ± 1 cm
        assertEquals(28 * 2, table.count { it.style == FormReport.Style.CELL || it.style == FormReport.Style.WARN })
        assertEquals(2 * 2, pages[2].items.count { it.style == FormReport.Style.CELL })
        assertEquals("Herramientas · 3/3", pages[2].items.last().text)
        assertTrue(pages.all { p -> p.items.all { it.y <= FormReport.HEIGHT && it.x >= FormReport.MARGIN } })
        // Wrapping keeps every word and each line fits.
        val lines = FormReport.wrap("uno dos tres cuatro cinco seis", 60f, measure)
        assertEquals("uno dos tres cuatro cinco seis", lines.joinToString(" ")); assertTrue(lines.all { it.length * 6f <= 60f })
        assertNull(LiveReading.photo?.takeIf { false })
    }
}
