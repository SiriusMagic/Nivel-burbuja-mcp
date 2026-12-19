package com.zirakusa.nivel.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.PhotoScale.Px
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.PhotoState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Anotar foto o PDF»: a picture from the phone (or a PDF page), the scale or the perspective, then lines, angles and
 * areas with their real measure. The picture is read in memory only; «Guardar» writes a PNG or a PDF where the person
 * chooses.
 */
@Composable fun PhotoScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val p = state.photo
    val unit = state.lengthUnit
    val tools = PhotoState.Tool.entries
    val accent = LevelColors.Accent.toArgb()
    ToolPage(stringResource(R.string.photo_title), onBack) {
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.photo_pick)) { actions.pickPicture() }
            OutlinedButton(actions.pickPdf) { Text(stringResource(R.string.photo_pdf), color = LevelColors.Text) }
        } }
        val pic = p.picture
        if (pic == null) { item { Hint(stringResource(R.string.photo_hint)) }; return@ToolPage }
        if (p.pageCount > 1) item { Chips((1..p.pageCount).map { "$it" }, p.page) { actions.pdfPage(it) } }
        item { Chips(listOf(R.string.photo_scale, R.string.photo_perspective, R.string.photo_line, R.string.photo_angle, R.string.photo_area).map { stringResource(it) },
            tools.indexOf(p.tool)) { p.tool = tools[it]; p.pending.clear() } }
        item {
            when (p.tool) {
                PhotoState.Tool.SCALE -> TextInput(p.scaleLength, stringResource(R.string.photo_scale_length, unitName(LengthUnit.M)), Modifier.fillMaxWidth(), max = 12) { p.scaleLength = it }
                PhotoState.Tool.PERSPECTIVE -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextInput(p.realWidth, stringResource(R.string.photo_real_width), Modifier.weight(1f), max = 12) { p.realWidth = it }
                    TextInput(p.realHeight, stringResource(R.string.photo_real_height), Modifier.weight(1f), max = 12) { p.realHeight = it }
                }
                else -> Unit
            }
            Hint(stringResource(if (p.mapping == null) R.string.photo_need_scale else R.string.photo_tap))
        }
        item {
            val marks = p.marks.toList(); val pending = p.pending.toList()
            Canvas(Modifier.fillMaxWidth().aspectRatio(pic.width.toFloat() / pic.height).pointerInput(pic) {
                detectTapGestures { at -> val k = pic.width.toFloat() / size.width; p.tap(Px(at.x * k.toDouble(), at.y * k.toDouble())) }
            }) {
                drawImage(pic.asImageBitmap(), dstSize = IntSize(size.width.toInt(), size.height.toInt()), dstOffset = IntOffset.Zero)
                val k = size.width / pic.width
                drawIntoCanvas { c -> paintMarks(c.nativeCanvas, p, marks, pending, unit, k, density, accent) }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(p::undo) { Text(stringResource(R.string.ar_undo), color = LevelColors.Text) }
            if (p.tool == PhotoState.Tool.AREA) OutlinedButton({ p.finish() }) { Text(stringResource(R.string.ar_done), color = LevelColors.Text) }
        } }
        p.marks.forEachIndexed { i, m -> item { Text("${i + 1}. " + p.describe(m, unit), color = LevelColors.Text) } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.save_png)) {
                val out = annotated(p, unit, accent)
                actions.saveFile("foto-{date}.png", "image/png") { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            OutlinedButton({
                val out = annotated(p, unit, accent)
                actions.saveFile("foto-{date}.pdf", "application/pdf") { s -> pdf(out, s) }
            }) { Text(stringResource(R.string.save_pdf), color = LevelColors.Text) }
        } }
        item { Hint(stringResource(R.string.photo_privacy)) }
    }
}

private fun unitName(u: LengthUnit) = u.symbol

/** The marks over the picture: lines with their measure, at [k] view pixels per image pixel. */
private fun paintMarks(c: android.graphics.Canvas, p: PhotoState, marks: List<PhotoState.Mark>, pending: List<Px>, unit: LengthUnit, k: Float, scale: Float, accent: Int) {
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f * scale; style = Paint.Style.STROKE }
    val ref = Paint(line).apply { color = 0xFF1E5AA8.toInt() }
    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 14f * scale; setShadowLayer(4f * scale, 0f, 0f, 0xFF000000.toInt()) }
    fun pt(q: Px) = q.x.toFloat() * k to q.y.toFloat() * k
    fun path(points: List<Px>, closed: Boolean, paint: Paint) {
        points.zipWithNext().forEach { (a, b) -> val (ax, ay) = pt(a); val (bx, by) = pt(b); c.drawLine(ax, ay, bx, by, paint) }
        if (closed && points.size > 2) { val (ax, ay) = pt(points.last()); val (bx, by) = pt(points.first()); c.drawLine(ax, ay, bx, by, paint) }
        points.forEach { val (x, y) = pt(it); c.drawCircle(x, y, 4f * scale, dot) }
    }
    path(p.scalePoints, false, ref); path(p.corners, true, ref)
    marks.forEach { m ->
        path(m.points, m.tool == PhotoState.Tool.AREA, line)
        val cx = m.points.map { it.x }.average(); val cy = m.points.map { it.y }.average()
        val (x, y) = pt(Px(cx, cy)); c.drawText(p.describe(m, unit), x + 6 * scale, y - 6 * scale, text)
    }
    path(pending, false, line)
}

/** The picture at full size with the marks drawn on it. */
private fun annotated(p: PhotoState, unit: LengthUnit, accent: Int): Bitmap {
    val src = p.picture!!
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val scale = (src.width / 400f).coerceIn(1f, 6f)
    paintMarks(android.graphics.Canvas(out), p, p.marks.toList(), emptyList(), unit, 1f, scale, accent)
    return out
}

private fun pdf(b: Bitmap, out: java.io.OutputStream) {
    val doc = android.graphics.pdf.PdfDocument()
    try {
        val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(b.width, b.height, 1).create())
        page.canvas.drawBitmap(b, 0f, 0f, null)
        doc.finishPage(page)
        doc.writeTo(out)
    } finally { doc.close() }
}
