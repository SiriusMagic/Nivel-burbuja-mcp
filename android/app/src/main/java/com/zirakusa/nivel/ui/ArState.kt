package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.mcp.LiveReading

/**
 * «Metro AR» (experimental, with Google's ARCore): what the cross points at in space, how far it is from the phone,
 * and a tape from a marked point. Any surface works (a wall, the ceiling, a roof), not only the floor. The ARCore side
 * ([com.zirakusa.nivel.ArMetro]) feeds [onFrame]; the page only paints this.
 */
class ArState {
    enum class Status { STARTING, UNSUPPORTED, NEEDS_INSTALL, LOOK_AROUND, READY, NO_SURFACE, FAILED }

    var status by mutableStateOf(Status.STARTING)
    /** Whether the phone gives ARCore depth (any surface); without it only flat surfaces it found count. */
    var depth by mutableStateOf(false)
    /** The point under the cross and its distance from the camera; null when nothing is found there. */
    var aimed by mutableStateOf<Tape.Point3?>(null); private set
    var distance by mutableStateOf<Double?>(null); private set
    /** The point marked with «Marcar», where the tape starts. */
    var marked by mutableStateOf<Tape.Point3?>(null); private set

    /** One frame: tracking or not, and what the cross hits (point and distance). */
    fun onFrame(tracking: Boolean, hit: Tape.Point3?, metres: Double?) {
        if (!tracking) { status = Status.LOOK_AROUND; aimed = null; distance = null; LiveReading.ar = null; return }
        if (hit == null || metres == null || !Tape.believable(metres)) { status = Status.NO_SURFACE; aimed = null; distance = null; LiveReading.ar = null; return }
        status = Status.READY; aimed = hit; distance = metres
        LiveReading.ar = Tape.Live(metres, span, depth, System.currentTimeMillis())
    }

    /** The page closed: the MCP tool stops answering with an old reading. */
    fun stop() { LiveReading.ar = null; aimed = null; distance = null; status = Status.STARTING }

    /** From the marked point to the one under the cross. */
    val span: Tape.Span? get() = marked?.let { m -> aimed?.let { Tape.span(m, it) } }

    fun mark(): Boolean { marked = aimed ?: return false; return true }
    fun clearMark() { marked = null }

    /** «＋ Punto»: the aimed point on the floor plan of Área por puntos. */
    fun addPoint(area: AreaState): Int? = aimed?.let { area.addPlan(Tape.onPlan(it)) }
    /** «＋ Lado»: the tape's straight length as the next side. */
    fun addSide(area: AreaState): Int? = span?.let { area.addSide(it.straight) }
}
