package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.North
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.ui.EmtState
import com.zirakusa.nivel.ui.theme.LevelColors

internal fun dirName(d: Emt.Dir) = when (d) {
    Emt.Dir.UP -> R.string.emt_up; Emt.Dir.DOWN -> R.string.emt_down; Emt.Dir.LEFT -> R.string.emt_left
    Emt.Dir.RIGHT -> R.string.emt_right; Emt.Dir.FRONT -> R.string.emt_front; Emt.Dir.BACK -> R.string.emt_back
}
private fun dirAngle(d: Emt.Dir) = when (d) { Emt.Dir.UP -> 0f; Emt.Dir.RIGHT -> 90f; Emt.Dir.DOWN -> 180f; Emt.Dir.LEFT -> 270f; Emt.Dir.FRONT -> 225f; Emt.Dir.BACK -> 45f }
@Composable internal fun DirIcon(d: Emt.Dir, tint: Color, modifier: Modifier = Modifier) = Icon(Icons.Outlined.North, null, modifier.rotate(dirAngle(d)), tint = tint)

/** «Direction, then inches»: six big arrows, the length with quick fractions, the angle, and the button that adds the leg. */
@Composable internal fun PadCard(s: EmtState) = Box16 {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Arrow(s, Emt.Dir.LEFT); Arrow(s, Emt.Dir.UP); Arrow(s, Emt.Dir.RIGHT) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Arrow(s, Emt.Dir.FRONT); Arrow(s, Emt.Dir.DOWN); Arrow(s, Emt.Dir.BACK) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        LengthInput(s.length, stringResource(R.string.emt_length, s.unit.symbol), Modifier.weight(1f)) { s.length = it }
        Segmented(com.zirakusa.nivel.data.EmtStore.UNITS.map { it.symbol }, com.zirakusa.nivel.data.EmtStore.UNITS.indexOf(s.unit), Modifier.weight(1f)) { s.unit(com.zirakusa.nivel.data.EmtStore.UNITS[it]) }
    }
    if (s.unit == com.zirakusa.nivel.data.LengthUnit.IN) Fractions(s.length) { s.length = it }
    if (s.steps.isNotEmpty() && s.editing != 0) {
        Text(stringResource(R.string.emt_bend_to), color = LevelColors.Muted, fontSize = 13.sp)
        val angles = listOf("22,5", "30", "45", "60")
        val chosen = when (val t = s.turn) { null -> 0; in angles -> 1 + angles.indexOf(t); else -> 5 }
        Chips(listOf(stringResource(R.string.emt_square)) + angles.map { "$it°" } + stringResource(R.string.emt_free), chosen) { s.turn = when (it) { 0 -> null; 5 -> ""; else -> angles[it - 1] } }
        if (chosen == 5) LengthInput(s.turn.orEmpty(), stringResource(R.string.emt_free) + " (°)", Modifier.fillMaxWidth()) { s.turn = it }
        if (chosen == 0) Hint(stringResource(R.string.emt_square_hint))
    }
    val ready = s.typed
    val allowed = s.allowed(s.dir)
    val full = s.editing == null && s.steps.size >= Emt.MAX_STEPS
    if (!allowed) Text(stringResource(R.string.emt_no_reverse), color = LevelColors.Danger, fontSize = 14.sp)
    if (full) Text(stringResource(R.string.emt_max, Emt.MAX_STEPS), color = LevelColors.Danger, fontSize = 14.sp)
    val e = s.editing
    AccentButton(if (e != null) stringResource(R.string.emt_change, e + 1) else stringResource(R.string.emt_add, stringResource(dirName(s.dir)), ready?.let { Emt.text(it.length, s.unit) } ?: "…"),
        Modifier.fillMaxWidth().height(56.dp).alpha(if (ready != null && allowed && !full) 1f else 0.45f)) { s.add() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (e != null) Small(Icons.Outlined.Close, R.string.emt_cancel_edit, true) { s.stopEditing() }
        Small(Icons.AutoMirrored.Outlined.Undo, R.string.emt_undo, s.canUndo) { s.undo() }
        Small(Icons.Outlined.DeleteSweep, R.string.emt_new, s.steps.isNotEmpty()) { s.clear() }
    }
}

@Composable private fun RowScope.Small(icon: ImageVector, text: Int, on: Boolean, onClick: () -> Unit) =
    Row(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(LevelColors.Chip).alpha(if (on) 1f else 0.4f).clickable(enabled = on, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = LevelColors.Text); Text(stringResource(text), color = LevelColors.Text, fontSize = 14.sp, maxLines = 1)
    }

@Composable private fun RowScope.Arrow(s: EmtState, d: Emt.Dir) {
    val on = s.dir == d; val name = stringResource(dirName(d))
    Column(Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(18.dp)).background(if (on) LevelColors.Accent else LevelColors.Chip)
        .alpha(if (s.allowed(d)) 1f else 0.35f).semantics { contentDescription = name }.clickable(onClickLabel = name) { s.dir = d },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val ink = if (on) LevelColors.OnAccent else LevelColors.Text
        DirIcon(d, ink, Modifier.size(40.dp)); Text(name, color = ink, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

/** Quick eighths: they replace the fraction typed («12» → «12 3/8»), so the keypad's missing «/» does not matter. */
@Composable internal fun Fractions(value: String, onChange: (String) -> Unit) {
    val all = listOf("1/8", "1/4", "3/8", "1/2", "5/8", "3/4", "7/8")
    val whole = value.trim().split(' ').firstOrNull { '/' !in it }.orEmpty()
    val now = value.trim().split(' ').firstOrNull { '/' in it }
    Chips(all, all.indexOf(now)) { i -> onChange(if (all[i] == now) whole else (whole + " " + all[i]).trim()) }
}

/** The legs drawn: tap to edit, arrows to reorder, bin to delete. */
@Composable internal fun LegsCard(s: EmtState) = Box16 {
    Text(stringResource(R.string.emt_legs), color = LevelColors.Muted, fontSize = 14.sp)
    var heading: com.zirakusa.nivel.data.Vec? = null
    s.steps.forEachIndexed { i, step ->
        val next = Emt.heading(heading, step)
        val angle = heading?.let { h -> next?.degreesTo(h) }
        heading = next ?: heading
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (s.editing == i) LevelColors.Chip else LevelColors.Card).clickable { s.edit(i) },
            verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", Modifier.padding(horizontal = 8.dp), color = LevelColors.Muted, fontSize = 14.sp)
            DirIcon(step.dir, LevelColors.AccentText, Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(stringResource(dirName(step.dir)) + " " + Emt.text(step.length, s.unit), color = LevelColors.Text, fontSize = 16.sp, maxLines = 1)
                if (angle != null) Text(if (angle < 1e-6) stringResource(R.string.emt_straight_on) else stringResource(R.string.emt_leg_bend, degrees(angle)), color = LevelColors.Muted, fontSize = 12.sp)
            }
            Tap(Icons.Outlined.ExpandLess, R.string.emt_move_up, i > 0) { s.move(i, -1) }
            Tap(Icons.Outlined.ExpandMore, R.string.emt_move_down, i < s.steps.lastIndex) { s.move(i, 1) }
            Tap(Icons.Outlined.Delete, R.string.delete, true) { s.remove(i) }
        }
    }
}

@Composable private fun Tap(icon: ImageVector, label: Int, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).alpha(if (on) 1f else 0.25f).clickable(enabled = on, onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, stringResource(label), tint = LevelColors.Text) }
