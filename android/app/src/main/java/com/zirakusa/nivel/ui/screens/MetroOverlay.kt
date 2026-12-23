package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.AreaState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Horizonte | Metro» at the top of Cámara. */
@Composable fun CameraModes(state: LevelState, modifier: Modifier = Modifier) =
    Row(modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).padding(4.dp)) {
        listOf(false to R.string.camera_horizon, true to R.string.camera_metro).forEach { (metro, label) ->
            val on = state.metro == metro
            Text(stringResource(label), Modifier.clip(CircleShape).background(if (on) LevelColors.Accent else Color.Transparent)
                .clickable { state.metro = metro; state.clearBase() }.padding(horizontal = 16.dp, vertical = 8.dp),
                color = if (on) LevelColors.OnAccent else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }

/**
 * Cámara › Metro: a target in the middle and, below, the phone's height (− / +), the distance to the floor under the
 * target with its ±, and after «Fijar base» the height of what the target points at. Only paints and calls [state].
 */
@Composable fun BoxScope.MetroOverlay(state: LevelState, actions: AppActions) {
    val distance = state.distance
    val aimed = if (state.base == null) distance != null else state.objectHeight != null
    Canvas(Modifier.fillMaxSize()) {
        val ring = if (aimed) LevelColors.Accent else Color.White.copy(alpha = 0.9f)
        drawCircle(ring, 26.dp.toPx(), style = Stroke(2.5.dp.toPx()))
        val arm = 40.dp.toPx(); val gap = 8.dp.toPx()
        listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d ->
            drawLine(ring, center + d * gap, center + d * arm, 2.dp.toPx())
        }
        drawCircle(ring, 2.5.dp.toPx())
    }
    // «Suelo | Techo» (what the cross aims at) under «Horizonte | Metro», so the panel below never covers the cross.
    if (state.base == null) Row(Modifier.align(Alignment.TopStart).systemBarsPadding().padding(start = 16.dp, top = 76.dp)
        .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).padding(4.dp)) {
        listOf(false to R.string.metro_floor, true to R.string.metro_ceiling).forEach { (up, label) ->
            val on = state.ceiling == up
            Text(stringResource(label), Modifier.clip(CircleShape).background(if (on) LevelColors.Accent else Color.Transparent)
                .clickable { state.ceiling = up }.padding(horizontal = 16.dp, vertical = 8.dp),
                color = if (on) LevelColors.OnAccent else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    if (state.base == null && actions.arOffered) Text(stringResource(R.string.ar_open),
        Modifier.align(Alignment.TopStart).systemBarsPadding().padding(start = 16.dp, top = 136.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f)).clickable { state.page = Page.AR }.padding(horizontal = 16.dp, vertical = 10.dp),
        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp)
        .clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.ceiling && state.base == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.metro_ceiling_height), color = Color.White, fontSize = 14.sp)
            Step(Icons.Outlined.Remove, stringResource(R.string.metro_lower)) { state.changeCeilingHeight(state.ceilingHeight - STEP) }
            Text(len(state.ceilingHeight), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Step(Icons.Outlined.Add, stringResource(R.string.metro_higher)) { state.changeCeilingHeight(state.ceilingHeight + STEP) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.metro_phone_height), color = Color.White, fontSize = 14.sp)
            Step(Icons.Outlined.Remove, stringResource(R.string.metro_lower)) { state.changePhoneHeight(state.phoneHeight - STEP) }
            Text(len(state.phoneHeight), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Step(Icons.Outlined.Add, stringResource(R.string.metro_higher)) { state.changePhoneHeight(state.phoneHeight + STEP) }
        }
        val base = state.base
        if (base == null) {
            Reading(stringResource(R.string.metro_distance), distance?.let(Format::metres), state.uncertainty,
                if (state.ceiling) R.string.metro_no_ceiling else R.string.metro_no_target)
            Text(stringResource(if (state.ceiling) R.string.metro_ceiling_hint else R.string.metro_hint), color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp, textAlign = TextAlign.Center)
        } else {
            Text("${stringResource(R.string.metro_distance)}: ${len(base)}", color = Color.White, fontSize = 14.sp)
            Reading(stringResource(R.string.metro_height), state.objectHeight?.let(Format::metres), null)
            Text(stringResource(R.string.metro_height_hint), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (base == null) { if (!state.ceiling) Button({ if (!state.fixBase()) actions.toast(R.string.metro_aim_floor) },
                colors = ButtonDefaults.buttonColors(LevelColors.Accent, LevelColors.OnAccent)) { Text(stringResource(R.string.metro_fix_base)) } }
            else {
                OutlinedButton(state::clearBase) { Text(stringResource(R.string.metro_again), color = Color.White) }
                // Base at the foot of a wall, cross where the wall meets the ceiling: that height is the ceiling's.
                OutlinedButton({ actions.toast(if (state.objectIsCeiling()) R.string.metro_ceiling_set else R.string.metro_aim_ceiling_line) }) {
                    Text(stringResource(R.string.metro_is_ceiling), color = Color.White)
                }
            }
            RoundButton(Icons.Outlined.BookmarkAdd, stringResource(R.string.save)) {
                actions.toast(if (state.save() != null) R.string.saved else if (state.measurementsFull) R.string.measurements_full else R.string.metro_aim_floor)
            }
        }
        if (base == null) MetroToArea(state, actions)
    }
}

/**
 * Área with the metro, without typing: «＋ Punto» (standing still, each corner from its distance and the phone's turn),
 * «＋ Lado» (the triangle's a, b, c in turn) and what is noted so far, which opens Área por puntos.
 */
@Composable private fun MetroToArea(state: LevelState, actions: AppActions) {
    val area = state.area
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({
            val n = state.metroPoint()
            actions.toast(when { state.heading == null -> R.string.area_no_gyro; n == null -> R.string.metro_aim_floor; else -> R.string.area_point_taken })
        }) { Text(stringResource(R.string.area_add_metro_point), color = Color.White) }
        OutlinedButton({ actions.toast(if (state.metroSide() != null) R.string.area_side_taken else R.string.metro_aim_floor) }) {
            Text(stringResource(R.string.area_add_metro_side), color = Color.White)
        }
    }
    // Only once something was noted with the metro: how many, the m² so far, and a way into Área por puntos.
    if (area.fromMetro > 0) Text(
        (if (area.kind == AreaState.Kind.POINTS) pluralStringResource(R.plurals.area_noted_points, area.parsed.size, area.parsed.size)
            else stringResource(R.string.area_noted_sides, 3 - area.missing)) +
            (area.result.shape?.let { " · ${sq(it.area)}" } ?: "") + "  ›",
        Modifier.clip(CircleShape).clickable { state.page = Page.AREA }.padding(horizontal = 12.dp, vertical = 4.dp),
        color = LevelColors.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
}

@Composable private fun Reading(label: String, value: String?, plusMinus: Double?, empty: Int = R.string.metro_no_target) =
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
        Text(value ?: stringResource(empty), color = if (value != null) LevelColors.Accent else Color.White,
            fontSize = if (value != null) 44.sp else 18.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        if (value != null && plusMinus != null) Text("± ${len(plusMinus)}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
    }

@Composable private fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) =
    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(20.dp), tint = Color.White) }

private const val STEP = 0.05

/** Leaving the camera forgets a half-done measurement. */
internal fun LevelState.leaveCamera() { clearBase(); tab = Tab.HOME }
