package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.EmtPaint
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtShape
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.EmtState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlin.math.ceil
import kotlin.math.floor

/** «Doblado EMT»: draw the route with big arrows, see the tube, and read what to cut, mark, turn and bend. */
@Composable fun EmtScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val s = state.emt
    val route = s.route
    ToolPage(stringResource(R.string.emt_title), onBack) {
        item { SizeRow(s) }
        if (s.benderOpen) item { BenderCard(s) }
        item { if (route == null) Box16 { Hint(stringResource(R.string.emt_empty)) } else DrawingCard(s, route) }
        item { PadCard(s) }
        item { AssistCard(s) }
        if (s.steps.isNotEmpty()) item { LegsCard(s) }
        if (route != null && route.possible && route.marks.isNotEmpty()) item { MarksCard(s, route) }
        if (route != null) item { MeasuresCard(s) }
        item { EmtSaveCard(state, actions, route) }
        item { Hint(stringResource(R.string.emt_code), Modifier.padding(bottom = 24.dp)) }
    }
}

/** 1/2, 3/4 and 1 first; «Más tamaños» opens the others. */
@Composable private fun SizeRow(s: EmtState) = Box16 {
    var more by remember { mutableStateOf(!s.job.size.main) }
    val sizes = Emt.Size.entries.filter { it.main || more || it == s.job.size }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.emt_size), Modifier.weight(1f), color = LevelColors.Muted, fontSize = 14.sp)
        Text(stringResource(R.string.emt_my_bender) + if (s.own) " ✓" else "", Modifier.clickable { s.benderOpen = !s.benderOpen }.padding(8.dp), color = LevelColors.AccentText, fontSize = 14.sp)
    }
    Chips(sizes.map { it.label + "″" } + if (more) emptyList() else listOf(stringResource(R.string.emt_other_sizes)), sizes.indexOf(s.job.size)) {
        if (it < sizes.size) s.size(sizes[it]) else more = true }
}

@Composable internal fun emtInk(dp: Float) = LevelColors.let { c ->
    EmtPaint.Ink(tube = 0xFFB4BFCC.toInt(), edge = if (c.isLight) 0xFF46525F.toInt() else 0xFF05090F.toInt(), shine = 0xFFF1F5F9.toInt(), mark = c.Accent.toArgb(),
        onMark = c.OnAccent.toArgb(), text = c.Text.toArgb(), muted = c.Muted.toArgb(), plate = c.Chip.toArgb(), dp = dp) }

/** The tube live: from the front, in 3D (turned with a finger) or being bent mark by mark. */
@Composable private fun DrawingCard(s: EmtState, route: Emt.Route) = Box16 {
    val bend = s.view == EmtState.View.BEND && route.possible
    Segmented(listOf(R.string.emt_view_front, R.string.emt_view_3d, R.string.emt_view_bend).map { stringResource(it) }, s.view.ordinal, Modifier.fillMaxWidth()) {
        s.view = EmtState.View.entries[it]; s.playing = false; s.done = if (s.view == EmtState.View.BEND) 0.0 else null }
    val ink = emtInk(androidx.compose.ui.platform.LocalDensity.current.density)
    val front = s.view == EmtState.View.FRONT
    val turn = if (front) Modifier else Modifier.pointerInput(Unit) { detectDragGestures { change, d -> change.consume(); s.camera = s.camera.dragged(d.x / 3.0, d.y / 3.0) } }
    val done = if (bend) s.done ?: route.marks.size.toDouble() else null
    val unit = s.unit
    val description = stringResource(R.string.emt_title)
    Canvas(Modifier.fillMaxWidth().height(260.dp).then(turn).semantics { contentDescription = description }) {
        drawIntoCanvas { EmtPaint.route(it.nativeCanvas, size.width, size.height, route, if (front) EmtShape.Camera.FRONT else s.camera, ink, done, s.arrowMarks) { leg ->
            legArrow(leg) + Emt.text(leg.steps.sumOf { i -> s.steps[i].length }, unit) } }
    }
    if (bend) BendSteps(s, route, done ?: 0.0) else if (!front) Hint(stringResource(R.string.emt_drag_hint))
    CutLines(s, route)
}

/** In the front view a leg that comes out or goes in shows as a point: ⊙ towards the person, ⊗ into the wall. */
internal fun legArrow(leg: Emt.Leg) = when { leg.heading.z > 0.9 -> "⊙ "; leg.heading.z < -0.9 -> "⊗ "; else -> "" }

/** Straight tube → bend 1 → bend 2…: by hand or playing, with what to do at each one. */
@Composable private fun BendSteps(s: EmtState, route: Emt.Route, done: Double) {
    val n = route.marks.size
    LaunchedEffect(s.playing) {
        var last = 0L
        while (s.playing) withFrameNanos { t ->
            val at = s.done ?: 0.0
            // Each bend takes 1,6 s.
            val step = if (last == 0L) 0.0 else (t - last) / 1.6e9
            last = t
            if (at >= n) s.playing = false else s.done = minOf(n.toDouble(), at + step)
        }
    }
    val k = ceil(done - 1e-6).toInt()
    Text(if (k == 0) stringResource(R.string.emt_bend_step_0, Emt.text(route.cut, s.unit))
        else route.marks[k - 1].let { stringResource(R.string.emt_bend_step, k, n, Emt.text(if (s.arrowMarks) it.pieceMark else it.pieceStart, s.unit), turnText(it), degrees(it.angle)) },
        color = LevelColors.Text, fontSize = 15.sp, minLines = 2)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
        RoundButton(Icons.Outlined.SkipPrevious, stringResource(R.string.emt_prev)) { s.playing = false; s.done = maxOf(0.0, ceil(done - 1e-6) - 1) }
        RoundButton(if (s.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(if (s.playing) R.string.emt_pause else R.string.emt_play), on = true) {
            if (!s.playing && done >= n) s.done = 0.0; s.playing = !s.playing }
        RoundButton(Icons.Outlined.SkipNext, stringResource(R.string.emt_next)) { s.playing = false; s.done = minOf(n.toDouble(), floor(done + 1e-6) + 1) }
    }
}
