package com.zirakusa.nivel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.zirakusa.nivel.data.ArDrawing
import java.io.File

/**
 * Paints Metro AR's measures ([ArDrawing] items) on an Android Canvas: the page over the camera and «Captura» on the
 * photo use this one painter, so the picture shows what the screen did. [scale] is the screen density.
 */
object ArPaint {
    fun paint(canvas: Canvas, items: List<ArDrawing.Item>, scale: Float, accent: Int) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f * scale; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val dash = Paint(line).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f * scale, 7f * scale), 0f) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; alpha = 60; style = Paint.Style.FILL }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
        val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3000000.toInt() }
        items.forEach { item ->
            when (item) {
                is ArDrawing.Outline -> {
                    val path = Path().apply { item.points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
                    if (item.fill) canvas.drawPath(path, fill)
                    canvas.drawPath(path, line)
                }
                is ArDrawing.Line -> canvas.drawLine(item.a.x, item.a.y, item.b.x, item.b.y, if (item.live) dash else line)
                is ArDrawing.Dot -> { canvas.drawCircle(item.at.x, item.at.y, 7f * scale, dot); canvas.drawCircle(item.at.x, item.at.y, 4f * scale, Paint(fill).apply { alpha = 255 }) }
                is ArDrawing.Label -> {
                    text.textSize = (if (item.big) 16f else 12f) * scale
                    text.isFakeBoldText = item.big
                    val lines = item.text.split('\n')
                    val h = text.textSize * 1.25f
                    val w = lines.maxOf { text.measureText(it) } + 16f * scale
                    val top = item.at.y - h * lines.size / 2 - 4f * scale
                    canvas.drawRoundRect(RectF(item.at.x - w / 2, top, item.at.x + w / 2, top + h * lines.size + 8f * scale), 10f * scale, 10f * scale, pill)
                    lines.forEachIndexed { i, l -> canvas.drawText(l, item.at.x, top + 4f * scale + h * (i + 1) - text.descent(), text) }
                    if (item.figure >= 0) {
                        val x = ArDrawing.closeAt(item, scale)
                        canvas.drawCircle(x.x, x.y, 11f * scale, pill)
                        val k = 4.5f * scale
                        val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f * scale; strokeCap = Paint.Cap.ROUND }
                        canvas.drawLine(x.x - k, x.y - k, x.x + k, x.y + k, cross); canvas.drawLine(x.x - k, x.y + k, x.x + k, x.y - k, cross)
                    }
                }
            }
        }
    }

    /** The camera's [photo] with the measures drawn on it (a new picture; the photo is recycled). */
    fun compose(photo: Bitmap, items: List<ArDrawing.Item>, scale: Float, accent: Int): Bitmap {
        val out = photo.copy(Bitmap.Config.ARGB_8888, true)
        photo.recycle()
        paint(Canvas(out), items, scale, accent)
        return out
    }
}

/** «Capturas»' pictures: PNG files in the app's own storage (never in the gallery unless the person saves one there). */
object CaptureFiles {
    fun dir(context: Context) = File(context.filesDir, "captures").apply { mkdirs() }
    fun file(context: Context, name: String) = File(dir(context), name).takeIf { it.parentFile == dir(context) && name.matches(Regex("[a-z0-9-]+\\.png")) }

    fun save(context: Context, bitmap: Bitmap): String? = runCatching {
        val name = java.util.UUID.randomUUID().toString() + ".png"
        File(dir(context), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        name
    }.getOrNull()

    fun delete(context: Context, names: List<String>) = names.forEach { n -> file(context, n)?.delete() }

    /** A small copy for the grid ([size] pixels on its long side), or null when the file is gone. */
    fun thumbnail(context: Context, name: String, size: Int): Bitmap? {
        val f = file(context, name)?.takeIf { it.exists() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
