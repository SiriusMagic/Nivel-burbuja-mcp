package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtAssist
import com.zirakusa.nivel.ui.EmtState
import com.zirakusa.nivel.ui.WorkshopState
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Mi dobladora»: this size's numbers, and «Calibrar» to get them from a test bend. */
@Composable internal fun BenderCard(s: EmtState) = Box16 {
    val size = s.job.size; val b = s.bender
    // Decimals, not sixteenths: a tube's diameter (0,706″) must not be rounded by opening the card.
    fun show(v: Double) = Calc.plain(Math.round(s.unit.of(v * Emt.INCH) * 1000) / 1000.0)
    var od by remember(b, s.unit) { mutableStateOf(show(b.od)) }
    var radius by remember(b, s.unit) { mutableStateOf(show(b.radius)) }
    var takeUp by remember(b, s.unit) { mutableStateOf(show(b.takeUp)) }
    var shoe by remember(b, s.unit) { mutableStateOf(show(b.shoe)) }
    var bad by remember(b) { mutableStateOf(false) }
    Text(stringResource(R.string.emt_bender_title, size.label + "″"), color = LevelColors.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    Hint(stringResource(if (size.main) R.string.emt_bender_hint else R.string.emt_bender_hint_big))
    val u = " (${s.unit.symbol})"
    LengthInput(takeUp, stringResource(R.string.emt_b_takeup) + u, Modifier.fillMaxWidth()) { takeUp = it }
    LengthInput(radius, stringResource(R.string.emt_b_radius) + u, Modifier.fillMaxWidth()) { radius = it }
    LengthInput(od, stringResource(R.string.emt_b_od) + u, Modifier.fillMaxWidth()) { od = it }
    LengthInput(shoe, stringResource(R.string.emt_b_shoe) + u, Modifier.fillMaxWidth()) { shoe = it }
    if (bad) Text(stringResource(R.string.emt_b_bad), color = LevelColors.Danger, fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentButton(stringResource(R.string.emt_b_save), Modifier.weight(1f)) {
            val v = listOf(od, radius, takeUp, shoe).map { Emt.parse(it, s.unit) }
            bad = v.any { it == null } || !s.saveBender(Emt.Bender(v[0]!!, v[1]!!, v[2]!!, v[3]!!))
        }
        OutlinedButton({ s.saveBender(null); bad = false }, Modifier.weight(1f)) { Text(stringResource(R.string.emt_b_reset), color = LevelColors.Text) }
    }
    var open by remember { mutableStateOf(false) }
    Text(stringResource(R.string.emt_cal) + if (open) " ▴" else " ▾", Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 10.dp), color = LevelColors.AccentText, fontSize = 16.sp)
    if (open) Calibrate(s)
}

@Composable private fun Calibrate(s: EmtState) {
    val v = remember { listOf(mutableStateOf(""), mutableStateOf(""), mutableStateOf(""), mutableStateOf("")) }
    val u = " (${s.unit.symbol})"
    Hint(stringResource(R.string.emt_cal_hint))
    listOf(R.string.emt_cal_tube, R.string.emt_cal_a, R.string.emt_cal_b, R.string.emt_cal_mark).forEachIndexed { i, label ->
        LengthInput(v[i].value, stringResource(label) + u, Modifier.fillMaxWidth()) { v[i].value = it }
    }
    val n = v.map { Emt.parse(it.value, s.unit) }
    if (v.take(3).any { it.value.isBlank() }) return
    val c = if (n.take(3).any { it == null } || (n[3] == null && v[3].value.isNotBlank())) null else Emt.calibrate(s.bender.od, n[0]!!, n[1]!!, n[2]!!, n[3])
    if (c == null) { Text(stringResource(R.string.emt_cal_bad), color = LevelColors.Danger, fontSize = 14.sp); return }
    Text(stringResource(R.string.emt_cal_result, Emt.text(c.gain, s.unit), Emt.text(c.radius, s.unit)), color = LevelColors.Text, fontSize = 16.sp)
    c.takeUp?.let { Text(stringResource(R.string.emt_cal_result_takeup, Emt.text(it, s.unit)), color = LevelColors.Text, fontSize = 16.sp) }
    AccentButton(stringResource(R.string.emt_cal_use), Modifier.fillMaxWidth()) { s.saveBender(s.bender.copy(radius = c.radius, takeUp = c.takeUp ?: s.bender.takeUp)) }
}

/** «Curvas hechas»: a stub, an offset, a saddle or back to back from a few numbers; it becomes ordinary legs to edit. */
@Composable internal fun AssistCard(s: EmtState) = Box16 {
    val kinds = EmtAssist.Kind.entries
    Text(stringResource(R.string.emt_assist), color = LevelColors.Muted, fontSize = 14.sp)
    Chips(listOf(R.string.emt_a_stub, R.string.emt_a_offset, R.string.emt_a_saddle3, R.string.emt_a_saddle4, R.string.emt_a_b2b).map { stringResource(it) }, s.assist?.ordinal ?: -1) {
        s.assist(if (s.assist == kinds[it]) null else kinds[it]) }
    val k = s.assist ?: return@Box16
    val u = " (${s.unit.symbol})"
    @Composable fun field(label: Int, value: String, set: (String) -> Unit) = LengthInput(value, stringResource(label) + u, Modifier.fillMaxWidth(), set)
    field(when (k) { EmtAssist.Kind.STUB, EmtAssist.Kind.BACK_TO_BACK -> R.string.emt_f_stub; EmtAssist.Kind.OFFSET -> R.string.emt_f_offset; else -> R.string.emt_f_obstacle }, s.aHeight) { s.aHeight = it }
    field(when (k) { EmtAssist.Kind.STUB -> R.string.emt_f_rest; EmtAssist.Kind.BACK_TO_BACK -> R.string.emt_f_between; EmtAssist.Kind.OFFSET -> R.string.emt_f_done_at; else -> R.string.emt_f_middle }, s.aDistance) { s.aDistance = it }
    if (k.wide) field(if (k == EmtAssist.Kind.SADDLE_4) R.string.emt_f_flat else R.string.emt_f_stub2, s.aWidth) { s.aWidth = it }
    if (k.angled) {
        val angles = if (k == EmtAssist.Kind.SADDLE_3) listOf("45", "60") else listOf("22,5", "30", "45", "60")
        field(R.string.emt_f_after, s.aAfter) { s.aAfter = it }
        Text(stringResource(if (k == EmtAssist.Kind.SADDLE_3) R.string.emt_f_angle_mid else R.string.emt_f_angle), color = LevelColors.Muted, fontSize = 13.sp)
        Chips(angles.map { "$it°" }, angles.indexOf(s.aAngle)) { s.aAngle = angles[it] }
        WorkshopState.number(s.aAngle)?.let { a -> (if (k == EmtAssist.Kind.SADDLE_3) a / 2 else a).let {
            Hint(stringResource(R.string.emt_assist_info, com.zirakusa.nivel.data.Units.number(Emt.multiplier(it), 2), Emt.text(Emt.shrink(it), com.zirakusa.nivel.data.LengthUnit.IN))) } }
    }
    if (s.assisted != null) AccentButton(stringResource(R.string.emt_assist_put), Modifier.fillMaxWidth()) { s.putAssisted() }
    else if (s.assistFilled) Text(stringResource(R.string.emt_assist_bad), color = LevelColors.Danger, fontSize = 14.sp)
}
