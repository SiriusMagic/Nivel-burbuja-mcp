package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.ArState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Metro AR» (experimental): the camera through ARCore with a cross in the middle. It gives the distance from the
 * phone to whatever the cross touches (a wall, the ceiling, a roof, the floor) and, from a marked point, the tape:
 * straight, level and upright parts and the slope. «＋ Punto» and «＋ Lado» feed Área por puntos.
 */
@Composable fun ArScreen(state: LevelState, actions: AppActions, camera: @Composable (Modifier) -> Unit, onBack: () -> Unit) {
    val ar = state.ar
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (state.cameraAllowed) camera(Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val ring = if (ar.status == ArState.Status.READY) LevelColors.Accent else Color.White.copy(alpha = 0.9f)
            drawCircle(ring, 26.dp.toPx(), style = Stroke(2.5.dp.toPx()))
            val arm = 40.dp.toPx(); val gap = 8.dp.toPx()
            listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d ->
                drawLine(ring, center + d * gap, center + d * arm, 2.dp.toPx())
            }
        }
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth().systemBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Text(stringResource(R.string.ar_title), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(if (ar.depth) R.string.ar_depth else R.string.ar_planes),
                Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 10.dp, vertical = 4.dp),
                color = Color.White, fontSize = 12.sp)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!state.cameraAllowed) {
                Text(stringResource(R.string.camera_permission), color = Color.White, textAlign = TextAlign.Center)
                Button(actions.askCamera, colors = ButtonDefaults.buttonColors(LevelColors.Accent, LevelColors.OnAccent)) {
                    Text(stringResource(R.string.camera_allow))
                }
                return@Column
            }
            val distance = ar.distance
            if (distance != null) {
                Text(stringResource(R.string.ar_to_surface), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                Text(Format.metres(distance), color = LevelColors.Accent, fontFamily = FontFamily.Monospace, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            } else Text(stringResource(statusText(ar.status)), color = Color.White, textAlign = TextAlign.Center, fontSize = 15.sp)
            ar.span?.let { s ->
                Text(stringResource(R.string.ar_from_mark, Format.metres(s.straight), Format.metres(s.level),
                    (if (s.upright >= 0) "+" else "−") + Format.metres(kotlin.math.abs(s.upright)), Format.angle(s.slopeDegrees)),
                    color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ar.marked == null) Button({ if (!ar.mark()) actions.toast(R.string.ar_no_surface) },
                    colors = ButtonDefaults.buttonColors(LevelColors.Accent, LevelColors.OnAccent)) { Text(stringResource(R.string.ar_mark)) }
                else OutlinedButton(ar::clearMark) { Text(stringResource(R.string.ar_unmark), color = Color.White) }
                OutlinedButton({ actions.toast(if (ar.addPoint(state.area) != null) R.string.area_point_taken else R.string.ar_no_surface) }) {
                    Text(stringResource(R.string.area_add_metro_point), color = Color.White)
                }
                OutlinedButton({ actions.toast(if (ar.addSide(state.area) != null) R.string.area_side_taken else R.string.ar_mark_first) }) {
                    Text(stringResource(R.string.area_add_metro_side), color = Color.White)
                }
            }
            if (state.area.fromMetro > 0) Text(stringResource(R.string.ar_open_area),
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 4.dp)
                    .clickable { state.page = Page.AREA }, color = Color.White, fontSize = 13.sp)
            Text(stringResource(R.string.ar_privacy), color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

private fun statusText(status: ArState.Status) = when (status) {
    ArState.Status.STARTING -> R.string.ar_starting
    ArState.Status.UNSUPPORTED -> R.string.ar_unsupported
    ArState.Status.NEEDS_INSTALL -> R.string.ar_install
    ArState.Status.LOOK_AROUND -> R.string.ar_look_around
    ArState.Status.READY, ArState.Status.NO_SURFACE -> R.string.ar_no_surface
    ArState.Status.FAILED -> R.string.ar_failed
}
