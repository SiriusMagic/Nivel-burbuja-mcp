package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.ArPaint
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.ArDrawing
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Units
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.ArState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Metro AR» (beta): the camera through ARCore with a cross in the middle and the nine tools in a row. «＋» puts the
 * point under the cross, «Deshacer» goes back a step, «Hecho» ends a chain or an outline, a finished point can be
 * dragged, and «Captura» keeps the picture with the measures drawn on it in «Capturas».
 */
@Composable fun ArScreen(state: LevelState, actions: AppActions, camera: @Composable (Modifier) -> Unit, onBack: () -> Unit) {
    val ar = state.ar
    val unit = state.lengthUnit
    @Suppress("UNUSED_VARIABLE") val repaint = ar.revision   // figures changed inside: paint again
    val items = ar.drawing(unit)
    val grab = with(LocalDensity.current) { 32.dp.toPx() }
    val density = LocalDensity.current.density
    val accent = LevelColors.Accent
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (state.cameraAllowed) camera(Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures(onDragStart = { at ->
                ar.drawing(state.lengthUnit).filterIsInstance<ArDrawing.Dot>()
                    .filter { ar.figures.getOrNull(it.figure)?.done == true }
                    .minByOrNull { (it.at.x - at.x) * (it.at.x - at.x) + (it.at.y - at.y) * (it.at.y - at.y) }
                    ?.takeIf { (it.at.x - at.x) * (it.at.x - at.x) + (it.at.y - at.y) * (it.at.y - at.y) <= grab * grab }
                    ?.let { ar.startDrag(it.figure, it.index, at.x, at.y) }
            }, onDragEnd = ar::release, onDragCancel = ar::release) { change, _ -> ar.moveDrag(change.position.x, change.position.y) }
        }.pointerInput(Unit) {
            // The «×» on a shape's label deletes that shape.
            detectTapGestures { at ->
                ar.drawing(state.lengthUnit).filterIsInstance<ArDrawing.Label>().filter { it.figure >= 0 }
                    .firstOrNull { val x = ArDrawing.closeAt(it, density); (x.x - at.x) * (x.x - at.x) + (x.y - at.y) * (x.y - at.y) <= grab * grab / 2 }
                    ?.let { ar.remove(it.figure) }
            }
        }) {
            drawIntoCanvas { ArPaint.paint(it.nativeCanvas, items, density, accent.toArgb()) }
            val ring = if (ar.status == ArState.Status.READY) accent else Color.White.copy(alpha = 0.9f)
            drawCircle(ring, 22.dp.toPx(), style = Stroke(2.5.dp.toPx()))
            listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d -> drawLine(ring, center + d * 7.dp.toPx(), center + d * 34.dp.toPx(), 2.dp.toPx()) }
        }
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().systemBarsPadding().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)
                Text(stringResource(R.string.ar_title), Modifier.weight(1f), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 17.sp)
                Text(unit.symbol, Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClickLabel = stringResource(R.string.length_unit)) { state.changeLengthUnit(LengthUnit.entries[(unit.ordinal + 1) % LengthUnit.entries.size]) }
                    .padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontSize = 15.sp)
                RoundButton(Icons.Outlined.FlashlightOn, stringResource(R.string.flashlight), on = ar.torch) { ar.torch = !ar.torch }
                RoundButton(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.ar_help)) { ar.help = true }
                RoundButton(Icons.Outlined.PhotoLibrary, stringResource(R.string.captures_title)) { state.captureOpen = null; state.page = Page.CAPTURES }
            }
            ArModes(ar)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(10.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!state.cameraAllowed) {
                Text(stringResource(R.string.camera_permission), color = Color.White, textAlign = TextAlign.Center)
                AccentButton(stringResource(R.string.camera_allow), onClick = actions.askCamera)
                return@Column
            }
            val live = ar.figures.lastOrNull()?.let { ArDrawing.summary(it, it.measures(ar.aimed, ar.camera, ar.liveHeight), unit) }.orEmpty()
            ar.distance?.let { Text(stringResource(R.string.ar_to_surface) + " " + Units.length(it, unit), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp) }
            if (live.isNotEmpty()) Text(live, color = accent, fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            ar.distance?.takeIf { ar.figures.isEmpty() }?.let { Text(Units.length(it, unit), color = accent, fontFamily = FontFamily.Monospace, fontSize = 40.sp, fontWeight = FontWeight.Bold) }
            ar.advice?.let { Text(stringResource(adviceText(it)), color = accent, textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            Text(stringResource(if (ar.status == ArState.Status.READY) guide(ar) else statusText(ar.status)), color = Color.White, textAlign = TextAlign.Center, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundButton(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.ar_undo)) { ar.undo() }
                RoundButton(Icons.Outlined.Add, stringResource(R.string.ar_add), Modifier.size(64.dp), on = true) { if (!ar.add()) actions.toast(R.string.ar_no_surface) }
                if (ar.current?.canFinish == true) RoundButton(Icons.Outlined.Check, stringResource(R.string.ar_done)) { ar.finish() }
                RoundButton(Icons.Outlined.PhotoCamera, stringResource(R.string.ar_capture)) { if (ar.figures.isEmpty()) actions.toast(R.string.ar_nothing) else ar.captureAsked = true }
            }
            ArExtras(state)
            Text(stringResource(R.string.ar_privacy), color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, textAlign = TextAlign.Center)
        }
        if (ar.help) ArHelp(ar) { ar.help = false }
    }
}
