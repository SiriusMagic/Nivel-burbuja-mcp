package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Nivel»: a horizontal vial (X), a vertical one (Y), the round level, the readouts and «Calibrar».
 *  Sideways it has its own layout ([LevelLandscape]); the portrait one below is unchanged. */
@Composable fun LevelScreen(state: LevelState, actions: AppActions) {
    if (isLandscape()) return LevelLandscape(state, actions)
    val tilt = state.tilt
    Column(Modifier.fillMaxSize().topo().statusBarsPadding()) {
        LevelTop(state, actions)
        Vial(tilt.x, vertical = false, modifier = Modifier.padding(start = 92.dp, end = 20.dp, top = 12.dp).fillMaxWidth().height(60.dp))
        Row(Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
            Vial(tilt.y, vertical = true, modifier = Modifier.width(60.dp).fillMaxHeight())
            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp), contentAlignment = Alignment.Center) {
                Bullseye(tilt, Modifier.fillMaxWidth().aspectRatio(1f))
            }
        }
        if (state.gravity == null) Text(stringResource(R.string.no_sensor), Modifier.align(Alignment.CenterHorizontally), color = LevelColors.Muted)
        Readouts(state, Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
    }
}

/** Sideways: the same frame as in portrait (X tube over the round level, Y tube to its left, both as long as the level is
 *  wide), sized from the height so it never spills off the screen; and a panel on the right with the buttons, X and Y one
 *  under the other (room for «-175 mm/m») and «Calibrar» at the bottom, where the thumb is. */
@Composable private fun LevelLandscape(state: LevelState, actions: AppActions) {
    val tilt = state.tilt
    Row(Modifier.fillMaxSize().topo().statusBarsPadding().padding(16.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            val tube = 52.dp
            val gap = 12.dp
            val side = maxOf(0.dp, minOf(maxWidth, maxHeight) - tube - gap)
            Column {
                Vial(tilt.x, vertical = false, modifier = Modifier.padding(start = tube + gap).width(side).height(tube))
                Row(Modifier.padding(top = gap)) {
                    Vial(tilt.y, vertical = true, modifier = Modifier.width(tube).height(side))
                    Bullseye(tilt, Modifier.padding(start = gap).size(side))
                }
            }
        }
        Column(Modifier.width(248.dp).fillMaxHeight().padding(start = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TorchButton(state, actions)
                MeasureButtons(state, actions)
                RoundButton(Icons.Outlined.Settings, stringResource(R.string.settings)) { state.tab = Tab.SETTINGS }
            }
            Spacer(Modifier.weight(1f))
            if (state.gravity == null) Text(stringResource(R.string.no_sensor), Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                color = LevelColors.Muted)
            Readout("X", Format.slope(tilt.x, state.unit), state.level, Modifier.fillMaxWidth())
            Readout("Y", Format.slope(tilt.y, state.unit), state.level, Modifier.padding(top = 10.dp).fillMaxWidth())
            Calibrate(state, Modifier.padding(top = 14.dp).fillMaxWidth())
        }
    }
}

@Composable private fun LevelTop(state: LevelState, actions: AppActions) =
    TopRow("", left = { TorchButton(state, actions) }) {
        MeasureButtons(state, actions); RoundButton(Icons.Outlined.Settings, stringResource(R.string.settings)) { state.tab = Tab.SETTINGS }
    }

/** The flashlight, when the phone has one. */
@Composable private fun TorchButton(state: LevelState, actions: AppActions) {
    if (actions.hasFlash) RoundButton(if (state.torch) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
        stringResource(R.string.flashlight), on = state.torch) { actions.torch(!state.torch) }
}

/** «X: …», «Calibrar», «Y: …». */
@Composable private fun Readouts(state: LevelState, modifier: Modifier) =
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Readout("X", Format.slope(state.tilt.x, state.unit), state.level, Modifier.weight(1f))
        Calibrate(state)
        Readout("Y", Format.slope(state.tilt.y, state.unit), state.level, Modifier.weight(1f))
    }

/** The «Calibrar» pill. */
@Composable private fun Calibrate(state: LevelState, modifier: Modifier = Modifier) =
    Text(stringResource(R.string.calibrate), modifier.clip(CircleShape).background(LevelColors.Accent).clickable(onClick = state::calibrate)
        .padding(horizontal = 18.dp, vertical = 12.dp), color = LevelColors.OnAccent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)

/** «Guardar medición» and «Mediciones guardadas», on every measuring screen. */
@Composable fun MeasureButtons(state: LevelState, actions: AppActions) {
    RoundButton(Icons.Outlined.BookmarkAdd, stringResource(R.string.save)) { if (state.save() != null) actions.toast(R.string.saved) else if (state.measurementsFull) actions.toast(R.string.measurements_full) }
    RoundButton(Icons.AutoMirrored.Outlined.List, stringResource(R.string.measurements)) { state.page = Page.MEASUREMENTS }
}

/** «X: 02,8°» in monospace; the accent when the phone is level. */
@Composable fun Readout(axis: String, value: String, level: Boolean, modifier: Modifier = Modifier) =
    Text("$axis: $value", modifier.clip(RoundedCornerShape(16.dp)).background(LevelColors.Card).padding(vertical = 12.dp),
        color = if (level) LevelColors.AccentText else LevelColors.Text, fontFamily = FontFamily.Monospace, fontSize = 18.sp,
        fontWeight = FontWeight.Bold, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
