package com.zirakusa.nivel.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlin.math.abs

/** Paints any calculator's [sketch] in the theme's colours; with [value], each dimension line carries its text (null = small picture, no dimensions). */
@Composable fun SketchView(sketch: Build.Sketch, modifier: Modifier, value: ((String) -> String?)? = null) {
    val ink = LevelColors.Text; val accent = LevelColors.Accent; val soft = LevelColors.Muted; val chip = LevelColors.Chip; val plate = LevelColors.Background
    Canvas(modifier) {
        val marks = if (value == null) sketch.marks.filterNot { it is Build.Dim } else sketch.marks
        val xs = mutableListOf<Double>(); val ys = mutableListOf<Double>()
        marks.forEach { m -> when (m) {
            is Build.Line -> { xs += m.x1; xs += m.x2; ys += m.y1; ys += m.y2 }
            is Build.Dim -> { xs += m.x1; xs += m.x2; ys += m.y1; ys += m.y2 }
            is Build.Poly -> m.points.forEach { xs += it.first; ys += it.second }
            is Build.Ring -> { xs += m.x - m.r; xs += m.x + m.r; ys += m.y - m.r; ys += m.y + m.r }
        } }
        if (xs.isEmpty()) return@Canvas
        val mx = if (value == null) 2.dp.toPx() else 48.dp.toPx(); val my = if (value == null) 2.dp.toPx() else 14.dp.toPx()
        val k = minOf((size.width - 2 * mx) / maxOf(xs.max() - xs.min(), 1.0), (size.height - 2 * my) / maxOf(ys.max() - ys.min(), 1.0)).toFloat()
        val dx = size.width / 2 - ((xs.min() + xs.max()) / 2).toFloat() * k; val dy = size.height / 2 - ((ys.min() + ys.max()) / 2).toFloat() * k
        fun p(x: Double, y: Double) = Offset(x.toFloat() * k + dx, y.toFloat() * k + dy)
        val w = 2.dp.toPx()
        marks.forEach { m -> when (m) {
            is Build.Line -> drawLine(if (m.soft) soft else ink, p(m.x1, m.y1), p(m.x2, m.y2), if (m.soft) w / 2 else w, StrokeCap.Round)
            is Build.Poly -> { val path = Path().apply { m.points.forEachIndexed { i, q -> p(q.first, q.second).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }; if (m.points.size > 2) close() }
                if (m.fill) drawPath(path, chip, style = Fill); drawPath(path, if (m.strong) accent else ink, style = Stroke(w)) }
            is Build.Ring -> { if (m.fill) drawCircle(chip, m.r.toFloat() * k, p(m.x, m.y)); drawCircle(if (m.strong) accent else ink, m.r.toFloat() * k, p(m.x, m.y), style = Stroke(w)) }
            is Build.Dim -> {
                val a = p(m.x1, m.y1); val b = p(m.x2, m.y2); drawLine(soft, a, b, w / 2)
                val across = abs(b.x - a.x) >= abs(b.y - a.y); val t = 4.dp.toPx()
                listOf(a, b).forEach { e -> if (across) drawLine(soft, Offset(e.x, e.y - t), Offset(e.x, e.y + t), w / 2) else drawLine(soft, Offset(e.x - t, e.y), Offset(e.x + t, e.y), w / 2) }
                val text = value?.invoke(m.key) ?: return@forEach
                drawIntoCanvas { c ->
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.toArgb(); textSize = 13.dp.toPx(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }
                    val half = paint.measureText(text) / 2 + 4.dp.toPx()
                    val x = ((a.x + b.x) / 2).coerceIn(half, maxOf(half, size.width - half)); val y = (a.y + b.y) / 2
                    drawRoundRect(plate, Offset(x - half, y - 10.dp.toPx()), Size(2 * half, 20.dp.toPx()), CornerRadius(5.dp.toPx()))
                    c.nativeCanvas.drawText(text, x, y + 4.5.dp.toPx(), paint)
                }
            }
        } }
    }
}
