package com.zirakusa.nivel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import com.zirakusa.nivel.data.Plan
import java.io.OutputStream

/**
 * Paints a [Plan.Drawing] on an Android Canvas (the screen's preview, the PNG and the PDF share this one painter) and
 * writes the three files. Nothing is sent anywhere: the person picks where the file goes with Android's «Guardar como».
 */
object PlanExport {
    enum class Kind(val mime: String, val extension: String) {
        PNG("image/png", "png"), PDF("application/pdf", "pdf"), SVG("image/svg+xml", "svg"), DXF("application/dxf", "dxf")
    }

    fun paint(canvas: Canvas, d: Plan.Drawing, scale: Float = 1f) {
        canvas.withScale(scale, scale) { draw(this, d) }
    }

    private fun draw(canvas: Canvas, d: Plan.Drawing) {
        canvas.drawColor(Color.WHITE)
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE3E6EA.toInt(); strokeWidth = 1f }
        d.grid.forEach { canvas.drawLine(it.x1.toFloat(), it.y1.toFloat(), it.x2.toFloat(), it.y2.toFloat(), grid) }
        if (d.corners.size >= 2) {
            val path = Path().apply {
                moveTo(d.corners[0].first.toFloat(), d.corners[0].second.toFloat())
                d.corners.drop(1).forEach { lineTo(it.first.toFloat(), it.second.toFloat()) }
                close()
            }
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99DDF5A8.toInt(); style = Paint.Style.FILL })
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1D2A16.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f; strokeJoin = Paint.Join.ROUND
            })
        }
        if (d.outer.size >= 3) canvas.drawPath(Path().apply {
            moveTo(d.outer[0].first.toFloat(), d.outer[0].second.toFloat()); d.outer.drop(1).forEach { lineTo(it.first.toFloat(), it.second.toFloat()) }; close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D2A16.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f })
        val gap = Paint().apply { color = Color.WHITE; strokeWidth = 9f }
        val symbol = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.5f }
        d.marks.forEach { m ->
            canvas.drawLine(m.gap.x1.toFloat(), m.gap.y1.toFloat(), m.gap.x2.toFloat(), m.gap.y2.toFloat(), gap)
            symbol.color = if (m.kind == Plan.OpeningKind.DOOR) 0xFF8A4B12.toInt() else 0xFF1E5AA8.toInt()
            m.lines.forEach { canvas.drawLine(it.x1.toFloat(), it.y1.toFloat(), it.x2.toFloat(), it.y2.toFloat(), symbol) }
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D2A16.toInt() }
        d.corners.forEach { canvas.drawCircle(it.first.toFloat(), it.second.toFloat(), 7f, dot) }
        canvas.drawLine(d.scale.x1.toFloat(), d.scale.y1.toFloat(), d.scale.x2.toFloat(), d.scale.y2.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D2A16.toInt(); strokeWidth = 6f })
        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        d.labels.forEach {
            text.textSize = it.size.toFloat()
            text.color = if (it.muted) 0xFF6B7280.toInt() else 0xFF111827.toInt()
            text.typeface = if (it.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            text.textAlign = when (it.anchor) {
                Plan.Anchor.START -> Paint.Align.LEFT; Plan.Anchor.MIDDLE -> Paint.Align.CENTER; Plan.Anchor.END -> Paint.Align.RIGHT
            }
            canvas.drawText(it.text, it.x.toFloat(), it.y.toFloat(), text)
        }
    }

    /** [dxf] is the drawing for CAD (metres), made by the caller with [com.zirakusa.nivel.data.Dxf]; only for [Kind.DXF]. */
    fun write(kind: Kind, d: Plan.Drawing, out: OutputStream, dxf: String = "") {
        when (kind) {
            Kind.DXF -> out.write(dxf.toByteArray(Charsets.US_ASCII))
            Kind.SVG -> out.write(Plan.svg(d).toByteArray(Charsets.UTF_8))
            Kind.PNG -> {
                val bitmap = createBitmap(Plan.WIDTH.toInt(), Plan.HEIGHT.toInt())
                paint(Canvas(bitmap), d)
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
            }
            Kind.PDF -> {
                // A4 in PostScript points (595 × 842): the page is drawn at that size.
                val doc = PdfDocument()
                val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                paint(page.canvas, d, (595 / Plan.WIDTH).toFloat())
                doc.finishPage(page)
                doc.writeTo(out)
                doc.close()
            }
        }
    }
}
