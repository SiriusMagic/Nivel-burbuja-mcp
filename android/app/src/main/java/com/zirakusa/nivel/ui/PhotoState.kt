package com.zirakusa.nivel.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.PhotoScale
import com.zirakusa.nivel.data.PhotoScale.Px
import com.zirakusa.nivel.data.Units

/**
 * «Anotar foto o PDF»: a picture (or a PDF page) the person picked, never copied anywhere: it stays in memory while
 * the page is open. First the scale («Escala»: two points and their real length) or the perspective («Perspectiva»:
 * the four corners of a real rectangle); then lines, angles and areas tapped on it, each with its real measure.
 */
class PhotoState {
    enum class Tool(val points: Int) { SCALE(2), PERSPECTIVE(4), LINE(2), ANGLE(3), AREA(0), ARROW(2), TEXT(1) }

    /**
     * One mark on the picture: its points (image pixels), its colour (ARGB) and stroke width (dp), and for TEXT what was
     * typed. A measure's text follows the scale ([describe]).
     */
    class Mark(val tool: Tool, val points: List<Px>, val color: Int = COLORS[0], val width: Float = 3f, val text: String = "")

    /** The trace: colour and width for the next marks, and the text a TEXT mark will carry. */
    var color by mutableIntStateOf(COLORS[0])
    var stroke by mutableFloatStateOf(3f)
    var note by mutableStateOf("")

    var picture by mutableStateOf<Bitmap?>(null)
    var pageCount by mutableIntStateOf(0)
    var page by mutableIntStateOf(0)
    var tool by mutableStateOf(Tool.SCALE)
    /** The points of the tool in use, not finished yet. */
    val pending = mutableStateListOf<Px>()
    val marks = mutableStateListOf<Mark>()
    /** Scale: its two points and the real length typed; perspective: corners and the real width and height. */
    var scalePoints by mutableStateOf<List<Px>>(emptyList())
    private var _scaleLength by mutableStateOf("")
    var scaleLength: String get() = _scaleLength; set(v) { _scaleLength = v; publish() }
    var corners by mutableStateOf<List<Px>>(emptyList())
    private var _realWidth by mutableStateOf("")
    var realWidth: String get() = _realWidth; set(v) { _realWidth = v; publish() }
    private var _realHeight by mutableStateOf("")
    var realHeight: String get() = _realHeight; set(v) { _realHeight = v; publish() }

    fun open(bitmap: Bitmap, pages: Int = 0, pageIndex: Int = 0) {
        picture = bitmap; pageCount = pages; page = pageIndex
        pending.clear(); marks.clear(); scalePoints = emptyList(); corners = emptyList()
        publish()
    }

    /** «Girar»: the page turns 90° clockwise, with its scale, perspective and marks. */
    fun rotate() {
        val b = picture ?: return
        val h = b.height
        val m = android.graphics.Matrix().apply { postRotate(90f) }
        picture = Bitmap.createBitmap(b, 0, 0, b.width, h, m, true)
        fun turn(list: List<Px>) = list.map { PhotoScale.rotate(it, h) }
        scalePoints = turn(scalePoints); corners = turn(corners)
        val old = marks.toList(); marks.clear(); old.forEach { marks.add(Mark(it.tool, turn(it.points), it.color, it.width, it.text)) }
        val p = turn(pending.toList()); pending.clear(); pending.addAll(p)
        publish()
    }

    /** What the AI may read of the open picture (level_annotation): sizes and notes, never the pixels. */
    /** The unit the notes are told in (the page sets it from Ajustes). */
    var unit = LengthUnit.M
    fun publish() {
        val b = picture ?: run { com.zirakusa.nivel.mcp.LiveReading.photo = null; return }
        com.zirakusa.nivel.mcp.LiveReading.photo = PhotoScale.Sheet(b.width, b.height, page, pageCount, mapping != null,
            marks.map { PhotoScale.Note(it.tool.name.lowercase(), describe(it, unit), it.points) }, System.currentTimeMillis())
    }

    /** How pixels become metres now: the perspective if it is complete, else the scale; null before either. */
    val mapping: PhotoScale.Mapping? get() {
        if (corners.size == 4) {
            val w = WorkshopState.number(realWidth); val h = WorkshopState.number(realHeight)
            if (w != null && h != null) PhotoScale.Perspective.of(corners, w, h)?.let { return it }
        }
        if (scalePoints.size == 2) WorkshopState.number(scaleLength)?.let { m -> PhotoScale.Scale.of(scalePoints[0], scalePoints[1], m)?.let { return it } }
        return null
    }

    /** A tap on the picture at image pixel [p]. Returns true when a measure got finished. */
    fun tap(p: Px): Boolean {
        pending.add(p)
        when (tool) {
            Tool.SCALE -> if (pending.size == 2) { scalePoints = pending.toList(); pending.clear(); publish(); return true }
            Tool.PERSPECTIVE -> if (pending.size == 4) { corners = pending.toList(); pending.clear(); publish(); return true }
            Tool.LINE, Tool.ANGLE, Tool.ARROW -> if (pending.size == tool.points) return finish()
            Tool.TEXT -> { if (note.isBlank()) { pending.clear(); return false }; return finish() }
            Tool.AREA -> Unit
        }
        return false
    }

    /** «Hecho» for an area (3 points or more). */
    fun finish(): Boolean {
        if (tool == Tool.SCALE || tool == Tool.PERSPECTIVE || (tool == Tool.AREA && pending.size < 3)) return false
        marks.add(Mark(tool, pending.toList(), color, stroke, if (tool == Tool.TEXT) note.trim().take(80) else "")); pending.clear(); publish(); return true
    }

    /** A measure's real value as text; «?» until the scale or the perspective is set (angles need neither on a flat photo). */
    fun describe(mark: Mark, unit: LengthUnit): String {
        if (mark.tool == Tool.TEXT) return mark.text
        val pts = mark.points
        val m = mapping ?: if (mark.tool == Tool.ANGLE) PhotoScale.Mapping { com.zirakusa.nivel.data.Area.Point(it.x, it.y) } else return "?"
        return when (mark.tool) {
            Tool.LINE, Tool.ARROW -> PhotoScale.length(m, pts[0], pts[1])?.let { Units.length(it, unit) }
            Tool.ANGLE -> PhotoScale.angle(m, pts[0], pts[1], pts[2])?.let { com.zirakusa.nivel.data.Format.angle(it) }
            Tool.AREA -> PhotoScale.area(m, pts).shape?.let { Units.area(it.area, unit) + " · P " + Units.length(it.perimeter, unit) }
            else -> null
        } ?: "?"
    }

    fun undo() { if (pending.isNotEmpty()) pending.removeAt(pending.lastIndex) else if (marks.isNotEmpty()) marks.removeAt(marks.lastIndex); publish() }

    companion object {
        /** The trace colours: our accent-free set (red, yellow, blue, green, white, black). */
        val COLORS = listOf(0xFFE53935.toInt(), 0xFFFFD600.toInt(), 0xFF1E88E5.toInt(), 0xFF43A047.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt())
    }
}
