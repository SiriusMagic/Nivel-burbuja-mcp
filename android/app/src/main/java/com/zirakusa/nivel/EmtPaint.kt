package com.zirakusa.nivel

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtShape
import com.zirakusa.nivel.data.Vec
import kotlin.math.abs
import kotlin.math.hypot

/** Paints an EMT route with plain lines on an Android Canvas: the screen, the image and the PDF share it. */
object EmtPaint {
    /** Colours for the screen's theme or for white paper; [dp] is a pixel's worth of dp there. */
    data class Ink(val tube: Int, val edge: Int, val shine: Int, val mark: Int, val onMark: Int, val text: Int, val muted: Int, val plate: Int, val dp: Float)

    private fun paint(c: Int, w: Float = 0f, cap: Paint.Cap = Paint.Cap.ROUND) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = c; strokeCap = cap
        if (w > 0) { style = Paint.Style.STROKE; strokeWidth = w }
    }

    /**
     * The tube with [done] bends made (null = all) seen by [camera] in [w] × [h]; [labels] gives each leg's length (only on
     * the finished tube). «A» is the end the marks are measured from. [arrow]: marks at the bender's arrow or the bend's start.
     */
    fun route(canvas: Canvas, w: Float, h: Float, route: Emt.Route, camera: EmtShape.Camera, ink: Ink, done: Double? = null, arrow: Boolean = true, labels: (Emt.Leg) -> String = { "" }) {
        val shape = EmtShape.bent(route, done ?: route.marks.size.toDouble(), 5.0)
        val fit = EmtShape.fit(shape.map { it.at }, camera, w.toDouble(), h.toDouble(), 46.0 * ink.dp)
        fun x(p: Vec) = fit.x(p).toFloat()
        fun y(p: Vec) = fit.y(p).toFloat()
        val wide = (route.bender.od * fit.scale).toFloat().coerceIn(7f * ink.dp, 26f * ink.dp)
        // Short pieces, far ones first, so the near part covers the far one where they cross.
        val pieces = shape.zipWithNext().flatMap { (a, b) ->
            val n = maxOf(1, ((b.s - a.s) / 3).toInt())
            (0 until n).map { i -> Triple(a.at + (b.at - a.at) * (i / n.toDouble()), a.at + (b.at - a.at) * ((i + 1) / n.toDouble()), n > 1) }
        }.sortedBy { (a, b) -> camera.see(a).z + camera.see(b).z }
        val edge = paint(ink.edge, wide + 3 * ink.dp, Paint.Cap.BUTT); val body = paint(ink.tube, wide); val flat = paint(ink.tube, wide, Paint.Cap.BUTT); val shine = paint(ink.shine, wide * 0.22f)
        pieces.forEach { (a, b, straight) ->
            val dx = x(b) - x(a); val dy = y(b) - y(a); val l = hypot(dx, dy)
            canvas.drawLine(x(a), y(a), x(b), y(b), edge)
            // Straight pieces have flat ends (a hair longer, so no gap shows); the curve's are round to close its corners.
            if (straight && l > 0.5f) { val ex = dx / l * 0.6f; val ey = dy / l * 0.6f; canvas.drawLine(x(a) - ex, y(a) - ey, x(b) + ex, y(b) + ey, flat) }
            else canvas.drawLine(x(a), y(a), x(b), y(b), body)
            if (l > 0.5f) { val ox = -abs(dy) / l * wide * 0.2f; val oy = -abs(dx) / l * wide * 0.2f; canvas.drawLine(x(a) + ox, y(a) + oy, x(b) + ox, y(b) + oy, shine) }
        }
        if (route.possible) route.marks.forEachIndexed { i, m ->
            val at = if (arrow) m.mark else m.start
            val p = EmtShape.along(shape, at); val q = EmtShape.along(shape, minOf(at + 0.5, route.cut))
            val dx = x(q) - x(p); val dy = y(q) - y(p); val l = hypot(dx, dy)
            if (l > 0.3f) { val nx = -dy / l * wide * 0.8f; val ny = dx / l * wide * 0.8f; canvas.drawLine(x(p) - nx, y(p) - ny, x(p) + nx, y(p) + ny, paint(ink.mark, 3 * ink.dp)) }
            val c = EmtShape.along(shape, m.centre)
            badge(canvas, x(c), y(c), "${i + 1}", if (done == null || done > i) ink.mark else ink.plate, if (done == null || done > i) ink.onMark else ink.text, ink)
        }
        val placed = mutableListOf<RectF>()
        if (done == null) route.legs.forEach { leg ->
            val text = labels(leg)
            if (text.isEmpty()) return@forEach
            val a = leg.from; val b = leg.to; val mx = (x(a) + x(b)) / 2; val my = (y(a) + y(b)) / 2
            val dx = x(b) - x(a); val dy = y(b) - y(a); val l = hypot(dx, dy)
            val off = wide / 2 + 15 * ink.dp
            val across = abs(dx) >= abs(dy)
            // A leg that comes straight at the person has no length on screen: its label goes above the point. Where another
            // label already is, it tries the other side and then further out.
            val side = off * 0.8f
            val spots = if (l < 12 * ink.dp) listOf(side to -off, -side to -off, side to off, -side to off, 0f to -2.6f * off)
                else if (across) listOf(0f to -off, 0f to off, 0f to -2.2f * off, 0f to 2.2f * off) else listOf(side to 0f, -side to 0f, side to off, -side to -off, 2.4f * side to 0f)
            val boxes = spots.map { (ox, oy) -> box(mx + ox, my + oy, text, ink, if (ox > 0) 1 else if (ox < 0) -1 else 0, w) }
            val chosen = boxes.firstOrNull { b -> placed.none { RectF.intersects(it, b) } } ?: boxes.first()
            placed += chosen; plate(canvas, chosen, text, ink)
        }
        val a = shape.first().at; val next = EmtShape.along(shape, 1.0)
        val dx = x(a) - x(next); val dy = y(a) - y(next); val l = hypot(dx, dy).coerceAtLeast(0.01f)
        badge(canvas, (x(a) + dx / l * 18 * ink.dp).coerceIn(12 * ink.dp, w - 12 * ink.dp), (y(a) + dy / l * 18 * ink.dp).coerceIn(12 * ink.dp, h - 12 * ink.dp), "A", ink.text, ink.plate, ink)
    }

    private fun badge(canvas: Canvas, x: Float, y: Float, text: String, back: Int, ink: Int, i: Ink) {
        canvas.drawCircle(x, y, 10 * i.dp, paint(back))
        canvas.drawText(text, x, y + 4.5f * i.dp, paint(ink).apply { textSize = 13 * i.dp; textAlign = Paint.Align.CENTER; isFakeBoldText = true })
    }
    private fun lettering(i: Ink) = paint(i.text).apply { textSize = 13 * i.dp; isFakeBoldText = true }
    /** Where a label goes: from [x] to the right ([side] 1), to the left (−1) or centred, inside the picture. */
    private fun box(x: Float, y: Float, text: String, i: Ink, side: Int, w: Float): RectF {
        val wide = lettering(i).measureText(text) + 8 * i.dp
        val left = (when (side) { 1 -> x; -1 -> x - wide; else -> x - wide / 2 }).coerceIn(0f, maxOf(0f, w - wide))
        return RectF(left, y - 10 * i.dp, left + wide, y + 8 * i.dp)
    }
    private fun plate(canvas: Canvas, r: RectF, text: String, i: Ink) {
        canvas.drawRoundRect(r, 5 * i.dp, 5 * i.dp, paint(i.plate))
        canvas.drawText(text, r.left + 4 * i.dp, r.bottom - 4 * i.dp, lettering(i))
    }

    /** The straight tube with its marks to scale (labels on alternate sides, so close marks can be read) and its couplings. */
    fun strip(canvas: Canvas, w: Float, h: Float, route: Emt.Route, ink: Ink, arrow: Boolean, text: (Double) -> String) {
        val x0 = 24 * ink.dp; val k = (w - 2 * x0) / route.cut.toFloat(); val mid = h / 2; val t = 12 * ink.dp
        canvas.drawLine(x0, mid, w - x0, mid, paint(ink.edge, t + 3 * ink.dp, Paint.Cap.BUTT)); canvas.drawLine(x0, mid, w - x0, mid, paint(ink.tube, t, Paint.Cap.BUTT))
        canvas.drawText("A", x0 / 2, mid + 5 * ink.dp, paint(ink.text).apply { textSize = 14 * ink.dp; textAlign = Paint.Align.CENTER; isFakeBoldText = true })
        route.couplings.forEach { c -> canvas.drawLine(x0 + c.toFloat() * k, mid - t, x0 + c.toFloat() * k, mid + t, paint(ink.muted, 6 * ink.dp, Paint.Cap.BUTT)) }
        val label = paint(ink.text).apply { textSize = 12 * ink.dp; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val rowEnd = FloatArray(4) { -1f }
        route.marks.forEach { m ->
            val x = x0 + (if (arrow) m.mark else m.start).toFloat() * k
            canvas.drawRect(x0 + m.start.toFloat() * k, mid - t / 2, x0 + m.end.toFloat() * k, mid + t / 2, paint(ink.mark).apply { alpha = 90 })
            val s = "${m.number} · " + text(if (arrow) m.mark else m.start)
            val wide = label.measureText(s); val cx = x.coerceIn(wide / 2 + 2 * ink.dp, w - wide / 2 - 2 * ink.dp)
            // Rows: near above, near below, far above, far below; the first where it does not touch the last label.
            val row = (0..3).firstOrNull { rowEnd[it] < cx - wide / 2 - 4 * ink.dp } ?: 3
            rowEnd[row] = cx + wide / 2
            val up = row % 2 == 0; val far = if (row >= 2) 16 * ink.dp else 0f
            val end = if (up) mid - t - 4 * ink.dp - far else mid + t + 4 * ink.dp + far
            canvas.drawLine(x, if (up) mid + t / 2 else mid - t / 2, x, end, paint(ink.mark, 2.5f * ink.dp))
            canvas.drawText(s, cx, if (up) end - 4 * ink.dp else end + 13 * ink.dp, label)
        }
    }
}
