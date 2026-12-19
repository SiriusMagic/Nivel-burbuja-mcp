package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.ArDrawing
import com.zirakusa.nivel.data.ArEnvironment
import com.zirakusa.nivel.data.ArEnvironment.Problem
import com.zirakusa.nivel.data.ArLive
import com.zirakusa.nivel.data.Figure
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Shapes
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.mcp.LiveReading

/**
 * «Metro AR» (beta, with Google's ARCore): what the cross points at in space and how far it is, and the shapes being
 * measured with the nine tools (line, height, angle, distance, polyline, rectangle, circle, area, volume). The ARCore
 * side ([com.zirakusa.nivel.ArMetroView]) feeds [onFrame] and [onCamera]; the page only paints this and calls [add],
 * [undo], [finish] and the drag functions.
 */
class ArState {
    enum class Status { STARTING, UNSUPPORTED, NEEDS_INSTALL, LOOK_AROUND, DARK, FAST, FEATURELESS, READY, NO_SURFACE, FAILED }

    var status by mutableStateOf(Status.STARTING)
    /** Whether the phone gives ARCore depth (any surface); without it only flat surfaces it found count. */
    var depth by mutableStateOf(false)
    /** The point under the cross and its distance from the camera; null when nothing is found there. */
    var aimed by mutableStateOf<Tape.Point3?>(null); private set
    var distance by mutableStateOf<Double?>(null); private set
    /** The surface's facing under the cross (for circles and flat shapes). */
    var normal by mutableStateOf<Tape.Point3?>(null); private set
    /** The point marked with «Marcar», where the tape starts (also the first point of a line). */
    var marked by mutableStateOf<Tape.Point3?>(null); private set

    /** Where the phone is and where it looks (ARCore's camera pose), and how the world lands on the screen. */
    var camera by mutableStateOf<Tape.Point3?>(null); private set
    var forward by mutableStateOf<Tape.Point3?>(null); private set
    var viewProj by mutableStateOf<FloatArray?>(null); private set
    var screen by mutableStateOf(0 to 0); private set

    /** The tool in use, and the shapes measured (the last one may be in progress). */
    var mode by mutableStateOf(Shapes.Kind.LINE)
    val figures = mutableStateListOf<Figure>()
    /** Bumped whenever a figure changes inside (figures are plain objects), so the page repaints. */
    var revision by mutableIntStateOf(0); private set
    /** Linterna (ARCore's own torch mode while the camera is in its hands). */
    var torch by mutableStateOf(false)
    /** «Cómo medir» is open. */
    var help by mutableStateOf(false)
    /** «Captura» asked: the drawing thread reads the picture on its next frame. */
    @Volatile var captureAsked = false
    /** A finished point being dragged: which figure and point, and where the finger is (pixels). */
    var dragging: Pair<Int, Int>? = null; private set
    @Volatile var dragAt: Pair<Float, Float>? = null

    /** One frame: tracking or not ([failure] says why not), and what the cross hits (point, distance, surface normal). */
    fun onFrame(tracking: Boolean, hit: Tape.Point3?, metres: Double?, surfaceNormal: Tape.Point3? = null, failure: Status? = null,
        light: Double? = null, at: Long = System.currentTimeMillis()) {
        val found = tracking && hit != null && metres != null && Tape.believable(metres)
        val why = when (failure) { Status.DARK -> Problem.DARK; Status.FAST -> Problem.FAST; Status.FEATURELESS -> Problem.FEATURELESS; else -> null }
        val angle = forward?.let { f -> surfaceNormal?.let { ArEnvironment.grazing(f, it) } }
        advice = watch.onFrame(ArEnvironment.Frame(at, tracking, found, metres, angle, why, light, camera))
        if (!tracking) { status = failure ?: Status.LOOK_AROUND; aimed = null; distance = null; publish(); return }
        if (hit == null || metres == null || !Tape.believable(metres)) { status = Status.NO_SURFACE; aimed = null; distance = null; publish(); return }
        status = Status.READY; aimed = hit; distance = metres; normal = surfaceNormal
        publish()
    }

    /** The camera this frame: its position, the direction it looks, projection × view and the screen size. */
    fun onCamera(position: Tape.Point3, looking: Tape.Point3, matrix: FloatArray, width: Int, height: Int) {
        camera = position; forward = looking; viewProj = matrix; screen = width to height
        val f = current?.takeIf { it.raising && it.kind == Shapes.Kind.VOLUME }
        raised = f?.let { raise.update(Shapes.heightFrom(it.points.first(), position, looking), ArEnvironment.pitch(looking)) }
    }

    /** The advice about the surroundings to show now (too dark, too close, too flat…), or null. */
    var advice by mutableStateOf<Problem?>(null); private set
    private val watch = ArEnvironment.Watch()
    /** A volume's height while it is raised, held when the phone points almost straight up (see [ArEnvironment.RaiseLimit]). */
    var raised by mutableStateOf<ArEnvironment.RaiseLimit.Reading?>(null); private set
    private val raise = ArEnvironment.RaiseLimit()

    private fun publish() {
        val now = System.currentTimeMillis()
        LiveReading.ar = distance?.let { Tape.Live(it, span, depth, now) }
        LiveReading.shapes = ArLive(figures.toList(), aimed, camera, liveHeight, now, advice, raised?.shown == false)
    }

    /** The page closed: the MCP tools stop answering with an old reading. */
    fun stop() { LiveReading.ar = null; LiveReading.shapes = null; aimed = null; distance = null; status = Status.STARTING }

    /** From the marked point to the one under the cross. */
    val span: Tape.Span? get() = marked?.let { m -> aimed?.let { Tape.span(m, it) } }

    fun mark(): Boolean { marked = aimed ?: return false; return true }
    fun clearMark() { marked = null }

    /** «＋ Punto»: the aimed point on the floor plan of Área por puntos. */
    fun addPoint(area: AreaState): Int? = aimed?.let { area.addPlan(Tape.onPlan(it)) }
    /** «＋ Lado»: the tape's straight length as the next side. */
    fun addSide(area: AreaState): Int? = span?.let { area.addSide(it.straight) }

    /** The shape in progress, if the last one is not finished. */
    val current: Figure? get() = figures.lastOrNull()?.takeIf { !it.done }

    /** How high the phone points over the base of a height or volume being raised. */
    val liveHeight: Double? get() {
        val f = current?.takeIf { it.raising } ?: return null
        if (f.kind == Shapes.Kind.VOLUME) return raised?.height
        val c = camera ?: return null; val d = forward ?: return null
        return Shapes.heightFrom(f.points.first(), c, d)
    }

    /** Another tool: a shape left half done with the old one goes away. */
    fun select(kind: Shapes.Kind) {
        current?.let { if (it.kind != kind) figures.removeAt(figures.lastIndex) }
        mode = kind; raise.reset(); raised = null; revision++
    }

    /** «＋»: the point under the cross goes into the shape in progress (a new one if none). False when nothing is aimed. */
    fun add(): Boolean {
        val open = current
        val p = aimed ?: if (open?.raising == true) open.points.first() else return false
        val f = open ?: Figure(mode, normal = normal).also { figures.add(it) }
        f.add(p, liveHeight, distance ?: 1.0)
        if (f.kind == Shapes.Kind.LINE && f.points.size == 1) marked = p
        if (f.done) { raise.reset(); raised = null }
        revision++; publish(); return true
    }

    fun finish() { current?.finish(); revision++; publish() }

    /** «Deshacer»: one step back in the last shape (reopening it if finished); an empty shape goes away. */
    fun undo(): Boolean {
        val f = figures.lastOrNull() ?: return false
        if (!f.undo()) figures.removeAt(figures.lastIndex)
        raise.reset(); raised = null
        revision++; publish(); return true
    }

    fun clear() { figures.clear(); marked = null; raise.reset(); raised = null; revision++; publish() }

    /** The «×» on a shape's label: that shape goes. */
    fun remove(index: Int): Boolean {
        if (index !in figures.indices) return false
        if (index == figures.lastIndex && current != null) { raise.reset(); raised = null }
        figures.removeAt(index); release(); revision++; publish(); return true
    }

    /** The finger went down on a finished point at [x], [y]: it is dragged until [release]. */
    fun startDrag(figure: Int, point: Int, x: Float, y: Float) { dragging = figure to point; dragAt = x to y }
    fun moveDrag(x: Float, y: Float) { if (dragging != null) dragAt = x to y }
    fun release() { dragging = null; dragAt = null }
    /** ARCore found the surface under the dragged finger. */
    fun dragged(to: Tape.Point3) {
        val (fi, pi) = dragging ?: return
        figures.getOrNull(fi)?.move(pi, to); revision++; publish()
    }

    /** What to paint over the camera now ([dots] off for the photo). Empty until ARCore gives the camera. */
    fun drawing(unit: LengthUnit, dots: Boolean = true): List<ArDrawing.Item> {
        val m = viewProj ?: return emptyList()
        val (w, h) = screen
        if (w == 0 || h == 0) return emptyList()
        val shownHeight = if (current?.kind == Shapes.Kind.VOLUME && raised?.shown == false) null else liveHeight
        return ArDrawing.items(figures, aimed, camera, shownHeight, unit, dots) { ArDrawing.project(m, it, w, h) }
    }

    /** Each shape's main text (kept with a capture, and searchable). */
    fun summaries(unit: LengthUnit): List<String> = figures.map { f ->
        ArDrawing.summary(f, f.measures(aimed, camera, liveHeight), unit).replace('\n', ' ')
    }.filter { it.isNotBlank() }
}
