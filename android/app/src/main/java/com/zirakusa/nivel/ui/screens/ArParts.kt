package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.ArEnvironment
import com.zirakusa.nivel.data.Shapes.Kind
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.ui.ArState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tool
import com.zirakusa.nivel.ui.theme.LevelColors

/** Metro AR's nine tools as a row of pills; the one in use in the accent. */
@Composable fun ArModes(ar: ArState) {
    val tools = Tool.entries.filter { it.ar != null }
    Chips(tools.map { stringResource(titleOf(it)) }, tools.indexOfFirst { it.ar == ar.mode }) { ar.select(tools[it].ar!!) }
}

/** The next step, in a line, for the tool in use. */
fun guide(ar: ArState): Int {
    val f = ar.current
    val n = f?.points?.size ?: 0
    return when (ar.mode) {
        Kind.LINE -> if (n == 0) R.string.guide_line_1 else R.string.guide_line_2
        Kind.HEIGHT -> if (f?.raising == true) R.string.guide_raise else R.string.guide_height_1
        Kind.ANGLE -> when (n) { 0 -> R.string.guide_angle_1; 1 -> R.string.guide_angle_2; else -> R.string.guide_angle_3 }
        Kind.DISTANCE -> R.string.guide_distance
        Kind.POLYLINE -> R.string.guide_polyline
        Kind.RECTANGLE -> when (n) { 0 -> R.string.guide_rect_1; 1 -> R.string.guide_rect_2; else -> R.string.guide_rect_3 }
        Kind.CIRCLE -> if (n == 0) R.string.guide_circle_1 else R.string.guide_circle_2
        Kind.AREA -> R.string.guide_area
        Kind.VOLUME -> if (f?.raising == true) R.string.guide_raise_box else R.string.guide_area
    }
}

fun statusText(status: ArState.Status) = when (status) {
    ArState.Status.STARTING -> R.string.ar_starting
    ArState.Status.UNSUPPORTED -> R.string.ar_unsupported
    ArState.Status.NEEDS_INSTALL -> R.string.ar_install
    ArState.Status.LOOK_AROUND -> R.string.ar_look_around
    ArState.Status.DARK -> R.string.ar_dark
    ArState.Status.FAST -> R.string.ar_fast
    ArState.Status.FEATURELESS -> R.string.ar_featureless
    ArState.Status.READY, ArState.Status.NO_SURFACE -> R.string.ar_no_surface
    ArState.Status.FAILED -> R.string.ar_failed
}

/** The advice about the surroundings, in a line. */
fun adviceText(p: ArEnvironment.Problem) = when (p) {
    ArEnvironment.Problem.DARK -> R.string.ar_dark
    ArEnvironment.Problem.FAST -> R.string.ar_fast
    ArEnvironment.Problem.FEATURELESS -> R.string.ar_featureless
    ArEnvironment.Problem.TOO_CLOSE -> R.string.ar_too_close
    ArEnvironment.Problem.STEEP -> R.string.ar_steep
}

/** Under the buttons: «Empezar de nuevo», and a finished floor outline can go to «Plano». */
@Composable fun ArExtras(state: LevelState) {
    val ar = state.ar
    val last = ar.figures.lastOrNull()
    if (ar.figures.isEmpty()) return
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(ar::clear) { Text(stringResource(R.string.area_clear), color = Color.White) }
        if (last != null && last.done && (last.kind == Kind.AREA || last.kind == Kind.RECTANGLE)) OutlinedButton({
            state.area.clear()
            last.corners.forEach { state.area.addPlan(Tape.onPlan(it)) }
            state.page = Page.PLAN
        }) { Text(stringResource(R.string.ar_to_plan), color = Color.White) }
    }
}

/** «Cómo medir»: how to get ARCore to find the surface and each tool's steps, in a few lines of our own. */
@Composable fun ArHelp(ar: ArState, onClose: () -> Unit) =
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).clickable(onClick = onClose).systemBarsPadding().padding(16.dp),
        contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(LevelColors.Card).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.ar_help), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = LevelColors.Text)
            listOf(R.string.help_1, R.string.help_2, R.string.help_3, R.string.help_4, R.string.ar_delete_hint, R.string.help_5).forEach {
                Text("• " + stringResource(it), color = LevelColors.Text, fontSize = 15.sp)
            }
            Text(stringResource(titleOf(Tool.entries.first { it.ar == ar.mode })), color = LevelColors.AccentText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(helpOf(ar.mode)), color = LevelColors.Text, fontSize = 15.sp)
            Text(stringResource(R.string.help_drag), color = LevelColors.Muted, fontSize = 14.sp)
            AccentButton(stringResource(R.string.close), Modifier.fillMaxWidth(), onClose)
        }
    }

private fun helpOf(k: Kind) = when (k) {
    Kind.LINE -> R.string.help_line; Kind.HEIGHT -> R.string.help_height; Kind.ANGLE -> R.string.help_angle
    Kind.DISTANCE -> R.string.help_distance; Kind.POLYLINE -> R.string.help_polyline; Kind.RECTANGLE -> R.string.help_rectangle
    Kind.CIRCLE -> R.string.help_circle; Kind.AREA -> R.string.help_area; Kind.VOLUME -> R.string.help_volume
}
