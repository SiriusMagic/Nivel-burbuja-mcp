package com.zirakusa.nivel.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** The marks over the picture, each in its colour and width, at [k] view pixels per image pixel. */
internal fun paintMarks(c: android.graphics.Canvas, p: PhotoState, marks: List<PhotoState.Mark>, pending: List<Px>, unit: LengthUnit, k: Float, scale: Float, accent: Int) {
    val ref = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E5AA8.toInt(); strokeWidth = 3f * scale; style = Paint.Style.STROKE }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 14f * scale; setShadowLayer(4f * scale, 0f, 0f, 0xFF000000.toInt()) }
    fun pt(q: Px) = q.x.toFloat() * k to q.y.toFloat() * k
    fun path(points: List<Px>, closed: Boolean, paint: Paint) {
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paint.color }
        points.zipWithNext().forEach { (a, b) -> val (ax, ay) = pt(a); val (bx, by) = pt(b); c.drawLine(ax, ay, bx, by, paint) }
        if (closed && points.size > 2) { val (ax, ay) = pt(points.last()); val (bx, by) = pt(points.first()); c.drawLine(ax, ay, bx, by, paint) }
        points.forEach { val (x, y) = pt(it); c.drawCircle(x, y, paint.strokeWidth * 1.4f, dot) }
    }
    path(p.scalePoints, false, ref); path(p.corners, true, ref)
    marks.forEach { m ->
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.color; strokeWidth = m.width * scale; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val label = p.describe(m, unit)
        when (m.tool) {
            PhotoState.Tool.TEXT -> { val (x, y) = pt(m.points[0]); c.drawText(label, x, y, Paint(text).apply { color = m.color; textSize = (10f + m.width * 2) * scale }) }
            PhotoState.Tool.ARROW -> {
                val (ax, ay) = pt(m.points[0]); val (bx, by) = pt(m.points[1])
                c.drawLine(ax, ay, bx, by, line)
                val ang = kotlin.math.atan2((by - ay).toDouble(), (bx - ax).toDouble()); val head = (8f + m.width * 2) * scale
                listOf(2.6, -2.6).forEach { d -> c.drawLine(bx, by, bx + head * kotlin.math.cos(ang + d).toFloat(), by + head * kotlin.math.sin(ang + d).toFloat(), line) }
                if (label != "?") c.drawText(label, (ax + bx) / 2 + 6 * scale, (ay + by) / 2 - 6 * scale, text)
            }
            else -> {
                path(m.points, m.tool == PhotoState.Tool.AREA, line)
                val cx = m.points.map { it.x }.average(); val cy = m.points.map { it.y }.average()
                val (x, y) = pt(Px(cx, cy)); c.drawText(label, x + 6 * scale, y - 6 * scale, text)
            }
        }
    }
    path(pending, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f * scale; style = Paint.Style.STROKE })
}

/** Colour and width of the trace for the next marks. */
@Composable internal fun TraceOptions(p: PhotoState) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
    PhotoState.COLORS.forEach { col ->
        androidx.compose.foundation.layout.Box(Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(col))
            .border(if (p.color == col) 3.dp else 1.dp, if (p.color == col) LevelColors.Accent else LevelColors.Lines, androidx.compose.foundation.shape.CircleShape)
            .clickable(onClickLabel = stringResource(R.string.photo_color)) { p.color = col })
    }
    listOf(2f, 3f, 5f, 8f).forEach { w ->
        Text("${w.toInt()}", Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(if (p.stroke == w) LevelColors.Accent else LevelColors.Chip)
            .clickable(onClickLabel = stringResource(R.string.photo_width)) { p.stroke = w }.padding(horizontal = 10.dp, vertical = 4.dp),
            color = if (p.stroke == w) LevelColors.OnAccent else LevelColors.Text)
    }
}

/** The picture at full size with the marks drawn on it. */
internal fun annotated(p: PhotoState, unit: LengthUnit, accent: Int): Bitmap {
    val src = p.picture!!
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val scale = (src.width / 400f).coerceIn(1f, 6f)
    paintMarks(android.graphics.Canvas(out), p, p.marks.toList(), emptyList(), unit, 1f, scale, accent)
    return out
}

internal fun pdf(b: Bitmap, out: java.io.OutputStream) {
    val doc = android.graphics.pdf.PdfDocument()
    try {
        val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(b.width, b.height, 1).create())
        page.canvas.drawBitmap(b, 0f, 0f, null)
        doc.finishPage(page)
        doc.writeTo(out)
    } finally { doc.close() }
}
