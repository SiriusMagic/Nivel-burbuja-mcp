package com.zirakusa.nivel.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Lab
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.MotionResult
import com.zirakusa.nivel.lab.MotionDesk
import com.zirakusa.nivel.lab.MotionKind
import com.zirakusa.nivel.lab.MotionVideo
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max

/** The marks on the first frame, in its pixels: the thing to follow and the two ends of something of a known [reference] (metres). */
data class MotionForm(val thing: Offset? = null, val from: Offset? = null, val to: Offset? = null, val active: Int = 0, val box: Float = 48f,
    val reference: String = "1", val kind: MotionKind = MotionKind.FALL, val length: String = "") {
    val marks get() = listOf(thing, from, to)
    /** Puts the active mark at [at] and goes on to the next one that is missing. */
    fun mark(at: Offset, next: Boolean): MotionForm {
        val f = when (active) { 0 -> copy(thing = at); 1 -> copy(from = at); else -> copy(to = at) }
        return if (!next) f else f.copy(active = f.marks.indexOfFirst { it == null }.takeIf { it >= 0 } ?: active)
    }
    /** Metres per pixel; null while something is missing. */
    val scale: Double? get() { val a = from; val b = to; val m = Lab.positive(reference); return if (thing == null || a == null || b == null || m == null) null else Lab.scale(m, (b.x - a.x).toDouble(), (b.y - a.y).toDouble()) }
    companion object {
        /** The sample video's marks: its ball, and a ruler of 640 pixels that is 1 m. */
        val SAMPLE = MotionForm(Offset(129f, 605.5f), Offset(320f, 690f), Offset(960f, 690f))
    }
}

/** «Movimiento en video»: marks something in a video, follows it and gives its acceleration, speed and, for a pendulum, its period. */
@Composable fun MotionScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val desk = remember { MotionDesk(context) }
    var video by remember { mutableStateOf<MotionVideo?>(null) }; var form by remember { mutableStateOf(MotionForm()) }
    var result by remember { mutableStateOf<MotionResult?>(null) }; var problem by remember { mutableStateOf<Int?>(null) }; var job by remember { mutableStateOf<Job?>(null) }
    fun work(block: suspend () -> Unit) { if (job != null) return; problem = null; job = scope.launch { try { block() } finally { job = null } } }
    fun open(load: suspend () -> MotionVideo?) = work {
        val v = load()
        if (v == null) problem = R.string.lab_motion_not_opened
        else { video = v; result = null; form = if (v.sample) MotionForm.SAMPLE else MotionForm(box = max(v.frame.width, v.frame.height) / 12f) }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) open { desk.open(uri) } }
    MotionContent(video?.frame, form, result, job != null, problem, onBack, onForm = { form = it; result = null },
        onPick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }, onSample = { open(desk::sample) },
        onSave = { result?.let { actions.toast(if (state.keep(Mode.MOTION, it.gravity, it.error) != null) R.string.saved else R.string.lab_full) } },
        onShare = { result?.let { r -> actions.shareFile("movimiento-{date}.csv", "text/csv") { it.write(r.csv().toByteArray()) } } }) {
        val v = video; val scale = form.scale; val at = form.thing
        if (v != null && scale != null && at != null) work {
            result = desk.measure(v, at, form.box, form.box, scale, form.kind, Lab.positive(form.length))
            if (result == null) problem = R.string.lab_motion_lost
        }
    }
}

@Composable fun MotionContent(frame: ImageBitmap?, form: MotionForm, result: MotionResult?, busy: Boolean, problem: Int?, onBack: () -> Unit, onForm: (MotionForm) -> Unit,
    onPick: () -> Unit, onSample: () -> Unit, onSave: () -> Unit, onShare: () -> Unit, onMeasure: () -> Unit) = ToolPage(stringResource(R.string.lab_motion), onBack) {
    item { Buttons { AccentButton(stringResource(R.string.lab_motion_pick), Modifier.weight(1f)) { if (!busy) onPick() }; SoftButton(stringResource(R.string.lab_motion_sample), Modifier.weight(1f), !busy, onSample) } }
    if (problem != null) item { Warn(stringResource(problem)) }
    if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = LevelColors.Accent, trackColor = LevelColors.Chip) }
    if (frame == null) { item { Hint(stringResource(R.string.lab_motion_how)) }; return@ToolPage }
    if (result != null) {
        item { Answer(stringResource(R.string.lab_motion_value, result.gravity), stringResource(R.string.lab_motion_error, result.error)) }
        item { Box16 {
            if (form.kind != MotionKind.CART) Text(stringResource(if (result.likeEarth) R.string.lab_motion_earth else R.string.lab_motion_not_earth), fontSize = 15.sp)
            if (result.period != null) Hint(if (result.length == null) stringResource(R.string.lab_motion_period, result.period) else stringResource(R.string.lab_motion_pendulum, result.period, result.length))
            val inner = result.points.filter { !it.edge }
            if (inner.size > 1) {
                TimeChart(stringResource(R.string.lab_motion_height), inner.map { it.t }, inner.map { it.y })
                TimeChart(stringResource(R.string.lab_motion_speed), inner.map { it.t }, inner.map { it.speed })
            }
        } }
        item { Buttons { SoftButton(stringResource(R.string.save), Modifier.weight(1f), onClick = onSave); if (result.points.isNotEmpty()) SoftButton("CSV", onClick = onShare) } }
    }
    item { Box16 {
        Choice(R.string.lab_motion_mark, listOf(R.string.lab_motion_thing, R.string.lab_motion_end_a, R.string.lab_motion_end_b).map { stringResource(it) }, form.active) { onForm(form.copy(active = it)) }
        Frame(frame, form, result, Modifier.align(Alignment.CenterHorizontally), onForm)
        Hint(stringResource(R.string.lab_motion_drag))
        LabSlider(stringResource(R.string.lab_motion_box), form.box, 16f..max(64f, max(frame.width, frame.height) / 4f)) { onForm(form.copy(box = it)) }
        LengthInput(form.reference, stringResource(R.string.lab_motion_reference), Modifier.fillMaxWidth()) { onForm(form.copy(reference = it)) }
        Choice(R.string.lab_motion_kind, listOf(R.string.lab_motion_fall, R.string.lab_motion_cart, R.string.lab_motion_swing).map { stringResource(it) }, form.kind.ordinal) { onForm(form.copy(kind = MotionKind.entries[it])) }
        if (form.kind == MotionKind.PENDULUM) LengthInput(form.length, stringResource(R.string.lab_motion_length), Modifier.fillMaxWidth()) { onForm(form.copy(length = it)) }
    } }
    item { if (form.scale == null) Hint(stringResource(R.string.lab_motion_missing)) else SoftButton(stringResource(R.string.lab_motion_measure), Modifier.fillMaxWidth(), !busy, onMeasure) }
    item { Hint(stringResource(R.string.lab_motion_note), Modifier.padding(bottom = 16.dp)) }
}

/** The first frame with its marks. A tap places the active mark; dragging anywhere moves it little by little, without the finger on top of it. */
@Composable private fun Frame(frame: ImageBitmap, form: MotionForm, result: MotionResult?, modifier: Modifier, onForm: (MotionForm) -> Unit) {
    val now by rememberUpdatedState(form); val change by rememberUpdatedState(onForm)
    val w = frame.width.toFloat(); val h = frame.height.toFloat()
    val mark = LevelColors.Accent; val path = LevelColors.Danger
    fun inside(o: Offset) = Offset(o.x.coerceIn(0f, w - 1), o.y.coerceIn(0f, h - 1))
    Canvas(modifier.heightIn(max = 420.dp).aspectRatio(w / h, matchHeightConstraintsFirst = h > w).clipToBounds()
        .pointerInput(frame) { detectTapGestures { change(now.mark(inside(it * (w / size.width)), next = true)) } }
        .pointerInput(frame) { detectDragGestures { c, d -> val at = now.marks[now.active] ?: return@detectDragGestures; c.consume(); change(now.mark(inside(at + d * (w / size.width)), next = false)) } }) {
        val k = size.width / w
        drawImage(frame, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
        val a = form.from; val b = form.to
        // Dark under light, so the marks show on any video.
        for ((color, width) in listOf(Color.Black to 5.dp.toPx(), mark to 2.5.dp.toPx())) {
            if (a != null && b != null) drawLine(color, a * k, b * k, width, StrokeCap.Round)
            listOfNotNull(a, b).forEach { drawCircle(color, 6.dp.toPx(), it * k, style = Stroke(width)) }
            form.thing?.let { drawRect(color, (it - Offset(form.box / 2, form.box / 2)) * k, Size(form.box * k, form.box * k), style = Stroke(width)) }
        }
        val scale = form.scale; val start = form.thing
        // Measured in metres from where it began, y upwards: back to pixels on the frame.
        if (result != null && scale != null && start != null && result.points.isNotEmpty()) {
            val first = result.points.first()
            result.points.zipWithNext { p, q -> drawLine(path, (start + Offset(((p.x - first.x) / scale).toFloat(), ((first.y - p.y) / scale).toFloat())) * k,
                (start + Offset(((q.x - first.x) / scale).toFloat(), ((first.y - q.y) / scale).toFloat())) * k, 2.dp.toPx(), StrokeCap.Round) }
        }
    }
}
