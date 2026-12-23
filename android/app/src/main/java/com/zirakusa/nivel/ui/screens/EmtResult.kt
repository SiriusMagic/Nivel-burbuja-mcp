package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.EmtExport
import com.zirakusa.nivel.EmtPaint
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.EmtState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** «90°», «22,5°». */
internal fun degrees(d: Double) = com.zirakusa.nivel.data.Units.number(d, 1).removeSuffix(",0") + "°"

@Composable internal fun turnText(m: Emt.Mark): String = when {
    m.number == 1 -> stringResource(R.string.emt_rotate_first)
    m.rotate == 0.0 -> stringResource(R.string.emt_rotate_none)
    m.rotate == 180.0 -> stringResource(R.string.emt_rotate_half)
    else -> stringResource(if (m.rotate > 0) R.string.emt_rotate_cw else R.string.emt_rotate_ccw, degrees(abs(m.rotate)))
}

@Composable internal fun noticeText(n: Emt.Notice, unit: com.zirakusa.nivel.data.LengthUnit): String {
    val inches = Emt.text(n.value, unit)
    return when (n.problem) {
        Emt.Problem.REVERSAL -> stringResource(R.string.emt_w_reversal, n.leg); Emt.Problem.TOO_SHORT -> stringResource(R.string.emt_w_short, n.leg, inches)
        Emt.Problem.MARK_OFF -> stringResource(R.string.emt_w_mark_off, n.leg, inches); Emt.Problem.SHOE -> stringResource(R.string.emt_w_shoe, n.leg, inches)
        Emt.Problem.OVER_90 -> stringResource(R.string.emt_w_over90, n.leg, degrees(n.value)); Emt.Problem.OVER_360 -> stringResource(R.string.emt_w_360, degrees(n.value))
        Emt.Problem.COUPLING -> stringResource(R.string.emt_w_coupling, Emt.text(Emt.STOCK, unit), inches); Emt.Problem.COLLIDES -> stringResource(R.string.emt_w_collides)
    }
}

/** What to cut and the warnings, right under the drawing. */
@Composable internal fun CutLines(s: EmtState, route: Emt.Route) {
    if (route.possible) {
        Text(stringResource(R.string.emt_cut, Emt.text(route.cut, s.unit)), color = LevelColors.AccentText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.emt_cut_sum, route.marks.size, degrees(route.degrees)), color = LevelColors.Muted, fontSize = 14.sp)
    }
    route.notices.forEach { Text("⚠ " + noticeText(it, s.unit), color = if (it.problem.stops) LevelColors.Danger else LevelColors.Text, fontSize = 15.sp) }
}

/** What the person's lengths mean and which end the marks start from. */
@Composable internal fun MeasuresCard(s: EmtState) = Box16 {
    Text(stringResource(R.string.emt_measured), color = LevelColors.Muted, fontSize = 13.sp)
    Segmented(listOf(R.string.emt_ref_back, R.string.emt_ref_axis, R.string.emt_ref_inner).map { stringResource(it) }, s.job.reference.ordinal, Modifier.fillMaxWidth()) { s.reference(Emt.Reference.entries[it]) }
    Hint(stringResource(R.string.emt_ref_hint))
    Text(stringResource(R.string.emt_from), color = LevelColors.Muted, fontSize = 13.sp)
    Segmented(listOf(R.string.emt_from_start, R.string.emt_from_end).map { stringResource(it) }, if (s.job.fromEnd) 1 else 0, Modifier.fillMaxWidth()) { s.fromEnd(it == 1) }
}

/** The straight tube with its marks and, one by one, where to mark, how to turn it and how far to bend. */
@Composable internal fun MarksCard(s: EmtState, route: Emt.Route) = if (!route.possible) Unit else Box16 {
    val unit = s.unit; val arrow = s.arrowMarks
    Text(stringResource(R.string.emt_marks), color = LevelColors.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    Segmented(listOf(R.string.emt_mark_hand, R.string.emt_mark_start).map { stringResource(it) }, if (arrow) 0 else 1, Modifier.fillMaxWidth()) { s.arrowMarks = it == 0 }
    val ink = emtInk(LocalDensity.current.density)
    Canvas(Modifier.fillMaxWidth().height(110.dp)) { drawIntoCanvas { EmtPaint.strip(it.nativeCanvas, size.width, size.height, route, ink, arrow) { v -> Emt.text(v, unit) } } }
    Hint(stringResource(R.string.emt_marks_hint))
    route.marks.forEach { m ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Dial(m.rotate)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.emt_mark_row, m.number, degrees(m.angle)) + if (route.couplings.isEmpty()) "" else " · " + stringResource(R.string.emt_mark_piece, m.piece), color = LevelColors.Muted, fontSize = 13.sp)
                Text(turnText(m), color = LevelColors.Text, fontSize = 15.sp)
                val from = m.pieceStart - m.start
                Text(if (arrow) stringResource(R.string.emt_mark_other_hand, Emt.text(m.pieceStart, unit), Emt.text(m.centre + from, unit))
                    else stringResource(R.string.emt_mark_other_start, Emt.text(m.pieceMark, unit), Emt.text(m.centre + from, unit)), color = LevelColors.Muted, fontSize = 12.sp)
            }
            Text(Emt.text(if (arrow) m.pieceMark else m.pieceStart, unit), color = LevelColors.AccentText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** The tube's end seen from A: the line at the top before turning, and where it must end up. */
@Composable private fun Dial(turn: Double) {
    val ink = LevelColors.Muted; val accent = LevelColors.Accent
    Canvas(Modifier.size(44.dp)) {
        val r = size.minDimension / 2 - 5.dp.toPx(); val c = center; val w = 3.dp.toPx()
        drawCircle(ink, r, c, style = Stroke(w))
        fun at(d: Double, k: Float) = Offset(c.x + (r * k * sin(Math.toRadians(d))).toFloat(), c.y - (r * k * cos(Math.toRadians(d))).toFloat())
        drawLine(ink, at(0.0, 0.55f), at(0.0, 1.15f), w)
        if (turn != 0.0) {
            drawArc(accent, -90f, turn.toFloat(), false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(w * 1.4f))
            drawLine(accent, at(turn, 0.3f), at(turn, 1.2f), w * 1.4f)
        } else drawCircle(accent, 3.dp.toPx(), at(0.0, 1f))
    }
}

/** «Trabajos guardados» and the bending sheet to share. */
@Composable internal fun EmtSaveCard(state: LevelState, actions: AppActions, route: Emt.Route?) = Box16 {
    val s = state.emt
    var name by remember { mutableStateOf("") }
    if (s.steps.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextInput(name, stringResource(R.string.emt_name), Modifier.weight(1f)) { name = it }
        OutlinedButton({ if (s.save(name) != null) name = "" }) { Text(stringResource(R.string.plans_save), color = LevelColors.Text) }
    }
    if (s.savedFull) FullNote(com.zirakusa.nivel.data.EmtStore.MAX)
    val sheet = route?.let { emtSheet(s, it, name) }
    if (sheet != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.emt_share_png), Modifier.weight(1f)) { actions.shareFile("doblado-{date}.png", "image/png") { EmtExport.png(sheet, it) } }
            AccentButton(stringResource(R.string.emt_share_pdf), Modifier.weight(1f)) { actions.shareFile("doblado-{date}.pdf", "application/pdf") { EmtExport.pdf(sheet, it) } }
        }
    }
    if (s.saved.isNotEmpty()) Text(stringResource(R.string.emt_saved), color = LevelColors.Muted, fontSize = 14.sp)
    s.saved.forEach { e -> NamedRow("${e.name} · ${e.job.size.label}″", onOpen = { s.load(e) }, onDelete = { s.delete(e.id) }) }
}

/** The sheet's words, in the person's language and unit; null when the tube cannot be bent: a sheet never carries marks that are not real. */
@Composable internal fun emtSheet(s: EmtState, route: Emt.Route, name: String): EmtExport.Sheet? {
    if (!route.possible) return null
    val unit = s.unit; val steps = s.steps; val b = route.bender
    val lines = listOf(stringResource(R.string.emt_cut, Emt.text(route.cut, unit)) + " · " + stringResource(R.string.emt_cut_sum, route.marks.size, degrees(route.degrees)),
        "EMT ${s.job.size.label}″ · " + stringResource(R.string.emt_sheet_bender, Emt.text(b.radius, unit), Emt.text(b.takeUp, unit), com.zirakusa.nivel.data.Units.number(unit.of(b.od * Emt.INCH), if (unit == com.zirakusa.nivel.data.LengthUnit.IN) 3 else 1) + " " + unit.symbol),
        stringResource(R.string.emt_measured) + ": " + stringResource(listOf(R.string.emt_ref_back, R.string.emt_ref_axis, R.string.emt_ref_inner)[s.job.reference.ordinal]))
    val rows = route.marks.map { m -> listOf("${m.number}", Emt.text(if (s.arrowMarks) m.pieceMark else m.pieceStart, unit) + if (route.couplings.isEmpty()) "" else " (" + stringResource(R.string.emt_mark_piece, m.piece) + ")",
        degrees(m.angle), turnText(m)) }
    return EmtExport.Sheet(name.trim().ifEmpty { stringResource(R.string.emt_sheet) }, lines, route, s.arrowMarks,
        listOf("N.º", stringResource(if (s.arrowMarks) R.string.emt_mark_hand else R.string.emt_mark_start), stringResource(R.string.emt_sheet_col_angle), stringResource(R.string.emt_sheet_col_turn)), rows,
        listOf(stringResource(R.string.emt_marks_hint)) + route.notices.map { noticeText(it, unit) } + stringResource(R.string.emt_code),
        { leg -> legArrow(leg) + Emt.text(leg.steps.sumOf { steps[it].length }, unit) }, { Emt.text(it, unit) })
}
