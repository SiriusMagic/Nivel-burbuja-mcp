package com.zirakusa.nivel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtShape
import java.io.OutputStream

/** The bending sheet: one A4 page with both views, the straight tube with its marks, and the table to follow. */
object EmtExport {
    /** Everything written on it, already in the person's language and unit. [rows]: number, mark, angle, turn. */
    data class Sheet(val title: String, val lines: List<String>, val route: Emt.Route, val arrow: Boolean, val head: List<String>, val rows: List<List<String>>,
        val notes: List<String>, val label: (Emt.Leg) -> String, val length: (Double) -> String)

    const val WIDTH = 1000
    const val HEIGHT = 1414
    private val PAPER = EmtPaint.Ink(0xFFC9D1DA.toInt(), 0xFF3B4756.toInt(), Color.WHITE, 0xFFC2410C.toInt(), Color.WHITE, 0xFF111827.toInt(), 0xFF6B7280.toInt(), 0xFFF3F4F6.toInt(), 1.4f)

    fun paint(canvas: Canvas, s: Sheet) {
        canvas.drawColor(Color.WHITE)
        fun text(size: Float, bold: Boolean = false, c: Int = PAPER.text) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = c; if (bold) typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText(s.title, 50f, 78f, fitted(text(36f, true), s.title, 900f))
        s.lines.forEachIndexed { i, l -> canvas.drawText(l, 50f, 116f + i * 28, fitted(text(21f, i == 0, if (i == 0) PAPER.text else PAPER.muted), l, 900f)) }
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD1D5DB.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f }
        listOf(50f to EmtShape.Camera.FRONT, 510f to EmtShape.Camera.CORNER).forEach { (x, camera) ->
            canvas.drawRoundRect(x, 200f, x + 440, 580f, 14f, 14f, frame)
            canvas.withTranslation(x, 200f) { EmtPaint.route(this, 440f, 380f, s.route, camera, PAPER, arrow = s.arrow, labels = s.label) }
        }
        canvas.withTranslation(50f, 595f) { EmtPaint.strip(this, 900f, 150f, s.route, PAPER, s.arrow, s.length) }
        val room = 1380f - 790f - s.notes.size.coerceAtMost(8) * 24
        val step = (room / (s.rows.size + 1)).coerceIn(20f, 36f)
        val size = (step * 0.62f).coerceAtMost(21f)
        val columns = floatArrayOf(50f, 110f, 420f, 540f)
        s.head.forEachIndexed { c, t -> canvas.drawText(t, columns[c], 775f, text(size, true)) }
        canvas.drawLine(50f, 785f, 950f, 785f, frame)
        s.rows.forEachIndexed { r, row ->
            val y = 790f + (r + 0.75f) * step
            row.forEachIndexed { c, t -> canvas.drawText(t, columns[c], y, fitted(text(size, c <= 1), t, (columns.getOrElse(c + 1) { 950f }) - columns[c] - 8)) }
        }
        val from = 790f + s.rows.size * step + 30
        s.notes.take(8).forEachIndexed { i, n -> canvas.drawText(n, 50f, from + i * 24, fitted(text(17f, c = PAPER.muted), n, 900f)) }
    }

    /** The same text a little smaller when it does not fit in [width]. */
    private fun fitted(p: Paint, t: String, width: Float) = p.apply { val w = measureText(t); if (w > width) textSize *= width / w }

    fun png(s: Sheet, out: OutputStream) {
        val b = createBitmap(WIDTH, HEIGHT)
        paint(Canvas(b), s); b.compress(Bitmap.CompressFormat.PNG, 100, out); b.recycle()
    }
    fun pdf(s: Sheet, out: OutputStream) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val k = 595f / WIDTH
        page.canvas.withScale(k, k) { paint(this, s) }
        doc.finishPage(page); doc.writeTo(out); doc.close()
    }
}
