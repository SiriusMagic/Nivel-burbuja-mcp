package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.zirakusa.nivel.ui.Tool
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Each tool's own little picture for the «Herramientas» grid, drawn here with lines and circles (no photos, no icon
 * sets): a bubble tube, a plumb bob, a tape, a box… On a 1 × 1 square, scaled to the card.
 */
@Composable fun ToolGlyph(tool: Tool, modifier: Modifier = Modifier) {
    val ink = LevelColors.Text; val accent = LevelColors.Accent; val soft = LevelColors.Chip
    Canvas(modifier) {
        val u = size.minDimension
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val w = Stroke(u * 0.06f, cap = StrokeCap.Round)
        val thin = Stroke(u * 0.035f, cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = ink, s: Stroke = w) = drawLine(c, p(x1, y1), p(x2, y2), s.width, cap = StrokeCap.Round)
        fun dot(x: Float, y: Float, c: Color = accent, r: Float = 0.07f) = drawCircle(c, r * u, p(x, y))
        fun ring(x: Float, y: Float, r: Float, c: Color = ink, s: Stroke = w) = drawCircle(c, r * u, p(x, y), style = s)
        fun box(x: Float, y: Float, bw: Float, bh: Float, c: Color = ink, fill: Boolean = false) =
            drawRoundRect(c, p(x, y), Size(bw * u, bh * u), CornerRadius(0.06f * u), style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else w)
        fun poly(vararg xy: Float, c: Color = ink, close: Boolean = true, fill: Boolean = false) = drawPath(Path().apply {
            moveTo(xy[0] * u, xy[1] * u); var i = 2; while (i < xy.size) { lineTo(xy[i] * u, xy[i + 1] * u); i += 2 }; if (close) close()
        }, c, style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else w)
        when (tool) {
            Tool.LEVEL -> { box(0.08f, 0.36f, 0.84f, 0.28f); box(0.36f, 0.41f, 0.28f, 0.18f, soft, fill = true); dot(0.5f, 0.5f) }
            Tool.PLUMB -> { line(0.5f, 0.08f, 0.5f, 0.6f, s = thin); poly(0.38f, 0.6f, 0.62f, 0.6f, 0.5f, 0.92f, c = accent, fill = true) }
            Tool.INCLINE -> { line(0.1f, 0.82f, 0.9f, 0.82f); line(0.1f, 0.82f, 0.85f, 0.35f, accent); arc(this, p(0.1f, 0.82f), 0.42f * u, -32f, 32f, ink, thin) }
            Tool.HORIZON -> { box(0.1f, 0.2f, 0.8f, 0.6f); line(0.1f, 0.56f, 0.9f, 0.44f, accent); line(0.5f, 0.38f, 0.5f, 0.62f, ink, thin) }
            Tool.RULER -> { box(0.08f, 0.32f, 0.84f, 0.36f); for (i in 0..6) line(0.16f + i * 0.113f, 0.32f, 0.16f + i * 0.113f, if (i % 2 == 0) 0.5f else 0.42f, ink, thin) }
            Tool.METRO -> { line(0.15f, 0.25f, 0.15f, 0.85f); line(0.15f, 0.25f, 0.85f, 0.85f, accent, thin); line(0.15f, 0.85f, 0.85f, 0.85f); dot(0.85f, 0.85f) }
            Tool.AREA -> { poly(0.12f, 0.2f, 0.62f, 0.2f, 0.62f, 0.5f, 0.88f, 0.5f, 0.88f, 0.84f, 0.12f, 0.84f, c = soft, fill = true)
                poly(0.12f, 0.2f, 0.62f, 0.2f, 0.62f, 0.5f, 0.88f, 0.5f, 0.88f, 0.84f, 0.12f, 0.84f); dot(0.12f, 0.2f); dot(0.88f, 0.84f) }
            Tool.PLAN -> { box(0.12f, 0.16f, 0.76f, 0.68f); line(0.12f, 0.5f, 0.45f, 0.5f, ink, thin); line(0.6f, 0.16f, 0.6f, 0.5f, ink, thin)
                arc(this, p(0.6f, 0.84f), 0.22f * u, 180f, 90f, accent, thin) }
            Tool.AR_LINE -> { line(0.15f, 0.75f, 0.85f, 0.3f, accent); dot(0.15f, 0.75f, ink); dot(0.85f, 0.3f, ink) }
            Tool.AR_HEIGHT -> { line(0.5f, 0.12f, 0.5f, 0.88f, accent); line(0.35f, 0.12f, 0.65f, 0.12f); line(0.3f, 0.88f, 0.7f, 0.88f) }
            Tool.AR_ANGLE -> { line(0.2f, 0.8f, 0.85f, 0.8f); line(0.2f, 0.8f, 0.7f, 0.2f); arc(this, p(0.2f, 0.8f), 0.3f * u, -50f, 50f, accent, thin) }
            Tool.AR_DISTANCE -> { ring(0.25f, 0.5f, 0.12f); line(0.4f, 0.5f, 0.85f, 0.5f, accent, thin); line(0.85f, 0.25f, 0.85f, 0.75f) }
            Tool.AR_POLYLINE -> { poly(0.1f, 0.75f, 0.35f, 0.3f, 0.6f, 0.65f, 0.9f, 0.25f, c = accent, close = false); listOf(0.1f to 0.75f, 0.35f to 0.3f, 0.6f to 0.65f, 0.9f to 0.25f).forEach { dot(it.first, it.second, ink, 0.05f) } }
            Tool.AR_RECTANGLE -> { box(0.15f, 0.25f, 0.7f, 0.5f, soft, fill = true); box(0.15f, 0.25f, 0.7f, 0.5f, accent) }
            Tool.AR_CIRCLE -> { drawCircle(soft, 0.36f * u, p(0.5f, 0.5f)); ring(0.5f, 0.5f, 0.36f, accent); line(0.5f, 0.5f, 0.86f, 0.5f, ink, thin); dot(0.5f, 0.5f, ink, 0.05f) }
            Tool.AR_AREA -> { poly(0.15f, 0.7f, 0.3f, 0.2f, 0.8f, 0.3f, 0.85f, 0.8f, c = soft, fill = true); poly(0.15f, 0.7f, 0.3f, 0.2f, 0.8f, 0.3f, 0.85f, 0.8f, c = accent) }
            Tool.AR_VOLUME -> { poly(0.15f, 0.4f, 0.55f, 0.4f, 0.55f, 0.85f, 0.15f, 0.85f); poly(0.15f, 0.4f, 0.35f, 0.18f, 0.8f, 0.18f, 0.55f, 0.4f, c = accent)
                poly(0.55f, 0.85f, 0.8f, 0.62f, 0.8f, 0.18f, c = accent, close = false) }
            Tool.EMT -> { line(0.1f, 0.82f, 0.4f, 0.82f); arc(this, p(0.4f, 0.57f), 0.25f * u, 0f, 90f, accent, w); line(0.65f, 0.57f, 0.65f, 0.15f)
                line(0.24f, 0.74f, 0.24f, 0.9f, accent, thin); poly(0.78f, 0.3f, 0.86f, 0.18f, 0.94f, 0.3f, close = false); line(0.86f, 0.2f, 0.86f, 0.5f, ink, thin) }
            Tool.ROOM -> { poly(0.12f, 0.2f, 0.88f, 0.2f, 0.88f, 0.82f, 0.5f, 0.82f, 0.5f, 0.55f, 0.12f, 0.55f); line(0.24f, 0.36f, 0.6f, 0.36f, accent, thin); poly(0.52f, 0.29f, 0.62f, 0.36f, 0.52f, 0.43f, c = accent, close = false) }
            Tool.MATERIALS -> { for (i in 0..2) { box(0.12f, 0.16f + i * 0.26f, 0.16f, 0.16f); line(0.4f, 0.24f + i * 0.26f, 0.88f, 0.24f + i * 0.26f) }; poly(0.15f, 0.23f, 0.2f, 0.29f, 0.32f, 0.12f, c = accent, close = false) }
            Tool.PROJECTS -> { poly(0.1f, 0.82f, 0.1f, 0.22f, 0.4f, 0.22f, 0.48f, 0.34f, 0.9f, 0.34f, 0.9f, 0.82f); line(0.28f, 0.52f, 0.72f, 0.52f, accent, thin); line(0.28f, 0.66f, 0.58f, 0.66f, accent, thin) }
            Tool.CALC -> { box(0.2f, 0.1f, 0.6f, 0.8f); box(0.3f, 0.2f, 0.4f, 0.15f, soft, fill = true)
                for (r in 0..1) for (c in 0..2) dot(0.33f + c * 0.17f, 0.52f + r * 0.2f, if (r == 1 && c == 2) accent else ink, 0.045f) }
            Tool.CONVERT -> { line(0.15f, 0.35f, 0.8f, 0.35f); poly(0.7f, 0.25f, 0.85f, 0.35f, 0.7f, 0.45f, close = false); line(0.85f, 0.65f, 0.2f, 0.65f, accent)
                poly(0.3f, 0.55f, 0.15f, 0.65f, 0.3f, 0.75f, c = accent, close = false) }
            Tool.BOARDS -> { box(0.08f, 0.25f, 0.84f, 0.16f); box(0.08f, 0.55f, 0.5f, 0.16f, accent); box(0.62f, 0.55f, 0.3f, 0.16f, soft, fill = true) }
            Tool.SHEETS -> { box(0.12f, 0.15f, 0.76f, 0.7f); box(0.12f, 0.15f, 0.4f, 0.35f, accent); box(0.52f, 0.15f, 0.36f, 0.35f, soft, fill = true); line(0.12f, 0.5f, 0.88f, 0.5f, ink, thin) }
            Tool.MITER -> { poly(0.1f, 0.85f, 0.1f, 0.15f, 0.35f, 0.4f, 0.35f, 0.85f); poly(0.1f, 0.85f, 0.9f, 0.85f, 0.65f, 0.6f, 0.35f, 0.6f, c = accent) }
            Tool.PHOTO -> { box(0.1f, 0.2f, 0.8f, 0.6f); poly(0.15f, 0.75f, 0.4f, 0.45f, 0.6f, 0.65f, 0.72f, 0.52f, 0.85f, 0.75f, c = soft, fill = true)
                line(0.2f, 0.32f, 0.6f, 0.32f, accent, thin); dot(0.2f, 0.32f, accent, 0.04f); dot(0.6f, 0.32f, accent, 0.04f) }
            Tool.SONAR -> { dot(0.18f, 0.5f, ink, 0.08f); for (i in 1..3) arc(this, p(0.18f, 0.5f), i * 0.21f * u, -42f, 84f, if (i == 3) accent else ink, if (i == 3) w else thin); line(0.92f, 0.2f, 0.92f, 0.8f) }
            Tool.QUAKE -> { line(0.08f, 0.84f, 0.92f, 0.84f, ink, thin); poly(0.08f, 0.48f, 0.28f, 0.48f, 0.38f, 0.2f, 0.5f, 0.74f, 0.6f, 0.34f, 0.68f, 0.48f, 0.92f, 0.48f, c = accent, close = false) }
            Tool.MOTOR -> { box(0.14f, 0.3f, 0.52f, 0.42f); line(0.66f, 0.51f, 0.88f, 0.51f, accent); line(0.24f, 0.72f, 0.24f, 0.84f); line(0.56f, 0.72f, 0.56f, 0.84f); for (i in 0..2) line(0.27f + i * 0.13f, 0.4f, 0.27f + i * 0.13f, 0.62f, accent, thin) }
            Tool.AIR -> { for (i in 0..2) { val x = 0.28f + i * 0.22f; arc(this, p(x, 0.62f), 0.1f * u, 90f, 180f, accent, w); arc(this, p(x, 0.42f), 0.1f * u, -90f, 180f, accent, w); }; line(0.12f, 0.88f, 0.88f, 0.88f) }
            Tool.SCOPE -> { box(0.08f, 0.18f, 0.84f, 0.64f); arc(this, p(0.35f, 0.5f), 0.15f * u, 180f, 180f, accent, w); arc(this, p(0.65f, 0.5f), 0.15f * u, 0f, 180f, accent, w) }
            Tool.MOTION -> { arc(this, p(0.5f, 0.86f), 0.4f * u, 190f, 160f, soft, w); dot(0.13f, 0.74f, ink, 0.05f); dot(0.3f, 0.51f, ink, 0.05f); dot(0.52f, 0.46f, ink, 0.06f); dot(0.8f, 0.6f, accent, 0.1f) }
            Tool.FORMS -> { box(0.18f, 0.1f, 0.64f, 0.8f); for (i in 0..3) { line(0.3f, 0.28f + i * 0.16f, 0.48f, 0.28f + i * 0.16f, ink, thin); line(0.56f, 0.28f + i * 0.16f, 0.7f, 0.28f + i * 0.16f, accent, thin) } }
            Tool.CAPTURES -> { box(0.1f, 0.25f, 0.8f, 0.55f); ring(0.5f, 0.52f, 0.15f, accent); box(0.32f, 0.16f, 0.2f, 0.1f, ink, fill = true) }
            Tool.MEASUREMENTS -> { for (i in 0..2) { dot(0.2f, 0.25f + i * 0.25f, accent, 0.05f); line(0.33f, 0.25f + i * 0.25f, 0.85f, 0.25f + i * 0.25f) } }
        }
    }
}

/** An arc round [centre] of [radius] pixels from [start] sweeping [sweep] degrees (0 = right, clockwise). */
private fun arc(scope: DrawScope, centre: Offset, radius: Float, start: Float, sweep: Float, color: Color, stroke: Stroke) = with(scope) {
    val pts = (0..16).map { i -> val a = Math.toRadians((start + sweep * i / 16).toDouble()); Offset(centre.x + radius * cos(a).toFloat(), centre.y + radius * sin(a).toFloat()) }
    pts.zipWithNext { a, b -> drawLine(color, a, b, stroke.width, cap = StrokeCap.Round) }
    Unit
}

